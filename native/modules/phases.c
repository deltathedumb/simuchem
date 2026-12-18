/* Vitra built-in module: phases (ABI 5).
   The gas phase above the liquid and everything that crosses the surface:
   - every volatile solute exchanges with the headspace by two-film transfer toward Henry's law;
   - dissolved gas far above saturation nucleates bubbles (effervescence), faster on solids and
     when stirred, and gas made in the liquid by reactions rises as bubbles;
   - an open vessel's headspace mixes with the room (fumes escape); a stoppered one keeps its gas,
     builds pressure, and its stopper pops when the closure gives;
   - water evaporates (vapour pressure, latent heat), and gas lines and cylinders move gas between
     vessels, bubbling it through a liquid or filling a headspace.
   The rates of what is seen (bubbles, fumes, steam, smoke) are kept on the vessel for drawing. */
#include "mod.h"
#include <math.h>
#include <stdio.h>
#include <string.h>

MODULE("phases", "Headspace gas, gas–liquid transfer, effervescence, evaporation, stoppers and gas lines", 35)

#define RGAS 0.0820574      /* L·atm/(mol·K): mmol = P[atm]·V[mL]/(RGAS·T) */
#define MLPMMOL 24.465      /* mL of gas per mmol at 25 °C, 1 atm */

/* Volatile solutes. kH: Henry solubility at 25 °C (M/atm); B = d ln kH / d(1/T) (K), so ΔH of solution is
   −R·B. Values from Sander (2015), Atmos. Chem. Phys. 15, 4399 (henrys-law). spc: the dissolved neutral
   species (its formula in basis terms is taken from the species table). HCl is volatile through
   p = a(H⁺)·a(Cl⁻)/K with K = 2.04×10⁶ M²/atm, ΔH −75 kJ/mol (Brimblecombe & Clegg 1988). */
typedef struct { const char *id, *label, *spc; double kH, B, mw; int g, s; } Volatile;
static Volatile VOL[] = {
  {"CO2", "CO₂", "CO2", .034, 2400, 44.01}, {"O2", "O₂", "O2aq", 1.3e-3, 1500, 32.00},
  {"NH3", "NH₃", "N", 59, 4200, 17.03}, {"H2S", "H₂S", "H2S", .10, 2100, 34.08},
  {"Cl2", "Cl₂", "Cl2aq", .092, 2000, 70.90}, {"Br2", "Br₂", "Br2aq", .73, 4100, 159.81},
  {"I2", "I₂", "I2", 3.0, 4400, 253.81},
};
#define NVOL ((int)(sizeof VOL / sizeof *VOL))
static int G_HCl = -1, G_N2 = -1, G_O2 = -1, G_Ar = -1, G_CO2 = -1, G_NH3 = -1, B_Hp = -1, B_Cl = -1, S_Hp = -1, S_Cl = -1;
static CupCapacityFn cupCap; static double roomPpm = 420;

static ClampFn clampT;
static double vaporKPa(double t) { return pow(10, 8.07131 - 1730.63 / (233.426 + t)) * .133322; }   /* water, Antoine */
static double latent(double t) { return 2501 - 2.37 * t; }                                             /* J/g */
static double khAt(const Volatile *v, double t) { return v->kH * exp(v->B * (1 / (t + 273.15) - 1 / 298.15)); }

