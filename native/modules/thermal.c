/* thermal: enthalpy model, heat balance, calorimeter, hot plate and ethanol–water distillation.
 * Enthalpies relative to the aqueous basis; kJ/mol = J/mmol. Volumes in mL, heat in joules. */
#include "mod.h"
MODULE("thermal", "Reaction and solution enthalpy, calorimetry, heating and distillation", 10)

static int B_N, B_Et;
static SettleFn settle; static MixFn mixS; static TransferFn transferS;

static double bindingHeat(const Vessel *b) {
  const Result *r = READ(b); double h = 0;
  for (int s = 0; s < NS; s++) if (!isnan(r->c[s])) h += r->c[s] * b->v * H->spc[s].dh;
  for (int m = 0; m < NP; m++) if (r->s[m] > 0) {
    const Mineral *p = &H->mins[m];
    h += r->s[m] * (p->hasBulkH ? -p->bulkH : (p->oh * 55.91 - p->dh));
  }
  return h;
}
static double cupCapacity(const Vessel *b) { return b->v * 4.18 + (b->orgKind ? b->orgV : 0) * 1.48; }
/* Find the final T where sensible heat gained equals the decrease in binding enthalpy.
   First try fixed-point steps for the common weak temperature feedback case. */
static void solveHeat(const Vessel *b, double start, double capacity, double Hh, double *tOut, double *qOut) {
  static Vessel probe; probe = *b; probe.t = start;
  double base = bindingHeat(&probe);
  if (fabs(Hh - base) < 1e-7) { *tOut = start; *qOut = 0; return; }
  double guess = start;
  for (int i = 0; i < 5; i++) {
    double q = Hh - bindingHeat(&probe), t = start + q / capacity;
    if (!(t >= 1 && t <= 100)) break;
    if (fabs(t - guess) < 1e-6) { *tOut = t; *qOut = q; return; }
    guess = t; probe.t = t;
  }
  double low = 1, high = 100;
  for (int i = 0; i < 33; i++) {
    double mid = (low + high) / 2; probe.t = mid;
    double residual = (mid - start) * capacity + bindingHeat(&probe) - Hh;
    if (fabs(residual) < 1e-6) { *tOut = mid; *qOut = (mid - start) * capacity; return; }
    if (residual > 0) high = mid; else low = mid;
  }
  NEED(low > 1.0000001 && high < 99.9999999, "Thermal result is outside the 1–100 °C aqueous model.");
  *tOut = probe.t; *qOut = (probe.t - start) * capacity;
}
/* What the model's speciation assigns, per mmol, when the reagent dissolves at infinite dilution
   (relative to its basis components): HCO₃⁻ forming from CO₃²⁻, NH₄⁺ from NH₃, and so on. The powder
   must hold its measured heat of solution relative to that form. Filled in at ready time. */
static double dissolvedBind[NR_MAX];
static double powderH(int id, double mg) {
  const Reagent *a = &H->rg[id]; double m = mg / a->mw;
  if (a->hasSolutionH) return -m * (a->solutionH - dissolvedBind[id]);
  if (a->phase >= 0) { const Mineral *p = &H->mins[a->phase]; return m * (p->oh * 55.91 - p->dh); }
  return 0;
}

/* ---------- calorimeter ---------- */
typedef struct { double temp, reading, leak, elapsed, capacity, loss, ambient, lag; } Cup;
static void cupStep(Cup *c, double dt, double power) {
  if (!dt) return;
  double before = c->temp;
  c->temp = c->loss > 0 ? before + (c->ambient + power / c->loss - before) * (-expm1(-dt * c->loss / c->capacity)) : before + power * dt / c->capacity;
  H->oknum(c->temp, 1, 100, "Cup temperature");
  /* Analytic response of the probe to the cooling curve. */
  double k = c->loss / c->capacity, F = exp(-dt / c->lag);
  if (!c->loss) c->reading = c->temp + (c->reading - before) * F - power / c->capacity * c->lag * (1 - F);
  else {
    double steady = c->ambient + power / c->loss;
    double gain = fabs(1 - c->lag * k) < 1e-7 ? F * dt / c->lag : (exp(-dt * k) - F) / (1 - c->lag * k);
    c->reading = steady + (c->reading - steady) * F + (before - steady) * gain;
  }
  c->leak += power * dt - (c->temp - before) * c->capacity;
  c->elapsed += dt;
}
/* p: mode (0 mix, 1 dissolve salt, 2 electrical), reagent, mg, ml, Ccup, loss, ambient, lag, delay, seconds, power.
   out: q, capacity, adiabatic, leak, temp, reading, tBase, n, then (t, probe, cup, leak) per point. */
