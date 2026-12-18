/* equipment: glassware, the bench clock (every vessel advances together), the four-channel pump
 * manifold, the centrifuge and filtration. */
#include "mod.h"
MODULE("equipment", "Glassware, bench clock, pump manifold, centrifuge and filtration", 60)

static AdvanceFn advance; static TransferFn transfer; static MixFn mix; static SamplePointFn samplePoint;

/* ---------- pump manifold ---------- */
/* Positive-displacement channels. Each inlet excludes solids. Tube inventory is a finite stack of
   liquid plugs (oldest first) without axial dispersion; neighbouring plugs merge when needed. */
static double linkVolume(const Pump *l) { return M_PI * l->d * l->d / 4 * l->length / 1000; }
static double lineHeld(const Pump *l) { double s = 0; for (int i = 0; i < (int)l->nplugs; i++) s += l->plugs[i].v; return s; }
enum { STOP_NONE, STOP_OFF, STOP_FEED, STOP_DOSE, STOP_LEVEL, STOP_NOPH, STOP_SET };
typedef struct { double rate, pressure, Re, head, available; int stop; } LineInfo;
static LineInfo lineInfo(const Pump *l, const Vessel *src, const Vessel *dst) {
  LineInfo o;
  double viscosity = 2.414e-5 * pow(10, 247.8 / (src->t + 133.15));
  o.pressure = 128 * viscosity * (l->length * .001) * (l->rate / 6e7) / (M_PI * pow(l->d * .001, 4)) / 1000;
  o.rate = l->rate * fmin(1, l->press / o.pressure);
  o.Re = 4 * 998 * o.rate / 6e7 / (M_PI * l->d * .001 * viscosity);
  o.head = fmax(0, linkVolume(l) - lineHeld(l));
  double remaining = H->space(dst);
  if ((int)l->mode == PM_LEVEL) remaining = fmin(remaining, l->target - dst->v);
  double limit = l->limit ? l->limit - l->total : INFINITY, p = READ(dst)->p;
  int m = (int)l->mode;
  o.stop = !l->on ? STOP_OFF : src->v < 1e-8 ? STOP_FEED : limit < 1e-8 ? STOP_DOSE : remaining < 1e-8 ? STOP_LEVEL :
    ((m == PM_BELOW || m == PM_ABOVE) && isnan(p)) ? STOP_NOPH :
    ((m == PM_BELOW && p >= l->target) || (m == PM_ABOVE && p <= l->target)) ? STOP_SET : STOP_NONE;
  o.available = fmin(fmin(src->v, remaining + o.head), limit);
  return o;
}
static void combinePlug(Plug *a, const Plug *b) {
  a->t = (a->t * a->v + b->t * b->v) / (a->v + b->v); a->v += b->v;
  plusv(a->n, b->n, 1, NB_MAX); plusv(a->dye, b->dye, 1, ND_MAX);
}
static void shiftPlug(Pump *l) { memmove(&l->plugs[0], &l->plugs[1], sizeof(Plug) * ((int)l->nplugs - 1)); l->nplugs--; }
static double drain(Pump *l, double v, Vessel *d, int sd) {
  static Plug mixed, part; memset(&mixed, 0, sizeof mixed); mixed.t = 25;
  while (v > 1e-10 && l->nplugs > 0) {
    Plug *plug = &l->plugs[0]; double amount = fmin(plug->v, v), f = amount / plug->v;
    part.v = amount; part.t = plug->t;
    for (int k = 0; k < NB_MAX; k++) part.n[k] = plug->n[k] * f;
    for (int k = 0; k < ND_MAX; k++) part.dye[k] = plug->dye[k] * f;
    combinePlug(&mixed, &part);
    if (f >= 1 - 1e-12) shiftPlug(l);
    else { plug->v -= amount; for (int k = 0; k < NB_MAX; k++) plug->n[k] *= 1 - f; for (int k = 0; k < ND_MAX; k++) plug->dye[k] *= 1 - f; }
    v -= amount;
  }
  if (mixed.v) mix(d, mixed.v, mixed.n, mixed.t, mixed.dye, 0, sd);
  return mixed.v;
}
static void pumpStep(Pump *l, Vessel **bench, const int *slots, double sec) {
  Vessel *src = bench[(int)l->from], *dst = bench[(int)l->to];
  LineInfo o = lineInfo(l, src, dst);
  if (o.stop) return;
  double amount = fmin(o.available, o.rate * sec / 60);
  if (amount < 1e-8) return;
  static Vessel plug; H->fresh(&plug, H->vtypeIndex("vial"), 1000);
  transfer(src, &plug, amount, MODE_CLEAR, 1, slots[(int)l->from], -1);
  if ((int)l->nplugs >= PLUG_MAX) { combinePlug(&l->plugs[1], &l->plugs[0]); shiftPlug(l); }
  Plug *pl = &l->plugs[(int)l->nplugs]; l->nplugs++;
  pl->v = amount; pl->t = plug.t; memcpy(pl->n, plug.n, sizeof pl->n); memcpy(pl->dye, plug.dye, sizeof pl->dye);
  l->total += amount;
  if (amount > o.head) drain(l, amount - o.head, dst, slots[(int)l->to]);
  while (l->nplugs > 64) { combinePlug(&l->plugs[1], &l->plugs[0]); shiftPlug(l); }
}
/* Bench clock. p: vessels, pumps, seconds, ppm CO2, watched vessel, record?, polarimeter path.
   out (when recording): sample points of the watched vessel. */
