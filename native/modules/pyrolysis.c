/* pyrolysis (0.2.0.0): what heat does to solids. Dehydration of hydrates and hydroxides, the bicarbonate
 * → carbonate step, sublimation of ammonium chloride and the oxidation of UO₂ to U₃O₈ in air.
 *
 * Each reaction runs first order in the solid it consumes, with a rate constant that is 1/300 s at its
 * onset temperature and follows an Arrhenius law around it (k = k_on·exp(−Ea/R·(1/T − 1/T_on))), so it
 * creeps below the onset and races above it. The reaction heat is taken from (or given to) the sample.
 * Onsets are the temperatures at which the change is quick on a hot plate or in a crucible, from the
 * thermogravimetric literature (CRC Handbook; Greenwood & Earnshaw): they are approximate. */
#include "mod.h"
MODULE("pyrolysis", "Heating solids: dehydration, carbonate and ammonium salt decomposition, oxidation in air", 45)

typedef struct {
  const char *from;      /* mineral id, or "s:<id>" for a redox-active solid */
  const char *to;        /* product solid (mineral id or "s:<id>"), or NULL */
  double ratio;          /* mol product per mol consumed */
  const char *gas1; double g1; const char *gas2; double g2;   /* gases released per mol consumed */
  double water;          /* g of water vapour released per mol consumed */
  double onset, ea, dh;  /* °C; kJ/mol; kJ per mol consumed (positive = absorbs heat) */
  int wet;               /* 1: also runs with liquid present (suspension); 0: only once the solid is dry */
  int air;               /* 1: needs air (an open or loosely covered vessel) */
  const char *note;
} Pyro;

/* ΔH from NBS ΔfH° (Wagman et al. 1982) with water and gases in the gas phase. */
static const Pyro P[] = {
  {"sol:NaHCO3", "sol:Na2CO3", .5, "CO2", .5, NULL, 0, 9.01, 110, 105, 64.4, 0, 0, "Sodium bicarbonate breaks down to sodium carbonate, giving off CO₂ and steam."},
  {"sol:CuSO4", "CuSO4anh", 1, NULL, 0, NULL, 0, 90.08, 120, 90, 299.6, 0, 0, "The blue crystals lose their water and turn to white anhydrous copper(II) sulfate."},
  {"CuHyd", "Tenorite", 1, NULL, 0, NULL, 0, 18.02, 80, 80, 54.7, 1, 0, "Blue copper(II) hydroxide darkens to black copper(II) oxide."},
  {"ZnHyd", "Zincite", 1, NULL, 0, NULL, 0, 18.02, 130, 100, 56.3, 0, 0, "Zinc hydroxide loses water: white zinc oxide (yellow while hot)."},
  {"MgHyd", "Periclase", 1, NULL, 0, NULL, 0, 18.02, 350, 150, 81.0, 0, 0, "Magnesium hydroxide loses water to magnesium oxide."},
  {"sol:NH4Cl", NULL, 0, "NH3", 1, "HCl", 1, 0, 300, 120, 176.0, 0, 0, "Ammonium chloride sublimes: NH₃ and HCl rise and recombine as white smoke on cooler glass."},
  {"s:UO2s", "s:U3O8s", 1.0 / 3, NULL, 0, NULL, 0, 0, 300, 90, -106.6, 0, 1, "UO₂ glows and oxidizes in air to olive-black U₃O₈."},
};
#define NPY ((int)(sizeof P / sizeof *P))
static int src[NPY], dst[NPY], srcEl[NPY], dstEl[NPY], g1[NPY], g2[NPY];
static CupCapacityFn cupCap;

static int solidIndex(const char *id, int *isEl) {
  *isEl = 0; if (!id) return -1;
  if (!strncmp(id, "s:", 2)) { for (int e = 0; e < NE; e++) if (!strcmp(H->els[e].id, id + 2)) { *isEl = 1; return e; } return -1; }
  return H->mineralIndex(id);
}
static double have(const Vessel *b, int i, int el) { return i < 0 ? 0 : el ? b->el[i] : b->cake[i]; }
static void take(Vessel *b, int i, int el, double x) { if (i < 0) return; if (el) b->el[i] = fmax(0, b->el[i] - x); else b->cake[i] = fmax(0, b->cake[i] - x); }
static void give(Vessel *b, int i, int el, double x) {
  if (i < 0 || !(x > 0)) return;
  if (el) b->el[i] += x; else { if (!(b->size[i] > 0)) b->size[i] = H->mins[i].size0 > 0 ? H->mins[i].size0 : 5e-4; b->cake[i] += x; }
}

