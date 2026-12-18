/* elements: the periodic table. Every element is in the stockroom in the form a laboratory really
 * holds it (metal, gas cylinder, salt, or a few accelerator-made atoms), with its aqueous ion,
 * hydrolysis, hydroxide or oxide solid and redox couple, and with radioactive decay for the
 * radioelements: real half-lives, daughters, α helium, decay heat and radon escaping from solution.
 *
 * Data: native/data/elements_chem.py builds elements_data.h from stored copies of the cited pages.
 * Each value carries an origin code that becomes a citation (see elements_chem.py). */
#include <stdarg.h>
#include "mod.h"
MODULE("elements", "The periodic table: all 118 elements, their aqueous chemistry and radioactive decay", 96)

typedef struct {
  int Z; const char *sym, *name, *group, *period, *block, *mwText; double mw;
  const char *density, *mp, *bp, *en, *origin;
  char kind; const char *form; double rho, size; int sheet; double kH, kW; int oxPassive;
  const char *ion, *ionLabel; int z; double lambda; int newIon;
  double E0; const char *eSrc; double dfH; const char *dfHSrc; double hyd; const char *hSrc;
  const char *solid; double ks; const char *kSrc; const char *solidNu; double solidMw; const char *cplx;
  const char *cpdName, *cpdFormula, *cpdNu; double cpdMw; const char *cpdHazard;
  double availMmol; const char *availText, *hazard, *note;
  int A; double half; const char *mode, *d1; double branch; const char *mode2, *d2; double Q;
  const char *existing, *natural; int cpdPhase;
} ElRow;
typedef struct { const char *sym, *id, *label; int z; double lambda; const char *sp, *solid; double ks; const char *kSrc, *solidNu; double solidMw;
                 const char *ox, *red; int n; double E0; const char *eSrc; } XIon;
typedef struct { int kind; double br, q; int dNuc, dZ, dZ2; } NucMode;
typedef struct { const char *id; int Z, A; double half; int ref, nm; NucMode m[2]; } Nuclide;
typedef struct { int nuc; double pb; } ProdCh;
typedef struct { int Z; const char *reaction; int targetA, nch; ProdCh ch[3]; const char *src; } Prod;
typedef struct { const char *sp; double eps, nm, w; const char *src; } BandRow;
typedef struct { const char *ox, *red; double k, ea, nH; const char *src, *text; } RateRow;
typedef struct { const char *sym, *nuc; double f[4]; int nc; const char *labels[4]; } IsoRow;
typedef struct { const char *sym, *id, *label, *nu; double lk, mw; const char *color, *src; double gamma, kSurf; } SolRow;
typedef struct { const char *sym, *id, *name, *formula, *nu; double mw; const char *color, *solid, *hazard; } RgRow;
typedef struct { const char *sym, *id, *name, *formula, *color; double mw, rho, size; const char *ox; int n; double E0; const char *src, *hazard; } OxRow;
#include "elements_data.h"
/* tag index of each non-reference nuclide; tag group of each element; reference nuclide of each element */
static int nucTag[NNUC], zGroup[119], zRef[119];
/* Co-precipitation of trace Ra in barite: Ra held in the (Ba,Ra)SO₄ solid solution is a tag carried
   by the barite itself, outside the aqueous chemistry. */
static int cpTag = -1, mBarite = -1, bRa = -1, bBa = -1;
#define D_RA_BARITE 1.8   /* concentration-based partition coefficient in dilute solution (Rosenberg et al. 2011) */
static double coprecipitated(const Vessel *b, int Z) { return Z == 88 && cpTag >= 0 ? fmax(0, b->tag[cpTag]) : 0; }

#define NZ 118
#define AVOG 6.02214076e23
#define MEV 1.602176634e-13
#define LN2 0.69314718055994531
static char coupleIds[NZ + 1][16];
/* Split s at sep in place (no strtok_r on every platform). */
static int split(char *s, char sep, char **out, int max) { int n = 0; out[n++] = s; for (char *c = s; *c && n < max; c++) if (*c == sep) { *c = 0; out[n++] = c + 1; } return n; }
static int zXB[NZ + 1][3], zNX[NZ + 1];   /* further components of an element (other oxidation states) */
static int zBasis[NZ + 1], zEl[NZ + 1], zReagent[NZ + 1], zCpd[NZ + 1], zSolid[NZ + 1], zGas[NZ + 1];
static int G_He = -1, G_O2 = -1, G_Rn = -1, G_Cl2 = -1;
static int bF = -1, bCl2 = -1, bCl = -1, bRn = -1;
static const ElRow *row(int Z) { return Z >= 1 && Z <= NZ ? &ROWS[Z - 1] : NULL; }
static int zOf(const char *sym) { for (int i = 0; i < NZ; i++) if (!strcmp(ROWS[i].sym, sym)) return ROWS[i].Z; return 0; }

static const char *srcOf(const char *code) {
  if (!code) return "vitra-model";
  if (!strcmp(code, "W")) return "wiki-e0";
  if (!strcmp(code, "WE")) return "wiki-elements";
  if (!strcmp(code, "WN")) return "wiki-nuclides";
  if (!strcmp(code, "NU")) return "nubase-recall";
  if (!strcmp(code, "S")) return "saylor-e0";
  if (!strcmp(code, "BM") || !strcmp(code, "BE")) return "wiki-hydrolysis";
  if (!strcmp(code, "NBS")) return "nbs-recall";
  if (!strcmp(code, "R")) return "lit-recall";
  if (!strcmp(code, "CB") || !strcmp(code, "CM") || !strcmp(code, "CN") || !strcmp(code, "CF") || !strcmp(code, "CT") || !strcmp(code, "CP")) return "cost-hydrolysis";
  if (!strcmp(code, "IU")) return "iupac-powell";
  if (!strcmp(code, "CK")) return "cruywagen2007";
  if (!strcmp(code, "CO")) return "codata-key";
  if (!strcmp(code, "OS")) return "openstax-thermo";
  if (!strcmp(code, "WK")) return "wiki-compounds";
  if (!strcmp(code, "HL")) return "henrys-law";
  if (!strcmp(code, "RB")) return "rosenberg2011";
  if (!strcmp(code, "KI")) return "kihara1999";
  if (!strcmp(code, "DS")) return "davison1983";
  if (!strcmp(code, "MG")) return "morgan1967";
  if (!strcmp(code, "BR")) return "br3-1984";
  if (!strcmp(code, "NG")) return "nea-u-2003";
  if (!strcmp(code, "HU")) return "nea-org-2005";
  if (!strcmp(code, "HS")) return "halpern-1956";
  if (!strcmp(code, "IA")) return "nubase-recall";
  if (!strcmp(code, "KC")) return "openstax-ksp";
  return "vitra-model";
}
/* The original compilation behind a code, for the citation note. */
static const char *origin(const char *code) {
  static const struct { const char *c, *t; } K[] = {{"CB", "Brown & Ekberg 2016"}, {"CM", "Baes & Mesmer 1976"}, {"CN", "NEA-TDB"}, {"CF", "Filella & May"},
    {"CT", "Thoenen et al. 2014"}, {"CP", "Powell et al. (IUPAC)"}, {"BM", "Baes & Mesmer 1976"}, {"BE", "Brown & Ekberg 2016"}, {"CK", "I = 1.0 M"},
    {"A", "estimate by analogy"}, {"R", "recalled"}};
  if (code) for (size_t i = 0; i < sizeof K / sizeof *K; i++) if (!strcmp(K[i].c, code)) return K[i].t;
  return NULL;
}
static const char *origin(const char *code);
static void C(const char *sym, const char *code, const char *fmt, ...) {
  char key[48], note[460]; va_list a; snprintf(key, sizeof key, "element:%s", sym);
  va_start(a, fmt); vsnprintf(note, 400, fmt, a); va_end(a);
  const char *o = origin(code);
  if (o && *note) { size_t n = strlen(note); snprintf(note + n, sizeof note - n, " (%s)", o); }
  H->cite(key, srcOf(code), note);
}
static const char *SUPD[] = {"⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"};
/* "Be²⁺" -> "Be", then add OH and the new charge. */
static void ohLabel(char *o, size_t cap, const char *ionLabel, int z) {
  char base[40]; snprintf(base, sizeof base, "%s", ionLabel);
  for (;;) {   /* strip trailing superscripts (UTF-8: 2 or 3 bytes) */
    size_t n = strlen(base); int cut = 0;
    static const char *tails[] = {"⁺", "⁻", "⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"};
    for (int i = 0; i < 12; i++) { size_t t = strlen(tails[i]); if (n >= t && !strcmp(base + n - t, tails[i])) { base[n - t] = 0; cut = 1; break; } }
    if (!cut) break;
  }
  int q = z - 1; char sp[16] = "";
  if (q) { if (abs(q) > 1) strcat(sp, SUPD[abs(q)]); strcat(sp, q > 0 ? "⁺" : "⁻"); }
  snprintf(o, cap, "%sOH%s", base, sp);
}
static const char *solidColor(const char *sym) {
  static const struct { const char *s, *c; } K[] = {{"Pd", "#6b4a2f"}, {"Hg", "#d9a32a"}, {"V", "#d88a2a"}, {"Sn", "#4a4a4a"}, {"U", "#e8d24a"},
    {"Np", "#8a9a6a"}, {"Pu", "#6a7a3a"}, {"Am", "#d9a0a0"}, {"Pr", "#b8d8a0"}, {"Nd", "#c8a8d0"}, {"Br", "#8a2a10"}, {"I", "#3a2a3a"}};
  for (size_t i = 0; i < sizeof K / sizeof *K; i++) if (!strcmp(K[i].s, sym)) return K[i].c;
  return "#ece8de";
}
static const char *metalColor(const ElRow *e) {
  static const struct { const char *s, *c; } K[] = {{"Au", "#d4af37"}, {"Cu", "#c7743c"}, {"C", "#2b2b2b"}, {"S", "#e8d84a"}, {"P", "#a8322a"},
    {"Se", "#5a5a5e"}, {"B", "#4a3a2a"}, {"Si", "#5d6670"}, {"Cs", "#cfc19a"}, {"Rb", "#cfc19a"}, {"Bi", "#b8a8b8"}, {"Hg", "#c8ccd0"}};
  for (size_t i = 0; i < sizeof K / sizeof *K; i++) if (!strcmp(K[i].s, e->sym)) return K[i].c;
  return "#a9afb6";
}
static int radioactive(const ElRow *e) { return e->half > 0; }

