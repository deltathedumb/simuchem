/* solvents: second liquid phases. Toluene (with mutual solubility in water) and octanol upper layers,
 * liquid–liquid extraction of the five markers and moving organic layers between vessels.
 * Aqueous Tol in mmol, the toluene layer in equivalent neat mL. Mutual solubilities interpolate
 * IUPAC–NIST mass fractions (mg/kg), held at the last point outside each range. */
#include "mod.h"
MODULE("solvents", "Toluene and octanol layers and liquid–liquid extraction", 50)

static int B_Tol, B_Et;
static SettleFn settle;
static const double tolMW = 92.1384, tolDensity = .8623;
#define tolM (tolDensity * 1000 / tolMW)
typedef struct { double a, w, rt, rw; } TolSat;
static double interp(const double (*d)[2], int n, double t) {
  for (int i = 1; i < n; i++) if (t <= d[i][0]) return d[i - 1][1] + (d[i][1] - d[i - 1][1]) * (t - d[i - 1][0]) / (d[i][0] - d[i - 1][0]);
  return d[n - 1][1];
}
static TolSat satWaterTol(double t) {
  static const double A[][2] = {{0, 690}, {5, 630}, {10, 590}, {20, 570}, {25, 526}, {30, 590}, {40, 640}, {45, 660}, {55, 860}};
  static const double W[][2] = {{0, 250}, {10, 360}, {20, 470}, {25, 550}, {30, 610}, {40, 740}, {50, 980}, {60, 1500}, {70, 2100}, {80, 2900}};
  TolSat s; s.a = interp(A, 9, t) / 1e6; s.w = interp(W, 10, t) / 1e6;
  s.rt = s.a / (1 - s.a) / tolDensity; s.rw = s.w / (1 - s.w) * tolDensity; return s;
}
/* Antoine fit, kPa */
static double vaporTol(double t) {
  double T = t + 273.15;
  return 100 * (T < 318 ? pow(10, 4.14157 - 1377.578 / (T - 50.507)) : pow(10, 4.07827 - 1343.943 / (T - 53.773)));
}
static int isTol(const Vessel *b) { return b->orgKind == ORG_TOL; }
static double totalTol(const Vessel *b) { return b->n[B_Tol] + (isTol(b) ? (b->orgV - b->orgWater) * tolM : 0); }
static void clearOrg(Vessel *b) { b->orgKind = 0; b->orgV = 0; b->orgWater = 0; memset(b->orgN, 0, sizeof b->orgN); }
/* "phase" hook: split toluene and water between the layers. */
static void balanceTol(Vessel *b, int slot) {
  (void)slot;
  double inventory = totalTol(b);
  if (!inventory) return;
  NEED(b->orgKind == ORG_NONE || isTol(b), "A mixed octanol–toluene phase is not supported. Use another vessel.");
  NEED(!b->v || !(b->n[B_Et] > 1e-10), "Ternary ethanol–water–toluene equilibrium is not modeled. Use another vessel.");
  double water = fmax(0, b->v - b->n[B_Tol] / tolM + (b->orgKind ? b->orgWater : 0));
  TolSat s = satWaterTol(b->t);
  double tol = inventory / tolM;
  int other = 0;
  for (int k = 0; k < NB; k++) if (k != B_Tol && b->n[k] > 0) other = 1;
  for (int k = 0; k < ND; k++) if (b->dye[k] > 0) other = 1;
  double minWater = other ? fmin(water, .0001) : 0;
  double waterAq = vclamp((water - s.rw * tol) / (1 - s.rt * s.rw), minWater, water);
  double dissolved = fmin(inventory, waterAq * s.rt * tolM);
  double upper = (inventory - dissolved) / tolM + water - waterAq;
  b->v = waterAq + dissolved / tolM;
  b->n[B_Tol] = dissolved > 1e-13 ? dissolved : 0;
  if (upper > 1e-10) { b->orgKind = ORG_TOL; b->orgV = upper; b->orgWater = water - waterAq; }
  else if (b->orgKind) { for (int k = 0; k < NPROBE; k++) b->n[H->probes[k].basis] += b->orgN[k]; clearOrg(b); }
}
static void addTol(Vessel *b, double v, double t, int slot) {
  H->reserve(b, v);
  NEED(b->orgKind == ORG_NONE || isTol(b), "Use a separate vessel for toluene and octanol.");
  NEED(!(b->n[B_Et] > 1e-10), "Ternary ethanol–water–toluene equilibrium is not modeled.");
  double C = b->v * 4.18 + (b->orgKind ? b->orgV : 0) * 1.48;
  b->t = (C * b->t + v * 1.48 * t) / (C + v * 1.48);
  if (!b->orgKind) { clearOrg(b); b->orgKind = ORG_TOL; }
  b->orgV += v;
  balanceTol(b, slot); b->q = 0;
}
OP(opAddTol) { UNUSED_OP; addTol(vs[0], p[0], H->oknum(p[1], 1, 95, "Stock temperature"), sl[0]); return 0; }
OP(opAddSolvent) {
  UNUSED_OP; Vessel *b = vs[0]; double ml = p[0];
  NEED(typeIs(b, "funnel"), "Choose a separatory funnel.");
  H->reserve(b, ml);
  NEED(!totalTol(b), "Use a separate vessel for octanol.");
  if (!b->orgKind) { clearOrg(b); b->orgKind = ORG_OCT; }
  b->orgV += ml; return 0;
}
/* Neutral molecules enter a second phase as a volume-weighted population with their own formation
   constant, so the shared H balance is preserved. Toluene: empirical C_org = 1.09 C + 1009 C² for
   benzoic acid (the second term counts two monomer units); other markers stay in water.
   out per marker: present, amount in upper layer, fraction, moved. */