OP(opCalorimetry) {
  Vessel *a = vs[0], *src = nv > 1 ? vs[1] : NULL;
  int mode = (int)p[0], id = (int)p[1]; double mg = p[2], ml = p[3], Ccup = p[4], loss = p[5], ambient = p[6], lag = p[7], delay = p[8], sec = p[9], power = p[10];
  NEED(cap >= 8 + 401 * 4, "Output too small.");
  NEED(a->v > 0 && !a->orgKind, "Select a charged aqueous sample without an upper liquid layer.");
  H->oknum(Ccup, 0, 2000, NULL); H->oknum(loss, 0, 20, NULL); H->oknum(ambient, 1, 90, NULL); H->oknum(lag, .05, 120, NULL);
  H->oknum(sec, 5, 3600, NULL); H->oknum(delay, 0, sec - .1, NULL);
  Cup c = {a->t, a->t, 0, 0, cupCapacity(a) + Ccup, loss, ambient, lag};
  double q = 0, tBase = a->t, adiabatic = 0; int after = 0, n = 0; double *pts = out + 8;
  for (int i = 0; i <= 400; i++) {
    double t = i * sec / 400;
    if (!after && t >= delay) {
      cupStep(&c, delay - c.elapsed, 0); a->t = tBase = c.temp; after = 1;
      if (mode == 0) {
        NEED(src && a != src && !src->orgKind, "Choose another aqueous solution.");
        H->oknum(ml, .001, src->v, "Aliquot");
        double sourceT = src->t;
        tBase = (c.capacity * c.temp + ml * 4.18 * sourceT) / (c.capacity + ml * 4.18);
        double h0 = bindingHeat(a);
        static Vessel portion; H->fresh(&portion, H->vtypeIndex("vial"), 1000);
        transferS(src, &portion, ml, MODE_CLEAR, 1, sl[1], -1);
        double h1 = bindingHeat(&portion);
        H->reserve(a, ml);
        a->v += ml; plusv(a->n, portion.n, 1, NB_MAX); plusv(a->dye, portion.dye, 1, ND_MAX);
        a->t = tBase; c.capacity += ml * 4.18;
        double tt, qq; solveHeat(a, tBase, c.capacity, h0 + h1, &tt, &qq); c.temp = tt; q = qq;
      } else if (mode == 1) {
        NEED(id >= 0 && id < NR, "Choose a salt.");
        double h = bindingHeat(a) + powderH(id, mg);
        H->oknum(mg, .01, a->v * 100, "Mass · mg");
        for (int k = 0; k < H->rg[id].n.len; k++) a->n[H->rg[id].n.k[k]] += H->rg[id].n.v[k] * mg / H->rg[id].mw;
        double tt, qq; solveHeat(a, tBase, c.capacity, h, &tt, &qq); c.temp = tt; q = qq;
      } else q = H->oknum(power, .1, 100, NULL) * (sec - delay);
      adiabatic = q / c.capacity;
    }
    cupStep(&c, t - c.elapsed, after && mode == 2 ? power : 0);
    double *pt = pts + n * 4; pt[0] = t; pt[1] = c.reading; pt[2] = c.temp; pt[3] = c.leak; n++;
  }
  a->t = c.temp; a->q = q; settle(a, 0, sl[0]);
  out[0] = q; out[1] = c.capacity; out[2] = adiabatic; out[3] = c.leak; out[4] = c.temp; out[5] = c.reading; out[6] = tBase; out[7] = n;
  return 8 + n * 4;
}

/* ---------- hot plate and still ---------- */
/* Ethanol/water vapor-liquid equilibrium at 1 atm, piecewise linear in liquid mole fraction. */
static const double xyT[][3] = {{0, 0, 100}, {.019, .17, 95.5}, {.0721, .3891, 89}, {.0966, .4375, 86.7}, {.1238, .4704, 85.3}, {.1661, .5089, 84.1}, {.2337, .5445, 82.7},
  {.3273, .5826, 81.5}, {.3965, .6122, 80.7}, {.5079, .6564, 79.8}, {.5732, .6841, 79.3}, {.6763, .7385, 78.74}, {.7472, .7815, 78.41}, {.8943, .8943, 78.15}, {1, 1, 78.3}};
