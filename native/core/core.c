/* Vitra kernel. Owns the tables, the aqueous equilibrium solver, the result cache and the
 * module loader. Chemistry, heat, handling and every instrument live in modules in sim/.
 *
 * Built-in modules are hardcoded below. They load first, in this order, and every one of them is
 * required: a missing or broken built-in means a damaged installation. Any other library in sim/ is
 * a mod: mods load afterwards in alphabetical order, each one in isolation, so a mod that fails is
 * rolled back and skipped. Replacements of existing ids are recorded in the module report. */
#include "../include/vitra.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdarg.h>
#include <setjmp.h>
#if defined(_WIN32)
#include <windows.h>
#define LIBEXT ".dll"
#else
#include <dlfcn.h>
#include <dirent.h>
#if defined(__APPLE__)
#define LIBEXT ".dylib"
#else
#define LIBEXT ".so"
#endif
#endif

static const char *BUILTINS[] = {"chemistry", "thermal", "handling", "kinetics", "redox", "solvents",
                                 "equipment", "optics", "chromatography", "electrochem", "reference", "elements", "phases", "stockroom", "pyrolysis"};
#define NBUILTIN ((int)(sizeof BUILTINS / sizeof *BUILTINS))

/* ---------- tables ---------- */
typedef struct {
  Basis basis[NB_MAX]; int NB;
  Species spc[NS_MAX]; int NS;
  Mineral mins[NP_MAX]; int NP;
  Reagent rg[NR_MAX]; int NR;
  Dye dyes[ND_MAX]; int ND;
  Probe probes[NPR]; int NPROBE;
  ElSolid els[NE_MAX]; int NE;
  Gas gases[NG_MAX]; int NG;
  Couple cps[NCP_MAX]; int NCP;
  VType vtypes[64]; int NT;
  Meter meters[16]; int NM;
  Electrode electrodes[16]; int NEL;
  Source sources[256]; int NSRC;
  Cite cites[4096]; int NCITE;
  struct { const char *table, *line; } info[4096]; int NINFO;
  TagGroup tgroups[NTG_MAX]; int NTG; Tag tags[NT_MAX]; int NTAG;
  RateLaw rates[96]; int NRATE;
} Tables;
static Tables T, Tsnap;

#define MAX_OPS 128
#define MAX_SERV 160
#define MAX_HOOKS 32
typedef struct { char name[48]; VitraOp fn; char module[32]; } OpEntry;
typedef struct { char name[64]; void *fn; char module[32]; } ServEntry;
typedef struct { char kind[16]; VitraHook fn; char module[32]; } HookEntry;
static OpEntry ops[MAX_OPS]; static int nops;
static ServEntry servs[MAX_SERV]; static int nservs;
static HookEntry hooks[MAX_HOOKS]; static int nhooks;
static OpEntry opsSnap[MAX_OPS]; static int nopsSnap;
static ServEntry servsSnap[MAX_SERV]; static int nservsSnap;
static HookEntry hooksSnap[MAX_HOOKS]; static int nhooksSnap;

typedef struct { char name[32], version[24], file[512], kind[12], status[160], description[200], pack[64]; } ModRec;
static ModRec modrec[64]; static int nmod;
static char report[16384];
static char curModule[32] = "core";
static int curIsMod;

static jmp_buf *jmpTarget;
static char errBuf[512];
char vitra_notes[32768];
const char *vitra_error(void) { return errBuf; }

static void logf_(const char *f, ...) {
  char line[512]; va_list a; va_start(a, f); vsnprintf(line, sizeof line, f, a); va_end(a);
  size_t l = strlen(report); snprintf(report + l, sizeof report - l, "%s\n", line);
}
static void vfail(const char *f, ...) {
  va_list a; va_start(a, f); vsnprintf(errBuf, sizeof errBuf, f, a); va_end(a);
  if (jmpTarget) longjmp(*jmpTarget, 1);
  fprintf(stderr, "vitra: %s\n", errBuf); abort();
}
static char *dup(const char *s) { if (!s) return NULL; size_t n = strlen(s) + 1; char *d = malloc(n); memcpy(d, s, n); return d; }

/* JS-style number formatting. fmtnum: String(+x.toFixed(d)), or x.toExponential(2) when tiny. */
static void fixedStrip(char *o, double x, int d) {
  char t[64]; snprintf(t, sizeof t, "%.*f", d, x);
  if (strchr(t, '.')) { char *p = t + strlen(t) - 1; while (*p == '0') *p-- = 0; if (*p == '.') *p = 0; }
  if (!strcmp(t, "-0")) strcpy(t, "0");
  strcpy(o, t);
}
static void fmtnum(char *o, double x, int d) {
  if (isnan(x)) { strcpy(o, "—"); return; }
  if (fabs(x) < pow(10, -d) && x != 0) {
    char t[48]; snprintf(t, sizeof t, "%.2e", x);
    char *e = strchr(t, 'e'); int ex = atoi(e + 1); *e = 0;
    sprintf(o, "%se%s%d", t, ex < 0 ? "-" : "+", abs(ex)); return;
  }
  fixedStrip(o, x, d);
}
static double oknum(double x, double lo, double hi, const char *tag) {
  if (!(isfinite(x) && x >= lo - 1e-9 && x <= hi + 1e-9)) {
    char a[48], b[48]; fixedStrip(a, lo, 5); fixedStrip(b, hi, 5);
    vfail("%s must be between %s and %s.", tag ? tag : "Value", a, b);
  }
  return vclamp(x, lo, hi);
}
static void note(int slot, const char *text) {
  if (slot < 0) return;
  size_t l = strlen(vitra_notes);
  snprintf(vitra_notes + l, sizeof vitra_notes - l, "%d\t%s\n", slot, text);
}

/* ---------- registration ---------- */
static void replaced(const char *what, const char *id) {
  logf_("override\t%s\t%s\t%s", curModule, what, id);
}
#define FIND(arr, n, field, id) for (int i_ = 0; i_ < (n); i_++) if (!strcmp(arr[i_].field, id)) return i_; return -1
static int basisIndex(const char *id) { FIND(T.basis, T.NB, id, id); }
static int speciesIndex(const char *id) { FIND(T.spc, T.NS, id, id); }
static int mineralIndex(const char *id) { FIND(T.mins, T.NP, id, id); }
static int reagentIndex(const char *id) { FIND(T.rg, T.NR, id, id); }
static int dyeIndex(const char *id) { FIND(T.dyes, T.ND, id, id); }
static int elIndex(const char *id) { FIND(T.els, T.NE, id, id); }
static int gasIndex(const char *id) { FIND(T.gases, T.NG, id, id); }
static int vtypeIndex(const char *id) { FIND(T.vtypes, T.NT, id, id); }
static int meterIndex(const char *id) { FIND(T.meters, T.NM, id, id); }

