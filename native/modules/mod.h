/* Shared conveniences for Vitra modules. Each module keeps its own copy of the host pointer. */
#include "../include/vitra.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static VitraHost *H;
#define NB (*H->NB)
#define NS (*H->NS)
#define NP (*H->NP)
#define NR (*H->NR)
#define ND (*H->ND)
#define NE (*H->NE)
#define NG (*H->NG)
#define NCP (*H->NCP)
#define NT (*H->NT)
#define NM (*H->NM)
#define NEL (*H->NEL)
#define NPROBE (*H->NPROBE)
#define NEED(c, ...) need(H, c, __VA_ARGS__)
#define FAIL H->fail
#define READ H->read
#define MODULE(name_, desc_, prio_) \
  VITRA_EXPORT int vitra_module_info(VitraModuleInfo *i) { i->name = name_; i->version = VITRA_VERSION; i->description = desc_; i->abi = VITRA_ABI; i->priority = prio_; return 0; }
#define OP(name) static int name(Vessel **vs, int nv, const int *sl, const double *p, int np, double *out, int cap)
#define UNUSED_OP (void)vs; (void)nv; (void)sl; (void)p; (void)np; (void)out; (void)cap
static inline void plusv(double *a, const double *b, double f, int n) { for (int i = 0; i < n; i++) a[i] += b[i] * f; }
static inline double elMassOf(const Vessel *b) { double m = 0; for (int i = 0; i < NE; i++) m += b->el[i] * H->els[i].mw; return m; }
static inline int typeIs(const Vessel *b, const char *id) { return !strcmp(H->vtypes[(int)b->type].id, id); }
/* Surface per mmol of a metal piece (cm²/mmol): size is grain diameter, sheet thickness or wire diameter
   (cm, 0: the metal's own default); the form picks the geometry (0: the metal's default geometry). */
static inline double metalAreaPer(const ElSolid *E, double size, int form) {
  double rho = E->rho > 0 ? E->rho : 7, vol = E->mw / 1000 / rho;
  int sheet = form ? (form == VITRA_FORM_SHEET || form == VITRA_FORM_TURNINGS || form == VITRA_FORM_FLAKES) : E->sheet;
  int wire = form == VITRA_FORM_WIRE || form == VITRA_FORM_WOOL;
  double d = size > 0 ? size : E->size > 0 ? E->size : .05;
  if (form == VITRA_FORM_MOSSY || form == VITRA_FORM_SPONGE) return 2 * vol / d;   /* thin crusts and webs */
  return (sheet ? 2 : wire ? 4 : 6) * vol / d;
}
/* Surface per mmol of metal e in vessel b. */
static inline double metalAreaIn(const Vessel *b, int e) { return b->elA[e] > 0 ? b->elA[e] : metalAreaPer(&H->els[e], 0, 0); }
/* Size that sets mass transfer to the surface (cm): the grain diameter with the same surface per volume. */
static inline double metalSizeIn(const Vessel *b, int e) {
  const ElSolid *E = &H->els[e]; if (!(b->elA[e] > 0)) return E->size > 0 ? E->size : .05;
  double rho = E->rho > 0 ? E->rho : 7; return 6 * (E->mw / 1000 / rho) / b->elA[e];
}
/* Adds mmol of metal e in a given form (area per mmol a, 0: default) to b; the larger portion names the form. */
static inline void addMetal(Vessel *b, int e, double mmol, double a, int form) {
  if (!(mmol > 0)) return;
  double n0 = b->el[e] > 0 ? b->el[e] : 0, a0 = metalAreaIn(b, e), a1 = a > 0 ? a : metalAreaPer(&H->els[e], 0, 0);
  b->elA[e] = n0 > 0 ? (a0 * n0 + a1 * mmol) / (n0 + mmol) : (a > 0 ? a : 0);
  if (mmol >= n0) b->elForm[e] = form;
  b->el[e] = n0 + mmol;
}
/* Adds mmol of solid m with particle size d (cm) and form; sizes average by amount, the larger portion names the form. */
static inline void addSolid(Vessel *b, int m, double mmol, double d, int form) {
  if (!(mmol > 0)) return;
  double s0 = b->cake[m] > 0 ? b->cake[m] : 0;
  b->cake[m] = s0 + mmol;
  if (d > 0) b->size[m] = s0 > 0 && b->size[m] > 0 ? (b->size[m] * s0 + d * mmol) / b->cake[m] : d;
  if (mmol >= s0) b->form[m] = form;
}
static inline void *needService(const char *name) { void *f = H->service(name); if (!f) H->fail("Service %s is missing.", name); return f; }

/* Service signatures shared by the built-in modules (mods may replace any of them). */
typedef double (*BindingHeatFn)(const Vessel *);
typedef double (*CupCapacityFn)(const Vessel *);
/* 0.2.0.0 (thermal): a sample's physical temperature limits and the phase changes at them.
   "thermal.bounds": freezing and boiling point of the liquid (or the dry range); "thermal.clamp":
   boils water off above the boiling point, freezes ice below the freezing point, melts ice first. */
typedef void (*BoundsFn)(const Vessel *, double *lo, double *hi);
typedef void (*ClampFn)(Vessel *, int slot);
typedef void (*SolveHeatFn)(const Vessel *, double start, double capacity, double Hh, double *t, double *q);
typedef double (*PowderHFn)(int reagent, double mg);
typedef const Result *(*SettleFn)(Vessel *, double oldMass, int slot);
typedef void (*MixFn)(Vessel *, double v, const double *n, double t, const double *dye, double movedMass, int slot);
typedef void (*DoseFn)(Vessel *, int reagent, double v, double M, double t, int slot);
typedef void (*TransferFn)(Vessel *b, Vessel *d, double v, int mode, double retention, int sb, int sd);
typedef void (*AdvanceFn)(Vessel *, double seconds, double ppm, int slot);
typedef void (*SamplePointFn)(const Vessel *, double x, double path, double *o);
typedef double (*RotationFn)(const Vessel *, double path);
typedef double (*TotalTolFn)(const Vessel *);
typedef void (*SpecialDoseFn)(Vessel *, double v, double t, int slot);
enum { MODE_MIX, MODE_CLEAR, MODE_DECANT, MODE_FILTER };
#define SPF 12
#define LN10 2.302585092994046
