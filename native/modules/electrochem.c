/* electrochem: metal electrodes and a galvanic cell discharged through a resistive load. An ideal KNO₃
 * salt bridge supplies the charge-compensating ions. Electrode reactions occur only within the cell. */
#include "mod.h"
MODULE("electrochem", "Electrode potentials and galvanic cell discharge", 90)

static int B_NO3, B_K; static SettleFn settle;
static double potential(const Vessel *b, int e, int vid) {
  const Electrode *el = &H->electrodes[e];
  const Result *r = READ(b);
  int s = H->speciesIndex(el->id);
  double a = b->v ? r->a[s] : NAN;
  if (!(a > 0)) FAIL("Missing %s in vessel %c.", H->basis[el->basis].label, vid);
  return el->E + .00008617333 * (273.15 + b->t) / el->z * log(a);
}
OP(opPotential) { UNUSED_OP; out[0] = potential(vs[0], (int)p[0], (int)p[1]); return 1; }
/* vessels: left, right. p: left electrode, right electrode, load Ω, internal Ω, seconds, left id, right id.
   out: initial EMF, charge C, work J, final EMF, plated electrode, mg plated, n, (s, V, mA, J)… */
OP(opCellRun) {
  UNUSED_OP; Vessel *left = vs[0], *right = vs[1]; int L = (int)p[0], R = (int)p[1]; double load = p[2], internal = p[3], sec = p[4];
  int idL = (int)p[5], idR = (int)p[6];
  NEED(left != right, "Choose two half-cells.");
  H->oknum(load, .1, 1e6, "Load (Ω)"); H->oknum(internal, .1, 1e5, "Internal resistance (Ω)"); H->oknum(sec, 0, 86400, "Duration");
  double initial = potential(right, R, idR) - potential(left, L, idL), sign = initial > 0 ? 1 : initial < 0 ? -1 : 0;
  double charge = 0, work = 0, voltage = initial, dt = sec / 80; int n = 0; double *pts = out + 7;
  for (int i = 0; i <= 80; i++) {
    voltage = potential(right, R, idR) - potential(left, L, idL);
    double amps = voltage / (load + internal);
    double *o = pts + n * 4; o[0] = i * dt; o[1] = voltage; o[2] = amps * 1000; o[3] = work; n++;
    if (!sec || sign * voltage <= 1e-8 || i == 80) break;
    Vessel *an = sign > 0 ? left : right, *ca = sign > 0 ? right : left; int A = sign > 0 ? L : R, C = sign > 0 ? R : L;
    int sa = sign > 0 ? sl[0] : sl[1], sc = sign > 0 ? sl[1] : sl[0];
    const Electrode *eA = &H->electrodes[A], *eC = &H->electrodes[C];
    double dn = fmin(fabs(amps) * dt / 96.48533, ca->n[eC->basis] * eC->z * .1);
    if (dn < 1e-12) break;
    double ma = READ(an)->mass, mc = READ(ca)->mass;
    an->n[eA->basis] += dn / eA->z; an->n[B_NO3] += dn;
    ca->n[eC->basis] -= dn / eC->z; ca->n[B_K] += dn;
    settle(an, ma, sa); settle(ca, mc, sc);
    charge += dn * 96.48533; work += fabs(amps) * load * dn * 96.48533;
  }
  int metal = sign > 0 ? R : L;
  out[0] = initial; out[1] = charge; out[2] = work; out[3] = voltage; out[4] = metal;
  out[5] = charge / 96.48533 * H->electrodes[metal].mw / H->electrodes[metal].z; out[6] = n;
  return 7 + n * 4;
}
VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  static const struct { const char *id; double E; int z; double mw; } E[] = {{"Ni", -.257, 2, 58.693}, {"Pb", -.126, 2, 207.2}, {"Zn", -.7628, 2, 65.38},
    {"Cu", .34, 2, 63.546}, {"Ag", .7996, 1, 107.868}, {"Fe", -.447, 2, 55.845}, {"Mn", -1.185, 2, 54.94}};
  for (size_t i = 0; i < sizeof E / sizeof *E; i++) H->addElectrode(E[i].id, E[i].E, E[i].z, E[i].mw);
  H->addOp("potential", opPotential); H->addOp("cellRun", opCellRun);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host; B_NO3 = H->basisIndex("NO3"); B_K = H->basisIndex("K"); settle = (SettleFn)needService("handling.settle");
}
