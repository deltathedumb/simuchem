/* kinetics: everything that happens as time passes. Approach to the bath or room temperature,
 * suspension and settling, CO₂ exchange with room air, acid-catalyzed sucrose inversion, and the
 * time course of every solid: nucleation, crystal growth and dissolution.
 *
 * Solids. read() is the state now (solids as they are, the rest dissolved); target() is where the
 * vessel is heading (full equilibrium). Each solid relaxes toward its target amount:
 *   growth and dissolution  flux = A·k·Δc, with 1/k = 1/k_mt + 1/k_surf (mass transfer in series with
 *                           surface integration); k_mt = D·(2/d + 1/δ) (Sherwood 2 for small particles
 *                           plus the stirring-dependent diffusion layer δ). D from Nernst–Einstein.
 *   acid attack             flux += A·k_acid·[H⁺], k_acid in series with H⁺ mass transfer (carbonates).
 *   nucleation              classical nucleation theory: J = A₀·exp(−B/ln²S), B = 16πγ³v²/(3(kT)³ν²);
 *                           γ measured where known, else Mersmann's estimate γ = 0.414·kT/d_m²·ln(c_s/c*)
 *                           with the heterogeneous factor f(60°) = 0.156 on the barrier.
 * Area from the particle size (spheres, 6V/d); the size follows the amount as (n/n₀)^⅓. */
#include "mod.h"
MODULE("kinetics", "Heat transfer, settling, gas exchange, sucrose inversion, nucleation, growth and dissolution", 30)

static int B_C, B_H2, B_Suc, B_Glc, B_Fru, S_CO2, S_Suc, S_H;
static SettleFn settle; static BindingHeatFn bindingHeat; static CupCapacityFn cupCapacity; static SolveHeatFn solveHeat;
typedef void (*SetPpmFn)(double); typedef void (*IdleFn)(Vessel *, double, int);
static SetPpmFn setPpm; static IdleFn idlePhases;

