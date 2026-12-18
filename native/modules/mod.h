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