OP(opTimedRun) {
  (void)np;
  int nvv = (int)p[0], npp = (int)p[1]; double sec = p[2], ppm = p[3]; int watch = (int)p[4], rec = (int)p[5]; double path = p[6];
  NEED(nvv + npp <= nv, "Bench arguments do not match.");
  Vessel **bench = vs; Pump *lines[8]; int nl = 0;
  for (int i = 0; i < npp && i < 8; i++) { Pump *l = (Pump *)vs[nvv + i]; if (l->on) lines[nl++] = l; }
  int n_out = 0;
  if (rec) { NEED(cap >= SPF * 400, "Output too small."); samplePoint(bench[watch], 0, path, out); n_out = 1; }
  if (!nl) {
    H->oknum(sec, .01, 86400, "Time (s)");
    int n = (int)fmin(240, fmax(1, ceil(sec / 5)));
    for (int j = 1; j <= n; j++) {
      for (int i = 0; i < nvv; i++) advance(bench[i], sec / n, ppm, sl[i]);
      if (rec) samplePoint(bench[watch], j * sec / n, path, out + SPF * n_out++);
    }
  } else {
    H->oknum(sec, .001, 86400, "Time (s)");
    double minStep = 1;
    for (int i = 0; i < nl; i++) minStep = fmin(minStep, fmax(.05, fmin(1, linkVolume(lines[i]) * 15 / lines[i]->rate)));
    double n = ceil(sec / minStep);
    if (!(n <= 12000)) FAIL("Use a shorter step for this flow rate. Maximum %d s.", (int)floor(12000 * sec / n));
    int every = (int)ceil(n / 300);
    for (int j = 1; j <= (int)n; j++) {
      for (int i = 0; i < nl; i++) pumpStep(lines[i], bench, sl, sec / n);
      for (int i = 0; i < nvv; i++) advance(bench[i], sec / n, ppm, sl[i]);
      if (rec && (j == (int)n || j % every == 0) && n_out < 400) samplePoint(bench[watch], j * sec / n, path, out + SPF * n_out++);
    }
  }
  return n_out * SPF;
}
/* vessels: feed, receiver, pump. out: rate, pressure kPa, Re, head mL, stop code, available, held, tube volume. */
OP(opLineInfo) {
  UNUSED_OP; const Pump *l = (const Pump *)vs[2]; LineInfo o = lineInfo(l, vs[0], vs[1]);
  out[0] = o.rate; out[1] = o.pressure; out[2] = o.Re; out[3] = o.head; out[4] = o.stop; out[5] = o.available; out[6] = lineHeld(l); out[7] = linkVolume(l);
  return 8;
}
OP(opDrain) { UNUSED_OP; out[0] = drain((Pump *)vs[0], p[0], vs[1], sl[1]); return 1; }