/* Space above the liquid and solids (mL). Glassware holds more than its nominal size. */
static double brim(const Vessel *b) {
  const char *id = H->vtypes[(int)b->type].id;
  double f = !strcmp(id, "beaker") ? 1.3 : !strcmp(id, "dish") ? 1.4 : !strcmp(id, "flask") || !strcmp(id, "sidearm") ? 1.18 : !strcmp(id, "round") ? 1.12
           : !strcmp(id, "tube") || !strcmp(id, "boiling") ? 1.15 : !strcmp(id, "volumetric") ? 1.15 : !strcmp(id, "syringe") ? 1 : 1.1;
  return b->cap * f;
}
static double headVolume(const Vessel *b) {
  double solid = 0; const Result *r = READ(b);
  for (int m = 0; m < NP; m++) if (b->cake[m] > 0) solid += b->cake[m] * H->mins[m].mw / 1000 / fmax(1, H->mins[m].rho > 0 ? H->mins[m].rho : 2.5);
  (void)r; return fmax(.5, brim(b) - b->v - (b->orgKind ? b->orgV : 0) - solid);
}
/* How fast an open vessel's headspace mixes with the room (s), by the shape of its mouth. */
static double openTau(const Vessel *b, double vh) {
  const char *id = H->vtypes[(int)b->type].id;
  double t0 = !strcmp(id, "beaker") ? 8 : !strcmp(id, "dish") ? 3 : !strcmp(id, "flask") || !strcmp(id, "sidearm") ? 45 : !strcmp(id, "round") ? 90
            : !strcmp(id, "volumetric") ? 240 : !strcmp(id, "cylinder") ? 40 : !strcmp(id, "tube") || !strcmp(id, "boiling") ? 25 : 30;
  double tau = t0 * cbrt(vh / 100);
  if (b->closure == 1) tau *= 25;   /* a watch glass slows exchange but holds no pressure */
  return tau;
}
static double surfaceArea(const Vessel *b) { return 35 * H->vtypes[(int)b->type].area * pow(fmax(b->cap, 1) / 250, .66); }
static int sealed(const Vessel *b) { return b->closure >= 2; }
static double burstAtm(const Vessel *b) {
  switch ((int)b->closure) { case 2: return 1.8; case 3: return 2.4; case 4: return 1.5; case 5: return 2.0; case 6: return 4.0; default: return 1; }
}
static const char *closureName(int c) {
  static const char *N[] = {"open", "watch glass", "cork", "rubber stopper", "glass stopper", "septum", "screw cap"};
  return c >= 0 && c < 7 ? N[c] : "closure";
}
/* Room air in a volume (mmol), by gas. */
static double roomAmount(int g, double vh, double t) {
  double x = g == G_N2 ? .7808 : g == G_O2 ? .2095 : g == G_Ar ? .0093 : g == G_CO2 ? roomPpm * 1e-6 : 0;
  return x * vh / (RGAS * (t + 273.15));
}
static void fillWithRoomAir(Vessel *b) {
  double vh = headVolume(b); for (int g = 0; g < NG; g++) b->head[g] = roomAmount(g, vh, b->t);
}

/* Moves a dissolved amount (mmol of the neutral species) out of (Δ>0) or into (Δ<0) the liquid. */
static void shiftDissolved(Vessel *b, const Volatile *v, double d) {
  const Nu *nu = &H->spc[v->s].nu;   /* protons follow from electroneutrality, so the H term is not stored */
  for (int i = 0; i < nu->len; i++) if (nu->k[i] != B_Hp) b->n[nu->k[i]] -= nu->v[i] * d;
}
static double heatOf(const Volatile *v) { return 8.314e-3 * v->B; }   /* J per mmol leaving the liquid */

/* Gas made in the liquid since the last look (any module adds to gasOut): it rises as bubbles. */
static double seen[64][NG_MAX];
static void newGas(Vessel *b, int slot, double dt, double *bubbleMl) {
  if (slot < 0 || slot >= 64) return;
  for (int g = 0; g < NG; g++) {
    double d = b->gasOut[g] - seen[slot][g]; seen[slot][g] = b->gasOut[g];
    if (d > 0 && d < 1e6) { b->head[g] += d; if (b->v > 0) *bubbleMl += d * MLPMMOL; }
  }
  (void)dt;
}

