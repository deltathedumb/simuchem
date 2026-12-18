/* redox: metals, escaping gases and redox couples, plus the engine that runs them. Half-reactions are
 * reductions in the analytical basis: H⁺ and water follow from electroneutrality, so only H activity
 * enters the Nernst term. E° in V at 25 °C; h is the reduction enthalpy in kJ/mol relative to H⁺/H₂.
 * Kinetic gates (approximate): hydrogen evolution needs a metal-specific overpotential, Mg and Al are
 * passive near neutral pH, permanganate goes to MnO₂ only above pH 3.5, nitrate attacks metals only
 * in strong acid and peroxide decomposes only on MnO₂.
 *
 * Time. Aqueous electron transfers between ions are treated as instantaneous (the "settle" hook).
 * Pairs with a slow step run on the clock (the "time" hook) under rate laws whose constants come from
 * the rate-law table (the reference module supplies literature values; defaults are fallbacks):
 *   metal + H⁺        flux = A·[H⁺]/(1/k_H + 1/k_mt,H)       (corrosion current, H⁺ mass transfer)
 *   metal + oxidant   flux = A·k_mt·[ox]                     (cementation is mass-transfer controlled)
 *   H₂O₂ + I⁻         r = (k₀ + k₁[H⁺])[H₂O₂][I⁻]            redox.H2O2+I  {k0, Ea0, k1, Ea1}
 *   H₂O₂ on MnO₂      r = k·[MnO₂ sites, mM]·[H₂O₂]          redox.MnO2+H2O2 {k, Ea}
 *   IO₃⁻ + I⁻         r = k[IO₃⁻][I⁻]²[H⁺]²                  redox.Dushman {k, Ea}
 *   MnO₄⁻ + oxalate   r = (k₀ + k_c[Mn²⁺])[MnO₄⁻][Ox]        redox.MnO4+Ox {k0, kc, Ea}
 *   Cr(VI) + oxalate  r = k[Cr(VI)][Ox]                      redox.Cr6+Ox {k, Ea}
 *   H₂O₂ + Fe²⁺       r = k[H₂O₂][Fe²⁺]                      redox.Fenton {k, Ea}
 * Each step is capped where the cell potential falls to the gate, so a rate can never overshoot. */
#include "mod.h"
MODULE("redox", "Metals, gases, redox couples and the redox equilibrium engine", 40)

static int B_O2 = -1, B_Cl = -1, B_H, B_Ox, B_Mn, B_I, B_IO3, B_MnO4, B_Cr6, B_H2O2, B_Fe, E_MnO2, selfSp[NB_MAX];
static CupCapacityFn cupCapacity;
typedef struct { const double *n; double v, t; Result *R; } EqCtx;
static void eqRun(void *c) { EqCtx *e = c; H->speciate(e->n, e->v, e->t, 0, NULL, 0, e->R); }
static int tryEquilibrium(const double *n, double v, double t, Result *R) { EqCtx e = {n, v, t, R}; return !H->attempt(eqRun, &e); }
static int isMetalTerm(int k) { return k >= TERM_EL && k < TERM_GAS; }
static int isGasTerm(int k) { return k >= TERM_GAS; }
/* Dissolved amount of a component: the total minus what the solids present hold. Redox draws only on
   dissolved material; a solid has to dissolve first. */
static double dissolved(const Vessel *b, int k) {
  double d = b->n[k];
  for (int m = 0; m < NP; m++) if (b->cake[m] > 0) { const Nu *nu = &H->mins[m].nu; for (int i = 0; i < nu->len; i++) if (nu->k[i] == k && nu->v[i] > 0) d -= nu->v[i] * b->cake[m]; }
  return d > 0 ? d : 0;
}
static double sideAvail(const Vessel *b, const Nu *side) {
  double lim = INFINITY;
  for (int i = 0; i < side->len; i++) {
    int k = side->k[i]; double c = side->v[i];
    if (k == B_H || isGasTerm(k)) continue;
    double have = isMetalTerm(k) ? b->el[k - TERM_EL] : dissolved(b, k);
    lim = fmin(lim, have / c);
  }
  return lim;
}
static double couplePotential(int ci, const Result *r, double t) {
  const Couple *cp = &H->cps[ci]; double lg = 0;
  for (int i = 0; i < cp->red.len; i++) { int k = cp->red.k[i]; if (k < TERM_EL) { double a = r->a[selfSp[k]]; lg += cp->red.v[i] * log10(fmax(1e-300, isnan(a) ? 0 : a)); } }
  for (int i = 0; i < cp->ox.len; i++) { int k = cp->ox.k[i]; if (k < TERM_EL) { double a = r->a[selfSp[k]]; lg -= cp->ox.v[i] * log10(fmax(1e-300, isnan(a) ? 0 : a)); } }
  return cp->E - 1.98428e-4 * (t + 273.15) / cp->n * lg;
}
enum { K_FAST, K_METAL_H, K_METAL_OX, K_PER_I, K_PER_MN, K_DUSHMAN, K_PERM_OX, K_CR_OX, K_FENTON, K_O2_FE, K_O2_MN, K_GEN, K_NONE };
/* 0.2.0.0: any module may give a pair a rate law (for a solid reductant k is per cm² of surface:
   −dn/dt = k·[ox]·[H⁺]^n·area) "pair:<oxidant couple>+<reductant couple>" {k, Ea kJ/mol, order in H⁺}:
   −d[red]/dt = k·[ox]·[red]·[H⁺]^n with total dissolved concentrations ([ox] = 1 when the oxidant is H⁺ or water). */