static double henry(double t) { return .034 * exp(2400 * (1 / (t + 273.15) - 1 / 298.15)); }
/* Pseudo-first-order in free H⁺ with an Arrhenius temperature term. */
static void invert(Vessel *b, double cSuc, double cH, double sec, double T) {
  if (!(cSuc > 0) || !(cH > 0)) return;
  double rate = .000124 * cH * exp(107000 / 8.3144626 * (1 / 298.15 - 1 / (T + 273.15)));
  double m = fmin(b->n[B_Suc], cSuc * b->v * (-expm1(-sec * rate)));
  if (m > 1e-14) { b->n[B_Suc] -= m; b->n[B_Glc] += m; b->n[B_Fru] += m; }
}
/* ---------- solids ---------- */
#define KB 1.380649e-23
#define NA 6.02214076e23
static BoundsFn bounds; static ClampFn clampT;
static double arrhenius(double ea, double t) { return exp(-ea * 1000 / 8.314462618 * (1 / (t + 273.15) - 1 / 298.15)); }
static double ionCount(const Mineral *M) {
  if (M->ions) return M->ions;
  double c = 0; for (int i = 0; i < M->nu.len; i++) { int k = M->nu.k[i]; if (k != B_H2 && k < TERM_EL && H->basis[k].z) c += fabs(M->nu.v[i]); }
  return c > 0 ? c : 1;
}
static double rhoOf(const Mineral *M) { return M->rho > 0 ? M->rho : 2.5; }
/* Dissolved concentration of the formula unit now (mol/L): the scarcest constituent. */
static double formulaConc(const Mineral *M, const Result *R, double v) {
  double c = INFINITY;
  for (int i = 0; i < M->nu.len; i++) { int k = M->nu.k[i]; if (k == B_H2 || k >= TERM_EL || M->nu.v[i] <= 0) continue; c = fmin(c, R->aqTotals[k] / v / M->nu.v[i]); }
  return isfinite(c) ? fmax(c, 0) : 0;
}
static double slowestD(const Mineral *M, double t) {
  double D = INFINITY;
  for (int i = 0; i < M->nu.len; i++) { int k = M->nu.k[i]; if (k == B_H2 || k >= TERM_EL) continue; D = fmin(D, H->diffusion(k, t)); }
  return isfinite(D) ? D : 1e-5;
}
/* Diffusion layer around a settled solid or a granule: natural convection, stirring, bubbles. */
static double layer(const Vessel *b) {
  double d = b->rpm > 0 ? vclamp(.002 * sqrt(600 / b->rpm), 5e-4, .015) : .015;
  if (b->fizz > 0) d = fmin(d, .005);
  return d;
}
static double kmt(double D, double size, const Vessel *b) { return D * (2 / fmax(size, 1e-6) + 1 / layer(b)); }
static double areaOf(const Mineral *M, double amount, double size) {
  double volume = amount * M->mw / 1000 / rhoOf(M);   /* mmol·g/mol = mg; cm³ */
  return 6 * volume / fmax(size, 1e-6);
}
/* Intrinsic solubility in water (mol/L) from Ksp, counting hydroxide written as −H as OH⁻ ions. */
static double waterSolubility(const Mineral *M) {
  double logKsp = M->logK, nuT = 0, prod = 0, nH = 0;
  for (int i = 0; i < M->nu.len; i++) { int k = M->nu.k[i]; double c = fabs(M->nu.v[i]);
    if (k == B_H2) { nH = M->nu.v[i]; continue; }
    if (k >= TERM_EL) continue;
    nuT += c; prod += c * log10(c); }
  if (nH < 0) { double oh = -nH; if (!M->oh) logKsp -= oh * 14; nuT += oh; prod += oh * log10(oh); }
  if (nuT <= 0) return 1e-6;
  return pow(10, (logKsp - prod) / nuT);
}
/* Saturation concentration of the formula (mol/L) for the dissolution driving force. In acid the
   saturation index would suggest unlimited solubility; that path is the separate acid-attack term,
   so the ordinary (neutral) term is capped at the solubility in water. */