static int addBasis(const char *id, const char *label, int z, double lambda) {
  int i = basisIndex(id);
  if (i >= 0) replaced("component", id); else { if (T.NB >= NB_MAX) vfail("Too many components."); i = T.NB++; }
  T.basis[i] = (Basis){dup(id), dup(label), z, lambda};
  return i;
}
static int addSpecies(const char *id, const char *label, Nu nu, double logK, double dh, double lambda) {
  int z = 0;
  for (int k = 0; k < nu.len; k++) z += (int)nu.v[k] * T.basis[nu.k[k]].z;
  int i = speciesIndex(id);
  if (i >= 0) replaced("species", id); else { if (T.NS >= NS_MAX) vfail("Too many species."); i = T.NS++; }
  T.spc[i] = (Species){dup(id), dup(label), nu, logK, dh, isnan(lambda) ? 45.0 * abs(z) : lambda, z, !strcmp(id, "OH")};
  return i;
}
static Mineral *addMineral(const char *id, const char *label, Nu nu, double logK, double mw, const char *color, double dh, double oh) {
  int i = mineralIndex(id);
  if (i >= 0) replaced("solid", id); else { if (T.NP >= NP_MAX) vfail("Too many solids."); i = T.NP++; }
  Mineral *m = &T.mins[i]; memset(m, 0, sizeof *m);
  m->id = dup(id); m->label = dup(label); m->nu = nu; m->logK = logK; m->mw = mw; m->color = dup(color ? color : "#f4f7ee");
  m->dh = dh; m->oh = oh; m->shift = -1; m->shiftN = 1;
  return m;
}
static Reagent *addReagent(const char *id, const char *name, const char *formula, const char *group, Nu n, double mw, int powder, const char *hue, double max) {
  int i = reagentIndex(id);
  if (i >= 0) replaced("reagent", id); else { if (T.NR >= NR_MAX) vfail("Too many reagents."); i = T.NR++; }
  Reagent *r = &T.rg[i]; memset(r, 0, sizeof *r);
  r->id = dup(id); r->name = dup(name); r->formula = dup(formula); r->group = dup(group); r->hue = dup(hue);
  r->n = n; r->mw = mw; r->powder = powder; r->max = max; r->metal = -1; r->dye = -1; r->phase = -1;
  return r;
}
/* ---------- references and rate laws ---------- */
static int addSource(const char *id, const char *title, const char *url, const char *detail) {
  for (int i = 0; i < T.NSRC; i++) if (!strcmp(T.sources[i].id, id)) { T.sources[i] = (Source){dup(id), dup(title), dup(url), dup(detail)}; return i; }
  if (T.NSRC >= 256) vfail("Too many sources.");
  T.sources[T.NSRC] = (Source){dup(id), dup(title), dup(url), dup(detail)}; return T.NSRC++;
}
static void cite(const char *key, const char *src, const char *note_) {
  for (int i = 0; i < T.NCITE; i++) if (!strcmp(T.cites[i].key, key) && !strcmp(T.cites[i].src, src)) { T.cites[i].note = dup(note_); return; }
  if (T.NCITE >= 4096) vfail("Too many citations.");
  T.cites[T.NCITE++] = (Cite){dup(key), dup(src), dup(note_)};
}
static const RateLaw *addRate(const char *id, const double *p, int np) {
  if (np > 8) vfail("A rate law has at most 8 parameters.");
  int i = -1; for (int j = 0; j < T.NRATE; j++) if (!strcmp(T.rates[j].id, id)) { i = j; replaced("rate law", id); }
  if (i < 0) { if (T.NRATE >= 96) vfail("Too many rate laws."); i = T.NRATE++; }
  RateLaw *r = &T.rates[i]; memset(r, 0, sizeof *r); r->id = dup(id); r->np = np; memcpy(r->p, p, sizeof(double) * np);
  return r;
}
static const RateLaw *rateLaw(const char *id) { for (int j = 0; j < T.NRATE; j++) if (!strcmp(T.rates[j].id, id)) return &T.rates[j]; return NULL; }
static int addDye(const char *id, double pKa, double acid, double base) {
  int i = dyeIndex(id);
  if (i >= 0) replaced("dye", id); else { if (T.ND >= ND_MAX) vfail("Too many dyes."); i = T.ND++; }
  T.dyes[i] = (Dye){dup(id), pKa, acid, base}; return i;
}
static int addProbe(const Probe *p) {
  for (int i = 0; i < T.NPROBE; i++) if (!strcmp(T.probes[i].key, p->key)) { replaced("marker", p->key); T.probes[i] = *p; return i; }
  if (T.NPROBE >= NPR) vfail("Too many chromatography markers.");
  T.probes[T.NPROBE] = *p; return T.NPROBE++;
}
static int addElSolid(const ElSolid *e) {
  int i = elIndex(e->id);
  if (i >= 0) replaced("metal", e->id); else { if (T.NE >= NE_MAX) vfail("Too many metals."); i = T.NE++; }
  T.els[i] = *e; return i;
}
static int addGas(const char *id, const char *label) {
  int i = gasIndex(id);
  if (i >= 0) replaced("gas", id); else { if (T.NG >= NG_MAX) vfail("Too many gases."); i = T.NG++; }
  T.gases[i] = (Gas){dup(id), dup(label)}; return i;
}
static int addCouple(const Couple *c) {
  for (int i = 0; i < T.NCP; i++) if (!strcmp(T.cps[i].id, c->id)) { replaced("couple", c->id); T.cps[i] = *c; return i; }
  if (T.NCP >= NCP_MAX) vfail("Too many redox couples.");
  T.cps[T.NCP] = *c; return T.NCP++;
}
static int addVType(const VType *t) {
  int i = vtypeIndex(t->id);
  if (i >= 0) replaced("glassware", t->id); else { if (T.NT >= 64) vfail("Too many glassware types."); i = T.NT++; }
  T.vtypes[i] = *t; return i;
}
static int addMeter(const Meter *m) {
  int i = meterIndex(m->id);
  if (i >= 0) replaced("device", m->id); else { if (T.NM >= 16) vfail("Too many delivery devices."); i = T.NM++; }
  T.meters[i] = *m; return i;
}
static int addElectrode(const char *id, double E, int z, double mw) {
  int b = basisIndex(id); if (b < 0) vfail("Electrode %s has no matching component.", id);
  for (int i = 0; i < T.NEL; i++) if (!strcmp(T.electrodes[i].id, id)) { replaced("electrode", id); T.electrodes[i] = (Electrode){dup(id), E, z, mw, b}; return i; }
  if (T.NEL >= 16) vfail("Too many electrodes.");
  T.electrodes[T.NEL] = (Electrode){dup(id), E, z, mw, b}; return T.NEL++;
}
/* "Cu:1 SO4:1" -> Nu. Couple terms accept m:Zn:1 and g:H2:1. */
static Nu parseNu(const char *spec) {
  Nu nu = {{0}, {0}, 0};
  char buf[200]; strncpy(buf, spec ? spec : "", sizeof buf - 1); buf[sizeof buf - 1] = 0;
  for (char *tok = strtok(buf, " "); tok; tok = strtok(NULL, " ")) {
    char *colon = strrchr(tok, ':'); if (!colon) vfail("Bad term %s.", tok);
    double v = atof(colon + 1); *colon = 0; int k;
    if (!strncmp(tok, "m:", 2)) { int e = elIndex(tok + 2); if (e < 0) vfail("Unknown metal %s.", tok + 2); k = TERM_EL + e; }
    else if (!strncmp(tok, "g:", 2)) { int g = gasIndex(tok + 2); if (g < 0) vfail("Unknown gas %s.", tok + 2); k = TERM_GAS + g; }
    else { k = basisIndex(tok); if (k < 0) vfail("Unknown component %s.", tok); }
    if (nu.len >= MAXNU) vfail("Too many terms in %s.", spec);
    nu.k[nu.len] = k; nu.v[nu.len] = v; nu.len++;
  }
  return nu;
}
static void addOp(const char *name, VitraOp fn) {
  for (int i = 0; i < nops; i++) if (!strcmp(ops[i].name, name)) { replaced("operation", name); ops[i].fn = fn; snprintf(ops[i].module, 32, "%s", curModule); return; }
  if (nops >= MAX_OPS) vfail("Too many operations.");
  snprintf(ops[nops].name, 48, "%s", name); ops[nops].fn = fn; snprintf(ops[nops].module, 32, "%s", curModule); nops++;
}
static void provide(const char *name, void *fn) {
  for (int i = 0; i < nservs; i++) if (!strcmp(servs[i].name, name)) { replaced("service", name); servs[i].fn = fn; snprintf(servs[i].module, 32, "%s", curModule); return; }
  if (nservs >= MAX_SERV) vfail("Too many services.");
  snprintf(servs[nservs].name, 64, "%s", name); servs[nservs].fn = fn; snprintf(servs[nservs].module, 32, "%s", curModule); nservs++;
}
static void *service(const char *name) { for (int i = 0; i < nservs; i++) if (!strcmp(servs[i].name, name)) return servs[i].fn; return NULL; }
static void addHook(const char *kind, VitraHook fn) {
  if (nhooks >= MAX_HOOKS) vfail("Too many hooks.");
  snprintf(hooks[nhooks].kind, 16, "%s", kind); hooks[nhooks].fn = fn; snprintf(hooks[nhooks].module, 32, "%s", curModule); nhooks++;
}
static void runHooks(const char *kind, Vessel *b, int slot) { for (int i = 0; i < nhooks; i++) if (!strcmp(hooks[i].kind, kind)) hooks[i].fn(b, slot); }

/* ---------- aqueous equilibrium ---------- */
/* x is log10 of the activity of each free basis component. For fixed activity coefficients the
   solver minimizes sum(c_i)/ln(10) - totals·x under linear mineral saturation bounds. Active
   constraint multipliers are mol/L of solid. The H balance follows from electroneutrality. */
#define LN10 2.302585092994046
static int B_H = -1;
static double waterPK(double t) {
  double Tk = t + 273.15;
  return 283.971 + .05069842 * Tk - 13323 / Tk - 102.24447 * log10(Tk) + 1119669 / (Tk * Tk);
}
static double logGamma(double I, double t) {
  double y = vclamp(I, 0, .5), r = sqrt(y);
  double dielectric = 87.74 - .40008 * t + 9.398e-4 * t * t - 1.410e-6 * t * t * t;
  return -1.82483e6 / pow((t + 273.15) * dielectric, 1.5) * (r / (1 + r) - .3 * y);
}
static double vanHoff(double t) { return (1 / 298.15 - 1 / (t + 273.15)) * 1000 / (8.314462618 * LN10); }
static double speciesK(int s, double t) { return T.spc[s].water ? -waterPK(t) : T.spc[s].logK + T.spc[s].dh * vanHoff(t); }

typedef struct {
  int np, pi[MAXNU]; double pv[MAXNU];
  double K, b, c, slope, amount; int z; double lambda;
  int kind, ref; const Nu *nu; double nuScale;
} Row;
#define DIM (NB_MAX + NP_MAX)
static double MT[DIM][DIM + 1];
static Row SR[NS_MAX + 8], BR[NP_MAX];