static void phaseHook(Vessel *b, int slot) {
  double dt = b->step; if (!(dt > 0)) return;
  if (typeIs(b, "syringe")) return;   /* gas syringes only receive gas through lines */
  double vh = headVolume(b), T = b->t + 273.15, A = surfaceArea(b), spin = sqrt(fmax(0, b->rpm) / 600), cap = cupCap(b);
  double bubbleMl = 0, heat = 0, smoke = 0;
  int empty = 1; for (int g = 0; g < NG; g++) if (b->head[g] > 0) { empty = 0; break; }
  if (empty) fillWithRoomAir(b);
  newGas(b, slot, dt, &bubbleMl);
  int sites = b->rpm > 0 || b->boiling > 0; for (int m = 0; m < NP && !sites; m++) if (b->cake[m] > 0) sites = 1; for (int e = 0; e < NE && !sites; e++) if (b->el[e] > 0) sites = 1;
  if (b->v > 0) {
    const Result *r = READ(b);
    double kL = 2e-3 * (1 + 3 * spin), kG = .3;
    for (int i = 0; i < NVOL; i++) {
      Volatile *v = &VOL[i]; if (v->s < 0 || v->g < 0) continue;
      double c = r->c[v->s]; if (!(c > 0) && !(b->head[v->g] > 0)) continue; if (isnan(c)) c = 0;
      double kh = khAt(v, b->t), p = b->head[v->g] * RGAS * T / vh;
      /* bubbles: far above saturation the gas nucleates and leaves in bulk */
      double theta = (sites ? 1.15 : 1.8) + (sealed(b) ? fmax(0, b->pHead - 1) : 0);
      double over = c - kh * theta;
      if (over > 0) {
        double kb = (sites ? .3 : .05) * (1 + 2 * spin), out = over * b->v * -expm1(-kb * dt);
        out = fmin(out, c * b->v);
        shiftDissolved(b, v, out); b->head[v->g] += out; bubbleMl += out * MLPMMOL; heat -= out * heatOf(v); c -= out / b->v;
      }
      /* surface: two-film exchange with the headspace */
      double Hd = 1 / (kh * RGAS * T), Kol = 1 / (1 / kL + 1 / (kG * Hd));
      double lam = Kol * A * (1 / b->v + kh * RGAS * T / vh), gap = c - kh * p;
      double moved = lam > 0 ? Kol * A * gap * -expm1(-lam * dt) / lam : 0;
      if (moved > 0) moved = fmin(moved, c * b->v); else moved = fmax(moved, -b->head[v->g]);
      if (fabs(moved) > 1e-15) { shiftDissolved(b, v, moved); b->head[v->g] += moved; heat -= moved * heatOf(v); }
    }
    /* hydrochloric acid fumes: HCl(g) over the solution */
    if (G_HCl >= 0 && S_Hp >= 0 && S_Cl >= 0) {
      double aH = r->a[S_Hp], aCl = r->a[S_Cl];
      if (aH > 0 && aCl > 0) {
        double K = 2.04e6 * exp(9000 * (1 / T - 1 / 298.15)), peq = aH * aCl / K, p = b->head[G_HCl] * RGAS * T / vh;
        double rate = 2e-3 * (1 + 3 * spin) * A, moved = rate * (peq - p) / (RGAS * T) * dt;   /* gas-film limited */
        double avail = fmin(isnan(r->c[S_Hp]) ? 0 : r->c[S_Hp] * b->v, b->n[B_Cl]) * .5;
        moved = moved > 0 ? fmin(moved, avail) : fmax(moved, -b->head[G_HCl]);
        if (fabs(moved) > 1e-15) { b->n[B_Cl] -= moved; b->head[G_HCl] += moved; heat -= moved * 75; }
      }
    }
    /* water: evaporation from an open vessel; a sealed one saturates its headspace */
    double ps = vaporKPa(b->t);
    if (!sealed(b)) {
      double room = .5 * vaporKPa(25), flux = 2.0e-6 * A * fmax(0, ps - room) * (1 + spin) * (b->closure == 1 ? .1 : 1);   /* g/s */
      double g = fmin(flux * dt, fmax(0, b->v - .05 * b->cap));
      if (g > 0) { b->v -= g; heat -= g * latent(b->t); b->steam = g / dt * 1000; } else b->steam = 0;
    } else b->steam = 0;
  }
  if (b->boiling > 0) { bubbleMl += b->boiling * 1700; b->steam += b->boiling * 1000; }   /* steam bubbles, g/s → mL/s */
  /* ammonium chloride smoke where NH₃ and HCl meet above the liquid (Kp = 1.1×10⁻¹⁶ atm² at 25 °C) */
  if (G_NH3 >= 0 && G_HCl >= 0 && b->head[G_NH3] > 0 && b->head[G_HCl] > 0) {
    double pa = b->head[G_NH3] * RGAS * T / vh, pb = b->head[G_HCl] * RGAS * T / vh;
    if (pa * pb > 1.1e-16) { double x = fmin(b->head[G_NH3], b->head[G_HCl]) * .999; b->head[G_NH3] -= x; b->head[G_HCl] -= x; smoke += x * 53.49 / dt; }
  }
  /* headspace: open vessels mix with the room; sealed ones hold pressure until the closure gives */
  double ntot = 0; for (int g = 0; g < NG; g++) ntot += fmax(0, b->head[g]);
  double pw = sealed(b) ? vaporKPa(b->t) / 101.325 : 0;
  b->pHead = ntot * RGAS * T / vh + pw;
  if (sealed(b) && b->vent > 0 && b->pHead > 1.02 && ntot > 0) {   /* a delivery tube relieves the pressure */
    double f = fmin(1, (b->pHead - 1.02) * vh / (RGAS * T) / ntot);
    for (int g = 0; g < NG; g++) if (b->head[g] > 0) { double x = b->head[g] * f; b->head[g] -= x; b->vented[g] += x; }
    b->pHead = 1.02;
  }
  if (sealed(b) && b->pHead > burstAtm(b)) {
    char msg[160]; snprintf(msg, sizeof msg, "The %s gave way at %.2f atm: gas rushed out.", closureName((int)b->closure), b->pHead);
    H->note(slot, msg); b->closure = 0;
  }
  for (int g = 0; g < NG; g++) b->fume[g] = 0;
  if (!sealed(b)) {
    double tau = openTau(b, vh), f = -expm1(-dt / tau);
    for (int g = 0; g < NG; g++) {
      double room = roomAmount(g, vh, b->t), d = (b->head[g] - room) * f;
      b->head[g] -= d; if (d > 0) b->fume[g] = d / dt;
    }
    /* an open vessel cannot hold more than room pressure: gas pouring off the liquid pushes the rest out */
    double nt = 0; for (int g = 0; g < NG; g++) nt += fmax(0, b->head[g]);
    double cap1 = vh / (RGAS * T);
    if (nt > cap1) { double f2 = cap1 / nt; for (int g = 0; g < NG; g++) if (b->head[g] > 0) { double x = b->head[g] * (1 - f2); b->head[g] -= x; b->fume[g] += x / dt; } }
    b->pHead = 1;
  }
  b->bubble = bubbleMl / dt; b->smoke = smoke;
  if (heat != 0 && cap > 0) { b->t += heat / cap; if (clampT) clampT(b, -1); }
  if (b->bubble > 1e-4 || b->steam > .05) b->kin = 1;
  for (int g = 0; g < NG; g++) if (b->fume[g] > 1e-9) { b->kin = 1; break; }
  b->boiling = 0;
}