/* --------------------------------------------------------------------------------------------- */
/* Registration */
static void registerElement(const ElRow *e) {
  int Z = e->Z; Nu none = {{0}, {0}, 0};
  zBasis[Z] = zEl[Z] = zReagent[Z] = zCpd[Z] = zSolid[Z] = zGas[Z] = -1;
  C(e->sym, "WE", "%s (Z = %d): group %s, period %s, %s; atomic weight %s; density %s g/cm³; mp %s K, bp %s K; electronegativity %s; %s",
    e->name, Z, e->group, e->period, e->block, e->mwText, e->density, e->mp, e->bp, e->en, e->origin);
  C(e->sym, "M", "Stockroom limit %s per dispense: %s", e->availText, e->form);
  /* aqueous ion */
  if (e->ion) {
    int k = H->basisIndex(e->ion);
    if (e->newIon || k < 0) {
      k = H->addBasis(e->ion, e->ionLabel, e->z, isnan(e->lambda) ? 0 : e->lambda);
      Nu self = {{k}, {1}, 1}; H->addSpecies(e->ion, e->ionLabel, self, 0, 0, isnan(e->lambda) ? 0 : e->lambda);
    }
    zBasis[Z] = k;
    if (radioactive(e) || e->availMmol < 1e-9) H->basis[k].trace = 1;
    if (!isnan(e->hyd)) {
      char id[32], lab[48]; snprintf(id, sizeof id, "%sOH", e->ion); ohLabel(lab, sizeof lab, e->ionLabel, e->z);
      Nu nu = {{k, H->basisIndex("H")}, {1, -1}, 2}; H->addSpecies(id, lab, nu, e->hyd, 0, 0);
      C(e->sym, e->hSrc, "First hydrolysis constant log *K₁ = %.2f (%s + H₂O ⇌ %s + H⁺)", e->hyd, e->ionLabel, lab);
    }
    if (e->solid) {
      char id[32]; snprintf(id, sizeof id, "x%s", e->sym);
      double mw = !isnan(e->solidMw) ? e->solidMw : e->mw + 17.007 * e->z;
      Mineral *m = H->addMineral(id, e->solid, H->nu(e->solidNu), e->ks, mw, solidColor(e->sym), 0, 0);
      zSolid[Z] = (int)(m - H->mins);
      C(e->sym, e->kSrc, "%s solubility: log *K = %.2f for dissolution in acid (solid + H⁺ → %s)", e->solid, e->ks, e->ionLabel);
    }
    if (e->cplx) {   /* "id|label|nu|logK|src;..." ; an id starting "s:" is a solid */
      static char buf[4096]; snprintf(buf, sizeof buf, "%s", e->cplx);
      char *items[32]; int ni = split(buf, ';', items, 32);
      for (int ii = 0; ii < ni; ii++) {
        char *f[5]; int nf = split(items[ii], '|', f, 5);
        if (nf < 5) continue;
        double lk = atof(f[3]);
        if (!strncmp(f[0], "s:", 2)) {
          H->addMineral(f[0] + 2, f[1], H->nu(f[2]), lk, e->mw + 96.06, "#f4f2ee", 0, 0);
          C(e->sym, f[4], "%s: log Ksp = %.2f", f[1], lk);
        } else {
          H->addSpecies(f[0], f[1], H->nu(f[2]), lk, 0, 0);
          C(e->sym, f[4], "%s: log K = %.2f", f[1], lk);
        }
      }
    }
  }
  /* the element itself as a solid or liquid metal / nonmetal */
  if (e->kind == 'M' || e->kind == 'I') {
    ElSolid s = {0};
    s.id = e->sym; s.name = e->form; s.label = e->sym; s.color = metalColor(e); s.mw = e->mw; s.eta = 0; s.passLo = NAN; s.passHi = NAN;
    s.particulate = e->size < .01; s.rho = isnan(e->rho) ? 7 : e->rho; s.size = e->size; s.sheet = e->sheet;
    s.kH = e->kH; s.eaH = 0; s.kW = e->kW; s.oxPassive = e->oxPassive;
    zEl[Z] = H->addElSolid(&s);
    char id[24]; snprintf(id, sizeof id, "el:%s", e->sym);
    Reagent *r = H->addReagent(id, e->form, e->sym, "Elements", none, e->mw, 1, s.color, 0); r->metal = zEl[Z];
    zReagent[Z] = (int)(r - H->rg);
    if (e->kH > 0 || e->kW > 0) C(e->sym, "M", "Corrosion constants: acid k = %g cm/s, water %g mmol e⁻/(cm²·s) at 25 °C (model estimates calibrated to demonstrations)", e->kH, e->kW);
  } else if (e->kind == 'X') {
    zReagent[Z] = H->reagentIndex(e->existing);
    if (zReagent[Z] >= 0) zEl[Z] = H->rg[zReagent[Z]].metal;
  }
  if (zBasis[Z] < 0) { int k = H->basisIndex(e->sym); if (k >= 0 && strcmp(e->sym, "H")) zBasis[Z] = k; }
  /* redox couple: ion / element */
  if (!isnan(e->E0) && zEl[Z] >= 0 && e->ion) {
    Couple c = {0}; snprintf(coupleIds[Z], sizeof coupleIds[Z], "e:%s", e->sym); c.id = coupleIds[Z];
    int chloro = !strcmp(e->ion, "AuCl4") || !strcmp(e->ion, "PtCl4");
    c.n = !strcmp(e->ion, "AuCl4") ? 3 : abs(e->z); c.E = e->E0;
    char ox[32], red[48]; snprintf(ox, sizeof ox, "%s:1", e->ion); snprintf(red, sizeof red, "m:%s:1%s", e->sym, chloro ? " Cl:4" : "");
    c.ox = H->nu(ox); c.red = H->nu(red);
    if (!isnan(e->dfH)) c.h = chloro ? 4 * -167.16 - e->dfH : -e->dfH;
    else c.h = -c.n * 96.485 * e->E0;
    c.minPH = c.maxPH = c.revMinPH = NAN;
    H->addCouple(&c);
    C(e->sym, e->eSrc, "E°(%s/%s) = %+.4g V", e->ionLabel, e->sym, e->E0);
    if (isnan(e->dfH)) C(e->sym, "M", "Reaction enthalpy estimated as ΔG = −nFE° (%.0f kJ/mol)", c.h);
    else C(e->sym, e->dfHSrc, "ΔfH°(%s) = %.1f kJ/mol", e->ionLabel, e->dfH);
  }
  if ((e->kind == 'C' || e->kind == 'B') && e->ion) {
    if (e->kind == 'C') C(e->sym, "HL", "Cl₂ Henry's law solubility 6.1×10⁻⁴ mol/(m³·Pa) = 0.062 M/atm at 25 °C");
    Couple c = {0}; char ox[24]; snprintf(coupleIds[Z], sizeof coupleIds[Z], "e:%s", e->sym); c.id = coupleIds[Z]; c.n = 2; c.E = e->E0;
    /* HOX + H⁺ + X⁻ + 2e⁻ → 2X⁻: the halogen held as its hypohalous acid (see elements_chem.py) */
    snprintf(ox, sizeof ox, "%s:1 H:1 %s:1", e->ion, e->kind == 'C' ? "Cl" : "Br"); c.ox = H->nu(ox); c.red = H->nu(e->kind == 'C' ? "Cl:2" : "Br:2");
    c.h = e->kind == 'C' ? 2 * -167.16 + 23.4 : 2 * -121.55 + 2.59; c.minPH = c.maxPH = c.revMinPH = NAN;
    H->addCouple(&c);
    C(e->sym, e->eSrc, "E°(%s/%s⁻) = %+.4g V", e->ionLabel, e->sym, e->E0);
  }
  /* compound (or the element's only stock form) */
  if (e->cpdName) {
    char id[24]; snprintf(id, sizeof id, "cpd:%s", e->sym);
    int restricted = radioactive(e) || e->availMmol * (isnan(e->cpdMw) || e->cpdMw <= 0 ? e->mw : e->cpdMw) < 1;
    double mw = isnan(e->cpdMw) || e->cpdMw <= 0 ? e->mw : e->cpdMw;
    Reagent *r = H->addReagent(id, e->cpdName, e->cpdFormula, "Compounds", H->nu(e->cpdNu), mw, !restricted, solidColor(e->sym), 0);
    if (e->cpdPhase && zSolid[Z] >= 0) r->phase = zSolid[Z];
    if (r->phase < 0) {   /* 0.2.0.0: the salt itself, so it can sit dry in glassware; very soluble (≈2 M) */
      static char sid[NZ + 1][24], slab[NZ + 1][64]; snprintf(sid[Z], sizeof sid[Z], "salt:%s", e->sym);
      snprintf(slab[Z], sizeof slab[Z], "%s (crystals)", e->cpdFormula ? e->cpdFormula : e->sym);
      Nu n = H->nu(e->cpdNu); double lk = 0;
      for (int i = 0; i < n.len; i++) if (n.v[i] > 0 && strcmp(H->basis[n.k[i]].id, "H")) lk += n.v[i] * log10(n.v[i] * 2);
      Mineral *m = H->addMineral(sid[Z], slab[Z], n, lk, mw, solidColor(e->sym), 0, 0);
      r->phase = (int)(m - H->mins);
    }
    zCpd[Z] = (int)(r - H->rg);
    if (e->kind == 'S' || e->kind == 'J') zReagent[Z] = zCpd[Z];
  }
  if (e->kind == 'B') {
    char id[24]; snprintf(id, sizeof id, "el:%s", e->sym);
    Reagent *r = H->addReagent(id, e->form, "Br₂", "Elements", H->nu("HOBr:1 Br:1"), 159.808, 1, "#8a2a10", 0);
    if (zSolid[Z] >= 0) r->phase = zSolid[Z];
    zReagent[Z] = (int)(r - H->rg);
  }
  /* decay */
  if (radioactive(e)) {
    C(e->sym, "WN", "Isotope held: %s-%d, half-life %.4g s", e->sym, e->A, e->half);
    C(e->sym, "NU", "Decays by %s%s%s%s; about %.3g MeV per decay is deposited as heat (short-lived progeny included)",
      e->mode, e->d1 ? " to " : "", e->d1 ? e->d1 : "", e->mode2 ? " (with a minor branch)" : "", e->Q);
  }
}