static void linear(int n, double *d) {
  for (int i = 0; i < n; i++) {
    int p = i;
    for (int j = i + 1; j < n; j++) if (fabs(MT[j][i]) > fabs(MT[p][i])) p = j;
    if (fabs(MT[p][i]) < 1e-33) vfail("Dependent phase constraints. Undo or change the sample.");
    if (p != i) for (int k = 0; k <= n; k++) { double t = MT[p][k]; MT[p][k] = MT[i][k]; MT[i][k] = t; }
    for (int j = i + 1; j < n; j++) { double f = MT[j][i] / MT[i][i]; if (f) for (int k = i + 1; k <= n; k++) MT[j][k] -= f * MT[i][k]; }
  }
  for (int i = n - 1; i >= 0; i--) { double r = MT[i][n]; for (int j = i + 1; j < n; j++) r -= MT[i][j] * d[j]; d[i] = r / MT[i][i]; }
}
static double dotx(const Row *r, const double *x) { double v = 0; for (int i = 0; i < r->np; i++) v += x[r->pi[i]] * r->pv[i]; return v; }
static int cmpKeys(const void *a, const void *b) { return strcmp(T.basis[*(const int *)a].id, T.basis[*(const int *)b].id); }
static int buildRow(Row *row, const Nu *nu, const int *idx) {
  row->np = 0;
  for (int i = 0; i < nu->len; i++) { int k = nu->k[i]; if (k >= TERM_EL || idx[k] < 0) return 0; row->pi[row->np] = idx[k]; row->pv[row->np] = nu->v[i]; row->np++; }
  return 1;
}
/* mode 0: full equilibrium, solids form where saturated. mode 1: aqueous speciation of the dissolved
   part only; no solid can form and supersaturation is reported in si. */
