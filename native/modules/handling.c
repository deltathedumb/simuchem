/* handling: everything that moves material. Dispensing, weighing, transfers, dry solids, evaporation,
 * delivery devices with gravimetric calibration, the manual burette valve and automatic titration.
 * After every change the "settle" hooks run (redox), and "phase" hooks keep liquid layers balanced. */
#include "mod.h"
MODULE("handling", "Dispensing, weighing, transfers, pipettes, calibration and titration", 20)

static int B_H, B_Suc, B_Glc, B_Fru, S_Suc, S_Glc, S_Fru;
static BindingHeatFn bindingHeat; static CupCapacityFn cupCapacity; static SolveHeatFn solveHeat; static PowderHFn powderH;
static RotationFn rotation; static AdvanceFn advanceFn;

static const Result *settleAfter(Vessel *b, double oldMass, int slot) {
  H->clean(b); b->kin = 1;
  if (b->v) H->runHooks("settle", b, slot);
  H->clean(b);
  const Result *r = READ(b);
  b->susp = r->mass > 1e-8 && b->v ? vclamp((oldMass * b->susp + fmax(0, r->mass - oldMass)) / r->mass, 0, 1) : 0;
  return r;
}
static void solidsN(const double *s, double *out) {
  memset(out, 0, sizeof(double) * NB_MAX);
  for (int m = 0; m < NP; m++) if (s[m] > 0) for (int i = 0; i < H->mins[m].nu.len; i++) out[H->mins[m].nu.k[i]] += H->mins[m].nu.v[i] * s[m];
  out[B_H] = 0;
}
/* ---------- heat of dilution (0.2.0.0) ----------
   A concentrated stock holds its heat of dilution as stored enthalpy H = κ·N²/V (κ = −ΔH_dil/c₀): all of
   it at the stock concentration, none at infinite dilution. Whenever liquid joins a vessel the stored
   enthalpy before and after is compared and the difference heats the sample. So 96 % H₂SO₄ poured into an
   empty beaker stays put, and water poured onto it then makes it hot. */
static ClampFn clampT;
static const double *formsIn;  /* forms of the solids arriving with a slurry (set by transfer) */
static double hxInN, hxInK;   /* dilution heat carried by the liquid being added (set by the caller) */
static double hxH(double N, double K, double V) { return V > 0 && N > 0 && K > 0 ? K * N * N / V / 1000 : 0; }   /* kJ */
static void hxHeat(Vessel *b, double kJ, int slot) {
  if (!(kJ > 1e-9) || !(b->v > 0)) return;
  double cap = cupCapacity(b); if (!(cap > 0)) return;
  double before = b->v; b->t += kJ * 1000 / cap; b->kin = 1;
  clampT(b, slot); if (b->v < before - 1e-6) H->note(slot, "The heat of dilution made it boil and spatter.");
}
/* Adds liquid (and any solids it carries) to b. Solids already in b stay solid: whether they dissolve
   or more precipitates is decided over time by the "time" hooks. */