static void info(const ElRow *e) {
  char line[4096];
  double half = e->half; if (zRef[e->Z] >= 0) half = NUCS[zRef[e->Z]].half;
  const char *rid = zReagent[e->Z] >= 0 ? H->rg[zReagent[e->Z]].id : "", *cid = zCpd[e->Z] >= 0 ? H->rg[zCpd[e->Z]].id : "";
  snprintf(line, sizeof line,
           "%d\t%s\t%s\t%s\t%s\t%s\t%s\t%.10g\t%s\t%s\t%s\t%s\t%s\t%c\t%s\t%s\t%d\t%.6g\t%s\t%.6g\t%s\t%s\t%.6g\t%s\t%s\t%.10g\t%s\t%s\t%s\t%d\t%.10g\t%s\t%s\t%.6g\t%s\t%s\t%.6g\t%s\t%s\t%s\t%s",
           e->Z, e->sym, e->name, e->group, e->period, e->block, e->mwText, e->mw, e->density, e->mp, e->bp, e->en, e->origin, e->kind, e->form,
           e->ionLabel ? e->ionLabel : "", e->z, e->E0, e->eSrc ? e->eSrc : "", e->hyd, e->solid ? e->solid : "", e->kSrc ? e->kSrc : "", e->ks,
           e->cpdName ? e->cpdName : "", e->cpdFormula ? e->cpdFormula : "", e->availMmol, e->availText, e->hazard, e->note, e->A, half,
           e->mode ? e->mode : "", e->d1 ? e->d1 : "", e->branch, e->mode2 ? e->mode2 : "", e->d2 ? e->d2 : "", e->Q, e->natural ? e->natural : "",
           rid, cid, e->cpdHazard ? e->cpdHazard : "");
  /* fields 41, 42: formula mass of the compound and element atoms per formula (to weigh it as the compound) */
  if (zCpd[e->Z] >= 0) { const Reagent *r = &H->rg[zCpd[e->Z]]; size_t n = strlen(line); snprintf(line + n, sizeof line - n, "\t%.10g\t%.6g", r->mw, r->n.len ? r->n.v[0] : 1); }
  else { size_t n = strlen(line); snprintf(line + n, sizeof line - n, "\t\t"); }
  H->addInfo("element", line);
}

/* --------------------------------------------------------------------------------------------- */
/* Radioactive decay ("decay" hook, every clock step, wet or dry) */
static unsigned long long rng = 0x9E3779B97F4A7C15ULL;
static double urand(void) { rng ^= rng << 13; rng ^= rng >> 7; rng ^= rng << 17; return (double)(rng >> 11) / 9007199254740992.0; }
static double amountOf(const Vessel *b, int Z) {
  double n = 0;
  if (zBasis[Z] >= 0) n += b->n[zBasis[Z]];
  for (int k = 0; k < zNX[Z]; k++) n += b->n[zXB[Z][k]];
  if (zEl[Z] >= 0) n += b->el[zEl[Z]];
  return n > 0 ? n : 0;
}
static void addElement(Vessel *b, int Z, double mmol) {
  if (Z < 1 || Z > NZ || !(mmol > 0)) return;
  if (zBasis[Z] >= 0) b->n[zBasis[Z]] += mmol;
  else if (zEl[Z] >= 0) b->el[zEl[Z]] += mmol;
  else if (zGas[Z] >= 0) b->gasOut[zGas[Z]] += mmol;
}
/* Amount of a nuclide in a vessel: a tagged nuclide is its tag; the reference (stocked) isotope is
   whatever of the element is not tagged as another isotope. */
static double nuclideAmount(const Vessel *b, int i) {
  const Nuclide *u = &NUCS[i];
  if (!u->ref) return nucTag[i] >= 0 ? fmax(0, b->tag[nucTag[i]]) : 0;
  double N = amountOf(b, u->Z) + coprecipitated(b, u->Z);
  double tagged = 0;
  for (int j = 0; j < NNUC; j++) if (NUCS[j].Z == u->Z && !NUCS[j].ref && nucTag[j] >= 0) tagged += b->tag[nucTag[j]];
  N -= tagged;
  /* rounding residue of (element − tagged nuclides) is not an atom: below 10⁻³ atom (or 10⁻¹² of the tagged amount) it is nothing */
  if (N < fmax(1e-3 * 1e3 / AVOG, 1e-12 * tagged)) return 0;
  return N;
}
/* Change an element's amount in place (decay): spread over its carriers and record it as internal. */
static void changeElement(Vessel *b, int Z, double delta) {
  if (Z < 1 || Z > NZ || delta == 0) return;
  if (delta > 0) addElement(b, Z, delta);
  else {
    double N = amountOf(b, Z); if (!(N > 0)) return;
    double f = fmax(0, 1 + delta / N);
    if (zBasis[Z] >= 0) b->n[zBasis[Z]] *= f;
    for (int k = 0; k < zNX[Z]; k++) b->n[zXB[Z][k]] *= f;
    if (zEl[Z] >= 0) b->el[zEl[Z]] *= f;
  }
  if (zGroup[Z] >= 0) b->tagInt[zGroup[Z]] += delta;
}
static void giveNuclide(Vessel *b, const NucMode *m, double mmol) {
  if (!(mmol > 0)) return;
  if (m->kind == 3) { changeElement(b, m->dZ, mmol); changeElement(b, m->dZ2, mmol); return; }   /* fission: two fragments */
  changeElement(b, m->dZ, mmol);
  if (m->dNuc >= 0 && !NUCS[m->dNuc].ref && nucTag[m->dNuc] >= 0) b->tag[nucTag[m->dNuc]] += mmol;
}
static double nucActivity(const Nuclide *u, double mmol) { return mmol * 1e-3 * AVOG * LN2 / u->half; }
static double prodStep[NNUC];   /* amount of each nuclide made during the current step */
/* 0.1.4.0: individual decays of whole atoms (fewer than 500 of a nuclide in a vessel), for the
   decay-event detector. Times are seconds on each vessel slot's own clock. */
#define NEV 8192
typedef struct { double t; int slot, nuc, kind; } DecayEvent;
static DecayEvent EV[NEV]; static long nEv; static double slotClock[64];
static void logEvent(int slot, double t, int nuc, int kind) {
  if (slot < 0 || slot >= 64) return;
  DecayEvent *e = &EV[nEv % NEV]; e->t = t; e->slot = slot; e->nuc = nuc; e->kind = kind; nEv++;
}
static void giveNuclide(Vessel *b, const NucMode *m, double mmol);
/* Decays of one nuclide in one step: the stock present at the start decays with f = 1 − e^(−λΔt);
   what was made during the step (constant rate) decays with g = 1 − (1 − e^(−λΔt))/(λΔt). Nuclides
   are in parent-before-daughter order, so a step carries short-lived progeny down the chain and a
   nuclide much shorter-lived than the step sits at its secular-equilibrium amount. */
static void decayHook(Vessel *b, int slot) {
  double dt = b->step; if (!(dt > 0)) return;
  double t0 = slot >= 0 && slot < 64 ? slotClock[slot] : 0; if (slot >= 0 && slot < 64) slotClock[slot] += dt;
  double heat = 0, moved = 0;
  static double amt[NNUC];
  for (int i = 0; i < NNUC; i++) { amt[i] = nuclideAmount(b, i); prodStep[i] = 0; }
  for (int i = 0; i < NNUC; i++) {
    const Nuclide *u = &NUCS[i]; double N = amt[i], P = prodStep[i];
    if (!(N > 0) && !(P > 0)) continue;
    double x = LN2 / u->half * dt, f = -expm1(-x), g = x > 1e-6 ? 1 + expm1(-x) / x : x / 2;
    double d = N * f + P * g, atoms = (N + P) * 1e-3 * AVOG;
    int whole = atoms < 500; double perAtom = 0; int k = 0;
    if (whole) {   /* a few hundred atoms or fewer: each atom decays or not, so counts stay whole */
      int n0 = (int)floor(N * 1e-3 * AVOG + .5), n1 = (int)floor(P * 1e-3 * AVOG + .5);
      for (int j = 0; j < n0; j++) if (urand() < f) k++;
      for (int j = 0; j < n1; j++) if (urand() < g) k++;
      perAtom = 1e3 / AVOG; d = k * perAtom;
      if (k == 0) continue;
    }
    if (!(d > 0)) continue;
    double cp = u->ref ? coprecipitated(b, u->Z) : 0, inCp = cp > 0 ? d * cp / fmax(1e-300, N + P) : 0;
    if (inCp > 0) { b->tag[cpTag] = fmax(0, b->tag[cpTag] - inCp); }   /* decays inside the crystal */
    changeElement(b, u->Z, -(d - inCp));
    if (!u->ref && nucTag[i] >= 0) b->tag[nucTag[i]] = fmax(0, b->tag[nucTag[i]] - d);
    double d1 = u->nm > 1 ? d * u->m[1].br : 0;
    if (whole && u->nm > 1) { int to1 = 0; for (int j = 0; j < k; j++) if (urand() < u->m[1].br) to1++; d1 = to1 * perAtom;
      for (int j = 0; j < k; j++) logEvent(slot, t0 + urand() * dt, i, u->m[j < to1 ? 1 : 0].kind); }
    else if (whole) for (int j = 0; j < k; j++) logEvent(slot, t0 + urand() * dt, i, u->m[0].kind);
    double d0 = d - d1;
    for (int j = 0; j < u->nm; j++) {
      double dj = j ? d1 : d0; if (!(dj > 0)) continue;
      giveNuclide(b, &u->m[j], dj);
      if (u->m[j].dNuc >= 0) prodStep[u->m[j].dNuc] += dj;
      if (u->m[j].kind == 0 && G_He >= 0) b->gasOut[G_He] += dj;
      heat += dj * 1e-3 * AVOG * u->m[j].q * MEV;
    }
    moved += d;
  }
  /* Dissolved radon leaves an open vessel like any dissolved gas. Open surface ≈ 35 cm² for a 250 mL
     beaker (scaled by the vessel's shape factor); liquid-film transfer velocity ≈ 1e-3 cm/s for an
     unstirred surface, faster when stirred (model estimate). This is real loss, not internal. */
  if (b->v > 0 && bRn >= 0 && b->n[bRn] > 0) {
    double area = 35 * H->vtypes[(int)b->type].area * pow(b->cap / 250, .66), spin = sqrt(fmax(0, b->rpm) / 600);
    double alpha = 1e-3 * (1 + 3 * spin) * area / b->v, loss = b->n[bRn] * -expm1(-alpha * dt);
    /* every radon isotope escapes alike: scale their tags here and book the change as internal */
    int g = zGroup[86];
    if (g >= 0) { double f = 1 - loss / fmax(1e-300, amountOf(b, 86)); for (int t = 0; t < *H->NTAG; t++) if (H->tags[t].group == g) b->tag[t] *= f; b->tagInt[g] -= loss; }
    b->n[bRn] -= loss; if (G_Rn >= 0) b->gasOut[G_Rn] += loss; moved += loss;
  }
  if (heat > 0 && b->v > 0) { CupCapacityFn cap = (CupCapacityFn)H->service("thermal.cupCapacity"); if (cap) b->t += heat / fmax(1e-6, cap(b)); }
  if (b->v > 0 && moved / b->v > 1e-10) b->kin = 1;
}