static const double *presentCake;   /* the vessel's solids, while its kinetic target is computed */
static void solve(const double *n, double v, double t, int ideal, const ExtraRow *extra, int nextra, Result *R, int mode) {
  if (!(v > 0)) vfail("Add solvent before solving.");
  int keys[NB_MAX], idx[NB_MAX], N = 0, tmp[NB_MAX], nt = 0;
  keys[N++] = B_H;
  for (int k = 0; k < T.NB; k++) if (k != B_H && n[k] / v > 1e-16) tmp[nt++] = k;
  qsort(tmp, nt, sizeof(int), cmpKeys);
  for (int i = 0; i < nt; i++) keys[N++] = tmp[i];
  for (int k = 0; k < T.NB; k++) idx[k] = -1;
  for (int i = 0; i < N; i++) idx[keys[i]] = i;
  double total[NB_MAX];
  total[0] = 0;
  for (int i = 1; i < N; i++) total[i] = n[keys[i]] / v;
  for (int i = 1; i < N; i++) total[0] -= T.basis[keys[i]].z * total[i];
  double pk = waterPK(t), vh = vanHoff(t);
  int ns = 0, nb = 0;
  for (int s = 0; s < T.NS; s++) {
    Row *r = &SR[ns];
    if (!buildRow(r, &T.spc[s].nu, idx)) continue;
    r->K = r->b = T.spc[s].water ? -pk : T.spc[s].logK + T.spc[s].dh * vh;
    r->z = T.spc[s].z; r->lambda = T.spc[s].lambda; r->kind = 0; r->ref = s; r->nu = &T.spc[s].nu; r->nuScale = 1; r->amount = 0;
    ns++;
  }
  for (int m = 0; m < T.NP; m++) {
    Row *r = &BR[nb]; const Mineral *M = &T.mins[m];
    /* A solid that cannot nucleate from solution (γ ≥ 0.5 J/m²: CuO and other oxides made by heating) is
       left out of the equilibrium target: it never grows from solution, still dissolves where the solution
       is undersaturated in it, and only heat (the pyrolysis module) makes more of it. */
    if (M->phantom || M->gamma >= .5 || !buildRow(r, &M->nu, idx)) continue;
    double K = M->logK + M->dh * vh + M->oh * pk;
    if (M->hasPoints == 2) {   /* ABI 4: 25 °C log K kept; the tabulated solubility gives only the temperature shape */
      double tt = fmin(100, fmax(0, t)); int i = (int)fmin(9, floor(tt / 10)); double u = tt / 10 - i;
      double sT = M->points[i] * (1 - u) + M->points[i + 1] * u, s25 = M->points[2] * .5 + M->points[3] * .5;
      double Q = M->oh;   /* Σν·z² of the dissolved ions; ionic strength of the saturated solution is s·Q/2 */
      for (int j = 0; j < M->nu.len; j++) { int k = M->nu.k[j]; if (k < TERM_EL && k != B_H) Q += M->nu.v[j] * T.basis[k].z * T.basis[k].z; }
      double mT = sT * 10 / M->mw, m25 = s25 * 10 / M->mw;
      if (sT > 0 && s25 > 0) K = M->logK + M->oh * pk + (M->ions ? M->ions : r->np) * log10(sT / s25)
                               + Q * (logGamma(mT * Q / 2, t) - logGamma(m25 * Q / 2, 25));
    } else if (M->hasPoints) {   /* tabulated 0–100 °C: held at the end values outside that range */
      double tt = fmin(100, fmax(0, t)); int i = (int)fmin(9, floor(tt / 10)); double u = tt / 10 - i;
      double sol = (M->points[i] * (1 - u) + M->points[i + 1] * u) * 10 / M->mw;
      int mm = M->ions ? M->ions : r->np;
      K = mm * (log10(sol) + (ideal || mm == 1 ? 0 : logGamma(sol, t))) + M->oh * pk;   /* oh: hydroxides (IAP written with H⁺) */
      if (M->shift >= 0) K -= (M->shiftN ? M->shiftN : 1) * speciesK(M->shift, t);
    }
    r->K = r->b = K; r->kind = 1; r->ref = m; r->nu = &M->nu; r->nuScale = 1; r->amount = 0; r->z = 0; r->lambda = 0;
    nb++;
  }
  for (int e = 0; e < nextra && e < 8; e++) {
    Row *r = &SR[ns];
    if (!buildRow(r, &extra[e].nu, idx)) continue;
    for (int i = 0; i < r->np; i++) r->pv[i] *= extra[e].nuScale;
    r->K = r->b = extra[e].K; r->z = extra[e].z; r->lambda = extra[e].lambda; r->kind = 2; r->ref = e; r->nu = &extra[e].nu; r->nuScale = extra[e].nuScale; r->amount = 0;
    ns++;
  }
  double x[NB_MAX];
  for (int i = 0; i < N; i++) x[i] = i ? log10(total[i]) : -pk / 2;
  /* A feasible starting point. Every listed mineral has a positive non-H constituent. */
  for (int pass = 0; pass < (mode ? 1 : 2); pass++) {
    int cnt = pass ? nb : ns;
    for (int q = 0; q < cnt; q++) {
      Row *r = pass ? &BR[q] : &SR[q]; int pj = -1;
      for (int j = 0; j < r->np; j++) if (r->pi[j] && r->pv[j] > 0) { pj = j; break; }
      if (pj < 0) continue;
      int i = r->pi[pj]; double y = r->pv[pj];
      double excess = dotx(r, x) + (pass ? -r->K : r->K - log10(total[i]));
      if (excess > 0) x[i] -= excess / y;
    }
  }
  int active[NP_MAX], na = 0, iterations = 0, restarted = 0;
  double lg = 0, I = 0, err = INFINITY;
  static double d[DIM], held[NB_MAX], dd[NB_MAX];
  for (int outer = 0; outer < 18; outer++) {
    for (int q = 0; q < ns; q++) SR[q].b = SR[q].K - SR[q].z * SR[q].z * lg;
    for (int it = 0; it < 160; it++) {
      iterations++;
      int size = N + na;
      for (int i = 0; i < size; i++) memset(MT[i], 0, sizeof(double) * (size + 1));
      for (int i = 0; i < N; i++) { MT[i][size] = total[i]; held[i] = 0; }
      for (int q = 0; q < ns; q++) {
        Row *r = &SR[q];
        double c = r->c = pow(10, r->b + dotx(r, x));
        for (int a = 0; a < r->np; a++) {
          int i = r->pi[a]; double av = r->pv[a];
          held[i] += fabs(av) * c; MT[i][size] -= av * c;
          for (int b = 0; b < r->np; b++) MT[i][r->pi[b]] += av * r->pv[b] * LN10 * c;
        }
      }
      for (int i = 0; i < na; i++) {
        Row *r = &BR[active[i]];
        for (int j = 0; j < r->np; j++) { MT[N + i][r->pi[j]] = r->pv[j]; MT[r->pi[j]][N + i] = r->pv[j]; }
        MT[N + i][size] = r->K - dotx(r, x);
      }
      linear(size, d);
      double step, maxD = 0, conv = 0; int hit = -1;
      /* Weight convergence by dissolved amount: a component held almost entirely in a solid
         (dissolved below 1e-6 M) has a log-step dominated by round-off and no material effect. */
      for (int i = 0; i < N; i++) { maxD = fmax(maxD, fabs(d[i])); conv = fmax(conv, fabs(d[i]) * fmin(1, held[i] / 1e-6)); dd[i] = d[i]; }
      if (!isfinite(maxD)) vfail("Equilibrium is outside the numerical range.");
      /* Late iterations: a trace component (e.g. Fe³⁺ at 1e-23 activity in alkaline solution) can stall
         the line search on round-off; a 1e-5 log-unit residual there has no material effect. */
      if (conv < (it > 120 ? 1e-5 : it > 30 ? 1e-7 : 1e-10)) {
        double mn = -1e-14; int drop = -1;
        for (int i = 0; i < na; i++) if (d[N + i] < mn) { mn = d[N + i]; drop = i; }
        if (drop >= 0) { for (int i = drop; i < na - 1; i++) active[i] = active[i + 1]; na--; continue; }
        for (int i = 0; i < na; i++) BR[active[i]].amount = fmax(0, d[N + i]);
        break;
      }
      step = fmin(1, 4 / maxD);
      for (int q = 0; q < (mode ? 0 : nb); q++) {
        int act = 0; for (int i = 0; i < na; i++) if (active[i] == q) act = 1;
        if (act) continue;
        double slope = dotx(&BR[q], dd);
        if (slope <= 1e-13) continue;
        double limit = fmax(0, (BR[q].K - dotx(&BR[q], x)) / slope);
        if (limit < step) { hit = q; step = limit; }
      }
      /* Exact difference of the convex objective, using expm1 to protect dilute samples.
         Accept a step once the objective change is below the round-off of its own terms. */
      double term = 0;
      for (int i = 0; i < N; i++) term -= total[i] * d[i];
      double mag = fabs(term);
      for (int q = 0; q < ns; q++) { SR[q].slope = LN10 * dotx(&SR[q], dd); mag += SR[q].c * fabs(SR[q].slope) / LN10; }
      for (int tries = 0; tries < 45 && maxD > 1e-4; tries++) {
        double diff = term * step;
        for (int q = 0; q < ns; q++) diff += SR[q].c * expm1(step * SR[q].slope) / LN10;
        if (diff <= 1e-18 * (1 + fabs(term)) + 1e-12 * mag * step || step < 1e-18) break;
        step *= .5; hit = -1;
      }
      for (int i = 0; i < N; i++) x[i] += step * d[i];
      if (hit >= 0) active[na++] = hit;
      if (it == 159) {
        /* Out of iterations. A residual this small changes no amount that matters: accept it. */
        if (conv < 1e-4) { for (int i = 0; i < na; i++) BR[active[i]].amount = fmax(0, d[N + i]); break; }
        /* Otherwise start once more from a dilute point (every species far below its total) with no
           solids assumed: Newton from there usually finds the way the first start missed. */
        if (!restarted) { restarted = 1; na = 0; for (int i = 0; i < N; i++) x[i] = i ? log10(total[i]) - 3 : -pk / 2; it = -1; continue; }
        vfail("Equilibrium did not converge. The change was rolled back.");
      }
    }
    I = 0; for (int q = 0; q < ns; q++) I += .5 * SR[q].c * SR[q].z * SR[q].z;
    double g = ideal ? 0 : logGamma(I, t);
    err = fabs(lg - g);
    if (err < 2e-10) break;
    lg = g;
  }
  for (int s = 0; s < T.NS; s++) { R->c[s] = NAN; R->a[s] = NAN; }
  for (int m = 0; m < T.NP; m++) { R->s[m] = 0; R->si[m] = NAN; R->ksp[m] = NAN; }
  memset(R->aqTotals, 0, sizeof R->aqTotals); memset(R->extra, 0, sizeof R->extra);
  double q = 0, mass = 0, conduct = 0, osm = 0, balance[NB_MAX];
  for (int r = 0; r < ns; r++) {
    Row *w = &SR[r];
    if (w->kind == 0) { R->c[w->ref] = w->c; R->a[w->ref] = w->c * pow(10, w->z * w->z * lg); }
    else R->extra[w->ref] = w->c;
    q += w->c * w->z; conduct += w->c * w->lambda; osm += w->c;
    for (int i = 0; i < w->nu->len; i++) R->aqTotals[w->nu->k[i]] += w->nu->v[i] * w->nuScale * w->c * v;
  }
  R->aqTotals[B_H] = 0;
  memcpy(balance, R->aqTotals, sizeof balance);
  for (int r = 0; r < nb; r++) {
    Row *w = &BR[r]; const Mineral *M = &T.mins[w->ref];
    R->si[w->ref] = dotx(w, x) - w->K; R->ksp[w->ref] = w->K - M->oh * pk;
    int act = 0; for (int i = 0; i < na; i++) if (active[i] == r) act = 1;
    if (act && w->amount > 1e-16) {
      R->s[w->ref] = w->amount * v; mass += R->s[w->ref] * M->mw;
      for (int i = 0; i < M->nu.len; i++) if (M->nu.k[i] != B_H) balance[M->nu.k[i]] += M->nu.v[i] * R->s[w->ref];
    }
  }
  /* Relative checks: a nearly dry vessel holds hundreds of mol/L, where an absolute 10⁻⁶ M is beyond double precision. */
  double residual = fabs(q) / fmax(1, I);
  for (int k = 0; k < T.NB; k++) if (n[k] != 0) residual = fmax(residual, fabs(balance[k] - n[k]) / fmax(fabs(n[k]), v * 1e-3));
  int over = 0; if (!mode) for (int m = 0; m < T.NP; m++) if (R->si[m] > 1e-5) over = 1;
  if ((!(residual < 1e-6) || over) && getenv("VITRA_DEBUG")) { fprintf(stderr, "check: residual %g q %g I %g v %g\n", residual, q, I, v);
    for (int m = 0; m < T.NP; m++) if (R->si[m] > 1e-5) fprintf(stderr, "  over %s si %g\n", T.mins[m].id, R->si[m]);
    for (int k = 0; k < T.NB; k++) if (n[k] != 0 && fabs(balance[k] - n[k]) / fmax(fabs(n[k]), v * 1e-3) > 1e-6) fprintf(stderr, "  bal %s %g vs %g\n", T.basis[k].id, balance[k], n[k]); }
  if (!(residual < 1e-6) || over) vfail("Material or saturation check failed. No changes applied.");
  R->p = -x[0]; R->pk = pk; R->lg = lg; R->I = I; R->q = q; R->mass = mass; R->iterations = iterations;
  R->residual = residual; R->err = err; R->osm = osm; R->ideal = ideal; R->valid = 1;
  R->ec = conduct * (1 + .019 * (t - 25)) / (1 + .68 * sqrt(I));
}
static void evaluate(const Vessel *b, int ideal, Result *R) {
  if (!b->v) {
    for (int s = 0; s < T.NS; s++) { R->c[s] = NAN; R->a[s] = NAN; }
    double mass = 0;
    for (int m = 0; m < T.NP; m++) { R->s[m] = b->cake[m] > 0 ? b->cake[m] : 0; R->si[m] = NAN; R->ksp[m] = NAN; mass += b->cake[m] * T.mins[m].mw; }
    memset(R->aqTotals, 0, sizeof R->aqTotals); memset(R->extra, 0, sizeof R->extra);
    R->p = NAN; R->I = 0; R->pk = waterPK(b->t); R->mass = mass; R->q = 0; R->residual = 0; R->ec = 0; R->osm = 0;
    R->err = 0; R->iterations = 0; R->lg = 0; R->ideal = ideal; R->valid = 1;
    return;
  }
  /* The state now: the solids present stay as they are; the rest is in solution. */
  double aq[NB_MAX], mass = 0; memcpy(aq, b->n, sizeof aq);
  for (int m = 0; m < T.NP; m++) if (b->cake[m] > 0) {
    const Mineral *M = &T.mins[m]; mass += b->cake[m] * M->mw;
    for (int i = 0; i < M->nu.len; i++) if (M->nu.k[i] != B_H && M->nu.k[i] < TERM_EL) aq[M->nu.k[i]] -= M->nu.v[i] * b->cake[m];
  }
  for (int k = 0; k < T.NB; k++) if (k != B_H && aq[k] < 0) aq[k] = 0;   /* clean() keeps solids within the totals */
  solve(aq, b->v, b->t, ideal, NULL, 0, R, 1);
  for (int m = 0; m < T.NP; m++) R->s[m] = b->cake[m] > 0 ? b->cake[m] : 0;
  R->mass = mass;
}
static void equilibrium(const double *n, double v, double t, int ideal, const ExtraRow *extra, int nextra, Result *R) { solve(n, v, t, ideal, extra, nextra, R, 0); }
static void speciate(const double *n, double v, double t, int ideal, const ExtraRow *extra, int nextra, Result *R) { solve(n, v, t, ideal, extra, nextra, R, 1); }
/* Content-keyed result cache. */
#define CACHE 96
typedef struct { int used; double n[NB_MAX], cake[NP_MAX], v, t; Result r; } Memo;
static Memo *cache; static int cacheNext;
static const Result *readv(const Vessel *b) {
  if (!cache) cache = calloc(CACHE, sizeof(Memo));
  for (int i = 0; i < CACHE; i++) {
    Memo *m = &cache[i];
    if (m->used && m->v == b->v && m->t == b->t && !memcmp(m->n, b->n, sizeof m->n) && !memcmp(m->cake, b->cake, sizeof m->cake)) return &m->r;
  }
  Memo *m = &cache[cacheNext]; m->used = 0;
  evaluate(b, 0, &m->r);
  memcpy(m->n, b->n, sizeof m->n); memcpy(m->cake, b->cake, sizeof m->cake); m->v = b->v; m->t = b->t; m->used = 1;
  cacheNext = (cacheNext + 1) % CACHE;
  return &m->r;
}
/* Where the vessel is heading: full equilibrium of its totals, cached on totals, volume and temperature. */
typedef struct { int used; unsigned inert; double n[NB_MAX], v, t; Result r; } Goal;
static Goal *goals; static int goalNext;
static const Result *targetv(const Vessel *b) {
  if (!goals) goals = calloc(32, sizeof(Goal));
  unsigned inert = 0; for (int m = 0; m < T.NP; m++) if (T.mins[m].gamma >= .5 && b->cake[m] > 0) inert = inert * 31 + (unsigned)m + 1;
  for (int i = 0; i < 32; i++) { Goal *g = &goals[i]; if (g->used && g->v == b->v && g->t == b->t && g->inert == inert && !memcmp(g->n, b->n, sizeof g->n)) return &g->r; }
  Goal *g = &goals[goalNext]; g->used = 0;
  static double cakeCopy[NP_MAX]; memcpy(cakeCopy, b->cake, sizeof(double) * T.NP); presentCake = cakeCopy;   /* a copy: safe if the solve fails */
  if (!b->v) evaluate(b, 0, &g->r); else equilibrium(b->n, b->v, b->t, 0, NULL, 0, &g->r);
  presentCake = NULL;
  memcpy(g->n, b->n, sizeof g->n); g->v = b->v; g->t = b->t; g->inert = inert; g->used = 1;
  goalNext = (goalNext + 1) % 32;
  return &g->r;
}
static int addTagGroup(const char *id, const int *basis, int nb, const int *els, int ne, const int *mins, int nm) {
  for (int i = 0; i < T.NTG; i++) if (!strcmp(T.tgroups[i].id, id)) return i;
  if (T.NTG >= NTG_MAX) vfail("Too many tag groups.");
  if (nb > 4 || ne > 4 || nm > 4) vfail("A tag group holds at most 4 components, 4 metals and 4 solids.");
  TagGroup *g = &T.tgroups[T.NTG]; memset(g, 0, sizeof *g); g->id = dup(id); g->nb = nb; g->ne = ne; g->nm = nm;
  for (int i = 0; i < nm; i++) g->mins[i] = mins[i];
  for (int i = 0; i < nb; i++) g->basis[i] = basis[i];
  for (int i = 0; i < ne; i++) g->els[i] = els[i];
  return T.NTG++;
}
static int addTag(const char *id, const char *label, int group) {
  for (int i = 0; i < T.NTAG; i++) if (!strcmp(T.tags[i].id, id)) return i;
  if (T.NTAG >= NT_MAX) vfail("Too many tags.");
  if (group < 0 || group >= T.NTG) vfail("Unknown tag group.");
  T.tags[T.NTAG].id = dup(id); T.tags[T.NTAG].label = dup(label); T.tags[T.NTAG].group = group;
  return T.NTAG++;
}
static void addInfo(const char *table, const char *line) {
  if (T.NINFO >= 4096) vfail("Too many reference rows.");
  T.info[T.NINFO].table = dup(table); T.info[T.NINFO].line = dup(line); T.NINFO++;
}
static void clean(Vessel *b) {
  double *arr[] = {b->n, b->dye, b->cake, b->el}; int len[] = {T.NB, T.ND, T.NP, T.NE};
  for (int m = 0; m < T.NP; m++) if (!(b->cake[m] > 1e-13)) { b->cake[m] = 0; b->size[m] = 0; b->form[m] = 0; }
  for (int e = 0; e < T.NE; e++) if (!(b->el[e] > 0)) { b->elA[e] = 0; b->elForm[e] = 0; }
  int solid[NP_MAX], nsolid = 0;
  for (int m = 0; m < T.NP; m++) if (b->cake[m] > 0) solid[nsolid++] = m;
  /* The solids present can never hold more of a component than the vessel contains. If a process
     took a component from the totals (a gas escaping, a reaction), trim the solids that hold it. */
  for (int pass = 0; pass < 3; pass++) {
    int trimmed = 0;
    for (int k = 0; k < T.NB && nsolid; k++) {
      if (k == B_H) continue;
      double locked = 0;
      for (int j = 0; j < nsolid; j++) { int m = solid[j]; if (!(b->cake[m] > 0)) continue; const Nu *nu = &T.mins[m].nu; for (int i = 0; i < nu->len; i++) if (nu->k[i] == k && nu->v[i] > 0) locked += nu->v[i] * b->cake[m]; }
      double have = b->n[k] > 0 ? b->n[k] : 0;
      if (locked <= have * (1 + 1e-12) + 1e-15) continue;
      double f = have / locked; trimmed = 1;
      for (int j = 0; j < nsolid; j++) { int m = solid[j]; if (!(b->cake[m] > 0)) continue; const Nu *nu = &T.mins[m].nu; for (int i = 0; i < nu->len; i++) if (nu->k[i] == k && nu->v[i] > 0) { b->cake[m] *= f; break; } }
    }
    if (!trimmed) break;
  }
  for (int m = 0; m < T.NP; m++) if (!(b->cake[m] > 1e-13)) { b->cake[m] = 0; b->size[m] = 0; b->form[m] = 0; }
  for (int e = 0; e < T.NE; e++) if (!(b->el[e] > 0)) { b->elA[e] = 0; b->elForm[e] = 0; }
  for (int a = 0; a < 4; a++) for (int k = 0; k < len[a]; k++) {
    if (!(arr[a][k] >= -1e-7)) vfail("Material balance failed.");
    /* Trace components (radioelements, superheavy atoms) are kept down to a fraction of one atom. */
    int trace = (a == 0 && T.basis[k].trace) || (a == 3 && T.els[k].trace);
    if (arr[a][k] < (trace ? 1e-24 : 1e-13)) arr[a][k] = 0;
  }
  if (b->v < 1e-9) {
    /* no liquid: a dry vessel keeps its temperature and any bath while it still holds solids or ice */
    int held = b->ice > 1e-9; for (int m = 0; m < T.NP && !held; m++) if (b->cake[m] > 0) held = 1;
    for (int e = 0; e < T.NE && !held; e++) if (b->el[e] > 0) held = 1;
    b->v = 0; b->rpm = 0; b->susp = 0; b->air = 0;
    if (!held) { b->target = NAN; if (b->orgKind == ORG_NONE) b->t = 25; }
  }
}
static void fresh(Vessel *b, int type, double cap) { memset(b, 0, sizeof *b); b->type = type; b->cap = cap; b->t = 25; b->target = NAN; }
/* Diffusion coefficient of a component from its limiting molar conductivity (Nernst–Einstein),
   scaled with temperature through T/η of water (Vogel equation). Neutral components: 1e-5 cm²/s. */