static const RateLaw *pairLaw(const Couple *A, const Couple *Bc) { char id[80]; snprintf(id, sizeof id, "pair:%s+%s", A->id, Bc->id); return H->rate(id); }
typedef struct { int A, B; double gate; int kind, metal; } Pair;
static int kindOf(const Couple *A, const Couple *Bc, int metal) {
  if (pairLaw(A, Bc)) return K_GEN;
  if (metal >= 0) return strcmp(A->id, "H2") ? K_METAL_OX : K_METAL_H;
  /* Dissolved O₂ oxidizes almost everything on paper but very little quickly: only pairs with a
     measured rate law react; all others are kinetically inert. */
  if (!strcmp(Bc->id, "MnOx")) return !strcmp(A->id, "O2aq") ? K_O2_MN : K_NONE;   /* Mn(II) → MnO₂ only by air here */
  if (!strcmp(A->id, "O2aq")) return !strcmp(Bc->id, "Fe3") ? K_O2_FE : K_NONE;
  if (!strcmp(Bc->id, "Ox")) return !strcmp(A->id, "Cr6") ? K_CR_OX : K_PERM_OX;
  /* Chloride is hard to oxidize quickly: chlorine comes fast only from permanganate, MnO₂ or dichromate
     with concentrated HCl (the concentration and temperature gates are in redoxPairs); H₂O₂, nitrate,
     Fe(III), vanadate... leave dilute chloride alone. */
  if (!strcmp(Bc->id, "e:Cl")) return !strcmp(A->id, "MnO4") || !strcmp(A->id, "MnO4b") || !strcmp(A->id, "MnO2") || !strcmp(A->id, "Cr6") ? K_FAST : K_NONE;
  if (!strcmp(A->id, "H2O2")) {
    if (!strcmp(Bc->id, "I2")) return K_PER_I;
    if (!strcmp(Bc->id, "O2")) return K_PER_MN;
    if (!strcmp(Bc->id, "Fe3")) return K_FENTON;
  }
  if (!strcmp(A->id, "IO3") && !strcmp(Bc->id, "I2")) return K_DUSHMAN;
  return K_FAST;
}
static int redoxPairs(const Vessel *b, const Result *r, Pair *out) {
  if (B_O2 < 0) B_O2 = H->basisIndex("O2aq");
  int no = 0, ox[NCP_MAX], nr = 0, red[NCP_MAX], np = 0;
  for (int c = 0; c < NCP; c++) {
    if (!H->cps[c].redOnly && sideAvail(b, &H->cps[c].ox) > 1e-12) ox[no++] = c;
    /* Mn(II) held as Mn(OH)₂ still reacts with dissolved O₂ (Winkler method), so count it whole. */
    int mnOH = !strcmp(H->cps[c].id, "MnOx") && B_Mn >= 0 && b->n[B_Mn] > 1e-12 && B_O2 >= 0 && b->n[B_O2] > 1e-12;
    if (!H->cps[c].oxOnly && (sideAvail(b, &H->cps[c].red) > 1e-12 || mnOH)) red[nr++] = c;
  }
  for (int i = 0; i < no; i++) for (int j = 0; j < nr; j++) {
    const Couple *A = &H->cps[ox[i]], *Bc = &H->cps[red[j]];
    if (ox[i] == red[j]) continue;
    int metal = -1;
    for (int q = 0; q < Bc->red.len; q++) if (isMetalTerm(Bc->red.k[q])) metal = Bc->red.k[q] - TERM_EL;
    if (A->metalsOnly && metal < 0 && !pairLaw(A, Bc)) continue;
    /* Oxalate is oxidized at a useful rate only by permanganate and dichromate. */
    if (!strcmp(Bc->id, "Ox") && strcmp(A->id, "MnO4") && strcmp(A->id, "MnO4b") && strcmp(A->id, "Cr6")) continue;
    if (!isnan(A->minPH) && !(r->p >= A->minPH)) continue;
    if (!isnan(A->maxPH) && !(r->p <= A->maxPH)) continue;
    if (!isnan(Bc->revMinPH) && !(r->p >= Bc->revMinPH)) continue;
    /* Peroxide disproportionation needs a catalyst surface. */
    if (!strcmp(A->id, "H2O2") && !strcmp(Bc->id, "O2") && !(b->el[E_MnO2] > 0)) continue;
    if (metal >= 0 && H->els[metal].oxPassive && strcmp(A->id, "H2")) continue;
    if (!strcmp(Bc->id, "e:Cl")) {   /* chlorine evolution needs concentrated hydrochloric acid */
      double cCl = B_Cl >= 0 && b->v > 0 ? b->n[B_Cl] / b->v : 0;
      if (!strcmp(A->id, "MnO4") || !strcmp(A->id, "MnO4b") ? cCl < 1 : (cCl < 5 || b->t < 50)) continue;
    }
    double gate = .003;
    if (!strcmp(A->id, "H2") && metal >= 0) {
      const ElSolid *e = &H->els[metal];
      if (!isnan(e->passLo) && r->p >= e->passLo && r->p <= e->passHi) continue;
      gate = e->eta;
    }
    int kind = kindOf(A, Bc, metal); if (kind == K_NONE) continue;
    out[np].A = ox[i]; out[np].B = red[j]; out[np].gate = gate; out[np].metal = metal; out[np].kind = kind; np++;
  }
  return np;
}
static void applyRedox(double *n, double *el, double *gasOut, int A, int Bc, double xi) {
  const Couple *ca = &H->cps[A], *cb = &H->cps[Bc];
  const Nu *sides[4] = {&ca->ox, &ca->red, &cb->red, &cb->ox};
  double f[4] = {xi / ca->n, xi / ca->n, xi / cb->n, xi / cb->n}; int sign[4] = {-1, 1, -1, 1};
  for (int s = 0; s < 4; s++) for (int i = 0; i < sides[s]->len; i++) {
    int k = sides[s]->k[i]; double c = sides[s]->v[i];
    if (k == B_H) continue;
    if (isGasTerm(k)) { if (sign[s] > 0 && gasOut) gasOut[k - TERM_GAS] += c * f[s]; continue; }
    if (isMetalTerm(k)) el[k - TERM_EL] += sign[s] * c * f[s];
    else n[k] += sign[s] * c * f[s];
  }
}
/* Cell potential after xi electron-mmol, with the solids present now held as they are. */
static double trialGap(const Vessel *b, int A, int Bc, double xi, double gate) {
  static double n[NB_MAX], el[NE_MAX]; static Result R;
  memcpy(n, b->n, sizeof n); memcpy(el, b->el, sizeof el);
  applyRedox(n, el, NULL, A, Bc, xi);
  for (int m = 0; m < NP; m++) if (b->cake[m] > 0) { const Mineral *M = &H->mins[m];
    for (int i = 0; i < M->nu.len; i++) if (M->nu.k[i] != B_H && M->nu.k[i] < TERM_EL) n[M->nu.k[i]] -= M->nu.v[i] * b->cake[m]; }
  for (int k = 0; k < NB; k++) if (n[k] < 1e-15) n[k] = 0;
  if (!tryEquilibrium(n, b->v, b->t, &R)) return -1;
  return couplePotential(A, &R, b->t) - couplePotential(Bc, &R, b->t) - gate;
}
static void termLabel(char *o, int k) {
  if (k == B_H) strcpy(o, "H⁺");
  else if (isGasTerm(k)) sprintf(o, "%s↑", H->gases[k - TERM_GAS].label);
  else if (isMetalTerm(k)) strcpy(o, H->els[k - TERM_EL].label);
  else strcpy(o, H->basis[k].label);
}
static int gcd(int a, int c) { return c ? gcd(c, a % c) : a; }
static void equationText(int A, int Bc, char *out, int *Lout) {
  const Couple *ca = &H->cps[A], *cb = &H->cps[Bc];
  int L = ca->n * cb->n / gcd(ca->n, cb->n);
  int lk[16], rk[16], nl = 0, nr = 0; double lv[16], rv[16];
  const Nu *sides[4] = {&ca->ox, &cb->red, &ca->red, &cb->ox}; double mul[4] = {L / ca->n, L / cb->n, L / ca->n, L / cb->n};
  for (int s = 0; s < 4; s++) for (int i = 0; i < sides[s]->len; i++) {
    int *ks = s < 2 ? lk : rk; double *vs = s < 2 ? lv : rv; int *cnt = s < 2 ? &nl : &nr;
    int k = sides[s]->k[i], f = -1;
    for (int j = 0; j < *cnt; j++) if (ks[j] == k) f = j;
    if (f < 0) { ks[*cnt] = k; vs[*cnt] = 0; f = (*cnt)++; }
    vs[f] += sides[s]->v[i] * mul[s];
  }
  int hl = -1, hr = -1;
  for (int j = 0; j < nl; j++) if (lk[j] == B_H) hl = j;
  for (int j = 0; j < nr; j++) if (rk[j] == B_H) hr = j;
  if (hl >= 0 && hr >= 0 && lv[hl] && rv[hr]) { double d = fmin(lv[hl], rv[hr]); lv[hl] -= d; rv[hr] -= d; }
  out[0] = 0;
  for (int side = 0; side < 2; side++) {
    int *ks = side ? rk : lk; double *vs = side ? rv : lv; int cnt = side ? nr : nl, first = 1;
    if (side) strcat(out, " → ");
    for (int j = 0; j < cnt; j++) {
      if (!(vs[j] > 0)) continue;
      char lab[48], num[24];
      termLabel(lab, ks[j]);
      if (!first) strcat(out, " + ");
      first = 0;
      if (vs[j] != 1) { H->fmtnum(num, vs[j], 3); strcat(out, num); }
      strcat(out, lab);
    }
  }
  *Lout = L;
}
/* Instantaneous redox equilibrium: repeatedly run the most favourable pair until its cell
   potential falls to zero (or to the kinetic gate), solving the extent by bisection. */