static void mixSlurry(Vessel *b, double v, const double *n, double t, const double *dye, const double *solids, const double *sizes, double movedMass, int slot) {
  H->reserve(b, v);
  double oldMass = READ(b)->mass;
  double hx0 = hxH(b->hxN, b->hxK, b->v) + hxH(hxInN, hxInK, v);
  if (hxInN > 0 && hxInK > 0) { b->hxK = (b->hxK * b->hxN + hxInK * hxInN) / (b->hxN + hxInN); b->hxN += hxInN; }
  hxInN = hxInK = 0;
  static Vessel incoming; H->fresh(&incoming, 1, 250); incoming.v = v; memcpy(incoming.n, n, sizeof incoming.n); incoming.t = t;
  if (solids) memcpy(incoming.cake, solids, sizeof incoming.cake);
  double h = bindingHeat(b) + bindingHeat(&incoming);
  double C = cupCapacity(b), T = (b->t * C + t * v * 4.18) / (C + v * 4.18);
  b->t = H->oknum(T, -196, 1600, "Mixing temperature"); b->v += v;
  plusv(b->n, n, 1, NB_MAX); if (dye) plusv(b->dye, dye, 1, ND_MAX);
  if (solids) for (int m = 0; m < NP; m++) if (solids[m] > 0) {
    double s0 = b->cake[m]; b->cake[m] += solids[m];
    double d = sizes && sizes[m] > 0 ? sizes[m] : b->size[m];
    b->size[m] = s0 > 0 && b->size[m] > 0 ? (b->size[m] * s0 + d * solids[m]) / b->cake[m] : d;
    if (formsIn && solids[m] >= s0) b->form[m] = formsIn[m];
  }
  formsIn = NULL;
  H->runHooks("phase", b, slot);
  double tt, qq; solveHeat(b, b->t, cupCapacity(b), h, &tt, &qq);
  b->t = tt; b->q = qq;
  hxHeat(b, hx0 - hxH(b->hxN, b->hxK, b->v), slot);
  clampT(b, slot);   /* boils or freezes at the solution's own limits */
  if (b->hxN > 0 && b->hxN / fmax(b->v, 1e-9) < 1e-3) b->hxN = 0;   /* fully diluted: nothing left to release */
  H->runHooks("phase", b, slot);
  const Result *r = settleAfter(b, oldMass, slot);
  if (movedMass > 0 || b->rpm) b->susp = r->mass ? 1 : 0;
}
static void mix(Vessel *b, double v, const double *n, double t, const double *dye, double movedMass, int slot) { mixSlurry(b, v, n, t, dye, NULL, NULL, movedMass, slot); }
static void dose(Vessel *b, int id, double v, double M, double t, int slot) {
  NEED(id >= 0 && id < NR && strcmp(H->rg[id].group, "Minerals"), "Choose a liquid stock.");
  NEED(!typeIs(b, "syringe"), "A gas syringe only collects gas: connect it with a delivery tube.");
  const Reagent *a = &H->rg[id];
  /* A module may take over dispensing of a stock (toluene forms its own layer). */
  char name[64]; snprintf(name, sizeof name, "dose.%s", a->id);
  SpecialDoseFn special = (SpecialDoseFn)H->service(name);
  if (special) { special(b, v, H->oknum(t, -20, 100, "Stock temperature"), slot); return; }
  if (a->dye >= 0) M = .001;
  if (!strcmp(a->id, "water")) M = 0;
  else {
    /* No stock ceiling: past what the bench usually keeps (a->max) the excess simply does not stay
       dissolved and precipitates in the vessel where a solid form exists. */
    H->oknum(M, 1e-12, 60, "Stock concentration (M)");
    if (a->max > 0 && M > a->max * (1 + 1e-9)) H->note(slot, "That is more concentrated than the stock can hold dissolved: expect the excess to crystallize.");
  }
  double n[NB_MAX] = {0}, dye[ND_MAX] = {0};
  for (int i = 0; i < a->n.len; i++) n[a->n.k[i]] += a->n.v[i] * v * M;
  if (a->dye >= 0) dye[a->dye] = M * v;
  /* Stock solutions stand in air: they carry dissolved O₂ at saturation (elements module). */
  typedef double (*O2SatFn)(double); O2SatFn sat = (O2SatFn)H->service("air.o2sat"); int kO2 = H->basisIndex("O2aq");
  if (sat && kO2 >= 0) n[kO2] += sat(t) * v;
  mix(b, v, n, H->oknum(t, -20, 100, "Stock temperature"), dye, 0, slot);
}
static void weighForm(Vessel *b, int id, double mg, int slot, double size, int form);
static void weigh(Vessel *b, int id, double mg, int slot) { weighForm(b, id, mg, slot, 0, 0); }
/* size: particle diameter, sheet thickness or wire diameter (cm, 0: the stock's default); form: VITRA_FORM_*. */
static void weighForm(Vessel *b, int id, double mg, int slot, double size, int form) {
  NEED(id >= 0 && id < NR && H->rg[id].powder, "This reagent has no powder form.");
  NEED(!typeIs(b, "syringe"), "A gas syringe only collects gas: connect it with a delivery tube.");
  const Reagent *p = &H->rg[id];
  if (p->metal >= 0) {
    H->oknum(mg, 1e-6, 1e12, "Mass (mg)");
    double m = READ(b)->mass;
    addMetal(b, p->metal, mg / p->mw, size > 0 || form ? metalAreaPer(&H->els[p->metal], size, form) : 0, form);
    settleAfter(b, m, slot); return;
  }
  H->oknum(mg, 1e-6, 1e12, "Mass (mg)");
  double m = READ(b)->mass, mmol = mg / p->mw;
  for (int i = 0; i < p->n.len; i++) b->n[p->n.k[i]] += p->n.v[i] * mmol;
  b->q = 0;
  /* The powder lands as a solid and dissolves over time (heat follows as it dissolves). */
  if (p->phase >= 0) {
    const Mineral *M = &H->mins[p->phase];
    double d = size > 0 ? size : p->size > 0 ? p->size : M->size0 > 0 ? M->size0 : .015;
    addSolid(b, p->phase, mmol, d, form);
  } else if (b->v > 0 && p->hasSolutionH) {
    double h = bindingHeat(b) + powderH(id, mg) - 0, tt, qq;
    solveHeat(b, b->t, cupCapacity(b), h, &tt, &qq); b->t = tt; b->q = qq;
  }
  H->runHooks("phase", b, slot);
  settleAfter(b, m, slot);
}
static void transfer(Vessel *b, Vessel *d, double v, int mode, double retention, int sb, int sd) {
  NEED(b != d, "Choose a different destination.");
  v = H->oknum(v, 1e-6, b->v, "Transfer volume (mL)");
  H->reserve(d, v);
  const Result *rr = READ(b);
  double rmass = rr->mass, rs[NP_MAX]; memcpy(rs, rr->s, sizeof rs);
  double fraction = v / b->v;
  double particle = mode == MODE_MIX ? 1 : mode == MODE_CLEAR ? 0 : mode == MODE_DECANT ? b->susp : 1 - retention;
  double f = fraction * particle;
  double moved[NB_MAX], residue[NB_MAX], dye[ND_MAX];
  solidsN(rs, residue);
  for (int k = 0; k < NB_MAX; k++) moved[k] = fmax(0, b->n[k] * fraction + residue[k] * (f - fraction));
  for (int k = 0; k < ND_MAX; k++) dye[k] = b->dye[k] * fraction;
  double carried[NP_MAX] = {0}, sizes[NP_MAX];
  for (int m = 0; m < NP; m++) carried[m] = rs[m] * f;
  memcpy(sizes, b->size, sizeof sizes);
  hxInN = b->hxN * fraction; hxInK = b->hxK;
  formsIn = b->form; mixSlurry(d, v, moved, b->t, dye, carried, sizes, rmass * f, sd);
  b->hxN *= 1 - fraction;
  b->v -= v; plusv(b->n, moved, -1, NB_MAX); plusv(b->dye, dye, -1, ND_MAX); b->q = 0;
  for (int m = 0; m < NP; m++) b->cake[m] = fmax(0, rs[m] - carried[m]);
  if (b->v < 1e-9) { solidsN(b->cake, b->n); memset(b->dye, 0, sizeof b->dye); }
  if (mode == MODE_DECANT && f < 1) b->susp = vclamp((b->susp - f) / (1 - f), 0, 1);
  /* Fine redox solids (MnO₂) travel with the slurry; metal pieces stay in the source. */
  int movedEl = 0;
  for (int k = 0; k < NE; k++) if ((H->els[k].particulate || metalSizeIn(b, k) < .01) && f > 0 && b->el[k] > 0) {   /* powders travel too */
    double m = b->el[k] * f; addMetal(d, k, m, b->elA[k], (int)b->elForm[k]); b->el[k] -= m; movedEl = 1; }
  if (movedEl) settleAfter(d, READ(d)->mass, sd);
  H->runHooks("phase", b, sb); settleAfter(b, rmass * (1 - f), sb);
}
static void samplePoint(const Vessel *b, double x, double path, double *o) {
  const Result *r = READ(b);
  o[0] = x; o[1] = rotation ? rotation(b, path) : 0; o[2] = r->p; o[3] = b->t; o[4] = r->ec; o[5] = r->mass; o[6] = b->gas;
  o[7] = r->mass * (1 - b->susp); o[8] = b->v;
  o[9] = cval(r, S_Suc) * 1000; o[10] = cval(r, S_Glc) * 1000; o[11] = cval(r, S_Fru) * 1000;
}