/* Puts gas into a vessel: bubbled through its liquid (absorbed up to equilibrium with the stream) or
   into its headspace. Returns the bubble volume (mL). */
static double inject(Vessel *b, int g, double mmol, int intoLiquid) {
  if (!(mmol > 0)) return 0;
  if (!intoLiquid || !(b->v > 0)) { b->head[g] += mmol; return 0; }
  const Volatile *v = NULL; for (int i = 0; i < NVOL; i++) if (VOL[i].g == g && VOL[i].s >= 0) v = &VOL[i];
  if (g == G_HCl && B_Cl >= 0) { b->n[B_Cl] += mmol; if (cupCap(b) > 0) { b->t += mmol * 75 / cupCap(b); if (clampT) clampT(b, -1); } return mmol * MLPMMOL; }
  if (!v) { b->head[g] += mmol; return mmol * MLPMMOL; }
  shiftDissolved(b, v, -mmol);
  const Result *r = READ(b);
  double c = isnan(r->c[v->s]) ? 0 : r->c[v->s], hold = khAt(v, b->t) * 1.0, back = fmax(0, fmin(mmol, (c - hold) * b->v));
  if (back > 0) { shiftDissolved(b, v, back); b->head[g] += back; }
  double cap = cupCap(b); if (cap > 0) { b->t += (mmol - back) * heatOf(v) / cap; if (clampT) clampT(b, -1); }
  return mmol * MLPMMOL;
}