static ClampFn clampT;
static int settleQuiet;   /* settling after a clock step: no log line per transfer */
static void redox(Vessel *b, int slot) {
  static Pair pairs[NCP_MAX * NCP_MAX];
  /* A pair whose product is absent shows a huge gap (log of zero) yet can move only a trace before the
     gap closes; such a pair is set aside for the rest of this settling so the others get their turn. */
  int doneA[64], doneB[64], nd = 0, traceMoves = 0;
  for (int pass = 0; pass < 48; pass++) {
    const Result *r = READ(b);
    int np = redoxPairs(b, r, pairs), best = -1; double bestGap = 0;
    for (int i = 0; i < np; i++) {
      if (pairs[i].kind != K_FAST) continue;
      int skip = 0; for (int j = 0; j < nd; j++) if (doneA[j] == pairs[i].A && doneB[j] == pairs[i].B) skip = 1;
      if (skip) continue;
      double gap = couplePotential(pairs[i].A, r, b->t) - couplePotential(pairs[i].B, r, b->t) - pairs[i].gate;
      if (gap > 1e-4 && (best < 0 || gap > bestGap)) { best = i; bestGap = gap; }
    }
    if (best < 0) break;
    int A = pairs[best].A, Bc = pairs[best].B; double gate = pairs[best].gate;
    double max = fmin(sideAvail(b, &H->cps[A].ox) * H->cps[A].n, sideAvail(b, &H->cps[Bc].red) * H->cps[Bc].n);
    if (!(max > 1e-12) || !isfinite(max)) break;
    double xi = max;
    if (trialGap(b, A, Bc, max, gate) < 0) {
      double lo = 0, hi = max;
      for (int i = 0; i < 50; i++) { double mid = (lo + hi) / 2; if (trialGap(b, A, Bc, mid, gate) > 0) lo = mid; else hi = mid; }
      xi = lo;
    }
    int trace = xi < 1e-6 * max || xi < 1e-9;
    if (trace && nd < 64) { doneA[nd] = A; doneB[nd] = Bc; nd++; }
    if (xi < 1e-12) continue;
    if (trace && ++traceMoves > 16) continue;
    applyRedox(b->n, b->el, b->gasOut, A, Bc, xi);
    for (int k = 0; k < NB; k++) if (b->n[k] < 1e-9) b->n[k] = 0;
    for (int k = 0; k < NE; k++) if (b->el[k] < 1e-9) b->el[k] = 0;
    double q = xi * (H->cps[Bc].h / H->cps[Bc].n - H->cps[A].h / H->cps[A].n), T = b->t + q / cupCapacity(b);
    b->t = T; b->q += q; clampT(b, slot);   /* past the boiling point the heat boils water off */
    char text[256], num[32]; int L;
    if (settleQuiet) continue;
    equationText(A, Bc, text, &L);
    if (xi / L < 1e-4) continue;
    int gas = 0;
    for (int i = 0; i < H->cps[A].red.len; i++) if (isGasTerm(H->cps[A].red.k[i])) gas = 1;
    for (int i = 0; i < H->cps[Bc].ox.len; i++) if (isGasTerm(H->cps[Bc].ox.k[i])) gas = 1;
    if (gas) b->fizz = fmax(b->fizz, 40);
    H->fmtnum(num, xi / L, 4);
    char note[320]; snprintf(note, sizeof note, "%s · %s mmol", text, num);
    H->note(slot, note);
  }
}