/* ---------- delivery devices and gravimetric calibration ---------- */
static double delivered(int id, double v) {
  NEED(id >= 0 && id < NM, "Unknown delivery device.");
  const Meter *m = &H->meters[id]; char tag[64]; snprintf(tag, sizeof tag, "%s (mL)", m->name);
  /* More than one fill holds: the device is simply filled and emptied again (errors add in quadrature). */
  if (!m->nfixed && v > m->hi * (1 + 1e-9) && isfinite(v)) {
    double fills = ceil(v / m->hi - 1e-9), per = v / fills;
    return sqrt(fills) * fmax(fmax(m->step / 2, m->e * per), !strcmp(m->id, "burette") ? .05 : 0);
  }
  H->oknum(v, m->lo, m->hi, tag);
  if (m->nfixed) {
    int ok = 0; for (int i = 0; i < m->nfixed; i++) if (m->fixed[i] == v) ok = 1;
    if (!ok) { char list[160] = ""; for (int i = 0; i < m->nfixed; i++) { char t[16]; H->fmtnum(t, m->fixed[i], 3); if (i) strcat(list, ", "); strcat(list, t); } FAIL("Available sizes in mL: %s", list); }
  }
  if (!(fabs(v / m->step - round(v / m->step)) < 1e-6)) { char t[32]; H->fmtnum(t, m->step, 7); FAIL("Set a multiple of %s mL for this instrument.", t); }
  if (!strcmp(m->id, "bulb")) { static const double V[] = {1, 2, 5, 10, 20, 25, 50}, T[] = {.006, .006, .01, .02, .03, .03, .05}; for (int i = 0; i < 7; i++) if (V[i] == v) return T[i]; }
  return fmax(fmax(m->step / 2, m->e * v), !strcmp(m->id, "burette") ? .05 : 0);
}
static double rho(double t) { return 1 - ((t + 288.9414) / (508929.2 * (t + 68.12963))) * pow(t - 3.9863, 2); }
static unsigned seedState;
static double rnd(void) { seedState = seedState * 1664525u + 1013904223u; return (seedState + .5) / 4294967296.0; }
static double gauss(void) { double a = rnd(), c = rnd(); return sqrt(-2 * log(a)) * cos(2 * M_PI * c); }
/* Seeded so undo and replay restore the same operation. The fixed bias stays attached to its range. */
static double trueDispense(int m, double v, double t) {
  double tol = delivered(m, v); int slot = m + 1;
  double offset = tol * (.61 * sin(slot * 7.49 + log(v + 1) * .45) + .025);
  const char *id = H->meters[m].id;
  double expansion = (!strcmp(id, "burette") || !strcmp(id, "cylinder") || !strcmp(id, "bulb")) ? .0000099 : .000046;
  return v * (1 + expansion * (t - 20)) + offset + gauss() * tol * .16;
}