/* p: closure code. Sealing traps the room air now in the headspace. */
OP(opClose) {
  UNUSED_OP; Vessel *b = vs[0]; int c = (int)p[0];
  NEED(c >= 0 && c <= 6, "Unknown closure.");
  NEED(!typeIs(b, "dish") || c <= 1, "An evaporating dish cannot be stoppered; cover it with a watch glass.");
  if (c >= 2 && !sealed(b)) fillWithRoomAir(b);
  b->closure = c; b->pHead = sealed(b) ? b->pHead : 1;
  if (np > 1) b->vent = p[1] > 0 && sealed(b) ? 1 : 0;
  if (!sealed(b)) b->vent = 0;
  out[0] = b->closure; return 1;
}
/* A gas line from vessel 0 to vessel 1 carries what vessel 0 vented through its tube (p[0]: 0 into the
   headspace, 1 bubbled into the liquid; p[1]: the step, s). out: mL moved. */
OP(opGasLine) {
  UNUSED_OP; Vessel *a = vs[0], *b = vs[1]; int into = (int)p[0]; double dt = p[1];
  NEED(nv == 2 && a != b, "A gas line joins two vessels.");
  double moved = 0, ml = 0;
  for (int g = 0; g < NG; g++) if (a->vented[g] > 0) { double x = a->vented[g]; a->vented[g] = 0; moved += x; ml += inject(b, g, x, into); }
  if (moved > 0) { b->bubble += ml / fmax(dt, 1e-6); b->kin = 1; }
  if (typeIs(b, "syringe")) {   /* the plunger moves out at room pressure; at its stop the rest leaks past */
    double n = 0; for (int g = 0; g < NG; g++) n += fmax(0, b->head[g]);
    double vol = n * RGAS * (b->t + 273.15), over = vol - b->cap;
    if (over > 0 && n > 0) { double f = b->cap / vol; for (int g = 0; g < NG; g++) b->head[g] *= f;
      if (!b->pHead) H->note(sl[1], "The plunger reached its stop: further gas leaks past it."); b->pHead = 1; }
  }
  out[0] = moved * MLPMMOL; return 1;
}
/* Gas from a cylinder: p: gas index, flow mL/min (at 25 °C, 1 atm), seconds, into liquid. out: mL delivered. */
OP(opGasFeed) {
  UNUSED_OP; Vessel *b = vs[0]; int g = (int)p[0]; double flow = p[1], dt = p[2]; int into = (int)p[3];
  NEED(g >= 0 && g < NG, "Unknown gas.");
  H->oknum(flow, 0, 2000, "Gas flow (mL/min)");
  double mmol = flow / 60 * dt / MLPMMOL, ml = inject(b, g, mmol, into);
  b->bubble += (into ? ml : 0) / fmax(dt, 1e-6); b->kin = 1;
  out[0] = mmol * MLPMMOL; return 1;
}
/* Headspace readout: out: pressure atm, volume mL, then partial pressure (atm) of every gas. */
OP(opHead) {
  UNUSED_OP; Vessel *b = vs[0]; double vh = headVolume(b), T = b->t + 273.15;
  if (typeIs(b, "syringe")) { double n = 0; for (int g = 0; g < NG; g++) n += fmax(0, b->head[g]); vh = fmax(1e-9, n * RGAS * T); }
  out[0] = b->pHead > 0 ? b->pHead : 1; out[1] = vh;
  for (int g = 0; g < NG && 2 + g < cap; g++) out[2 + g] = b->head[g] * RGAS * T / vh;
  return 2 + NG;
}
static void setPpm(double ppm) { if (ppm > 0) roomPpm = ppm; }
/* An idle vessel (nothing reacting, at its set temperature) still evaporates and its headspace still
   mixes with the room; no solve is needed for that. */