/* ---------- separations ---------- */
/* Ideal Stokes settling of a dilute suspension of spheres in a balanced rotor. out: g, mm/s, pellet fraction. */
OP(opCentrifuge) {
  UNUSED_OP; Vessel *b = vs[0]; double rpm = p[0], radius = p[1], time = p[2], diameter = p[3], excess = p[4];
  NEED(typeIs(b, "cone"), "Load a centrifuge tube first.");
  NEED(b->v && READ(b)->mass > 0, "A suspension is required.");
  H->oknum(rpm, 100, 15000, "Rotor speed"); H->oknum(radius, 3, 18, "Radius");
  H->oknum(diameter, .01, 100, "Diameter"); H->oknum(excess, .01, 15, "Density contrast"); H->oknum(time, 1, 7200, "Duration");
  double g = 1.118e-5 * radius * rpm * rpm;
  double viscosity = 2.414e-5 * pow(10, 247.8 / (b->t + 133.15));
  double speed = excess * 1000 * 9.80665 * g * pow(diameter * 1e-6, 2) / (18 * viscosity);
  double depth = .075 * cbrt(b->cap / 15) * b->v / b->cap;
  double suspended = b->susp;
  b->rpm = 0; b->target = NAN; advance(b, time, 425, sl[0]);
  b->susp = vclamp(suspended * (1 - speed * time / depth), 0, 1);
  out[0] = g; out[1] = speed; out[2] = 1 - b->susp; return 3;
}
/* Effective permeability from a single particle size; not manufacturer filter constants.
   p: vacuum?, pore µm, particle µm, ΔP kPa, area cm², volume mL. out: capture, seconds, retained mg. */
OP(opFiltration) {
  UNUSED_OP; Vessel *b = vs[0], *d = vs[1]; int vacuum = (int)p[0]; double um = p[1], diameter = p[2], delta = p[3], area = p[4], v = p[5];
  NEED(b->v, "Select a liquid feed.");
  NEED(!vacuum || typeIs(d, "sidearm"), "Vacuum filtration needs a filter flask as receiver.");
  H->oknum(um, .02, 50, "Pore rating"); H->oknum(diameter, .01, 100, "Particle diameter");
  H->oknum(delta, 1, 90, "Pressure drop"); H->oknum(area, 1, 250, "Filter area");
  double capture = 1 / (1 + pow(um / diameter, 4));
  double mass0 = READ(b)->mass, load = mass0 * v / b->v / area;
  double resistance = (1 + load * .09) / (vclamp(pow(um, 1.4), .02, 30) * area * .035);
  double sec = v * resistance / (vacuum ? delta : 1);
  double mass = mass0 * v / b->v * capture;
  transfer(b, d, v, MODE_FILTER, capture, sl[0], sl[1]);
  out[0] = capture; out[1] = sec; out[2] = mass; return 3;
}

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  static const VType T[] = {
    {"funnel", "Separatory funnel", {60, 125, 250, 500, 1000}, 5, .35}, {"beaker", "Beaker", {50, 100, 150, 250, 400, 600, 1000}, 7, 1},
    {"flask", "Erlenmeyer", {50, 100, 125, 250, 500, 1000}, 6, .66}, {"tube", "Test tube", {5, 10, 15, 25, 50}, 5, .14},
    {"cylinder", "Graduated cylinder", {10, 25, 50, 100, 250, 500, 1000}, 7, .28}, {"volumetric", "Volumetric flask", {10, 25, 50, 100, 200, 250, 500, 1000}, 8, .36},
    {"vial", "Sample vial", {2, 5, 10, 20, 40, 60}, 6, .22}, {"dish", "Evaporating dish", {30, 50, 100, 150, 250}, 5, 1.95},
    {"round", "Round-bottom flask", {50, 100, 250, 500, 1000}, 5, .43}, {"cone", "Centrifuge tube", {1.5, 2, 15, 50}, 4, .18},
    {"cell", "Cuvette", {1, 3, 4}, 3, .06}, {"sidearm", "Filter flask", {125, 250, 500, 1000}, 4, .7},
    /* 0.2.0.0 */
    {"syringe", "Gas syringe", {50, 100}, 2, .05}, {"drechsel", "Gas-washing bottle", {125, 250, 500}, 3, .5},
    {"threeneck", "Three-neck flask", {100, 250, 500, 1000}, 4, .43}, {"florence", "Flat-bottom flask", {100, 250, 500, 1000}, 4, .43},
    {"crucible", "Crucible", {15, 25, 50}, 3, .6}, {"crystal", "Crystallizing dish", {100, 250, 500}, 3, 2.2}};
  for (size_t i = 0; i < sizeof T / sizeof *T; i++) H->addVType(&T[i]);
  H->addOp("timedRun", opTimedRun); H->addOp("lineInfo", opLineInfo); H->addOp("drain", opDrain);
  H->addOp("centrifuge", opCentrifuge); H->addOp("filtration", opFiltration);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host;
  advance = (AdvanceFn)needService("kinetics.advance");
  transfer = (TransferFn)needService("handling.transfer");
  mix = (MixFn)needService("handling.mix");
  samplePoint = (SamplePointFn)needService("handling.samplePoint");
}