OP(opExtract) {
  UNUSED_OP; Vessel *b = vs[0]; double time = p[0], intensity = p[1];
  NEED(typeIs(b, "funnel") && b->v > 0 && b->orgKind && b->orgV > 0, "Charge both the aqueous and organic phases first.");
  NEED(!b->n[B_Et] || b->n[B_Et] / b->v < .25, "The binary solvent model does not accept appreciable ethanol.");
  H->oknum(time, .01, 3600, "Contact time"); H->oknum(intensity, .001, 2, "Exchange rate");
  static double total[NB_MAX]; static Result S;
  memcpy(total, b->n, sizeof total);
  for (int k = 0; k < NPROBE; k++) total[H->probes[k].basis] += b->orgN[k];
  double ratio = b->orgV / b->v; int tol = isTol(b);
  ExtraRow ex[8]; int nx = 0, orgIdx[NPR], dimIdx = -1;
  for (int k = 0; k < NPROBE; k++) {
    const Probe *P = &H->probes[k]; orgIdx[k] = -1;
    char fid[16]; if (!isnan(P->pKa)) snprintf(fid, sizeof fid, "H%s", P->key); else snprintf(fid, sizeof fid, "%s", P->key);
    int s = H->speciesIndex(fid);
    if (s < 0 || !(total[P->basis] / b->v > 1e-16)) continue;
    if (tol && strcmp(P->key, "Bz")) continue;
    double formK = H->speciesK(s, b->t);
    if (tol) { dimIdx = nx; ex[nx++] = (ExtraRow){H->spc[s].nu, 2 * formK + log10(ratio * 1009 / 2), 0, 0, 2}; }
    orgIdx[k] = nx; ex[nx++] = (ExtraRow){H->spc[s].nu, formK + (tol ? log10(1.09) : P->logP) + log10(ratio), H->spc[s].z, H->spc[s].lambda, 1};
  }
  H->equilibrium(total, b->v, b->t, 0, ex, nx, &S);
  double f = -expm1(-time * intensity), beforeMass = READ(b)->mass;
  for (int k = 0; k < NPROBE; k++) {
    int kb = H->probes[k].basis; double *o = out + k * 4;
    o[0] = 0; o[1] = o[2] = o[3] = 0;
    if (!total[kb]) continue;
    double target = ((orgIdx[k] >= 0 ? S.extra[orgIdx[k]] : 0) + (k == 0 && dimIdx >= 0 ? 2 * S.extra[dimIdx] : 0)) * b->v, current = b->orgN[k];
    double amount = vclamp(current + (target - current) * f, 0, total[kb]);
    b->orgN[k] = amount; b->n[kb] = total[kb] - amount;
    o[0] = 1; o[1] = amount; o[2] = amount / total[kb]; o[3] = amount - current;
  }
  settle(b, beforeMass, sl[0]);
  return NPR * 4;
}
OP(opMoveOrganic) {
  UNUSED_OP; Vessel *b = vs[0], *d = vs[1]; double ml = p[0];
  NEED(b != d && b->orgKind && b->orgV > 0, "Select a charged source and a separate receiver.");
  NEED(isTol(b) || typeIs(d, "funnel") || typeIs(d, "vial"), "Choose a separatory funnel or a sample vial.");
  H->oknum(ml, .00001, b->orgV, "Volume"); H->reserve(d, ml);
  NEED(!d->orgKind || isTol(b) == isTol(d), "Cannot combine two different organic solvents.");
  NEED(isTol(b) || !totalTol(d), "Toluene is present in the receiver.");
  if (!d->orgKind) { clearOrg(d); d->orgKind = b->orgKind; }
  double capc = d->v * 4.18 + d->orgV * 1.48;
  d->t = (d->t * capc + ml * 1.48 * b->t) / (capc + ml * 1.48);
  double frac = ml / b->orgV;
  if (isTol(b)) { double wat = b->orgWater * frac; d->orgWater += wat; b->orgWater -= wat; }
  for (int k = 0; k < NPR; k++) { double m = b->orgN[k] * frac; d->orgN[k] += m; b->orgN[k] -= m; }
  d->orgV += ml; b->orgV -= ml;
  if (b->orgV < 1e-8) clearOrg(b);
  balanceTol(d, sl[1]); balanceTol(b, sl[0]); return 0;
}
/* out: total mmol, vapor kPa, total mg, partial kPa, upper mL, dissolved mg, sat. a, sat. w, neat molarity */
OP(opTolInfo) {
  UNUSED_OP; const Vessel *b = vs[0]; TolSat s = satWaterTol(b->t);
  double content = totalTol(b), ps = vaporTol(b->t), denom = b->v * s.a * 1000 / tolMW;
  double f = isTol(b) ? 1 : vclamp(b->n[B_Tol] / (denom ? denom : 1), 0, 1);
  out[0] = content; out[1] = ps; out[2] = content * tolMW; out[3] = ps * f; out[4] = isTol(b) ? b->orgV : 0; out[5] = b->n[B_Tol] * tolMW;
  out[6] = s.a; out[7] = s.w; out[8] = tolM; return 9;
}
OP(opTolCurves) {
  UNUSED_OP;
  for (int t = 1; t <= 95; t++) { TolSat s = satWaterTol(t); double *o = out + (t - 1) * 4; o[0] = t; o[1] = vaporTol(t); o[2] = s.a * 1e6; o[3] = s.w * 1e6; }
  return 95 * 4;
}
static void doseTol(Vessel *b, double v, double t, int slot) { addTol(b, v, t, slot); }

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->addHook("phase", balanceTol);
  H->provide("solvents.totalTol", (void *)totalTol);
  H->provide("dose.Tol", (void *)doseTol);
  H->addOp("addTol", opAddTol); H->addOp("addSolvent", opAddSolvent); H->addOp("extract", opExtract);
  H->addOp("moveOrganic", opMoveOrganic); H->addOp("tolInfo", opTolInfo); H->addOp("tolCurves", opTolCurves);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host;
  B_Tol = H->basisIndex("Tol"); B_Et = H->basisIndex("Et");
  settle = (SettleFn)needService("handling.settle");
}