static void idle(Vessel *b, double dt, int slot) {
  (void)slot; if (!(dt > 0)) return;
  double vh = headVolume(b), spin = sqrt(fmax(0, b->rpm) / 600);
  for (int g = 0; g < NG; g++) b->fume[g] = 0;
  b->bubble = 0; b->smoke = 0;
  if (b->v > 0 && !sealed(b)) {
    double ps = vaporKPa(b->t), room = .5 * vaporKPa(25), flux = 2.0e-6 * surfaceArea(b) * fmax(0, ps - room) * (1 + spin) * (b->closure == 1 ? .1 : 1);
    double g = fmin(flux * dt, fmax(0, b->v - .05 * b->cap)); b->v -= g; b->steam = g / dt * 1000;
  }
  if (!sealed(b)) { double f = -expm1(-dt / openTau(b, vh)); for (int g = 0; g < NG; g++) b->head[g] -= (b->head[g] - roomAmount(g, vh, b->t)) * f; }
}

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->addSource("henrys-law", "Sander, Compilation of Henry's law constants (version 4.0) for water as solvent, Atmos. Chem. Phys. 15 (2015) 4399",
               "https://doi.org/10.5194/acp-15-4399-2015", "Henry solubilities and their temperature dependence");
  H->addSource("brimblecombe1988", "Brimblecombe & Clegg, The solubility and behaviour of acid gases in the marine aerosol, J. Atmos. Chem. 7 (1988) 1",
               "https://doi.org/10.1007/BF00048251", "HCl: K = a(H⁺)a(Cl⁻)/p(HCl) = 2.04×10⁶ M²/atm at 25 °C");
  static const struct { const char *id, *label; } NEW[] = {{"CO2", "CO₂"}, {"NH3", "NH₃"}, {"HCl", "HCl"}, {"H2S", "H₂S"}, {"Br2", "Br₂"}, {"I2", "I₂"}, {"NO2", "NO₂"}};
  for (size_t i = 0; i < sizeof NEW / sizeof *NEW; i++) if (H->gasIndex(NEW[i].id) < 0) H->addGas(NEW[i].id, NEW[i].label);
  H->addHook("time", phaseHook);
  H->addOp("close", opClose); H->addOp("gasline", opGasLine); H->addOp("gasfeed", opGasFeed); H->addOp("head", opHead);
  H->provide("phases.setPpm", (void *)setPpm); H->provide("phases.idle", (void *)idle);
}
/* Indices resolve after every module has registered (gases from redox and elements load later). */
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  (void)host;
  for (int i = 0; i < NVOL; i++) { VOL[i].g = H->gasIndex(VOL[i].id); VOL[i].s = H->speciesIndex(VOL[i].spc); }
  G_HCl = H->gasIndex("HCl"); G_N2 = H->gasIndex("N2"); G_O2 = H->gasIndex("O2"); G_Ar = H->gasIndex("Ar"); G_CO2 = H->gasIndex("CO2"); G_NH3 = H->gasIndex("NH3");
  B_Hp = H->basisIndex("H"); B_Cl = H->basisIndex("Cl"); S_Hp = H->speciesIndex("H"); S_Cl = H->speciesIndex("Cl");
  cupCap = (CupCapacityFn)needService("thermal.cupCapacity");
  clampT = (ClampFn)H->service("thermal.clamp");
}