/* ---------- operations ---------- */
/* p: reagent, mL, M, °C [, heat of dilution kJ/mol of solute: a concentrated stock warms the sample]. */
OP(opDose) {
  UNUSED_OP; Vessel *b = vs[0]; double M = p[2];
  if (np > 4 && p[4] < 0 && M > 0) { hxInN = p[1] * M; hxInK = -p[4] / M; }
  dose(b, (int)p[0], p[1], M, p[3], sl[0]);
  hxInN = hxInK = 0;
  return 0;
}
/* p: reagent, mg [, waters of hydration per formula unit, assay (mass fraction of the reagent; the rest water),
   particle size or piece thickness (cm, 0: default), form (VITRA_FORM_*)]. */
OP(opWeigh) {
  UNUSED_OP; Vessel *b = vs[0]; int id = (int)p[0]; double mg = p[1], w = np > 2 ? p[2] : 0, assay = np > 3 && p[3] > 0 ? p[3] : 1;
  NEED(w >= 0 && w <= 24 && assay > 0 && assay <= 1, "Bad hydrate or assay.");
  double size = np > 4 ? p[4] : 0; int form = np > 5 ? (int)p[5] : 0;
  NEED(size >= 0 && size < 20 && form >= 0 && form < VITRA_FORM_COUNT, "Bad particle size or form.");
  if (w == 0 && assay == 1) { weighForm(b, id, mg, sl[0], size, form); return 0; }
  NEED(id >= 0 && id < NR, "Choose a reagent.");
  const Reagent *a = &H->rg[id];
  double mmol = mg * assay / (a->mw + 18.015 * w), waterMg = mg - mmol * a->mw;   /* crystal water and moisture */
  weighForm(b, id, mmol * a->mw, sl[0], size, form);
  if (waterMg > 0 && b->v > 0) { double h0 = hxH(b->hxN, b->hxK, b->v); b->v += waterMg / 1000; b->kin = 1; hxHeat(b, h0 - hxH(b->hxN, b->hxK, b->v), sl[0]); }
  return 0;
}
OP(opTransfer) { UNUSED_OP; transfer(vs[0], vs[1], p[0], (int)p[1], p[2], sl[0], sl[1]); return 0; }
OP(opMoveCake) {
  UNUSED_OP; Vessel *b = vs[0], *d = vs[1]; double f = p[0];
  NEED(!b->v && (READ(b)->mass > 0 || elMassOf(b) > 0), "Filter off the liquid first.");
  NEED(d != b, "Choose another receiver.");
  H->oknum(f, 1e-6, 1, "Fraction");
  double m = READ(d)->mass;
  plusv(d->n, b->n, f, NB_MAX); for (int k = 0; k < NB_MAX; k++) b->n[k] *= 1 - f;
  for (int k = 0; k < NE; k++) if (b->el[k] > 0) { addMetal(d, k, b->el[k] * f, b->elA[k], (int)b->elForm[k]); b->el[k] *= 1 - f; }
  for (int k = 0; k < NP; k++) if (b->cake[k] > 0) addSolid(d, k, b->cake[k] * f, b->size[k], (int)b->form[k]);
  for (int k = 0; k < NP_MAX; k++) b->cake[k] *= 1 - f;
  H->clean(b); settleAfter(d, m, sl[1]); return 0;
}
OP(opEvaporate) {
  UNUSED_OP; Vessel *b = vs[0], *d = p[1] ? vs[1] : NULL;
  double v = H->oknum(p[0], .001, b->v - .05, "Water removed (mL)");
  double m = READ(b)->mass;
  if (d) { NEED(d != b, "Receiver must be a different vessel."); dose(d, H->reagentIndex("water"), v, 0, 25, sl[1]); }
  b->v -= v; settleAfter(b, m, sl[0]); return 0;
}
OP(opDelivered) { UNUSED_OP; out[0] = delivered((int)p[0], p[1]); return 1; }
/* p: meter, nominal mL, temperature, errors active, seed, stored correction. out: delivered mL, next seed. */
OP(opMetered) {
  UNUSED_OP; int m = (int)p[0]; double v = p[1], t = p[2]; seedState = (unsigned)p[4];
  delivered(m, v);
  out[0] = p[3] ? fmax(1e-6, trueDispense(m, v, t) - p[5]) : v; out[1] = seedState; return 2;
}
/* p: meter, nominal, water °C, replicates, readability mg, seed. */
OP(opReplicate) {
  UNUSED_OP; int m = (int)p[0]; double v = p[1], t = p[2], count = p[3], readability = p[4]; seedState = (unsigned)p[5];
  H->oknum(t, 5, 40, "Water temperature"); H->oknum(count, 3, 50, "Replicates");
  NEED(count == floor(count), "Replicates must be an integer."); H->oknum(readability, .001, 10, "Readability");
  double density = rho(t), air = .0012, weight = 8, factor = (1 - air / weight) / (density - air);
  int cnt = (int)count; double mean = 0, *data = out + 8;
  for (int j = 0; j < cnt; j++) {
    double q = trueDispense(m, v, t), g = gauss();
    double mg = floor((q * 1000 / factor + g * readability * .25) / readability + .5) * readability;
    data[j * 2] = mg; data[j * 2 + 1] = mg * factor / 1000; mean += data[j * 2 + 1];
  }
  mean /= cnt; double ss = 0; for (int j = 0; j < cnt; j++) ss += pow(data[j * 2 + 1] - mean, 2);
  double sd = sqrt(ss / (cnt - 1));
  double u = hypot(hypot(sd / sqrt(cnt), readability / 1000 * factor / sqrt(12)), .00005 * mean);
  out[0] = seedState; out[1] = mean; out[2] = mean - v; out[3] = sd; out[4] = u; out[5] = density; out[6] = factor; out[7] = cnt;
  return 8 + cnt * 2;
}
/* Manual burette: vessels tube, tip, receiver. The tip keeps 0.20 mL between deliveries; an
   unprimed tip consumes the first part of a stroke. */