static double waterEta(double t) { return .02939 * exp(507.88 / (t + 273.15 - 149.3)); }
static double diffusion(int k, double t) {
  double D = 1e-5;
  if (k >= 0 && k < T.NB && T.basis[k].z && T.basis[k].lambda > 0)
    D = 8.314462618 * 298.15 * T.basis[k].lambda / (T.basis[k].z * T.basis[k].z * 96485.33212 * 96485.33212);
  return D * (t + 273.15) / 298.15 * waterEta(25) / waterEta(t);
}
static double space(const Vessel *b) { return fmax(0, b->cap - b->v - (b->orgKind ? b->orgV : 0)); }
static void reserve(const Vessel *b, double v) {
  if (!(v > 0 && isfinite(v))) vfail("The delivered volume must be positive.");
  if (!(v <= space(b) + 1e-8)) { char s[32]; fixedStrip(s, space(b), 4); vfail("Insufficient capacity. Free volume is %s mL.", s); }
}

/* ---------- built-in kernel operations ---------- */
static int opSolve(Vessel **vs, int nv, const int *sl, const double *p, int np, double *out, int cap) {
  (void)nv; (void)sl; (void)np; if (cap < RSIZE) vfail("Output too small.");
  Result *R = (Result *)out; evaluate(vs[0], (int)p[0], R); return RSIZE;
}
static int opClean(Vessel **vs, int nv, const int *sl, const double *p, int np, double *out, int cap) {
  (void)nv; (void)sl; (void)p; (void)np; (void)out; (void)cap; clean(vs[0]); readv(vs[0]); return 0;
}
static int opScale(Vessel **vs, int nv, const int *sl, const double *p, int np, double *out, int cap) {
  (void)nv; (void)sl; (void)np; (void)out; (void)cap;
  Vessel *b = vs[0]; double f = p[0];
  b->v *= f;
  for (int k = 0; k < NB_MAX; k++) b->n[k] *= f;
  for (int k = 0; k < ND_MAX; k++) b->dye[k] *= f;
  for (int k = 0; k < NP_MAX; k++) b->cake[k] *= f;
  for (int k = 0; k < NE_MAX; k++) b->el[k] *= f;
  for (int k = 0; k < NPR; k++) b->orgN[k] *= f;
  if (b->orgKind) { b->orgV *= f; b->orgWater *= f; }
  clean(b); readv(b); return 0;
}