/* Ra follows barite: (Ra/Ba)solid = D·(Ra/Ba)solution. Uptake approaches that balance over about an
   hour as the fine precipitate recrystallizes; release when barite dissolves is fast. Model of a
   homogeneous solid solution with a measured partition coefficient. */
static void coprecipHook(Vessel *b, int slot) {
  (void)slot; if (cpTag < 0 || mBarite < 0 || bRa < 0 || bBa < 0) return;
  double dt = b->step; if (!(dt > 0)) return;
  double Bs = fmax(0, b->cake[mBarite]), x = fmax(0, b->tag[cpTag]), Raq = fmax(0, b->n[bRa]);
  if (!(Bs > 0) && !(x > 0)) return;
  if (!(Raq > 0) && !(x > 0)) return;
  double move;
  if (!(Bs > 0)) move = -x;
  else {
    double Baq = fmax(1e-30, b->n[bBa] - Bs), tot = Raq + x, target = D_RA_BARITE * Bs * tot / (Baq + D_RA_BARITE * Bs);
    double tau = target > x ? 3600 : 60; move = (target - x) * -expm1(-dt / tau);
  }
  if (fabs(move) < 1e-30) return;
  if (move > Raq) move = Raq;
  b->n[bRa] -= move; b->tag[cpTag] = fmax(0, x + move);
  if (zGroup[88] >= 0) b->tagInt[zGroup[88]] -= move;
}

/* Saturation concentration (M) of O₂ in water under air (pO₂ 0.2095 atm) at t °C. */
static int bO2 = -1;
static double o2sat(double t) {
  double pw = pow(10, 8.07131 - 1730.63 / (233.426 + t)) / 760;   /* water vapour (Antoine), atm */
  return 1.3e-3 * exp(1500 * (1 / (t + 273.15) - 1 / 298.15)) * .2095 * fmax(0, 1 - pw);
}
/* Open vessels exchange O₂ with the room: same liquid-film law as radon (k_L ≈ 1e-3 cm/s still,
   faster when stirred; open surface ≈ 35 cm² for a 250 mL beaker). */

/* --------------------------------------------------------------------------------------------- */
/* Operations */
static double massNow(const Vessel *b) { return READ(b)->mass; }
/* p: Z, form (0 element as stocked, 1 compound), amount mmol of the element. out[0] mmol taken. */

/* ---------- accelerator production of the superheavy elements ----------
   No stock of these elements exists: atoms are made one at a time in heavy-ion fusion and must be
   used within seconds to minutes. A run is modelled at a standard facility: 1 particle-µA of beam
   (6.24×10¹² ions/s) on a 0.5 mg/cm² target; a recoil separator and He/KCl gas jet bring 40 % of the
   recoils to the chemistry in about 2 s (typical of TASCA/GARIS gas-jet setups, model values).
   Atoms are made at random times during the run (Poisson statistics from the measured cross
   section); each one then follows its own decay chain through the transfer and the rest of the
   collection, so what reaches the vessel is whatever has survived, daughters included. */
#define BEAM_PPS 6.2415e12
#define TARGET_MG_CM2 0.5
#define BEAM_EFF 0.40
#define BEAM_TRANSFER_S 2.0
#define BEAM_MAX_H 2000.0
static const Prod *prodOf(int Z) { for (int i = 0; i < NPROD; i++) if (PRODS[i].Z == Z) return &PRODS[i]; return NULL; }
static double prodRate(const Prod *P, int c) {   /* atoms made per second in the target */
  return P->ch[c].pb * 1e-36 * BEAM_PPS * TARGET_MG_CM2 * 1e-3 / P->targetA * AVOG;
}
static long poisson(double mean) {
  if (!(mean > 0)) return 0;
  if (mean < 30) { double L = exp(-mean), p = 1; long k = 0; do { k++; p *= urand(); } while (p > L); return k - 1; }
  double u1 = fmax(1e-300, urand()), u2 = urand(), z = sqrt(-2 * log(u1)) * cos(2 * M_PI * u2);
  long k = (long)floor(mean + sqrt(mean) * z + .5); return k < 0 ? 0 : k;
}
/* out[1..4]: atoms made, atoms transferred, atoms of the element present at the end, amount delivered (mmol) */
/* online = 1: one clock step of a running beam (hours = step / 3600). Atoms made in the step reach the
   vessel one transfer time later, so each has lived the transfer plus a random part of the step. */
static void beamRun(Vessel *b, int slot, const Prod *P, double hours, int online, double *out) {
  double T = hours * 3600, made = 0, moved = 0, delivered = 0;
  static double endN[NNUC]; double elZ[128]; memset(endN, 0, sizeof endN); memset(elZ, 0, sizeof elZ);
  for (int c = 0; c < P->nch; c++) {
    long N = poisson(prodRate(P, c) * T); made += N;
    long sim = N > 20000 ? 20000 : N; double w = sim ? (double)N / sim : 0, per = w * 1e3 / AVOG;
    for (long j = 0; j < sim; j++) {
      if (urand() >= BEAM_EFF) continue;                     /* lost in the separator or the gas jet */
      double left = online ? BEAM_TRANSFER_S + T * urand() : T * urand();   /* time from formation to now */
      if (left < BEAM_TRANSFER_S) continue;                  /* still in the capillary when the beam stops */
      moved += w;
      int n = P->ch[c].nuc, z1 = 0, z2 = 0; double t = 0;
      for (int guard = 0; guard < 64; guard++) {
        double life = -log(fmax(1e-300, 1 - urand())) * NUCS[n].half / LN2;
        if (t + life >= left) break;                         /* survives as n */
        t += life;
        const NucMode *m = &NUCS[n].m[NUCS[n].nm > 1 && urand() < NUCS[n].m[1].br ? 1 : 0];
        if (online && t >= BEAM_TRANSFER_S && w == 1 && slot >= 0 && slot < 64) logEvent(slot, slotClock[slot] - (left - t), n, m->kind);   /* decayed in the vessel */
        if (m->kind == 3) { z1 = m->dZ; z2 = m->dZ2; n = -1; break; }
        if (m->dNuc >= 0) { n = m->dNuc; continue; }
        z1 = m->dZ; n = -1; break;
      }
      if (n >= 0) endN[n] += per;
      else { if (z1 > 0 && z1 < 128) elZ[z1] += per; if (z2 > 0 && z2 < 128) elZ[z2] += per; }
    }
  }
  double present = 0; char list[512] = ""; int nl = 0;
  for (int n = 0; n < NNUC; n++) if (endN[n] > 0) {
    changeElement(b, NUCS[n].Z, endN[n]);
    if (!NUCS[n].ref && nucTag[n] >= 0) b->tag[nucTag[n]] += endN[n];
    delivered += endN[n];
    double atoms = endN[n] * 1e-3 * AVOG;
    if (NUCS[n].Z == P->Z) present += atoms;
    if (nl < (int)sizeof list - 48) nl += snprintf(list + nl, sizeof list - nl, "%s%s ×%.0f", nl ? ", " : "", NUCS[n].id, atoms);
  }
  for (int z = 1; z < 128; z++) if (elZ[z] > 0) { changeElement(b, z, elZ[z]); delivered += elZ[z]; }
  if (online) { out[1] = made; out[2] = moved; out[3] = present; out[4] = delivered; if (delivered > 0) b->kin = 1; return; }
  char note[900];
  snprintf(note, sizeof note, "Beam %.3g h on %s: %.0f atoms made, %.0f reached the vessel. %s%s",
           hours, P->reaction, made, moved, nl ? "Present at the end of the run: " : "Nothing survived to the end of the run: every atom decayed on the way or during collection.", list);
  H->note(slot, note);
  out[1] = made; out[2] = moved; out[3] = present; out[4] = delivered;
}