static double solubility(const Mineral *M, const Result *R, double v, double t, double c) {
  (void)v;
  if (M->phantom) return 1;
  if (M->hasPoints == 1) { double tt = fmin(100, fmax(0, t)); int i = (int)fmin(9, floor(tt / 10)); double u = tt / 10 - i; return (M->points[i] * (1 - u) + M->points[i + 1] * u) * 10 / M->mw; }
  double nuT = ionCount(M), sw = waterSolubility(M);
  int idx = (int)(M - H->mins);
  if (c > 1e-12 && isfinite(R->si[idx])) return fmin(c * pow(10, -R->si[idx] / nuT), fmax(sw, c));
  return sw;
}
typedef struct { int kind; double tau, flux, J, gap; } SolidRate;   /* kind 0 idle, 1 growth, 2 dissolution, 3 nucleation */
static SolidRate solidRate(const Vessel *b, const Result *R, const Result *E, int m) {
  SolidRate o = {0, INFINITY, 0, 0, 0};
  const Mineral *M = &H->mins[m]; double v = b->v, t = b->t, have = b->cake[m];
  double gap = (M->phantom ? 0 : E->s[m]) - have; o.gap = gap;
  double scale = fmax(have, M->phantom ? 0 : E->s[m]);
  if (fabs(gap) <= 1e-10 + 1e-7 * scale) return o;
  double si = R->si[m], nuT = ionCount(M), c = formulaConc(M, R, v);
  double D = slowestD(M, t), ks = (M->kSurf > 0 ? M->kSurf : .5) * arrhenius(M->eaSurf > 0 ? M->eaSurf : 40, t);
  if (gap > 0) {
    if (isfinite(si) && si < -.005) return o;
    if (have <= 0) {
      if (!(si > 1e-4) || M->gamma >= .5) return o;   /* γ ≥ 0.5 J/m²: made by heating, never nucleates from solution */
      double lnS = si * LN10 / nuT;
      double vm = M->mw / (rhoOf(M) * NA) * 1e-6;          /* m³ per formula unit */
      double dm = cbrt(vm), kT = KB * (t + 273.15);
      /* A measured γ comes from induction times and already reflects nucleation on real surfaces.
         Mersmann's estimate is for homogeneous nucleation; in glassware nuclei form on walls and dust,
         which scales the barrier by f(θ) = (2 + cos θ)(1 − cos θ)²/4 = 0.156 for θ = 60°. */
      double gamma = M->gamma, het = 1;
      if (!(gamma > 0)) {
        double cs = fmax(c * exp(-lnS), 1e-30), cc = rhoOf(M) / M->mw * 1000;
        gamma = .414 * kT / (dm * dm) * log(fmax(cc / cs, 1.0001)); het = .156;
      }
      double Bn = het * 16 * M_PI * gamma * gamma * gamma * vm * vm / (3 * kT * kT * kT * nuT * nuT);
      double expo = -Bn / (lnS * lnS);
      o.J = expo < -700 ? 0 : 1e25 * exp(expo);          /* nuclei per cm³ per s */
      o.kind = o.J > 0 ? 3 : 0;
      return o;
    }
    double size = b->size[m] > 0 ? b->size[m] : 1e-4;
    double A = areaOf(M, have, size), km = kmt(D, size, b), k = 1 / (1 / km + 1 / ks);
    o.flux = A * k * gap / v; o.kind = 1;
  } else {
    if (have <= 0) return o;
    if (isfinite(si) && si > .005) return o;
    double size = b->size[m] > 0 ? b->size[m] : (M->size0 > 0 ? M->size0 : .015);
    double A = areaOf(M, have, size), km = kmt(D, size, b), k = 1 / (1 / km + 1 / ks);
    double dc = fmax(-gap / v, solubility(M, R, v, t, c) - c);
    o.flux = A * k * dc;
    if (M->kAcid > 0) {
      double cH = cval(R, S_H), kh = M->kAcid * arrhenius(M->eaAcid, t), kmH = kmt(H->diffusion(B_H2, t), size, b);
      o.flux += A * cH / (1 / kh + 1 / kmH);
    }
    o.kind = 2;
  }
  o.tau = o.flux > 0 ? fabs(gap) / o.flux : INFINITY;
  return o;
}
static double newSize(double size, double before, double after) { return before > 0 && size > 0 ? size * cbrt(fmax(after, 1e-30) / before) : size; }
static double finalSize(double si, double nuT) { double lnS = fmax(si * LN10 / nuT, .2); return vclamp(1e-3 / (lnS * lnS), 2e-5, 5e-3); }
/* "time" hook: advance every solid by b->step seconds in adaptive substeps. Each substep moves a
   solid toward its target by gap·(1 − e^(−h/τ)), which cannot overshoot equilibrium. */