/* ---------- host ---------- */
static int attempt(void (*fn)(void *), void *ctx) {
  jmp_buf jb, *prev = jmpTarget; jmpTarget = &jb;
  if (setjmp(jb)) { jmpTarget = prev; return 1; }
  fn(ctx); jmpTarget = prev; return 0;
}
static VitraHost HOST;
static void hostLog(const char *f, ...) { char line[480]; va_list a; va_start(a, f); vsnprintf(line, sizeof line, f, a); va_end(a); logf_("log\t%s\t%s", curModule, line); }
static void initHost(void) {
  VitraHost h = {
    VITRA_ABI, VITRA_VERSION,
    T.basis, &T.NB, T.spc, &T.NS, T.mins, &T.NP, T.rg, &T.NR, T.dyes, &T.ND, T.probes, &T.NPROBE, T.els, &T.NE, T.gases, &T.NG,
    T.cps, &T.NCP, T.vtypes, &T.NT, T.meters, &T.NM, T.electrodes, &T.NEL,
    addBasis, addSpecies, addMineral, addReagent, addDye, addProbe, addElSolid, addGas, addCouple, addVType, addMeter, addElectrode,
    basisIndex, speciesIndex, mineralIndex, reagentIndex, dyeIndex, elIndex, gasIndex, vtypeIndex, meterIndex, parseNu,
    addOp, provide, service, addHook, runHooks,
    vfail, oknum, fmtnum, note, waterPK, logGamma, speciesK, equilibrium, evaluate, readv, clean, fresh, space, reserve, hostLog, attempt,
    speciate, targetv, addSource, cite, addRate, rateLaw, diffusion, T.sources, &T.NSRC, T.cites, &T.NCITE, addInfo, addTagGroup, addTag, T.tgroups, &T.NTG, T.tags, &T.NTAG};
  HOST = h;
}