OP(opElement) {
  UNUSED_OP; Vessel *b = vs[0]; int slot = sl[0], Z = (int)p[0], form = (int)p[1]; double mmol = p[2];
  const ElRow *e = row(Z); NEED(e != NULL, "Unknown element.");
  NEED(mmol > 0 && isfinite(mmol), "Enter an amount.");
  const Prod *P = prodOf(Z);
  if (P) {   /* superheavy: an accelerator run; mmol carries the hours of beam */
    NEED(form == 2 || form == 3, "%s cannot be stocked: order an accelerator run (beam time in hours).", e->name);
    NEED(isfinite(mmol), "Enter the beam time in hours.");
    NEED(b->v > 0, "The gas jet delivers the atoms into a solution: put solvent in the vessel first.");
    if (form == 3) { beamRun(b, slot, P, mmol, 1, out); out[0] = out[4]; return 5; }   /* one step of an online beam */
    double m0 = massNow(b);
    beamRun(b, slot, P, mmol, 0, out);
    b->q = 0; H->runHooks("phase", b, slot);
    SettleFn settle = (SettleFn)needService("handling.settle"); settle(b, m0, slot);
    out[0] = out[4]; return 5;
  }
  double m0 = massNow(b);
  char kind = form == 1 && zCpd[Z] >= 0 ? 'S' : e->kind;
  int rid = form == 1 && zCpd[Z] >= 0 ? zCpd[Z] : zReagent[Z];   /* no separate compound: the stock form */
  switch (kind) {
  case 'M': case 'I': case 'X':
    NEED(zEl[Z] >= 0, "%s has no solid form here.", e->name);
    b->el[zEl[Z]] += mmol;
    if (b->v > 0 && form == 0) {
      if (Z == 19) H->note(slot, "Potassium skates on the water and the hydrogen ignites with a lilac flame.");
      else if (Z == 37 || Z == 55) H->note(slot, "The metal explodes on contact with water; the hydrogen ignites.");
      else if (Z == 11 && mmol > 4) H->note(slot, "Sodium melts into a ball and fizzes; with a larger piece the hydrogen can ignite (yellow flame).");
      else if (Z == 3) H->note(slot, "Lithium floats and fizzes steadily.");
    }
    break;
  case 'G': {
    int g = zGas[Z]; if (g >= 0) b->gasOut[g] += mmol;
    H->note(slot, b->v > 0 ? "Bubbled through and vented." : "The gas fills the vessel and drifts away.");
    break; }
  case 'F': {
    NEED(b->v > 0, "Fluorine needs water to react with; add water first.");
    NEED(bF >= 0, "Fluoride is not registered.");
    /* 2 F₂ + 2 H₂O → 4 HF + O₂, ΔH = −759 kJ per 2 F₂ (NBS ΔfH of HF(aq) −332.6 and H₂O −285.8 kJ/mol). */
    b->n[bF] += 2 * mmol; if (G_O2 >= 0) b->gasOut[G_O2] += mmol / 2;
    CupCapacityFn cap = (CupCapacityFn)H->service("thermal.cupCapacity");
    if (cap) b->t += 379.4 * mmol / fmax(1e-6, cap(b));
    H->note(slot, "Fluorine reacts at once with water: HF forms and oxygen bubbles off.");
    break; }
  case 'C': {
    NEED(bCl2 >= 0, "Chlorine is not registered.");
    /* At 1 atm the water takes 0.0618 M molecular Cl₂ (Henry, Sander 2023) plus what hydrolyses to
       HOCl + HCl (Kac 4.2×10⁻⁴): 0.091 M of chlorine in all. The rest escapes. */
    double room = b->v > 0 ? fmax(0, .0914 * b->v - b->n[bCl2]) : 0, take = fmin(mmol, room);
    b->n[bCl2] += take; b->n[bCl] += take; if (G_Cl2 >= 0) b->gasOut[G_Cl2] += mmol - take;
    if (mmol - take > 1e-9) H->note(slot, "The solution is saturated with chlorine; the rest escapes.");
    break; }
  case 'D':
    if (b->v > 0 && bRn >= 0) b->n[bRn] += mmol; else if (G_Rn >= 0) b->gasOut[G_Rn] += mmol;
    break;
  case 'B': case 'J': case 'S': default: {
    NEED(rid >= 0, "%s is not stocked in that form.", e->name);
    const Reagent *r = &H->rg[rid];
    NEED(b->v > 0 || r->phase >= 0, "%s comes only as a solution: put solvent in the vessel first.", r->name);
    for (int i = 0; i < r->n.len; i++) b->n[r->n.k[i]] += r->n.v[i] * mmol / (r->n.v[0] > 0 ? r->n.v[0] : 1);
    if (r->phase >= 0 && !H->mins[r->phase].phantom) {   /* lands as a solid that dissolves over time */
      double per = r->n.v[0] > 0 ? r->n.v[0] : 1, d = H->mins[r->phase].size0 > 0 ? H->mins[r->phase].size0 : .01;
      b->cake[r->phase] += mmol / per; if (!(b->size[r->phase] > 0)) b->size[r->phase] = d;
    }
    break; }
  }
  /* isotopic composition of the stock: p[3] picks one (0 is the stockroom default) */
  { int comp = np > 3 ? (int)p[3] : 0;
    for (int i = 0; i < NISOROW; i++) { const IsoRow *x = &ISOROWS[i]; if (zOf(x->sym) != Z) continue;
      NEED(comp >= 0 && comp < x->nc, "Unknown isotopic composition.");
      for (int j = 0; j < NNUC; j++) if (!strcmp(NUCS[j].id, x->nuc) && nucTag[j] >= 0) b->tag[nucTag[j]] += mmol * x->f[comp]; } }
  b->q = 0;
  H->runHooks("phase", b, slot);
  SettleFn settle = (SettleFn)needService("handling.settle"); settle(b, m0, slot);
  out[0] = mmol; return 1;
}
/* Decay events since index p[0] for vessel slot p[1] (−1: all). out: next index, count, then per event
   (time s, slot, Z, A, kind 0 α 1 β⁻ 2 EC 3 SF 4 IT, energy MeV: α particle energy, fission ~170). */
OP(opEvents) {
  UNUSED_OP; long since = (long)p[0]; int want = np > 1 ? (int)p[1] : -1, n = 0;
  if (since < nEv - NEV) since = nEv - NEV;
  if (since < 0) since = 0;
  for (long i = since; i < nEv && 2 + 6 * (n + 1) <= cap; i++) {
    const DecayEvent *e = &EV[i % NEV]; if (want >= 0 && e->slot != want) continue;
    const Nuclide *u = &NUCS[e->nuc]; double E = 0;
    for (int j = 0; j < u->nm; j++) if (u->m[j].kind == e->kind) E = e->kind == 0 ? u->m[j].q * (u->A - 4) / u->A : u->m[j].q;
    double *o = out + 2 + 6 * n; o[0] = e->t; o[1] = e->slot; o[2] = u->Z; o[3] = u->A; o[4] = e->kind; o[5] = E; n++;
  }
  out[0] = (double)nEv; out[1] = n; return 2 + 6 * n;
}
/* out: total Bq, decay heat W, count, then (Z, Bq, mmol) for every radioelement present. Natural
   ⁴⁰K and ⁸⁷Rb are included in the activity. */
/* out: total Bq, decay heat W, count, then (Z, A, Bq, mmol) for every radionuclide present.
   Natural ⁴⁰K and ⁸⁷Rb are included in the activity (A = 40, 87). */
OP(opRadiation) {
  UNUSED_OP; const Vessel *b = vs[0]; double tot = 0, W = 0; int n = 0;
#define PUT(z, a, act, mm) do { tot += (act); if (3 + 4 * (n + 1) <= cap) { out[3 + 4 * n] = (z); out[4 + 4 * n] = (a); out[5 + 4 * n] = (act); out[6 + 4 * n] = (mm); n++; } } while (0)
  for (int i = 0; i < NNUC; i++) {
    const Nuclide *u = &NUCS[i]; double N = nuclideAmount(b, i); if (!(N > 0)) continue;
    double A = nucActivity(u, N);
    for (int j = 0; j < u->nm; j++) W += A * u->m[j].br * u->m[j].q * MEV;
    PUT(u->Z, u->A, A, N);
  }
  double K = amountOf(b, 19), Rb = amountOf(b, 37);
  if (K > 0) PUT(19, 40, K * 1e-3 * AVOG * 1.17e-4 * LN2 / (1.248e9 * 3.15576e7), K * 1.17e-4);
  if (Rb > 0) PUT(37, 87, Rb * 1e-3 * AVOG * .2783 * LN2 / (4.97e10 * 3.15576e7), Rb * .2783);
#undef PUT
  out[0] = tot; out[1] = W; out[2] = n; return 3 + 4 * n;
}

/* ---------- reaction enthalpies ----------
   Temperature dependence (van 't Hoff) for reactions registered without one. Values are ΔH° of the
   reaction as Vitra writes it, kJ/mol. MINTEQA2 v4 data (from NIST SRD 46) are used where its reaction
   maps one to one onto Vitra's; for Cr(III) and Hg(II), whose MINTEQ master species are Cr(OH)₂⁺ and
   Hg(OH)₂, the values are recombined to start from Cr³⁺ and Hg²⁺. MINTEQ's NH₄⁺-based ammine entries
   are not used: they do not convert consistently to NH₃. Only reactions that still have ΔH = 0 change. */