OP(opOpenValve) {
  UNUSED_OP; Vessel *tube = vs[0], *tip = vs[1], *b = vs[2]; double amount = p[0];
  double requested = fmin(amount, tube->v);
  NEED(requested >= 1e-6, "Refill the burette.");
  double prime = fmin(requested, fmax(0, .2 - tip->v)), net = requested - prime;
  if (net > 1e-9) H->reserve(b, net);
  if (prime > 1e-9) transfer(tube, tip, prime, MODE_CLEAR, 1, -1, -1);
  double lead = fmin(net, tip->v);
  if (lead > 1e-9) { transfer(tip, b, lead, MODE_MIX, 1, -1, sl[2]); transfer(tube, tip, lead, MODE_CLEAR, 1, -1, -1); }
  if (net - lead > 1e-9) transfer(tube, b, net - lead, MODE_CLEAR, 1, -1, sl[2]);
  out[0] = net; return 1;
}
/* p: reagent, molarity, total mL, increment mL, stock °C, apply (1) or preview on a copy (0),
   optional wait after each increment in s (default 10; reactions keep running meanwhile).
   out: points, best volume, max slope, then 13 values per point (sample point + dpH/dV). */
OP(opTitrate) {
  UNUSED_OP; Vessel *b = vs[0]; static Vessel copy; Vessel *target = p[5] ? b : (copy = *b, &copy);
  int id = (int)p[0]; double m = p[1], v = p[2], dv = p[3], T = p[4], wait = np > 6 ? H->oknum(p[6], 0, 600, "Wait per increment (s)") : 10;
  NEED(b->v, "Load the analyte first.");
  int bur = H->meterIndex("burette"); delivered(bur, v); delivered(bur, dv); H->reserve(target, v);
  NEED(v / dv <= 1000, "Limit the run to 1,000 increments or fewer.");
  int n = (int)ceil(v / dv - 1e-10); NEED((n + 1) * 13 + 3 <= cap, "Output too small.");
  double *pts = out + 3;
  samplePoint(target, 0, 1, pts); pts[SPF] = 0;
  for (int i = 1; i <= n; i++) {
    double x = fmin(i * dv, v);
    dose(target, id, x - pts[(i - 1) * 13], m, T, p[5] ? sl[0] : -1);
    if (advanceFn && wait > 0) advanceFn(target, wait, 420, p[5] ? sl[0] : -1);
    samplePoint(target, x, 1, pts + i * 13); pts[i * 13 + SPF] = 0;
  }
  double best = 0, slope = -1;
  for (int i = 0; i <= n; i++) {
    double *a = pts + (i > 0 ? i - 1 : 0) * 13, *z = pts + (i < n ? i + 1 : n) * 13;
    double der = (z[2] - a[2]) / (z[0] - a[0]); pts[i * 13 + SPF] = der;
    if (fabs(der) > slope) { slope = fabs(der); best = pts[i * 13]; }
  }
  out[0] = n + 1; out[1] = best; out[2] = slope; return 3 + (n + 1) * 13;
}
OP(opSamplePoint) { UNUSED_OP; samplePoint(vs[0], p[0], p[1], out); return SPF; }

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  static const Meter M[] = {
    {"dispenser", "Bottle dispenser", .1, 1000, .01, .002, {0}, 0}, {"drop", "Dropping pipette", .05, 2, .05, .08, {0}, 0},
    {"p20", "P20 micropipette", .002, .02, .00001, .01, {0}, 0}, {"p200", "P200 micropipette", .02, .2, .0001, .008, {0}, 0},
    {"p1000", "P1000 micropipette", .1, 1, .001, .008, {0}, 0}, {"bulb", "Class A pipette", 1, 50, 1, .0012, {1, 2, 5, 10, 20, 25, 50}, 7},
    {"burette", "50 mL burette", .01, 50, .01, .001, {0}, 0}, {"cylinder", "Graduated cylinder", 1, 1000, .5, .005, {0}, 0}};
  for (size_t i = 0; i < sizeof M / sizeof *M; i++) H->addMeter(&M[i]);
  H->provide("handling.settle", (void *)settleAfter);
  H->provide("handling.mix", (void *)mix);
  H->provide("handling.mixSlurry", (void *)mixSlurry);
  H->provide("handling.dose", (void *)dose);
  H->provide("handling.transfer", (void *)transfer);
  H->provide("handling.samplePoint", (void *)samplePoint);
  H->addOp("dose", opDose); H->addOp("weigh", opWeigh); H->addOp("transfer", opTransfer); H->addOp("moveCake", opMoveCake);
  H->addOp("evaporate", opEvaporate); H->addOp("delivered", opDelivered); H->addOp("metered", opMetered); H->addOp("replicate", opReplicate);
  H->addOp("openValve", opOpenValve); H->addOp("titrate", opTitrate); H->addOp("samplePoint", opSamplePoint);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host;
  B_H = H->basisIndex("H"); B_Suc = H->basisIndex("Suc"); B_Glc = H->basisIndex("Glc"); B_Fru = H->basisIndex("Fru");
  S_Suc = H->speciesIndex("Suc"); S_Glc = H->speciesIndex("Glc"); S_Fru = H->speciesIndex("Fru");
  bindingHeat = (BindingHeatFn)needService("thermal.bindingHeat");
  cupCapacity = (CupCapacityFn)needService("thermal.cupCapacity");
  solveHeat = (SolveHeatFn)needService("thermal.solveHeat");
  powderH = (PowderHFn)needService("thermal.powderH");
  clampT = (ClampFn)needService("thermal.clamp");
  rotation = (RotationFn)H->service("optics.rotation");
  advanceFn = (AdvanceFn)H->service("kinetics.advance");
}