/* ---------- module loader ---------- */
typedef int (*InfoFn)(VitraModuleInfo *);
typedef void (*InitFn)(VitraHost *);
static void *libOpen(const char *path) {
#if defined(_WIN32)
  WCHAR w[1024]; if (!MultiByteToWideChar(CP_UTF8, 0, path, -1, w, 1024)) return NULL;
  for (WCHAR *c = w; *c; c++) if (*c == '/') *c = '\\';
  return (void *)LoadLibraryExW(w, NULL, LOAD_WITH_ALTERED_SEARCH_PATH);
#else
  return dlopen(path, RTLD_NOW | RTLD_LOCAL);
#endif
}
static void *libSym(void *lib, const char *name) {
#if defined(_WIN32)
  return (void *)GetProcAddress((HMODULE)lib, name);
#else
  return dlsym(lib, name);
#endif
}
static void libClose(void *lib) {
#if defined(_WIN32)
  FreeLibrary((HMODULE)lib);
#else
  dlclose(lib);
#endif
}
typedef struct { void *lib; InitFn ready; char name[32]; } Loaded;
static Loaded loaded[64]; static int nloaded;
static void snapshot(void) {
  memcpy(&Tsnap, &T, sizeof T);
  memcpy(opsSnap, ops, sizeof ops); nopsSnap = nops;
  memcpy(servsSnap, servs, sizeof servs); nservsSnap = nservs;
  memcpy(hooksSnap, hooks, sizeof hooks); nhooksSnap = nhooks;
}
static void rollback(void) {
  memcpy(&T, &Tsnap, sizeof T);
  memcpy(ops, opsSnap, sizeof ops); nops = nopsSnap;
  memcpy(servs, servsSnap, sizeof servs); nservs = nservsSnap;
  memcpy(hooks, hooksSnap, sizeof hooks); nhooks = nhooksSnap;
}
/* Returns 0 on success. Built-ins that fail abort the boot; addons are rolled back and skipped. */
static int loadModule(const char *path, const char *expect, int builtin, const char *pack) {
  ModRec *rec = &modrec[nmod++];
  memset(rec, 0, sizeof *rec); snprintf(rec->pack, sizeof rec->pack, "%s", pack);
  snprintf(rec->file, sizeof rec->file, "%s", path); snprintf(rec->kind, sizeof rec->kind, "%s", builtin ? "builtin" : "addon");
  snprintf(rec->name, sizeof rec->name, "%s", expect);
  void *lib = libOpen(path);
  if (!lib) { snprintf(rec->status, sizeof rec->status, builtin ? "missing" : "not a loadable library"); return 1; }
  InfoFn info = (InfoFn)libSym(lib, "vitra_module_info");
  InitFn init = (InitFn)libSym(lib, "vitra_module_init");
  if (!info || !init) {
    /* A plain dependency library: kept loaded so modules can link to it. */
    snprintf(rec->status, sizeof rec->status, builtin ? "not a Vitra module" : "library (no module entry points)");
    snprintf(rec->kind, sizeof rec->kind, builtin ? "builtin" : "library");
    return builtin;
  }
  VitraModuleInfo mi; memset(&mi, 0, sizeof mi);
  info(&mi);
  snprintf(rec->name, sizeof rec->name, "%s", mi.name ? mi.name : expect);
  snprintf(rec->version, sizeof rec->version, "%s", mi.version ? mi.version : "?");
  snprintf(rec->description, sizeof rec->description, "%s", mi.description ? mi.description : "");
  if (mi.abi != VITRA_ABI) { snprintf(rec->status, sizeof rec->status, "needs module ABI %d, core provides %d", mi.abi, VITRA_ABI); libClose(lib); return 1; }
  if (builtin && strcmp(rec->name, expect)) { snprintf(rec->status, sizeof rec->status, "file %s declares module %s", expect, rec->name); return 1; }
  if (!builtin) for (int i = 0; i < NBUILTIN; i++) if (!strcmp(rec->name, BUILTINS[i])) {
    snprintf(rec->status, sizeof rec->status, "uses the reserved built-in name %s", rec->name); libClose(lib); return 1;
  }
  snprintf(curModule, sizeof curModule, "%s", rec->name); curIsMod = !builtin;
  snapshot();
  jmp_buf jb, *prev = jmpTarget; jmpTarget = &jb;
  if (setjmp(jb)) {
    jmpTarget = prev; rollback();
    snprintf(rec->status, sizeof rec->status, "failed: %s", errBuf);
    snprintf(curModule, sizeof curModule, "core");
    if (!builtin) libClose(lib);
    return 1;
  }
  init(&HOST);
  jmpTarget = prev;
  snprintf(rec->status, sizeof rec->status, "loaded");
  loaded[nloaded].lib = lib; loaded[nloaded].ready = (InitFn)libSym(lib, "vitra_module_ready");
  snprintf(loaded[nloaded].name, 32, "%s", rec->name); nloaded++;
  snprintf(curModule, sizeof curModule, "core");
  return 0;
}
static int cmpStr(const void *a, const void *b) { return strcmp(*(char *const *)a, *(char *const *)b); }
/* Libraries in one folder. */
static void listLibs(const char *dirPath, char **names, int max, int *nn) {
  char path[1024];
#if defined(_WIN32)
  WIN32_FIND_DATAW fd; WCHAR wpath[1024]; snprintf(path, sizeof path, "%s/*%s", dirPath, LIBEXT);
  HANDLE h = MultiByteToWideChar(CP_UTF8, 0, path, -1, wpath, 1024) ? FindFirstFileW(wpath, &fd) : INVALID_HANDLE_VALUE;
  if (h != INVALID_HANDLE_VALUE) { do { char u[1024];
      size_t l, el = strlen(LIBEXT);
      /* The pattern also matches 8.3 short names, so check the real suffix. File names are case-insensitive. */
      if (*nn < max && WideCharToMultiByte(CP_UTF8, 0, fd.cFileName, -1, u, sizeof u, NULL, NULL) && (l = strlen(u)) > el) {
        int ok = 1; for (size_t k = 0; k < el; k++) { char c = u[l - el + k]; if (c >= 'A' && c <= 'Z') c += 32; if (c != LIBEXT[k]) ok = 0; }
        if (ok) names[(*nn)++] = dup(u);
      }
    } while (FindNextFileW(h, &fd)); FindClose(h); }
#else
  (void)path;
  DIR *dir = opendir(dirPath);
  if (dir) { struct dirent *e; size_t el = strlen(LIBEXT);
    while ((e = readdir(dir))) { size_t l = strlen(e->d_name); if (l > el && !strcmp(e->d_name + l - el, LIBEXT) && *nn < max) names[(*nn)++] = dup(e->d_name); }
    closedir(dir); }
#endif
}
static int isDir(const char *p) {
#if defined(_WIN32)
  WCHAR w[1024]; if (!MultiByteToWideChar(CP_UTF8, 0, p, -1, w, 1024)) return 0;
  DWORD a = GetFileAttributesW(w); return a != INVALID_FILE_ATTRIBUTES && (a & FILE_ATTRIBUTE_DIRECTORY);
#else
  DIR *d = opendir(p); if (!d) return 0; closedir(d); return 1;
#endif
}
/* Sub-folders of a folder (addon packs). Returns 0. */
static int listDirs(const char *dirPath, char **names, int max, int *nn) {
  char path[1024];
#if defined(_WIN32)
  WIN32_FIND_DATAW fd; WCHAR wpath[1024]; snprintf(path, sizeof path, "%s/*", dirPath);
  HANDLE h = MultiByteToWideChar(CP_UTF8, 0, path, -1, wpath, 1024) ? FindFirstFileW(wpath, &fd) : INVALID_HANDLE_VALUE;
  if (h != INVALID_HANDLE_VALUE) { do { char u[512];
      if ((fd.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY) && *nn < max && WideCharToMultiByte(CP_UTF8, 0, fd.cFileName, -1, u, sizeof u, NULL, NULL) && u[0] != '.') names[(*nn)++] = dup(u);
    } while (FindNextFileW(h, &fd)); FindClose(h); }
#else
  DIR *dir = opendir(dirPath);
  if (dir) { struct dirent *e;
    while ((e = readdir(dir))) { if (e->d_name[0] == '.' || *nn >= max) continue; snprintf(path, sizeof path, "%s/%s", dirPath, e->d_name); if (isDir(path)) names[(*nn)++] = dup(e->d_name); }
    closedir(dir); }
#endif
  return 0;
}
static int booted; static char bootError[1024];
/* Load the built-in pack and every addon from the include folder. safeMode skips addons. Returns NULL or a fatal error. */
const char *vitra_boot(const char *simDir, int safeMode) {
  if (booted) return bootError[0] ? bootError : NULL;
  booted = 1; initHost();
  addOp("solve", opSolve); addOp("clean", opClean); addOp("scale", opScale);
  /* 0.2.0.0 layout: include/base/ holds the built-in pack; every other folder in include/ is an addon,
     loaded folder by folder (alphabetical), its libraries alphabetical. Without base/ the old flat layout
     (every library directly in the folder) is read. */
  char path[1024], baseDir[1024]; int packs = 0;
  snprintf(baseDir, sizeof baseDir, "%s/base", simDir);
  packs = isDir(baseDir);
  const char *bdir = packs ? baseDir : simDir;
  for (int i = 0; i < NBUILTIN; i++) {
    snprintf(path, sizeof path, "%s/%s%s", bdir, BUILTINS[i], LIBEXT);
    if (loadModule(path, BUILTINS[i], 1, "base")) {
      snprintf(bootError, sizeof bootError, "Built-in module %s could not be loaded (%s). The installation is damaged; reinstall Simuchem.", BUILTINS[i], modrec[nmod - 1].status);
      return bootError;
    }
  }
  /* addons */
  char *dirs[128]; int nd = 0;
  if (packs) listDirs(simDir, dirs, 128, &nd); else { dirs[0] = dup("."); nd = 1; }
  qsort(dirs, nd, sizeof *dirs, cmpStr);
  for (int d = 0; d < nd; d++) {
    char dirPath[1024]; snprintf(dirPath, sizeof dirPath, "%s/%s", simDir, dirs[d]);
    const char *pack = packs ? dirs[d] : "";
    char *names[256]; int nn = 0; listLibs(dirPath, names, 256, &nn);
    qsort(names, nn, sizeof *names, cmpStr);
    for (int i = 0; i < nn; i++) {
      char base[256]; snprintf(base, sizeof base, "%s", names[i]); base[strlen(base) - strlen(LIBEXT)] = 0;
#if defined(_WIN32)
      for (char *c = base; *c; c++) if (*c >= 'A' && *c <= 'Z') *c += 32;
#endif
      int isBuiltin = !strcmp(base, "core");
      for (int j = 0; j < NBUILTIN; j++) if (!strcmp(base, BUILTINS[j])) isBuiltin = 1;
      if (isBuiltin && (!packs || !strcmp(dirs[d], "base"))) continue;
      if (safeMode) { ModRec *r = &modrec[nmod++]; memset(r, 0, sizeof *r); snprintf(r->name, 32, "%s", base); snprintf(r->kind, sizeof r->kind, "addon"); snprintf(r->pack, sizeof r->pack, "%s", pack);
        snprintf(r->file, sizeof r->file, "%s/%s", dirPath, names[i]); snprintf(r->status, sizeof r->status, "skipped (safe mode)"); continue; }
      snprintf(path, sizeof path, "%s/%s", dirPath, names[i]);
      loadModule(path, base, 0, packs && !strcmp(dirs[d], "base") ? "base" : pack);
    }
    for (int i = 0; i < nn; i++) free(names[i]);
  }
  for (int d = 0; d < nd; d++) free(dirs[d]);
  B_H = basisIndex("H");
  if (B_H < 0) { snprintf(bootError, sizeof bootError, "No hydrogen component was registered. The installation is damaged."); return bootError; }
  /* Every powder lands as a solid and dissolves over time. A powder with no solid phase of its own
     (no solubility data) gets an undissolved-powder phase that never takes part in equilibrium. */
  snprintf(curModule, sizeof curModule, "core");
  for (int i = 0; i < T.NR; i++) {
    Reagent *r = &T.rg[i];
    if (!r->powder || r->metal >= 0 || r->dye >= 0 || r->phase >= 0 || !r->n.len || T.NP >= NP_MAX) continue;
    char id[64]; snprintf(id, sizeof id, "pw:%s", r->id);
    Mineral *m = addMineral(id, r->name, r->n, 99, r->mw, NULL, 0, 0);
    m->phantom = 1; m->size0 = .03; r->phase = (int)(m - T.mins);
  }
  /* Second phase: let modules resolve ids now that every table is complete. */
  for (int i = 0; i < nloaded; i++) if (loaded[i].ready) {
    snprintf(curModule, sizeof curModule, "%s", loaded[i].name);
    jmp_buf jb; jmpTarget = &jb;
    if (setjmp(jb)) { jmpTarget = NULL; snprintf(bootError, sizeof bootError, "Module %s failed to start: %s", loaded[i].name, errBuf); return bootError; }
    loaded[i].ready(&HOST);
    jmpTarget = NULL;
  }
  snprintf(curModule, sizeof curModule, "core");
  return NULL;
}

/* ---------- dispatch ---------- */
int vitra_op_index(const char *name) { for (int i = 0; i < nops; i++) if (!strcmp(ops[i].name, name)) return i; return -1; }
/* params: one slot per vessel argument, then the operation's own parameters. */
int vitra_call(int op, double **vs, int nv, const double *P, int np, double *out, int outCap, int *outLen) {
  jmp_buf jb; jmpTarget = &jb; errBuf[0] = 0;
  if (setjmp(jb)) { jmpTarget = NULL; return 1; }
  if (op < 0 || op >= nops) vfail("Unknown operation.");
  int slots[48]; for (int i = 0; i < nv && i < 48; i++) slots[i] = (int)P[i];
  *outLen = ops[op].fn((Vessel **)vs, nv, slots, P + nv, np - nv, out, outCap);
  jmpTarget = NULL;
  return 0;
}

