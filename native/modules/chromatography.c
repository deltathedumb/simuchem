/* chromatography: reversed-phase liquid chromatography of the five markers with a linear solvent
 * strength gradient, Gaussian band broadening, UV detection and a timed fraction valve. LSS
 * parameters and bands are illustrative, not a specific commercial column. */
#include "mod.h"
MODULE("chromatography", "Gradient liquid chromatography with UV detection and fraction collection", 80)

static TransferFn transfer; static MixFn mix;
typedef struct { int k; double tr, sd, mmol, areaAU, height, rs; } Peak;
typedef struct { double length, diam, particle, flow, phi0, phi1, ramp, ph, run, volume, wave, plates, stationary; } LC;
static void readLC(const double *p, LC *c) {
  c->length = p[0]; c->diam = p[1]; c->particle = p[2]; c->flow = p[3]; c->phi0 = p[4]; c->phi1 = p[5]; c->ramp = p[6];
  c->ph = p[7]; c->run = p[8]; c->volume = p[9]; c->wave = p[10]; c->plates = p[11]; c->stationary = p[12];
}
static int lcRun(const Vessel *b, const LC *c, Peak *peaks, int *npk, double *t0o, double *No, double *pressure, double *pts) {
  H->oknum(c->length, 25, 300, "Column length"); H->oknum(c->diam, 1, 10, "Column ID");
  H->oknum(c->particle, 1.5, 10, "Particle diameter"); H->oknum(c->flow, .05, 10, "Flow rate");
  H->oknum(c->phi0, 0, 100, "Initial organic %"); H->oknum(c->phi1, 0, 100, "Final organic %");
  H->oknum(c->ramp, .1, 120, "Ramp time"); H->oknum(c->ph, 1, 12, "Eluent pH");
  H->oknum(c->run, .5, 120, "Run time"); H->oknum(c->volume, .1, 100, "Injection volume");
  H->oknum(c->wave, 200, 400, "Detector wavelength"); H->oknum(c->plates, .25, 2, "Efficiency multiplier");
  NEED(b->v >= c->volume / 1000, "Insufficient sample for the injection volume.");
  const Result *sample = READ(b);
  int analytes[NPR], na = 0;
  for (int k = 0; k < NPROBE; k++) if (sample->aqTotals[H->probes[k].basis] > 1e-13) analytes[na++] = k;
  NEED(na, "Load a supported marker from the organics shelf.");
  double area = M_PI * c->diam * c->diam / 4, voidVol = area * c->length * .68 / 1000, t0 = voidVol / c->flow, lin = c->length / (60 * t0);
  double Hp = c->particle * (1.1 + .72 / lin + .42 * lin) * .001 / c->plates, N = c->length / Hp;
  *pressure = 180 * .001 * c->length * .001 * (c->flow / 6e7) / (area * 1e-6) * pow(1 - .4, 2) / (pow(.4, 3) * pow(c->particle * 1e-6, 2)) / 1e5;
  double dt = c->run / 4000;
  for (int a = 0; a < na; a++) {
    int k = analytes[a]; const Probe *P = &H->probes[k];
    double neutral = !isnan(P->pKa) ? 1 / (1 + pow(10, c->ph - P->pKa)) : 1, dist = 0, tr = 0;
    for (int i = 0; i <= 4000; i++) {
      double t = dt * i, phi = (c->phi0 + (c->phi1 - c->phi0) * vclamp((t - t0 * dist) / c->ramp, 0, 1)) / 100;
      double retain = pow(10, P->K * c->stationary - P->S * phi) * (.018 + .982 * neutral);
      double dx = dt / t0 / (1 + retain);
      if (dist + dx >= 1) { tr = t + dt * (1 - dist) / dx; break; }
      dist += dx;
    }
    if (tr > c->run) tr = 0;
    double sd = hypot(hypot(tr / sqrt(N), c->volume / 1000 / c->flow / sqrt(12)), .005 / c->flow);
    double mmol = sample->aqTotals[P->basis] / b->v * c->volume / 1000;
    double epsilon = P->ext * exp(-.5 * pow((c->wave - P->band) / 23, 2)), areaAU = epsilon * mmol / c->flow;
    peaks[a] = (Peak){k, tr, sd, mmol, areaAU, areaAU / (sd * sqrt(2 * M_PI)), NAN};
  }
  for (int i = 1; i < na; i++) { Peak x = peaks[i]; int j = i - 1; double kx = x.tr ? x.tr : INFINITY;
    while (j >= 0 && (peaks[j].tr ? peaks[j].tr : INFINITY) > kx) { peaks[j + 1] = peaks[j]; j--; } peaks[j + 1] = x; }
  for (int i = 1; i < na; i++) if (peaks[i].tr) peaks[i].rs = (peaks[i].tr - peaks[i - 1].tr) / (2 * (peaks[i].sd + peaks[i - 1].sd));
  *npk = na; *t0o = t0; *No = N;
  if (!pts) return 0;
  static double times[821 + 37 * NPR]; int nt = 0;
  for (int i = 0; i <= 820; i++) times[nt++] = i * c->run / 820;
  for (int a = 0; a < na; a++) if (peaks[a].tr) for (int i = -18; i <= 18; i++) { double t = peaks[a].tr + peaks[a].sd * i / 4; if (t > 0 && t < c->run) times[nt++] = t; }
  for (int i = 1; i < nt; i++) { double x = times[i]; int j = i - 1; while (j >= 0 && times[j] > x) { times[j + 1] = times[j]; j--; } times[j + 1] = x; }
  for (int i = 0; i < nt; i++) {
    double x = times[i], ab = 0;
    for (int a = 0; a < na; a++) if (peaks[a].tr) ab += peaks[a].height * exp(-.5 * pow((x - peaks[a].tr) / peaks[a].sd, 2));
    pts[i * 3] = x; pts[i * 3 + 1] = ab * 1000; pts[i * 3 + 2] = c->phi0 + (c->phi1 - c->phi0) * vclamp(x / c->ramp, 0, 1);
  }
  return nt;
}
/* Gaussian integral approximation for the fraction valve. */
static double normalCdf(double x) {
  double v = fabs(x) / M_SQRT2, t = 1 / (1 + .3275911 * v);
  double erf = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - .284496736) * t + .254829592) * t * exp(-v * v);
  return (1 + (x > 0 ? 1 : x < 0 ? -1 : 0) * erf) / 2;
}
/* p: 13 method values. out: t0, plates, bar, peaks, 7 values per peak slot, points, (min, mAU, organic %)… */
OP(opLcRun) {
  UNUSED_OP; LC c; readLC(p, &c); Peak pk[NPR]; int npk; double t0, N, pr;
  NEED(cap >= 4 + NPR * 7 + 1 + (821 + 37 * NPR) * 3, "Output too small.");
  double *pts = out + 4 + NPR * 7 + 1;
  int n = lcRun(vs[0], &c, pk, &npk, &t0, &N, &pr, pts);
  out[0] = t0; out[1] = N; out[2] = pr; out[3] = npk;
  for (int i = 0; i < NPR; i++) { double *o = out + 4 + i * 7;
    if (i < npk) { o[0] = pk[i].k; o[1] = pk[i].tr; o[2] = pk[i].sd; o[3] = pk[i].mmol; o[4] = pk[i].areaAU; o[5] = pk[i].height; o[6] = pk[i].rs; }
    else for (int j = 0; j < 7; j++) o[j] = NAN; }
  out[4 + NPR * 7] = n;
  return 4 + NPR * 7 + 1 + n * 3;
}
/* One real injection; the chosen window is reconstituted in water in the receiver. p: method, start, end. out: mmol per marker. */
OP(opCollectLC) {
  UNUSED_OP; LC c; readLC(p, &c); Peak pk[NPR]; int npk; double t0, N, pr; double start = p[13], end = p[14];
  lcRun(vs[0], &c, pk, &npk, &t0, &N, &pr, NULL);
  H->oknum(start, 0, c.run, NULL); H->oknum(end, start + .001, c.run, NULL);
  NEED(vs[0] != vs[1], "Choose a different fraction vessel.");
  double ml = (end - start) * c.flow; H->reserve(vs[1], ml);
  static Vessel lost; H->fresh(&lost, H->vtypeIndex("vial"), 100);
  transfer(vs[0], &lost, c.volume / 1000, MODE_CLEAR, 1, sl[0], -1);
  double comp[NB_MAX] = {0};
  for (int i = 0; i < NPR; i++) out[i] = 0;
  for (int i = 0; i < npk; i++) if (pk[i].tr) {
    double f = normalCdf((end - pk[i].tr) / pk[i].sd) - normalCdf((start - pk[i].tr) / pk[i].sd);
    double x = fmax(0, pk[i].mmol * f); comp[H->probes[pk[i].k].basis] = x; out[pk[i].k] = x;
  }
  mix(vs[1], ml, comp, 25, NULL, 0, sl[1]);
  return NPR;
}
VITRA_EXPORT void vitra_module_init(VitraHost *host) { H = host; H->addOp("lcRun", opLcRun); H->addOp("collectLC", opCollectLC); }
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host; transfer = (TransferFn)needService("handling.transfer"); mix = (MixFn)needService("handling.mix");
}