static void heat(Vessel *b, int slot) {
  double dt = b->step; if (!(dt > 0)) return;
  int wetNow = b->v > 1e-6, airy = b->closure <= 1;
  for (int i = 0; i < NPY; i++) {
    if (src[i] < 0 || (P[i].to && dst[i] < 0)) continue;
    if (wetNow && !P[i].wet) continue;
    if (P[i].air && !airy) continue;
    double n = have(b, src[i], srcEl[i]); if (!(n > 1e-12)) continue;
    double T = b->t + 273.15, Ton = P[i].onset + 273.15;
    if (T < Ton - (wetNow ? 15 : 60)) continue;   /* in suspension only near the onset; dry solids creep a little below it */
    double k = exp(-P[i].ea * 1000 / 8.314462618 * (1 / T - 1 / Ton)) / 300;
    double x = n * -expm1(-k * dt); if (!(x > 1e-12)) continue;
    /* heat: endothermic steps cool the solid (and stall at their onset), the oxidation warms it */
    double cap = cupCap(b) + 30;
    take(b, src[i], srcEl[i], x);
    if (P[i].to) give(b, dst[i], dstEl[i], x * P[i].ratio);
    if (g1[i] >= 0) b->gasOut[g1[i]] += x * P[i].g1;
    if (g2[i] >= 0) b->gasOut[g2[i]] += x * P[i].g2;
    /* water released by a dry solid leaves as steam with the hot air; the oxygen for U₃O₈ comes from the room */
    b->t -= x * P[i].dh / cap;   /* mmol × kJ/mol = J */
    b->kin = 1;
    if (x > 1e-6 && n > 1e-6 && x / n > .02) H->note(slot, P[i].note);
  }
}

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  /* the products that the other modules do not have */
  Mineral *m;
  m = H->addMineral("CuSO4anh", "CuSO₄ (anhydrous, white)", H->nu("Cu:1 SO4:1"), 3.0, 159.61, "#f1efe8", 0, 0); m->gamma = .8;   /* takes up water again at once: very soluble */
  m = H->addMineral("Tenorite", "CuO (black)", H->nu("Cu:1 H:-2"), 7.62, 79.55, "#1d1b1a", 0, 0); m->gamma = .8; m->kSurf = 2e-7;   /* Wagman: CuO + 2H⁺ → Cu²⁺ + H₂O */
  m = H->addMineral("Zincite", "ZnO (white)", H->nu("Zn:1 H:-2"), 11.12, 81.38, "#f6f6f2", 0, 0); m->gamma = .8; m->kSurf = 2e-7;
  m = H->addMineral("Periclase", "MgO (white)", H->nu("Mg:1 H:-2"), 21.58, 40.30, "#f6f6f4", 0, 0); m->gamma = .8; m->kSurf = 2e-7;
  H->addSource("pyro-onsets", "Decomposition temperatures: CRC Handbook of Chemistry and Physics; Greenwood & Earnshaw, Chemistry of the Elements (2nd ed.); reaction enthalpies from NBS ΔfH° (Wagman et al. 1982)",
               "https://doi.org/10.1201/9781003254287", "Onset temperatures are where the change is quick on a hot plate or in a crucible; approximate");
  H->cite("mineral:Tenorite", "pyro-onsets", "CuO; log *K = 7.62 for CuO + 2H⁺ → Cu²⁺ + H₂O (from NBS ΔfG°); forms on heating Cu(OH)₂ (it does not precipitate from cold solution)");
  H->addHook("time", heat); H->addHook("dry", heat);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  (void)host;
  for (int i = 0; i < NPY; i++) {
    src[i] = solidIndex(P[i].from, &srcEl[i]); dst[i] = solidIndex(P[i].to, &dstEl[i]);
    g1[i] = P[i].gas1 ? H->gasIndex(P[i].gas1) : -1; g2[i] = P[i].gas2 ? H->gasIndex(P[i].gas2) : -1;
    /* published for the recipe book: what heating this solid makes, and at what temperature */
    char line[512]; snprintf(line, sizeof line, "%s\t%s\t%.6g\t%.6g\t%d\t%d\t%s", P[i].from, P[i].to ? P[i].to : "", P[i].ratio, P[i].onset, P[i].wet, P[i].air, P[i].note);
    H->addInfo("pyro", line);
  }
  cupCap = (CupCapacityFn)needService("thermal.cupCapacity");
}