/* ---------- catalog ---------- */
static char *cat; static size_t clen, ccap;
static void out(const char *f, ...) {
  va_list a;
  for (;;) {
    va_start(a, f); int n = vsnprintf(cat + clen, ccap - clen, f, a); va_end(a);
    if (n >= 0 && (size_t)n < ccap - clen) { clen += n; return; }
    ccap = ccap * 2 + 65536; cat = realloc(cat, ccap);
  }
}
static const char *num(double x) { static char s[8][40]; static int i; i = (i + 1) % 8; if (isnan(x)) strcpy(s[i], "NaN"); else snprintf(s[i], 40, "%.17g", x); return s[i]; }
static void nu(const Nu *n) { for (int i = 0; i < n->len; i++) out("%s%d:%s", i ? "," : "", n->k[i], num(n->v[i])); }
#define OFF(Ty, f) (int)(offsetof(Ty, f) / sizeof(double))
const char *vitra_catalog(void) {
  free(cat); ccap = 1 << 18; cat = malloc(ccap); clen = 0; cat[0] = 0;
  out("VERSION\t%s\t%d\n", VITRA_VERSION, VITRA_ABI);
  out("VESSEL\t%d\ttype=%d\tcap=%d\tv=%d\tt=%d\tsusp=%d\trpm=%d\ttarget=%d\tair=%d\tgas=%d\tq=%d\tfizz=%d\torgKind=%d\torgV=%d\torgWater=%d\torgN=%d\tn=%d\tdye=%d\tcake=%d\tel=%d\tgasOut=%d\tkin=%d\tstep=%d\tnuc=%d\tsize=%d\ttag=%d\ttagInt=%d\thead=%d\tclosure=%d\tpHead=%d\tbubble=%d\tsteam=%d\tsmoke=%d\tboiling=%d\theater=%d\tfume=%d\tvent=%d\tvented=%d\thxN=%d\thxK=%d\tice=%d\telA=%d\tform=%d\telForm=%d\n",
      VSIZE, OFF(Vessel, type), OFF(Vessel, cap), OFF(Vessel, v), OFF(Vessel, t), OFF(Vessel, susp), OFF(Vessel, rpm), OFF(Vessel, target), OFF(Vessel, air),
      OFF(Vessel, gas), OFF(Vessel, q), OFF(Vessel, fizz), OFF(Vessel, orgKind), OFF(Vessel, orgV), OFF(Vessel, orgWater), OFF(Vessel, orgN), OFF(Vessel, n),
      OFF(Vessel, dye), OFF(Vessel, cake), OFF(Vessel, el), OFF(Vessel, gasOut), OFF(Vessel, kin), OFF(Vessel, step), OFF(Vessel, nuc), OFF(Vessel, size), OFF(Vessel, tag), OFF(Vessel, tagInt),
      OFF(Vessel, head), OFF(Vessel, closure), OFF(Vessel, pHead), OFF(Vessel, bubble), OFF(Vessel, steam), OFF(Vessel, smoke), OFF(Vessel, boiling), OFF(Vessel, heater), OFF(Vessel, fume), OFF(Vessel, vent), OFF(Vessel, vented), OFF(Vessel, hxN), OFF(Vessel, hxK), OFF(Vessel, ice), OFF(Vessel, elA), OFF(Vessel, form), OFF(Vessel, elForm));
  out("PUMP\t%d\tfrom=%d\tto=%d\td=%d\tlength=%d\trate=%d\tpress=%d\tmode=%d\ttarget=%d\tlimit=%d\ttotal=%d\ton=%d\tnplugs=%d\tplugs=%d\tplug=%d\tplugV=%d\tplugT=%d\tplugN=%d\tplugDye=%d\tplugMax=%d\n",
      PSIZE, OFF(Pump, from), OFF(Pump, to), OFF(Pump, d), OFF(Pump, length), OFF(Pump, rate), OFF(Pump, press), OFF(Pump, mode), OFF(Pump, target), OFF(Pump, limit),
      OFF(Pump, total), OFF(Pump, on), OFF(Pump, nplugs), OFF(Pump, plugs), (int)(sizeof(Plug) / sizeof(double)), OFF(Plug, v), OFF(Plug, t), OFF(Plug, n), OFF(Plug, dye), PLUG_MAX);
  out("RESULT\t%d\tp=%d\tpk=%d\tlg=%d\tI=%d\tq=%d\tmass=%d\titerations=%d\tresidual=%d\terr=%d\tosm=%d\tec=%d\textra=%d\tc=%d\ta=%d\ts=%d\tsi=%d\tksp=%d\taqTotals=%d\n",
      RSIZE, OFF(Result, p), OFF(Result, pk), OFF(Result, lg), OFF(Result, I), OFF(Result, q), OFF(Result, mass), OFF(Result, iterations), OFF(Result, residual),
      OFF(Result, err), OFF(Result, osm), OFF(Result, ec), OFF(Result, extra), OFF(Result, c), OFF(Result, a), OFF(Result, s), OFF(Result, si), OFF(Result, ksp), OFF(Result, aqTotals));
  for (int i = 0; i < nmod; i++) out("MODULE\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n", modrec[i].name, modrec[i].version, modrec[i].kind, modrec[i].status, modrec[i].file, modrec[i].description, modrec[i].pack);
  { char *rep = dup(report); for (char *l = strtok(rep, "\n"); l; l = strtok(NULL, "\n")) out("REPORT\t%s\n", l); free(rep); }
  for (int i = 0; i < nops; i++) out("OP\t%s\t%d\t%s\n", ops[i].name, i, ops[i].module);
  for (int i = 0; i < nservs; i++) out("SERVICE\t%s\t%s\n", servs[i].name, servs[i].module);
  for (int i = 0; i < T.NB; i++) out("B\t%s\t%s\t%d\t%s\n", T.basis[i].id, T.basis[i].label, T.basis[i].z, num(T.basis[i].lambda));
  for (int i = 0; i < T.NS; i++) { out("S\t%s\t%s\t%d\t%s\t%s\t", T.spc[i].id, T.spc[i].label, T.spc[i].z, num(T.spc[i].logK), num(T.spc[i].dh)); nu(&T.spc[i].nu); out("\n"); }
  for (int i = 0; i < T.NP; i++) { const Mineral *m = &T.mins[i];
    out("M\t%s\t%s\t%s\t%s\t%s\t%s\t%d\t", m->id, m->label, m->color, num(m->mw), num(m->oh), num(m->logK), m->hasPoints); nu(&m->nu);
    out("\t%d\t%s\t%s\n", m->phantom, num(m->rho), num(m->dh)); }
  for (int i = 0; i < T.NR; i++) { const Reagent *r = &T.rg[i];
    out("R\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%d\t%d\t%d\t%d\t%s\t", r->id, r->name, r->formula, r->group, r->hue ? r->hue : "", num(r->mw), num(r->max), r->powder,
        r->metal, r->dye, r->phase, r->hasSolutionH ? num(r->solutionH) : "NaN"); nu(&r->n); out("\n"); }
  for (int i = 0; i < T.ND; i++) out("D\t%s\t%s\t%s\t%s\n", T.dyes[i].id, num(T.dyes[i].pKa), num(T.dyes[i].acid), num(T.dyes[i].base));
  for (int i = 0; i < T.NE; i++) out("E\t%s\t%s\t%s\t%s\t%s\t%d\n", T.els[i].id, T.els[i].name, T.els[i].label, num(T.els[i].mw), T.els[i].color, T.els[i].particulate);
  for (int i = 0; i < T.NG; i++) out("G\t%s\t%s\n", T.gases[i].id, T.gases[i].label);
  for (int i = 0; i < T.NCP; i++) { const Couple *c = &T.cps[i]; out("C\t%s\t%d\t%s\t%s\t", c->id, c->n, num(c->E), num(c->h)); nu(&c->ox); out("\t"); nu(&c->red); out("\n"); }
  for (int i = 0; i < T.NT; i++) { out("T\t%s\t%s\t%s\t", T.vtypes[i].id, T.vtypes[i].name, num(T.vtypes[i].area)); for (int j = 0; j < T.vtypes[i].ncaps; j++) out("%s%s", j ? "," : "", num(T.vtypes[i].caps[j])); out("\n"); }
  for (int i = 0; i < T.NM; i++) { const Meter *m = &T.meters[i]; out("MT\t%s\t%s\t%s\t%s\t%s\t%s\t", m->id, m->name, num(m->lo), num(m->hi), num(m->step), num(m->e));
    for (int j = 0; j < m->nfixed; j++) out("%s%s", j ? "," : "", num(m->fixed[j])); out("\n"); }
  for (int i = 0; i < T.NEL; i++) out("L\t%s\t%s\t%d\t%s\t%d\n", T.electrodes[i].id, num(T.electrodes[i].E), T.electrodes[i].z, num(T.electrodes[i].mw), T.electrodes[i].basis);
  for (int i = 0; i < T.NPROBE; i++) out("X\t%s\t%s\t%s\t%s\t%s\t%s\t%d\n", T.probes[i].key, T.probes[i].name, T.probes[i].formula, num(T.probes[i].mw), num(T.probes[i].pKa), num(T.probes[i].logP), T.probes[i].basis);
  for (int i = 0; i < T.NSRC; i++) out("SRC\t%s\t%s\t%s\t%s\n", T.sources[i].id, T.sources[i].title, T.sources[i].url ? T.sources[i].url : "", T.sources[i].detail ? T.sources[i].detail : "");
  for (int i = 0; i < T.NTG; i++) {
    const TagGroup *g = &T.tgroups[i]; out("TAGGROUP\t%s\t", g->id);
    for (int j = 0; j < g->nb; j++) out("%s%d", j ? "," : "", g->basis[j]);
    out("\t"); for (int j = 0; j < g->ne; j++) out("%s%d", j ? "," : "", g->els[j]);
    out("\t"); for (int j = 0; j < g->nm; j++) out("%s%d", j ? "," : "", g->mins[j]); out("\n");
  }
  for (int i = 0; i < T.NTAG; i++) out("TAG\t%s\t%s\t%d\n", T.tags[i].id, T.tags[i].label, T.tags[i].group);
  for (int i = 0; i < T.NINFO; i++) out("INFO\t%s\t%s\n", T.info[i].table, T.info[i].line);
  for (int i = 0; i < T.NCITE; i++) out("CITE\t%s\t%s\t%s\n", T.cites[i].key, T.cites[i].src, T.cites[i].note ? T.cites[i].note : "");
  return cat;
}