static void vle(double x, double *y, double *boil) {
  for (int j = 1; j < 15; j++) if (x <= xyT[j][0]) {
    double f = (x - xyT[j - 1][0]) / (xyT[j][0] - xyT[j - 1][0]);
    *y = xyT[j - 1][1] + (xyT[j][1] - xyT[j - 1][1]) * f; *boil = xyT[j - 1][2] + (xyT[j][2] - xyT[j - 1][2]) * f; return;
  }
  *y = 1; *boil = 78.3;
}
/* p: seconds, power W, efficiency 0–1, loss W/K, receiver?, coolant L/min, inlet °C, vessel J/K.
   out: elapsed, vent, collected, removed, energy, ethanol out, n, then (t, pot T, distillate, liquid %, vapor %). */
OP(opHeatRun) {
  Vessel *b = vs[0], *rec = p[4] ? vs[1] : NULL;
  double sec = p[0], power = p[1], eff = p[2], loss = p[3], coolant = p[5], inlet = p[6], hold = p[7];
  TotalTolFn totalTol = (TotalTolFn)H->service("solvents.totalTol");
  NEED(cap >= 7 + 110 * 5, "Output too small.");
  NEED(b->orgKind == ORG_NONE && !(totalTol && totalTol(b)), "Separate the organic layer before heating.");
  NEED(b->v > .1, "Load a sample first.");
  H->oknum(sec, 1, 21600, "Duration"); H->oknum(power, 0, 3000, "Power"); H->oknum(eff, .01, 1, "Efficiency"); H->oknum(loss, 0, 50, "Heat loss");
  if (rec) {
    NEED(rec != b, "Choose a different receiver.");
    NEED(typeIs(b, "round"), "Select a charged round-bottom flask for distillation.");
    H->oknum(coolant, 0, 10, "Coolant flow"); H->oknum(inlet, 1, 60, "Coolant inlet");
  }
  double v0 = b->v, et = b->n[B_Et], w = (v0 - et * .05837) / .01807;
  NEED(w >= -1e-7, "Inconsistent solvent inventory.");
  double m = READ(b)->mass, dt = sec / 500, waterOut = 0, etOut = 0, vent = 0, energy = 0, elapsed = 0;
  int n = 0; double *pts = out + 7;
  for (int i = 0; i < 500; i++) {
    double x = et / (w + et), y, boil; vle(x, &y, &boil);
    double heat = (power * eff - loss * (b->t - 25)) * dt, cp = w * .0753 + et * .112 + hold;
    double used = fmin(heat, cp * (boil - b->t));
    b->t = fmax(1, b->t + used / cp); heat -= used;
    if (heat > 0) {
      double latent = 40.66 * (1 - y) + 38.56 * y, dn = fmin(heat / latent, (w + et) * .025);
      double de = fmin(et, dn * y), dw = fmin(w, dn * (1 - y));
      if ((et - de) * .05837 + (w - dw) * .01807 < fmax(.1, v0 * .03)) break;
      double recovered = rec ? vclamp(coolant * 4180 / 60 * (boil - inlet) * .68 * dt / heat, 0, 1) : 0;
      et -= de; w -= dw; etOut += recovered * de; waterOut += recovered * dw;
      vent += (de * .05837 + dw * .01807) * (1 - recovered); energy += dn * latent;
    }
    elapsed += dt;
    if (i % 5 == 0 || i == 499) { double *pt = pts + n * 5; pt[0] = elapsed; pt[1] = b->t; pt[2] = waterOut * .01807 + etOut * .05837; pt[3] = x * 100; pt[4] = y * 100; n++; }
  }
  b->v = et * .05837 + w * .01807; b->n[B_Et] = et; b->target = NAN;
  double collected = waterOut * .01807 + etOut * .05837;
  if (rec && collected > 1e-9) { double nn[NB_MAX] = {0}; nn[B_Et] = etOut; mixS(rec, collected, nn, inlet + 4, NULL, 0, sl[1]); }
  settle(b, m, sl[0]);
  out[0] = elapsed; out[1] = vent; out[2] = collected; out[3] = v0 - b->v; out[4] = energy; out[5] = etOut; out[6] = n;
  return 7 + n * 5;
}
OP(opVle) { UNUSED_OP; vle(p[0], out, out + 1); return 2; }
OP(opBinding) { UNUSED_OP; out[0] = bindingHeat(vs[0]); out[1] = cupCapacity(vs[0]); return 2; }

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  /* Solution enthalpies of salts (kJ/mol, dissolution) and bulk lattice terms for curve solids. */
  /* Measured (CRC, Parker 1965) or from NBS standard enthalpies of formation (Wagman et al. 1982):
     ΔsolH = ΣΔfH(aq ions) − ΔfH(solid), checked against published values where both exist. */
  static const struct { const char *id; double h; } SOL[] = {{"NH4NO3", 25.69}, {"NaCl", 3.87}, {"KCl", 17.22}, {"KNO3", 34.89}, {"NH4Cl", 14.78},
    {"NaNO3", 20.50}, {"CaCl2", -81.3}, {"LiCl", -37.0}, {"KI", 20.33}, {"NaHCO3", 18.70}, {"Na2CO3", -26.70}, {"K2CO3", -30.88},
    {"NaOH", -44.50}, {"KOH", -57.61}, {"LiOH", -23.55}, {"NaAc", -17.32}, {"KAc", -15.39}, {"NaBr", -0.61}, {"KBr", 19.87},
    {"AgNO3", 22.59}, {"KSCN", 24.22}, {"KMnO4", 43.42}, {"KIO3", 27.69}, {"Na2SO4", -2.43}, {"K2SO4", 23.76}, {"MgSO4", -91.22},
    {"ZnSO4", -80.36}, {"BaCl2", -13.36}, {"MgCl2", -159.85}, {"K2Cr2O7", 66.44}, {"K2CrO4", 17.79}, {"AmmS", 6.56}};
  for (size_t i = 0; i < sizeof SOL / sizeof *SOL; i++) { int r = H->reagentIndex(SOL[i].id); if (r >= 0) { H->rg[r].hasSolutionH = 1; H->rg[r].solutionH = SOL[i].h; } }
  static const struct { const char *id; double h; } BULK[] = {{"Halite", 3.9}, {"Sylvite", 17.2}, {"Niter", 34.9}, {"AmmNit", 77.91}};
  for (size_t i = 0; i < sizeof BULK / sizeof *BULK; i++) { int m = H->mineralIndex(BULK[i].id); if (m >= 0) { H->mins[m].hasBulkH = 1; H->mins[m].bulkH = BULK[i].h; } }
  H->provide("thermal.bindingHeat", (void *)bindingHeat);
  H->provide("thermal.cupCapacity", (void *)cupCapacity);
  H->provide("thermal.solveHeat", (void *)solveHeat);
  H->provide("thermal.powderH", (void *)powderH);
  H->addOp("calorimetry", opCalorimetry);
  H->addOp("heatRun", opHeatRun);
  H->addOp("vle", opVle);
  H->addOp("binding", opBinding);
}
static struct { Vessel *b; double h; } probeCtx;
static void probeBind(void *ctx) { (void)ctx; probeCtx.h = bindingHeat(probeCtx.b); }
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host;
  /* A powder's solid keeps the heat of solution until it dissolves: give its phase the matching
     bulk term so the binding heat of solid + solution stays continuous as it dissolves. */
  { static Vessel probe; int vt = H->vtypeIndex("beaker");
    for (int i = 0; i < NR; i++) { const Reagent *r = &H->rg[i]; if (!r->hasSolutionH) continue;
      H->fresh(&probe, vt, 1000); probe.v = 1000;
      for (int k = 0; k < r->n.len; k++) if (r->n.k[k] < TERM_EL) probe.n[r->n.k[k]] += r->n.v[k] * .01;
      probeCtx.b = &probe; probeCtx.h = 0;
      double bind = H->attempt(probeBind, &probeCtx) ? 0 : probeCtx.h / .01;
      dissolvedBind[i] = bind;
      if (r->phase >= 0) { Mineral *M = &H->mins[r->phase]; M->hasBulkH = 1; M->bulkH = r->solutionH - bind; } } }
  B_N = H->basisIndex("N"); B_Et = H->basisIndex("Et");
  settle = (SettleFn)needService("handling.settle");
  mixS = (MixFn)needService("handling.mix");
  transferS = (TransferFn)needService("handling.transfer");
}