/* ---------- slow pairs on the clock ---------- */
static double rl(const char *id, int i, double def) { const RateLaw *r = H->rate(id); return r && i < r->np ? r->p[i] : def; }
static double arrh(double ea, double t) { return exp(-ea * 1000 / 8.314462618 * (1 / (t + 273.15) - 1 / 298.15)); }
static double layerOf(const Vessel *b) {
  double d = b->rpm > 0 ? vclamp(.002 * sqrt(600 / b->rpm), 5e-4, .015) : .015;
  if (b->fizz > 0) d = fmin(d, .005);
  return d;
}
static double metalArea(const Vessel *b, int e) {
  const ElSolid *E = &H->els[e]; double rho = E->rho > 0 ? E->rho : 7, size = E->size > 0 ? E->size : .05;
  double volume = b->el[e] * E->mw / 1000 / rho;
  return (E->sheet ? 2 : 6) * volume / size;
}
static double cs(const Result *R, int basis) { if (basis < 0 || selfSp[basis] < 0) return 0; double c = R->c[selfSp[basis]]; return isnan(c) ? 0 : c; }
static double tot(const Result *R, int basis, double v) { return basis < 0 ? 0 : R->aqTotals[basis] / v; }
/* Electron-mmol per second for one pair in the state R. */
static double pairRate(const Vessel *b, const Result *R, const Pair *pr) {
  const Couple *A = &H->cps[pr->A]; double t = b->t, v = b->v, cH = cs(R, B_H);
  switch (pr->kind) {
  case K_METAL_H: {
    const ElSolid *E = &H->els[pr->metal];
    double kh = (E->kH > 0 ? E->kH : 1e-5) * arrh(E->eaH > 0 ? E->eaH : 40, t);
    double km = H->diffusion(B_H, t) * (2 / fmax(E->size > 0 ? E->size : .05, 1e-4) + 1 / layerOf(b));
    /* Very reactive metals also reduce water itself (alkali and alkaline-earth metals). */
    double kw = E->kW > 0 ? E->kW * arrh(E->eaH > 0 ? E->eaH : 40, t) : 0;
    return metalArea(b, pr->metal) * (cH / (1 / kh + 1 / km) + kw);
  }
  case K_METAL_OX: {
    int k = -1; double coef = 1;
    for (int i = 0; i < A->ox.len; i++) if (A->ox.k[i] != B_H && A->ox.k[i] < TERM_EL) { k = A->ox.k[i]; coef = A->ox.v[i]; break; }
    if (k < 0) return 0;
    const ElSolid *E = &H->els[pr->metal];
    double km = H->diffusion(k, t) * (2 / fmax(E->size > 0 ? E->size : .05, 1e-4) + 1 / layerOf(b));
    double f = !strcmp(A->id, "NO3") ? rl("redox.NO3+metal", 0, .1) : 1;
    return metalArea(b, pr->metal) * km * tot(R, k, v) * A->n / coef * f;
  }
  case K_PER_I: {
    double r = (rl("redox.H2O2+I", 0, .0115) * arrh(rl("redox.H2O2+I", 1, 56.1), t) + rl("redox.H2O2+I", 2, .167) * arrh(rl("redox.H2O2+I", 3, 43.7), t) * cH)
               * cs(R, B_H2O2) * cs(R, B_I);
    return 2 * r * v;
  }
  case K_PER_MN: {
    double mM = b->el[E_MnO2] / v * 1000;
    return rl("redox.MnO2+H2O2", 0, 4.17e-4) * arrh(rl("redox.MnO2+H2O2", 1, 58), t) * mM * cs(R, B_H2O2) * v;
  }
  case K_DUSHMAN: { double cI = cs(R, B_I); return 5 * rl("redox.Dushman", 0, 4.2e8) * arrh(rl("redox.Dushman", 1, 21), t) * cs(R, B_IO3) * cI * cI * cH * cH * v; }
  case K_PERM_OX:
    return A->n * (rl("redox.MnO4+Ox", 0, .5) + rl("redox.MnO4+Ox", 1, 1000) * cs(R, B_Mn)) * arrh(rl("redox.MnO4+Ox", 2, 70), t) * cs(R, B_MnO4) * tot(R, B_Ox, v) * v;
  case K_CR_OX: return 3 * rl("redox.Cr6+Ox", 0, .01) * arrh(rl("redox.Cr6+Ox", 1, 70), t) * tot(R, B_Cr6, v) * tot(R, B_Ox, v) * v;
  case K_O2_FE: {   /* −d[Fe(II)]/dt = k[Fe(II)][O₂][OH⁻]² (Stumm & Lee 1961; k from Davison & Seed 1983) */
    /* 2×10¹³ M⁻² atm⁻¹ min⁻¹ per atm O₂ = 2.56×10¹⁴ M⁻³ s⁻¹ per M of dissolved O₂ (Henry 1.3×10⁻³ M/atm) */
    if (B_O2 < 0) B_O2 = H->basisIndex("O2aq");
    double cOH = pow(10, -H->waterPK(t)) / fmax(cH, 1e-15);
    return rl("redox.O2+Fe", 0, 2.56e14) * arrh(rl("redox.O2+Fe", 1, 96), t) * cs(R, B_Fe) * cs(R, B_O2) * cOH * cOH * v;
  }
  case K_O2_MN: {   /* −d[Mn(II)]/dt = k[Mn(II)][O₂][OH⁻]², k = 4×10¹² M⁻³ d⁻¹ (Morgan 1967); fast in the
                       strong alkali of the Winkler method, days below pH 9. Mn(II) counted dissolved or as Mn(OH)₂. */
    if (B_O2 < 0) B_O2 = H->basisIndex("O2aq");
    double cOH = pow(10, -H->waterPK(t)) / fmax(cH, 1e-15), mnT = fmax(0, b->n[B_Mn]) / fmax(v, 1e-9);
    return 2 * rl("redox.O2+Mn", 0, 4e12 / 86400) * arrh(rl("redox.O2+Mn", 1, 60), t) * mnT * cs(R, B_O2) * cOH * cOH * v;
  }
  case K_GEN: {
    const RateLaw *L = pairLaw(A, &H->cps[pr->B]); const Couple *Bc = &H->cps[pr->B]; if (!L) return 0;
    double cOx = 1, cRed = 0, coef = 1;
    for (int i = 0; i < A->ox.len; i++) if (A->ox.k[i] != B_H && A->ox.k[i] < TERM_EL) { cOx = tot(R, A->ox.k[i], v); break; }
    for (int i = 0; i < Bc->red.len; i++) if (Bc->red.k[i] != B_H && Bc->red.k[i] < TERM_EL) { cRed = tot(R, Bc->red.k[i], v); coef = Bc->red.v[i]; break; }
    double nH = L->np > 2 ? L->p[2] : 0, kT = L->p[0] * arrh(L->np > 1 ? L->p[1] : 50, t) * cOx * pow(fmax(cH, 1e-14), nH);
    /* a solid reductant (oxide, metal): k is per cm² of its surface, mmol/(cm²·s) per M of oxidant */
    if (pr->metal >= 0) return kT * metalArea(b, pr->metal) * Bc->n;
    return kT * cRed * v * Bc->n / fmax(coef, 1e-9);
  }
  case K_FENTON: return 2 * rl("redox.Fenton", 0, 76) * arrh(rl("redox.Fenton", 1, 39), t) * cs(R, B_H2O2) * cs(R, B_Fe) * v;
  }
  return 0;
}
static int hasGas(int A, int Bc) {
  for (int i = 0; i < H->cps[A].red.len; i++) if (isGasTerm(H->cps[A].red.k[i])) return 1;
  for (int i = 0; i < H->cps[Bc].ox.len; i++) if (isGasTerm(H->cps[Bc].ox.k[i])) return 1;
  return 0;
}
/* "time" hook: advance every slow pair by b->step seconds. */
static void redoxTime(Vessel *b, int slot) {
  double dt = b->step; if (!(dt > 0) || !b->v) return;
  static Pair pairs[NCP_MAX * NCP_MAX];
  double left = dt; int pending = 0;
  for (int it = 0; it < 80 && left > 1e-9; it++) {
    const Result *r = READ(b); static Result R; R = *r;
    int np = redoxPairs(b, &R, pairs), live = 0; static double rate[NCP_MAX * NCP_MAX], avail[NCP_MAX * NCP_MAX];
    double h = left;
    for (int i = 0; i < np; i++) {
      rate[i] = 0; if (pairs[i].kind == K_FAST) continue;
      double gap = couplePotential(pairs[i].A, &R, b->t) - couplePotential(pairs[i].B, &R, b->t) - pairs[i].gate;
      if (gap <= 1e-4) continue;
      double redHave = pairs[i].kind == K_O2_MN ? fmax(0, b->n[B_Mn]) : sideAvail(b, &H->cps[pairs[i].B].red);   /* Mn(OH)₂ counts */
      avail[i] = fmin(sideAvail(b, &H->cps[pairs[i].A].ox) * H->cps[pairs[i].A].n, redHave * H->cps[pairs[i].B].n);
      if (!(avail[i] > 1e-12) || !isfinite(avail[i])) continue;
      rate[i] = pairRate(b, &R, &pairs[i]);
      if (!(rate[i] > 1e-15)) { rate[i] = 0; continue; }
      live++; h = fmin(h, fmax(.2 * avail[i] / rate[i], 1e-3));
    }
    if (!live) break;
    pending = 1;
    for (int i = 0; i < np; i++) {
      if (!rate[i]) continue;
      int A = pairs[i].A, Bc = pairs[i].B; double gate = pairs[i].gate;
      double xi = fmin(rate[i] * h, avail[i]);
      /* Mn(II) + O₂ in base is far from equilibrium; the trial would see only the dissolved Mn²⁺. */
      if (pairs[i].kind != K_O2_MN && trialGap(b, A, Bc, xi, gate) < 0) {
        double lo = 0, hi = xi;
        for (int k = 0; k < 30; k++) { double mid = (lo + hi) / 2; if (trialGap(b, A, Bc, mid, gate) > 0) lo = mid; else hi = mid; }
        xi = lo;
      }
      if (xi < 1e-14) continue;
      applyRedox(b->n, b->el, b->gasOut, A, Bc, xi);
      for (int k = 0; k < NB; k++) if (b->n[k] < 1e-12) b->n[k] = 0;
      for (int k = 0; k < NE; k++) if (b->el[k] < 1e-12) b->el[k] = 0;
      double q = xi * (H->cps[Bc].h / H->cps[Bc].n - H->cps[A].h / H->cps[A].n);
      b->t += q / cupCapacity(b); b->q += q; clampT(b, slot);
      if (hasGas(A, Bc) && rate[i] > 1e-5) b->fizz = fmax(b->fizz, fmin(40, 2 + 2000 * rate[i] / fmax(b->v, 1)));
    }
    left -= h;
    /* products of the slow step meet the other ions: electron transfers between ions settle at once
       (V(V) + V(III) → 2 V(IV) while zinc reduces vanadate, Fe³⁺ + U(IV), ...) */
    settleQuiet = 1; redox(b, slot); settleQuiet = 0;
  }
  if (pending) b->kin = 1;
}
/* out per slow reaction running now: oxidant couple, reductant couple, electron-mmol/s, electrons per equation, seconds to finish at this rate */
OP(opReactions) {
  UNUSED_OP; Vessel *b = vs[0]; int n = 0;
  if (!b->v) return 0;
  static Pair pairs[NCP_MAX * NCP_MAX]; static Result R; R = *READ(b);
  int npairs = redoxPairs(b, &R, pairs);
  for (int i = 0; i < npairs && n + 5 <= cap; i++) {
    if (pairs[i].kind == K_FAST) continue;
    double gap = couplePotential(pairs[i].A, &R, b->t) - couplePotential(pairs[i].B, &R, b->t) - pairs[i].gate;
    if (gap <= 1e-4) continue;
    double rate = pairRate(b, &R, &pairs[i]); if (!(rate > 1e-12)) continue;
    double avail = fmin(sideAvail(b, &H->cps[pairs[i].A].ox) * H->cps[pairs[i].A].n, sideAvail(b, &H->cps[pairs[i].B].red) * H->cps[pairs[i].B].n);
    int L = H->cps[pairs[i].A].n * H->cps[pairs[i].B].n / gcd(H->cps[pairs[i].A].n, H->cps[pairs[i].B].n);
    out[n++] = pairs[i].A; out[n++] = pairs[i].B; out[n++] = rate; out[n++] = L; out[n++] = avail / rate;
  }
  return n;
}
/* out: current potential of every couple (NaN for an empty vessel). */
OP(opCouples) {
  UNUSED_OP; const Vessel *b = vs[0]; const Result *r = b->v ? READ(b) : NULL;
  for (int c = 0; c < NCP; c++) out[c] = r ? couplePotential(c, r, b->t) : NAN;
  return NCP;
}
VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->addGas("H2", "H₂"); H->addGas("O2", "O₂"); H->addGas("NO", "NO");
  static const ElSolid M[] = {
    {"Zn", "Zinc granules", "Zn", "#a8b0b8", 65.38, .45, NAN, NAN, 0}, {"Cu", "Copper turnings", "Cu", "#c7743c", 63.546, 0, NAN, NAN, 0},
    {"Fe", "Iron filings", "Fe", "#59606a", 55.845, .35, NAN, NAN, 0}, {"Mg", "Magnesium ribbon", "Mg", "#c9cfd6", 24.305, .9, 6, 15, 0},
    {"Al", "Aluminum foil", "Al", "#d4d9de", 26.982, .9, 4, 10.5, 0}, {"Ag", "Silver", "Ag", "#7d8187", 107.868, 0, NAN, NAN, 0},
    {"Pb", "Lead shot", "Pb", "#6e737a", 207.2, .6, NAN, NAN, 0}, {"Ni", "Nickel powder", "Ni", "#9da3a8", 58.693, .4, NAN, NAN, 0},
    {"MnO2", "Manganese dioxide", "MnO₂", "#3b2a20", 86.937, 0, NAN, NAN, 1}};
  for (size_t i = 0; i < sizeof M / sizeof *M; i++) {
    int e = H->addElSolid(&M[i]);
    char id[24]; snprintf(id, sizeof id, "m%s", M[i].id);
    Nu none = {{0}, {0}, 0};
    Reagent *r = H->addReagent(id, M[i].name, M[i].label, "Metals", none, M[i].mw, 1, M[i].color, 0); r->metal = e;
  }
  static const struct { const char *id; int n; double E; const char *ox, *red; double h; int oxOnly, redOnly, metalsOnly; double minPH, maxPH, revMinPH; } C[] = {
    {"Mg", 2, -2.372, "Mg:1", "m:Mg:1", 466.85, 0, 0, 0, NAN, NAN, NAN}, {"Al", 3, -1.662, "Al:1", "m:Al:1", 531, 0, 0, 0, NAN, NAN, NAN},
    {"Zn", 2, -.7618, "Zn:1", "m:Zn:1", 153.89, 0, 0, 0, NAN, NAN, NAN}, {"FeM", 2, -.447, "Fe:1", "m:Fe:1", 89.1, 0, 0, 0, NAN, NAN, NAN},
    {"Ni", 2, -.257, "Ni:1", "m:Ni:1", 54, 0, 0, 0, NAN, NAN, NAN}, {"Pb", 2, -.126, "Pb:1", "m:Pb:1", -.92, 0, 0, 0, NAN, NAN, NAN},
    {"H2", 2, 0, "H:2", "g:H2:1", 0, 1, 0, 1, NAN, NAN, NAN}, {"S4O6", 2, .08, "S4O6:1", "S2O3:2", -80.4, 0, 0, 0, NAN, NAN, NAN},
    {"Cu", 2, .34, "Cu:1", "m:Cu:1", -64.77, 0, 0, 0, NAN, NAN, NAN}, {"I2", 2, .5355, "I2:1", "I:2", -132.98, 0, 0, 0, NAN, NAN, NAN},
    {"O2", 2, .695, "g:O2:1 H:2", "H2O2:1", -191.17, 0, 1, 0, NAN, NAN, NAN}, {"Fe3", 1, .771, "Fe3:1", "Fe:1", -40.6, 0, 0, 0, NAN, NAN, NAN},
    {"Ag", 1, .7996, "Ag:1", "m:Ag:1", -105.58, 0, 0, 0, NAN, NAN, NAN}, {"NO3", 3, .957, "NO3:1 H:4", "g:NO:1", -276.41, 1, 0, 1, NAN, .7, NAN},
    {"IO3", 10, 1.195, "IO3:2 H:12", "I2:1", -1249.78, 1, 0, 0, NAN, NAN, NAN}, {"MnO2", 2, 1.224, "m:MnO2:1 H:4", "Mn:1", -272.38, 1, 0, 0, NAN, 4, NAN},
    {"Cr6", 3, 1.4734, "Cr6:1 H:8", "Cr:1", -426.5, 0, 0, 0, NAN, NAN, 8}, {"MnO4", 5, 1.507, "MnO4:1 H:8", "Mn:1", -822.67, 1, 0, 0, NAN, NAN, NAN},
    {"MnO4b", 3, 1.679, "MnO4:1 H:4", "m:MnO2:1", -550.29, 1, 0, 0, 3.5, NAN, NAN}, {"H2O2", 2, 1.776, "H2O2:1 H:2", "", -380.49, 1, 0, 0, NAN, NAN, NAN},
    /* 2CO₂ + 2H⁺ + 2e⁻ → H₂C₂O₄ (E° −0.49 V) written in the carbonate/oxalate basis:
       2CO₃²⁻ + 4H⁺ + 2e⁻ → C₂O₄²⁻ + 2H₂O, E° = 0.334 V. Acts only as a reductant. */
    {"Ox", 2, .334, "C:2 H:4", "Ox:1", -42.5, 0, 1, 0, NAN, NAN, NAN}};
  for (size_t i = 0; i < sizeof C / sizeof *C; i++) {
    Couple c; memset(&c, 0, sizeof c);
    c.id = C[i].id; c.n = C[i].n; c.E = C[i].E; c.h = C[i].h; c.ox = H->nu(C[i].ox); c.red = H->nu(C[i].red);
    c.oxOnly = C[i].oxOnly; c.redOnly = C[i].redOnly; c.metalsOnly = C[i].metalsOnly; c.minPH = C[i].minPH; c.maxPH = C[i].maxPH; c.revMinPH = C[i].revMinPH;
    H->addCouple(&c);
  }
  H->addHook("settle", redox);
  H->addHook("time", redoxTime);
  H->addOp("couples", opCouples);
  H->addOp("reactions", opReactions);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host;
  B_H = H->basisIndex("H"); E_MnO2 = H->elIndex("MnO2");
  B_Ox = H->basisIndex("Ox"); B_Mn = H->basisIndex("Mn"); B_I = H->basisIndex("I"); B_IO3 = H->basisIndex("IO3");
  B_MnO4 = H->basisIndex("MnO4"); B_Cr6 = H->basisIndex("Cr6"); B_H2O2 = H->basisIndex("H2O2"); B_Fe = H->basisIndex("Fe"); B_Cl = H->basisIndex("Cl");
  for (int k = 0; k < NB; k++) selfSp[k] = H->speciesIndex(H->basis[k].id);
  cupCapacity = (CupCapacityFn)needService("thermal.cupCapacity");
  clampT = (ClampFn)needService("thermal.clamp");
}