static void solids(Vessel *b, int slot) {
  (void)slot;
  double dt = b->step; if (!(dt > 0) || !b->v) return;
  double h0 = bindingHeat(b), left = dt; int pending = 0, changed = 0;
  static double cake0[NP_MAX], size0[NP_MAX]; memcpy(cake0, b->cake, sizeof(double) * NP); memcpy(size0, b->size, sizeof(double) * NP);
  for (int it = 0; it < 60 && left > 1e-9; it++) {
    const Result *R = READ(b); const Result *E = H->target(b);
    static SolidRate rate[NP_MAX]; int active = 0; double tmin = INFINITY, nucDue = INFINITY;
    for (int m = 0; m < NP; m++) {
      rate[m] = solidRate(b, R, E, m);
      if (rate[m].kind == 3) { double need = (1 - b->nuc[m]) / (rate[m].J * b->v); nucDue = fmin(nucDue, need); pending = 1; }
      else if (rate[m].kind) { active++; tmin = fmin(tmin, rate[m].tau); }
    }
    if (!active && !isfinite(nucDue)) break;
    double h = fmin(left, fmax(fmax(2 * tmin, left / 30), 1e-3));
    if (nucDue < h) h = fmax(nucDue, 1e-6);
    h = fmin(h, left);
    double siNow[NP_MAX]; for (int m = 0; m < NP; m++) siNow[m] = R->si[m];   /* R may be evicted below */
    for (int m = 0; m < NP; m++) {
      const Mineral *M = &H->mins[m]; SolidRate *q = &rate[m];
      if (q->kind == 3) {
        b->nuc[m] += q->J * b->v * h;
        if (b->nuc[m] >= 1 - 1e-9) {
          double seed = fmin(q->gap, fmax(1e-9, q->gap * 1e-2));
          b->cake[m] = seed; b->nuc[m] = 0;
          b->size[m] = finalSize(siNow[m], ionCount(M)) * cbrt(seed / q->gap); changed = 1;
        }
      } else if (q->kind) {
        double before = b->cake[m], d = q->gap * (-expm1(-h / q->tau));
        b->cake[m] = fmax(0, before + d);
        if (b->cake[m] < 1e-13) { b->cake[m] = 0; b->size[m] = 0; }
        else b->size[m] = newSize(b->size[m] > 0 ? b->size[m] : (M->size0 > 0 ? M->size0 : 1e-4), before, b->cake[m]);
        if (fabs(d) > 0) changed = 1;
      }
    }
    for (int m = 0; m < NP; m++) if (!b->cake[m] && rate[m].kind != 3) b->nuc[m] = fmax(0, b->nuc[m] - h / 600);   /* embryos redissolve */
    left -= h;
  }
  if (changed) {
    /* A step that would chill (or heat) the sample absurdly far in one go is scaled back; ordinary
       cooling below the freezing point makes ice (thermal.clamp) and solubility falls as it cools. */
    double cap0 = cupCapacity(b), tEst = b->t + (h0 - bindingHeat(b)) / fmax(1e-9, cap0);
    if (tEst < -60 || tEst > 1500) {
      double edge = tEst < -60 ? -60 : 1500, f = fmax(0, fmin(1, (edge - b->t) / (tEst - b->t)));
      for (int m = 0; m < NP; m++) if (b->cake[m] != cake0[m]) {
        b->cake[m] = cake0[m] + f * (b->cake[m] - cake0[m]);
        if (b->cake[m] < 1e-13) { b->cake[m] = 0; b->size[m] = 0; }
        else b->size[m] = newSize(size0[m] > 0 ? size0[m] : (H->mins[m].size0 > 0 ? H->mins[m].size0 : 1e-4), cake0[m], b->cake[m]);
      }
      pending = 1;
    }
    double tt, qq; solveHeat(b, b->t, cupCapacity(b), h0, &tt, &qq); b->t = tt;
    const Result *R = READ(b); const Result *E = H->target(b);
    for (int m = 0; m < NP && !pending; m++) { SolidRate q = solidRate(b, R, E, m); if (q.kind) pending = 1; }
  }
  if (pending) b->kin = 1;
}
/* out per solid in progress: index, amount now, target, seconds to go (e-folding), nucleation 0..1, kind */
OP(opSolids) {
  UNUSED_OP; Vessel *b = vs[0]; int n = 0;
  if (!b->v) return 0;
  const Result *R = READ(b); static Result Rc; Rc = *R; const Result *E = H->target(b);
  for (int m = 0; m < NP && n + 6 <= cap; m++) {
    SolidRate q = solidRate(b, &Rc, E, m);
    if (!q.kind) continue;
    out[n++] = m; out[n++] = b->cake[m]; out[n++] = H->mins[m].phantom ? 0 : E->s[m];
    out[n++] = q.kind == 3 ? (1 - b->nuc[m]) / (q.J * b->v) : q.tau; out[n++] = b->nuc[m]; out[n++] = q.kind;
  }
  return n;
}
/* Settle every solid at its equilibrium amount at once (prepared solutions, older sessions). */
OP(opEquilibrate) {
  UNUSED_OP; Vessel *b = vs[0]; if (!b->v) return 0;
  const Result *E = H->target(b); static double want[NP_MAX]; for (int m = 0; m < NP; m++) want[m] = H->mins[m].phantom ? 0 : E->s[m];
  for (int m = 0; m < NP; m++) {
    if (want[m] > 0 && !(b->size[m] > 0)) b->size[m] = H->mins[m].hasPoints == 1 ? .03 : 1e-3;
    b->cake[m] = want[m]; b->nuc[m] = 0;
  }
  H->clean(b); b->kin = 0; return 0;
}
static void advance(Vessel *b, double seconds, double ppm, int slot) {
  /* Radioactive decay runs in every vessel, wet or dry, before anything else. */
  if (seconds > 0) { double k0 = b->kin; b->kin = 0; b->step = seconds; H->runHooks("decay", b, slot); b->kin = k0 || b->kin; }
  if (!b->v && seconds > 0) {   /* 0.2.0.0: dry solids and ice still heat, cool and react */
    int stuff = b->ice > 0 || b->heater > 0;
    for (int m = 0; m < NP && !stuff; m++) if (b->cake[m] > 0) stuff = 1;
    for (int e = 0; e < NE && !stuff; e++) if (b->el[e] > 0) stuff = 1;
    if (stuff && b->orgKind != ORG_TOL) {
      double C = cupCapacity(b) + 65;   /* the glass (≈65 J/K) heats with the solid */
      if (b->heater > 0) { double P = b->heater * .7, L = .45, tInf = 25 + P / L; b->t = tInf + (b->t - tInf) * exp(-L * seconds / C); }
      else { double goal = isnan(b->target) ? 25 : b->target, tau = C / (isnan(b->target) ? .45 : 4); b->t += (goal - b->t) * (-expm1(-seconds / tau)); }
      b->step = seconds; H->runHooks("dry", b, slot);
      clampT(b, slot);   /* ice melts into liquid */
      /* gas given off by a dry solid rises out of the vessel into the room (seconds for an open vessel) */
      int gNH3 = H->gasIndex("NH3"), gHCl = H->gasIndex("HCl"); b->smoke = 0;
      for (int g = 0; g < NG; g++) {
        b->head[g] += b->gasOut[g]; b->gasOut[g] = 0;
        double x = b->head[g] > 0 ? b->head[g] * -expm1(-seconds / (b->closure >= 2 ? 1e9 : 20)) : 0;
        b->head[g] -= x; b->fume[g] = x / seconds;
      }
      if (gNH3 >= 0 && gHCl >= 0) b->smoke = fmin(b->fume[gNH3], b->fume[gHCl]);   /* they meet as NH₄Cl smoke */
      return;
    }
  }
  if (!b->v || seconds <= 0) {
    if (b->orgKind == ORG_TOL) {
      double goal = isnan(b->target) ? 25 : b->target;
      b->t += (goal - b->t) * (-expm1(-seconds / (isnan(b->target) ? 1600 : 140)));
      H->runHooks("phase", b, slot);
    }
    return;
  }
  double goal = isnan(b->target) ? 25 : b->target, rest = b->rpm ? fmin(1, b->rpm / 450) : 0;
  if (!setPpm) { setPpm = (SetPpmFn)H->service("phases.setPpm"); idlePhases = (IdleFn)H->service("phases.idle"); }
  if (setPpm) setPpm(ppm);
  /* Nothing left to change: skip the solve (the surface still evaporates and breathes). */
  if (!b->kin && !b->heater && !b->n[B_Suc] && fabs(b->t - goal) < 1e-3 && fabs(b->susp - rest) < 1e-4) {
    if (b->fizz) b->fizz = fmax(0, b->fizz - seconds);
    if (idlePhases) idlePhases(b, seconds, slot);
    return;
  }
  if (b->fizz) b->fizz = fmax(0, b->fizz - seconds);
  double oldT = b->t;
  const Result *r = READ(b);
  double rmass = r->mass, cSuc = cval(r, S_Suc), cH = cval(r, S_H);
  int thermal = 0;
  for (int m = 0; m < NP; m++) if (H->mins[m].hasBulkH && !isnan(r->si[m]) && r->si[m] > -.5) thermal = 1;
  double spin = sqrt(b->rpm / 600);
  double tau = (isnan(b->target) ? 1750 : 150) * pow(b->v / 100, .55) / (1 + .65 * spin);
  if (!(b->v > 1e-6)) tau = (cupCapacity(b) + 65) / .45;   /* dry: the glass and solids exchange heat with the room */
  double h = thermal ? bindingHeat(b) : 0;
  if (b->heater > 0) {
    /* Hot plate: 70 % of the input reaches the liquid; losses 0.45 W/K to the room; glass 65 J/K. */
    double C = cupCapacity(b) + 65, P = b->heater * .7, L = .45, tInf = 25 + P / L;
    b->t = tInf + (b->t - tInf) * exp(-L * seconds / C);
    /* the solution's own boiling point (solutes and a stoppered headspace raise it); a dry vessel just
       keeps heating towards the plate temperature */
    double lo, tb; bounds(b, &lo, &tb);
    if (b->v > 1e-6 && b->t > tb) {
      double g = (b->t - tb) * C / (2501 - 2.37 * tb);
      if (g >= b->v) { double left = (b->t - tb) * C - b->v * (2501 - 2.37 * tb); b->boiling = b->v / seconds; b->v = 0; b->t = tb + fmax(0, left) / C;
        H->note(slot, "It boiled dry; the solids now heat up on the plate."); }
      else { b->v -= g; b->t = tb; b->boiling = g / seconds; }
    }
  } else b->t += (goal - b->t) * (-expm1(-seconds / tau));
  if (thermal && fabs(b->t - oldT) > 1e-6) { double tt, qq; solveHeat(b, b->t, cupCapacity(b), h, &tt, &qq); b->t = tt; }
  clampT(b, slot);
  H->runHooks("phase", b, slot);
  invert(b, cSuc, cH, seconds, (oldT + b->t) / 2);
  /* Time-dependent chemistry: solids here, slow redox in its module, and any mod's "time" hook. */
  b->kin = 0; b->step = seconds;
  H->runHooks("time", b, slot);
  double kin = b->kin || fabs(b->t - oldT) > 1e-3;
  double sus = spin ? fmin(1, b->rpm / 450) : 0;
  b->susp = sus + (b->susp - sus) * exp(-seconds / (spin ? 4 : 120));
  settle(b, rmass, slot);
  b->kin = kin;
}
OP(opAdvance) { UNUSED_OP; advance(vs[0], p[0], p[1], sl[0]); return 0; }

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->provide("kinetics.advance", (void *)advance);
  H->addOp("advance", opAdvance);
  H->addOp("solids", opSolids);
  H->addOp("equilibrate", opEquilibrate);
  H->addHook("time", solids);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host;
  B_C = H->basisIndex("C"); B_H2 = H->basisIndex("H"); B_Suc = H->basisIndex("Suc"); B_Glc = H->basisIndex("Glc"); B_Fru = H->basisIndex("Fru");
  S_CO2 = H->speciesIndex("CO2"); S_Suc = H->speciesIndex("Suc"); S_H = H->speciesIndex("H");
  settle = (SettleFn)needService("handling.settle");
  bindingHeat = (BindingHeatFn)needService("thermal.bindingHeat");
  cupCapacity = (CupCapacityFn)needService("thermal.cupCapacity");
  bounds = (BoundsFn)needService("thermal.bounds"); clampT = (ClampFn)needService("thermal.clamp");
  solveHeat = (SolveHeatFn)needService("thermal.solveHeat");
}