static void enthalpies(void) {
  static const struct { const char *id; double dh; const char *src; } T[] = {
    /* hydrolysis M + n H₂O ⇌ M(OH)n + n H⁺ */
    {"CuOH1", 35.81, "minteq-v4"}, {"CaOH1", 64.11, "minteq-v4"}, {"MnOH1", 55.81, "minteq-v4"}, {"SrOH1", 60.81, "minteq-v4"},
    {"BaOH1", 60.81, "minteq-v4"}, {"NiOH1", 51.81, "minteq-v4"}, {"CdOH", 54.81, "minteq-v4"}, {"Cd2OH", 45.81, "minteq-v4"},
    {"TlOH", 56.81, "minteq-v4"}, {"UO2OH", 47.81, "minteq-v4"}, {"U2O4OH2", 41.82, "minteq-v4"}, {"U3O6OH5", 108.05, "minteq-v4"},
    {"CrOH1", 51.71, "minteq-v4"}, {"CrOH2", 129.62, "minteq-v4"}, {"HgOH", 20.81, "minteq-v4"}, {"HgOH2", 39.72, "minteq-v4"},
    {"SiOOH3", 20.0, "minteq-v4"}, {"SiO2OH2", 61.0, "minteq-v4"}, {"H2AsO3", 27.41, "minteq-v4"},
    /* chloride, fluoride, sulfate, phosphate complexes */
    {"HgCl", -23.0, "minteq-v4"}, {"HgCl2", -52.70, "minteq-v4"}, {"HgCl3", -54.30, "minteq-v4"}, {"HgCl4", -61.0, "minteq-v4"}, {"HgOHCl", -3.0, "minteq-v4"},
    {"ZnCl1", 5.4, "minteq-v4"}, {"ZnCl2", 37.0, "minteq-v4"}, {"ZnCl3", 40.0, "minteq-v4"}, {"ZnCl4", 45.86, "minteq-v4"},
    {"CuCl1", 8.3, "minteq-v4"}, {"AgCl1", -12.0, "minteq-v4"}, {"AgCl2", -16.0, "minteq-v4"}, {"Fe3Cl1", 23.0, "minteq-v4"},
    {"PbCl1", 8.7, "minteq-v4"}, {"PbCl2", 12.0, "minteq-v4"}, {"PbCl3", 4.0, "minteq-v4"}, {"NiCl1", 2.0, "minteq-v4"}, {"CoCl1", 2.0, "minteq-v4"},
    {"CdCl", 1.0, "minteq-v4"}, {"CdCl2", 3.0, "minteq-v4"}, {"CdCl3", 10.0, "minteq-v4"},
    {"AlF1", 4.6, "minteq-v4"}, {"AlF2", 8.3, "minteq-v4"}, {"AlF3", 8.7, "minteq-v4"}, {"AlF4", 8.7, "minteq-v4"},
    {"Fe3F1", 10.0, "minteq-v4"}, {"Fe3F2", 17.0, "minteq-v4"}, {"Fe3F3", 29.0, "minteq-v4"}, {"MgF1", 13.0, "minteq-v4"}, {"CaF1", 14.0, "minteq-v4"},
    {"MnSO41", 8.7, "minteq-v4"}, {"SrSO41", 8.0, "minteq-v4"}, {"NiSO41", 5.8, "minteq-v4"}, {"CoSO41", 6.2, "minteq-v4"},
    {"CaP", 12.97, "minteq-v4"}, {"CaHP", -3.0, "minteq-v4"}, {"CaH2P", -6.0, "minteq-v4"}, {"MgP", 12.97, "minteq-v4"}, {"MgHP", -3.0, "minteq-v4"}, {"MgH2P", -4.69, "minteq-v4"},
    /* organic ligands and EDTA */
    {"HCit", 3.35, "minteq-v4"}, {"H2Cit", 1.30, "minteq-v4"}, {"H3Cit", -2.76, "minteq-v4"}, {"HTart", -0.75, "minteq-v4"}, {"H2Tart", -3.68, "minteq-v4"},
    {"HGly", -44.35, "minteq-v4"}, {"H2Gly", -48.45, "minteq-v4"}, {"HSal", -3.01, "minteq-v4"}, {"HBz", -0.46, "minteq-v4"}, {"HFm", 0.17, "minteq-v4"},
    {"PbAc1", -0.4, "minteq-v4"}, {"PbAc2", -0.8, "minteq-v4"}, {"ZnAc1", 8.3, "minteq-v4"}, {"CuAc1", 7.1, "minteq-v4"}, {"CuAc2", 12.0, "minteq-v4"}, {"CaAc1", 4.0, "minteq-v4"},
    {"PbEDTA", -54.81, "minteq-v4"}, {"AlEDTA", 52.72, "minteq-v4"}, {"ZnEDTA", -19.25, "minteq-v4"}, {"CuEDTA", -34.73, "minteq-v4"}, {"NiEDTA", -30.96, "minteq-v4"},
    {"CoEDTA", -15.0, "minteq-v4"}, {"FeEDTA", -16.74, "minteq-v4"}, {"Fe3EDTA", -11.30, "minteq-v4"}, {"MnEDTA", -19.25, "minteq-v4"}, {"MgEDTA", 13.81, "minteq-v4"},
    {"CaEDTA", -25.52, "minteq-v4"}, {"SrEDTA", -17.0, "minteq-v4"}, {"BaEDTA", -20.50, "minteq-v4"},
    /* oxyanions */
    {"HSeO3", -5.02, "minteq-v4"}, {"HMoO4", 20.0, "minteq-v4"}, {"H2MoO4", -26.0, "minteq-v4"}, {"Mo7O24", -228.0, "minteq-v4"},
    {"OCl", 14.4, "morris1966"},
  };
  /* Solids: ΔH° of dissolution as Vitra writes it. Hydroxides whose log K is in OH⁻ form (oh > 0) get
     MINTEQ's H⁺-form value plus oh·55.84 kJ/mol (water ionization); sulfides get MINTEQ's HS⁻-form value
     plus 49.4 kJ/mol (HS⁻ ⇌ S²⁻ + H⁺). Solids whose MINTEQ log K differs from Vitra's by more than about
     one unit are a different solid and are left alone. Solids with a solubility curve already have it. */
  static const struct { const char *id; double dh; } M[] = {
    {"CuHyd", 55.26}, {"CaHyd", -16.94}, {"MgHyd", -2.32}, {"ZnHyd", 31.06}, {"MnHyd", 14.67}, {"AgO", 66.06}, {"NiHyd", 15.72},
    {"CrHyd", 8.13}, {"Fe3Hyd", -73.37}, {"xCd", -94.62}, {"xHg", -78.62}, {"xU", -49.79}, {"xAs", 29.98},
    {"FeC", -16.0}, {"ZnC", -15.84}, {"BaC", 4.0}, {"MnC", -1.88}, {"AgC", 42.15}, {"PbCO3", 24.79}, {"NiCO3", -41.59}, {"CoCO3", -12.76},
    {"AgBr", 84.5}, {"AgI", 110.0}, {"PbBr2", 35.5}, {"CaF2", 8.0}, {"MgF2", -8.0}, {"SrF2", 4.0}, {"BaF2", 4.0}, {"PbF2", 20.0},
    {"AgS", 17.0}, {"PbSO4", 12.0}, {"PbCrO4", 44.18}, {"BaCrO4", 33.0}, {"AgCrO4", 62.0},
    {"CuS", 146.4}, {"ZnS", 79.4}, {"PbS", 129.4}, {"FeS", 38.4}, {"AgS2", 276.4}, {"MnS", 17.4},
  };
  for (size_t i = 0; i < sizeof M / sizeof *M; i++) {
    int m = H->mineralIndex(M[i].id); if (m < 0 || H->mins[m].dh != 0 || H->mins[m].hasPoints) continue;
    H->mins[m].dh = M[i].dh;
    char key[96], note[160]; snprintf(key, sizeof key, "mineral:%s", M[i].id);
    snprintf(note, sizeof note, "ΔH° of dissolution %+.2f kJ/mol (van 't Hoff temperature dependence)", M[i].dh);
    H->cite(key, "minteq-v4", note);
  }
  for (size_t i = 0; i < sizeof T / sizeof *T; i++) {
    int s = H->speciesIndex(T[i].id); if (s < 0 || H->spc[s].dh != 0) continue;
    H->spc[s].dh = T[i].dh;
    char key[96], note[160]; snprintf(key, sizeof key, "species:%s", T[i].id);
    snprintf(note, sizeof note, "ΔH° = %+.2f kJ/mol (van 't Hoff temperature dependence)", T[i].dh);
    H->cite(key, T[i].src, note);
  }
}

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->addSource("wiki-elements", "Wikipedia, List of chemical elements", "https://en.wikipedia.org/wiki/List_of_chemical_elements",
               "Atomic weights, densities, melting and boiling points, electronegativities, origin");
  H->addSource("wiki-nuclides", "Wikipedia, List of elements by stability of isotopes; List of radioactive nuclides by half-life",
               "https://en.wikipedia.org/wiki/List_of_elements_by_stability_of_isotopes", "Half-lives of the longest-lived and of laboratory isotopes");
  H->addSource("wiki-e0", "Wikipedia, Standard electrode potential (data page)", "https://en.wikipedia.org/wiki/Standard_electrode_potential_(data_page)",
               "Standard reduction potentials, 25 °C");
  H->addSource("saylor-e0", "General Chemistry: Principles, Patterns, and Applications, Appendix E: Standard Reduction Potentials (CRC data)",
               "https://saylordotorg.github.io/text_general-chemistry-principles-patterns-and-applications-v1.0/s33-appendix-e-standard-reduction-.html",
               "Standard reduction potentials, 25 °C");
  H->addSource("wiki-hydrolysis", "Wikipedia, Hydrolysis constant (Baes & Mesmer 1976; Brown & Ekberg 2016)", "https://en.wikipedia.org/wiki/Hydrolysis_constant",
               "First hydrolysis constants and hydroxide/oxide solubility constants at infinite dilution, 25 °C");
  H->addSource("nbs-recall", "NBS Tables of Chemical Thermodynamic Properties (Wagman et al. 1982)", "",
               "Ion enthalpies of formation. Recalled values, not checked against a fetched copy in this build");
  H->addSource("lit-recall", "Standard compilations (NEA-TDB, NIST SRD 46, CRC Handbook)", "",
               "Constants recalled from standard compilations, not checked against a fetched copy in this build");
  H->addSource("nubase-recall", "NUBASE2020 / NNDC decay data", "https://www.nndc.bnl.gov/nudat3/",
               "Decay modes, branchings and decay energies. Recalled values, not checked against a fetched copy in this build");
  H->addSource("cost-hydrolysis", "COST Action CA18202 compilation of hydrolysis constants (equilibriumdata.github.io)", "https://equilibriumdata.github.io/hydrolysis.html",
               "Hydrolysis and solubility constants at infinite dilution, 298 K, side by side from Baes & Mesmer 1976, Brown & Ekberg 2016, NEA-TDB, IUPAC and others");
  H->addSource("iupac-powell", "Powell et al., IUPAC Technical Reports on Hg(II) (2005) and Cd(II) (2011) speciation", "https://doi.org/10.1351/pac200577040739",
               "Critically evaluated chloro and hydroxo complex constants at infinite dilution");
  H->addSource("cruywagen2007", "Cruywagen & Kriek, Complexation of palladium(II) with chloride and hydroxide, J. Coord. Chem. 60 (2007) 439", "https://doi.org/10.1080/00958970600873588",
               "Pd(II) chloro complexes at 25 °C, I = 1.0 M");
  H->addSource("codata-key", "CODATA Key Values for Thermodynamics (Cox, Wagman & Medvedev 1989)", "https://www.codata.info/resources/databases/key1.html",
               "Enthalpies of formation of aqueous ions");
  H->addSource("openstax-thermo", "OpenStax Chemistry 2e, Appendix G: Standard Thermodynamic Properties", "https://openstax.org/books/chemistry-2e/pages/g-standard-thermodynamic-properties-for-selected-substances",
               "Enthalpies of formation");
  H->addSource("wiki-compounds", "Wikipedia articles on the compounds (Radium sulfate, Iodine, Chlorine, Bromine, Hypochlorous acid, Hypobromous acid, Arsenic trioxide)", "https://en.wikipedia.org/wiki/Radium_sulfate",
               "Solubility products, solubilities and hydrolysis constants quoted in the article infoboxes");
  H->addSource("henrys-law", "Sander, Compilation of Henry's law constants v5.0.0 (2023)", "https://henrys-law.org",
               "Gas solubilities in water at 298.15 K");
  H->addSource("rosenberg2011", "Rosenberg, Metz & Ganor, Co-precipitation of radium in high ionic strength systems (Geochim. Cosmochim. Acta 2011)", "https://cris.bgu.ac.il/en/publications/co-precipitation-of-radium-in-high-ionic-strength-systems-2-kinet-2/",
               "Ra/barite partition coefficient 1.8 ± 0.1 in dilute solution");
  H->addSource("br3-1984", "Formation constants of tribromide and pentabromide, J. Solution Chem. (vapor partitioning, 5–80 °C)", "https://doi.org/10.1007/BF00646261",
               "K(Br₂ + Br⁻ ⇌ Br₃⁻) = 16.73 at 25 °C");
  H->addSource("kihara1999", "Kihara et al., A critical evaluation of the redox properties of uranium, neptunium and plutonium ions in acidic aqueous solutions (IUPAC Technical Report), Pure Appl. Chem. 71 (1999) 1771", "https://doi.org/10.1351/pac199971091771",
               "Standard potentials of the U, Np and Pu couples");
  H->addSource("davison1983", "Davison & Seed, The kinetics of the oxidation of ferrous iron in synthetic and natural waters, Geochim. Cosmochim. Acta 47 (1983) 67", "https://ui.adsabs.harvard.edu/abs/1983GeCoA..47...67D/abstract",
               "k = 2×10¹³ M⁻² atm⁻¹ min⁻¹ in −d[Fe(II)]/dt = k[Fe(II)]pO₂[OH⁻]² (Stumm & Lee rate law)");
  H->addSource("morgan1967", "Morgan, Chemical equilibria and kinetic properties of manganese in natural waters (1967); von Langen et al., Oxidation kinetics of manganese(II) in seawater (1997)", "https://repository.geologyscience.ru/handle/123456789/20982",
               "Homogeneous Mn(II) oxygenation rate law and rate constant");
  H->addSource("minteq-v4", "MINTEQA2 version 4 thermodynamic database as distributed with PHREEQC (minteq.v4.dat), derived from NIST Critical Stability Constants (SRD 46)",
               "https://github.com/usgs-coupled/phreeqc3/blob/master/database/minteq.v4.dat", "Reaction enthalpies ΔH° at 25 °C");
  H->addSource("morris1966", "Morris, The acid ionization constant of HOCl from 5 to 35 °C, J. Phys. Chem. 70 (1966) 3798", "https://doi.org/10.1021/j100884a007",
               "pKa = 3000.0/T − 10.0686 + 0.0253·T; ΔH° of ionization 14.4 kJ/mol at 25 °C");
  H->addSource("wiki-isotopes", "Wikipedia, Isotopes of rutherfordium … oganesson (isotope tables and fusion cross-section tables, NUBASE2020 half-lives)",
               "https://en.wikipedia.org/wiki/Isotopes_of_flerovium", "Half-lives, decay branches and production cross sections of the superheavy nuclides");
  H->addSource("nagame2002", "Nagame et al., Production cross sections of ²⁶¹Rf and ²⁶²Db in bombardments of ²⁴⁸Cm with ¹⁸O and ¹⁹F ions, J. Nucl. Radiochem. Sci. 3 (2002) 85",
               "https://www.jstage.jst.go.jp/article/jnrs2000/3/1/3_1_85/_article", "σ(²⁴⁸Cm(¹⁸O,5n)²⁶¹Rf) = 13 ± 3 nb at 94 MeV; 11 nb for the 2.1 s state (Haba et al., Phys. Rev. C 2011)");
  H->addSource("nea-u-2003", "Guillaumont et al., Update on the Chemical Thermodynamics of Uranium, Neptunium, Plutonium, Americium and Technetium (NEA-TDB vol. 5, 2003)", "https://www.oecd-nea.org/jcms/pl_13950",
               "Uranyl and U(IV) complex and solid constants at I = 0, 25 °C. Recalled values, not checked against a fetched copy in this build");
  H->addSource("nea-org-2005", "Hummel et al., Chemical Thermodynamics of Compounds and Complexes of U, Np, Pu, Am, Tc, Se, Ni and Zr with Selected Organic Ligands (NEA-TDB vol. 9, 2005)", "https://www.oecd-nea.org/jcms/pl_14272",
               "Oxalate, citrate and acetate complexes. Recalled values");
  H->addSource("halpern-1956", "Halpern & Smith, Kinetics of the oxidation of uranium(IV) by molecular oxygen in aqueous perchloric acid solution, Can. J. Chem. 34 (1956) 1419", "https://doi.org/10.1139/v56-182",
               "−d[U(IV)]/dt = k[U(IV)][O₂]/[H⁺], k ≈ 2×10¹⁴ exp(−22 000/RT) s⁻¹");
  H->addSource("openstax-ksp", "Introductory Chemistry (OpenStax/BCcampus), Appendix C: Solubility Constants for Compounds at 25 °C (CRC Handbook values)",
               "https://opentextbc.ca/introductorychemistry/back-matter/appendix-solubility-constants-for-compounds-at-25c/", "Solubility products at 25 °C; stored copy in native/data/ksp_crc.txt");
  H->addSource("vitra-model", "Vitra model estimate", "", "No literature value was found; chosen to reproduce common laboratory behaviour");
  static const struct { const char *id, *label, *sym; } GASES[] = {{"He", "He", "He"}, {"Ne", "Ne", "Ne"}, {"Ar", "Ar", "Ar"}, {"Kr", "Kr", "Kr"},
    {"Xe", "Xe", "Xe"}, {"N2", "N₂", "N"}, {"Rn", "Rn", "Rn"}, {"Cl2", "Cl₂", "Cl"}};
  for (size_t i = 0; i < sizeof GASES / sizeof *GASES; i++) H->addGas(GASES[i].id, GASES[i].label);
  for (int i = 0; i < NZ; i++) registerElement(&ROWS[i]);
  for (int i = 0; i < NXION; i++) {
    const XIon *x = &XIONS[i]; int Z = zOf(x->sym); if (!Z || zNX[Z] >= 3) continue;
    int k = H->addBasis(x->id, x->label, x->z, x->lambda);
    Nu self = {{k}, {1}, 1}; H->addSpecies(x->id, x->label, self, 0, 0, x->lambda);
    if (row(Z)->half > 0) H->basis[k].trace = 1;
    zXB[Z][zNX[Z]++] = k;
    if (x->sp) {
      static char buf[2048]; snprintf(buf, sizeof buf, "%s", x->sp);
      char *items[16]; int ni = split(buf, ';', items, 16);
      for (int j = 0; j < ni; j++) { char *f[5]; if (split(items[j], '|', f, 5) < 5) continue;
        H->addSpecies(f[0], f[1], H->nu(f[2]), atof(f[3]), 0, 0); C(x->sym, f[4], "%s: log K = %.2f", f[1], atof(f[3])); }
    }
    if (x->solid) {
      char id[32]; snprintf(id, sizeof id, "x%s", x->id);
      H->addMineral(id, x->solid, H->nu(x->solidNu), x->ks, x->solidMw, solidColor(x->sym), 0, 0);
      C(x->sym, x->kSrc, "%s solubility: log *K = %.2f", x->solid, x->ks);
    }
    Couple c = {0}; static char cids[64][16]; snprintf(cids[i], sizeof cids[i], "x:%s", x->id); c.id = cids[i];
    c.n = x->n; c.E = x->E0; c.ox = H->nu(x->ox); c.red = H->nu(x->red); c.h = -x->n * 96.485 * x->E0;
    c.minPH = c.maxPH = c.revMinPH = NAN;
    H->addCouple(&c);
    C(x->sym, x->eSrc, "E° = %+.3f V for %s ⇌ %s (%d e⁻)", x->E0, x->ox, x->red, x->n);
  }
  /* 0.2.0.0 depth data: further solids, stock compounds, absorption bands and slow redox pairs */
  for (int i = 0; i < NSOLROW; i++) { const SolRow *x = &SOLROWS[i];
    Mineral *m = H->addMineral(x->id, x->label, H->nu(x->nu), x->lk, x->mw, x->color, 0, 0);
    if (x->gamma > 0) m->gamma = x->gamma;
    if (x->kSurf > 0) m->kSurf = x->kSurf;
    C(x->sym, x->src, "%s: log K = %.2f for %s", x->label, x->lk, x->nu); }
  for (int i = 0; i < NRGROW; i++) { const RgRow *x = &RGROWS[i];
    Nu full = H->nu(x->nu), n = {{0}, {0}, 0}; int bh = H->basisIndex("H");   /* protons follow from charge balance */
    for (int j = 0; j < full.len; j++) if (full.k[j] != bh) { n.k[n.len] = full.k[j]; n.v[n.len] = full.v[j]; n.len++; }
    Reagent *r = H->addReagent(x->id, x->name, x->formula, "Compounds", n, x->mw, 1, x->color, 0);
    if (x->solid && *x->solid) { int m = H->mineralIndex(x->solid); if (m >= 0) r->phase = m; }
    if (x->hazard && *x->hazard) C(x->sym, "M", "%s: %s", x->name, x->hazard); }
  for (int i = 0; i < NOXROW; i++) { const OxRow *x = &OXROWS[i];   /* redox-active solids (oxides that dissolve by oxidation) */
    ElSolid e = {0}; e.id = x->id; e.name = x->name; e.label = x->formula; e.color = x->color; e.mw = x->mw; e.passLo = e.passHi = NAN;
    e.particulate = 1; e.rho = x->rho; e.size = x->size;
    int k = H->addElSolid(&e); static char rid[16][32], cid[16][24]; snprintf(rid[i], sizeof rid[i], "cpd:%s", x->id); snprintf(cid[i], sizeof cid[i], "s:%s", x->id);
    Nu none = {{0}, {0}, 0}; Reagent *r = H->addReagent(rid[i], x->name, x->formula, "Compounds", none, x->mw, 1, x->color, 0); r->metal = k;
    char red[40]; snprintf(red, sizeof red, "m:%s:1", x->id);
    Couple c = {0}; c.id = cid[i]; c.n = x->n; c.E = x->E0; c.ox = H->nu(x->ox); c.red = H->nu(red); c.h = -x->n * 96.485 * x->E0;
    c.minPH = c.maxPH = c.revMinPH = NAN; c.redOnly = 1;   /* only dissolves: the crystal never forms from solution here */
    H->addCouple(&c);
    C(x->sym, x->src, "%s: E° = %+.3f V for %s + %de⁻ ⇌ %s", x->name, x->E0, x->ox, x->n, x->formula);
    if (x->hazard && *x->hazard) C(x->sym, "M", "%s: %s", x->name, x->hazard); }
  { void (*band)(const char *, double, double, double) = (void (*)(const char *, double, double, double))H->service("optics.band");
    if (band) for (int i = 0; i < NBANDROW; i++) band(BANDROWS[i].sp, BANDROWS[i].eps, BANDROWS[i].nm, BANDROWS[i].w); }
  for (int i = 0; i < NRATEROW; i++) { const RateRow *x = &RATEROWS[i]; char id[80]; double pr[3] = {x->k, x->ea, x->nH};
    snprintf(id, sizeof id, "pair:%s+%s", x->ox, x->red); H->addRate(id, pr, 3);
    const char *sym = strchr(x->red, ':') ? x->red + 2 : x->red; char el[4] = {0}; el[0] = sym[0]; if (sym[1] >= 'a' && sym[1] <= 'z') el[1] = sym[1];
    C(el, x->src, "%s", x->text); }
  /* Dissolved oxygen: water in contact with air holds O₂ at its Henry's-law saturation. */
  bO2 = H->addBasis("O2aq", "O₂(aq)", 0, 0);
  { Nu self = {{bO2}, {1}, 1}; H->addSpecies("O2aq", "O₂(aq)", self, 0, 0, 0); }
  { Couple c = {0}; c.id = "O2aq"; c.n = 4; c.E = 1.229 + 0.0147871 * -log10(1.3e-3); c.ox = H->nu("O2aq:1 H:4"); c.red = H->nu(""); c.h = 2 * -285.83 + 11.7;
    c.oxOnly = 1; c.minPH = c.maxPH = c.revMinPH = NAN; H->addCouple(&c); }
  { Couple c = {0}; c.id = "MnOx"; c.n = 2; c.E = 1.224; c.ox = H->nu("m:MnO2:1 H:4"); c.red = H->nu("Mn:1"); c.h = -272.38;
    c.redOnly = 1; c.minPH = c.maxPH = c.revMinPH = NAN; H->addCouple(&c); }   /* Mn(II) → MnO₂ by dissolved O₂ (redox: K_O2_MN) */
  C("O", "HL", "O₂ Henry's law solubility 1.3×10⁻⁵ mol/(m³·Pa) = 1.3×10⁻³ M/atm at 25 °C, d ln H/d(1/T) = 1500 K; with humid air at 1 atm, water at 25 °C holds 8.4 mg/L");
  C("O", "MG", "Mn(II) oxygenation −d[Mn(II)]/dt = k[Mn(II)][O₂][OH⁻]², k = 4×10¹² M⁻³ d⁻¹ (confirmed 1.7×10¹² by von Langen et al. 1997); Ea 60 kJ/mol model estimate");
  C("O", "DS", "Fe(II) oxygenation −d[Fe(II)]/dt = k[Fe(II)]pO₂[OH⁻]², k = 2×10¹³ M⁻² atm⁻¹ min⁻¹; activation energy 96 kJ/mol (model estimate)");
  H->provide("air.o2sat", (void *)o2sat);
  G_He = H->gasIndex("He"); G_O2 = H->gasIndex("O2"); G_Rn = H->gasIndex("Rn"); G_Cl2 = H->gasIndex("Cl2");
  for (size_t i = 0; i < sizeof GASES / sizeof *GASES; i++) zGas[zOf(GASES[i].sym)] = H->gasIndex(GASES[i].id);
  zGas[1] = H->gasIndex("H2"); zGas[8] = H->gasIndex("O2");
  bF = H->basisIndex("F"); bCl2 = H->basisIndex("HOCl"); bCl = H->basisIndex("Cl"); bRn = H->basisIndex("Rn");
  /* Nuclides: the stocked isotope of each element is its reference; every other nuclide the decay
     chains produce is a tag carried by the element's components and metal. */
  for (int z = 0; z <= NZ; z++) { zGroup[z] = -1; zRef[z] = -1; }
  for (int i = 0; i < NNUC; i++) { nucTag[i] = -1; if (NUCS[i].ref) zRef[NUCS[i].Z] = i; }
  for (int i = 0; i < NNUC; i++) {
    const Nuclide *u = &NUCS[i]; int Z = u->Z; if (u->ref) continue;
    if (zGroup[Z] < 0) {
      int nb = 0, ne = 0, bs[4], es[1];
      if (zBasis[Z] >= 0) { bs[nb++] = zBasis[Z]; H->basis[zBasis[Z]].trace = 1; }
      for (int k = 0; k < zNX[Z] && nb < 4; k++) { bs[nb++] = zXB[Z][k]; H->basis[zXB[Z][k]].trace = 1; }
      if (zEl[Z] >= 0) { es[ne++] = zEl[Z]; H->els[zEl[Z]].trace = 1; }
      if (!nb && !ne) continue;
      char gid[16]; snprintf(gid, sizeof gid, "Z%d", Z);
      zGroup[Z] = H->addTagGroup(gid, bs, nb, es, ne, NULL, 0);
    }
    char label[24]; snprintf(label, sizeof label, "%s", u->id);
    nucTag[i] = H->addTag(u->id, label, zGroup[Z]);
  }
  mBarite = H->mineralIndex ? H->mineralIndex("Barite") : -1; bRa = H->basisIndex("Ra"); bBa = H->basisIndex("Ba");
  if (mBarite >= 0) {
    int mins[1] = {mBarite}; int g = H->addTagGroup("Barite", NULL, 0, NULL, 0, mins, 1);
    cpTag = H->addTag("Ra@Barite", "Ra in (Ba,Ra)SO₄", g);
    C("Ra", "RB", "Co-precipitates with barite: partition coefficient (Ra/Ba)solid/(Ra/Ba)solution = 1.8 in dilute solution");
    H->addHook("time", coprecipHook);
  }
  for (int i = 0; i < NNUC; i++) {   /* every element a chain passes through is kept down to single atoms */
    if (zBasis[NUCS[i].Z] >= 0) H->basis[zBasis[NUCS[i].Z]].trace = 1;
    for (int j = 0; j < NUCS[i].nm; j++) { int zs[2] = {NUCS[i].m[j].dZ, NUCS[i].m[j].dZ2}; for (int q = 0; q < 2; q++) if (zs[q] > 0 && zBasis[zs[q]] >= 0) H->basis[zBasis[zs[q]]].trace = 1; }
  }
  for (int i = 0; i < NZ; i++) {
    const ElRow *e = &ROWS[i];
    /* daughters can be present at the atom scale: keep their ions down to single atoms */
    const char *ds[2] = {e->d1, e->d2};
    for (int j = 0; j < 2; j++) if (ds[j]) {
      char buf[16], *parts[2]; snprintf(buf, sizeof buf, "%s", ds[j]); int np2 = split(buf, '+', parts, 2);
      for (int q = 0; q < np2; q++) { int z = zOf(parts[q]); if (z && zBasis[z] >= 0) H->basis[zBasis[z]].trace = 1; }
    }
    info(e);
  }
  for (int i = 0; i < NISOROW; i++) {   /* isotopic compositions on offer: Z, labels (one row per element) */
    const IsoRow *x = &ISOROWS[i]; int seen = 0; for (int j = 0; j < i; j++) if (!strcmp(ISOROWS[j].sym, x->sym)) seen = 1;
    if (seen) continue;
    char line[512]; int n = snprintf(line, sizeof line, "%d", zOf(x->sym));
    for (int j = 0; j < x->nc; j++) n += snprintf(line + n, sizeof line - n, "\t%s", x->labels[j]);
    H->addInfo("isotopes", line);
  }
  for (int i = 0; i < NNUC; i++) {   /* nuclide table for the element card: id, Z, A, half-life, reference, modes */
    const Nuclide *u = &NUCS[i]; char line[512]; int n = snprintf(line, sizeof line, "%s\t%d\t%d\t%.10g\t%d", u->id, u->Z, u->A, u->half, u->ref);
    static const char *KN[] = {"α", "β⁻", "EC", "SF", "IT"};
    for (int j = 0; j < u->nm && n < (int)sizeof line - 80; j++)
      n += snprintf(line + n, sizeof line - n, "\t%s\t%.6g\t%s\t%d\t%.6g", KN[u->m[j].kind], u->m[j].br, u->m[j].dNuc >= 0 ? NUCS[u->m[j].dNuc].id : "", u->m[j].dZ,
                    u->m[j].kind == 1 ? u->m[j].q / 0.4 : u->m[j].kind == 3 ? u->m[j].q / 0.85 : u->m[j].q);   /* decay energy, MeV */
    H->addInfo("nuclide", line);
  }
  for (int i = 0; i < NPROD; i++) {   /* production table for the element card and the run planner */
    const Prod *P = &PRODS[i]; char line[640];
    int n = snprintf(line, sizeof line, "%d\t%s\t%d\t%s\t%.6g\t%.3g\t%.3g\t%.3g\t%.0f", P->Z, P->reaction, P->targetA, P->src,
                     BEAM_PPS, TARGET_MG_CM2, BEAM_EFF, BEAM_TRANSFER_S, BEAM_MAX_H);
    for (int c = 0; c < P->nch && n < (int)sizeof line - 80; c++)
      n += snprintf(line + n, sizeof line - n, "\t%s\t%.6g\t%.6g", NUCS[P->ch[c].nuc].id, P->ch[c].pb, prodRate(P, c) * 3600);
    H->addInfo("production", line);
  }
  H->addOp("element", opElement);
  H->addOp("radiation", opRadiation);
  H->addOp("events", opEvents);
  H->addHook("decay", decayHook);
  enthalpies();
}
