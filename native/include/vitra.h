/* Vitra simulation module interface, ABI 5.
 *
 * Every library in sim/ is loaded by core. A module exports:
 *   int  vitra_module_info(VitraModuleInfo *info);   required: name, version, ABI
 *   void vitra_module_init(VitraHost *host);         required: register data, operations, services, hooks
 *   void vitra_module_ready(VitraHost *host);        optional: resolve ids once every module is registered
 *
 * Built-in modules are listed in core and load first, in a fixed order. Mods load after them in
 * alphabetical order and may add data or replace operations and services by id; every replacement
 * is recorded in the module report. Errors inside an operation go through host->fail(), which
 * unwinds back to core: modules must not keep resources across a call that can fail.
 *
 * Every vessel, pump and result is a flat block of doubles with the fixed layout below, so the
 * Java bridge only copies double arrays. */
#ifndef VITRA_H
#define VITRA_H
#include <math.h>
#include <stddef.h>

#define VITRA_VERSION "0.2.0.0-indev6"
#define VITRA_ABI 5

#if defined(_WIN32)
#define VITRA_EXPORT __declspec(dllexport)
#else
#define VITRA_EXPORT __attribute__((visibility("default")))
#endif

#define NB_MAX 256  /* analytical components */
#define NS_MAX 1280  /* aqueous species */
#define NP_MAX 384  /* solid phases */
#define ND_MAX 24   /* optical dyes */
#define NE_MAX 128  /* metals and redox solids */
#define NG_MAX 32   /* gases (ABI 5: 32) */
#define NPR 5       /* extraction and chromatography markers */
#define NR_MAX 512  /* reagents */
#define NCP_MAX 128  /* redox couples */
#define NT_MAX 128   /* ABI 4: tags (e.g. nuclides) carried along with an element */
#define NTG_MAX 64   /* ABI 4: tag groups (the carrier of a set of tags) */
#define MAXNU 4

typedef struct {
  /* kin: 1 while something is still changing with time (nucleation, growth, dissolution, slow redox);
     step: seconds of the time step being run, for "time" hooks. */
  double type, cap, v, t, susp, rpm, target, air, gas, q, fizz, orgKind, orgV, orgWater, kin, step;
  double orgN[NPR];
  double n[NB_MAX];     /* totals, dissolved and solid */
  double dye[ND_MAX];
  double cake[NP_MAX];  /* solid present now (mmol of each phase); the dissolved part is n minus these */
  double el[NE_MAX];
  double gasOut[NG_MAX];
  double nuc[NP_MAX];   /* nucleation progress toward the first crystal, 0..1 */
  double size[NP_MAX];  /* mean particle diameter of each solid (cm); 0 = not yet set */
  /* ABI 4. Tags are amounts (mmol) that ride along with a carrier: a group of components and metals
     holding one element. When material moves between vessels the interface moves tags in proportion
     to the carrier. A module that changes a carrier in place (radioactive decay) adds the change to
     tagInt[group] so that it is not mistaken for material leaving the vessel. */
  double tag[NT_MAX];
  double tagInt[NTG_MAX];
  /* ABI 5. The gas above the liquid and what the eye sees. head[g] is the amount of each gas in the
     headspace (mmol); an open vessel exchanges it with the room, a closed one keeps it and builds
     pressure. closure: 0 open, 1 watch glass, 2 cork, 3 rubber stopper, 4 glass stopper, 5 septum,
     6 screw cap. The effect fields are rates over the last step, for drawing: bubble = gas leaving
     the liquid as bubbles (mL/s at room conditions), fume[g] = gas escaping to the room (mmol/s),
     steam = water evaporating (mg/s), smoke = aerosol formed above the liquid (mg/s). pHead is the
     headspace pressure (atm). */
  double head[NG_MAX];
  double closure, pHead, bubble, steam, smoke, boiling, heater;   /* heater: hot-plate power (W), 0 off */
  double fume[NG_MAX];
  double vent;              /* 1: a delivery tube leaves the closure; gas above 1 atm goes into vented[] */
  double vented[NG_MAX];    /* gas pushed into the tube since the line last carried it (mmol) */
  /* Heat of dilution still held by concentrated solute (strong acids and bases from concentrated
     stock): stored enthalpy κ·N²/V, released as the solution is diluted. N mmol, κ kJ/mol per M. */
  double hxN, hxK;
  double ice;               /* water frozen out of the solution (g); melts back before the liquid warms */
  /* 0.2.0.0 stock forms. form[] and elForm[] hold the physical form of each solid and metal as it went in
     (VITRA_FORM_*, 0: judged from the particle size); elA[] is each metal's surface per mmol (cm²/mmol,
     0: the metal's default piece size), set by the form it was weighed in. */
  double elA[NE_MAX];
  double form[NP_MAX];
  double elForm[NE_MAX];
} Vessel;
#define VSIZE ((int)(sizeof(Vessel) / sizeof(double)))
enum { ORG_NONE, ORG_OCT, ORG_TOL };

#define PLUG_MAX 100
typedef struct { double v, t, n[NB_MAX], dye[ND_MAX]; } Plug;
typedef struct {
  double from, to, d, length, rate, press, mode, target, limit, total, on, nplugs, pad[4];
  Plug plugs[PLUG_MAX];
} Pump;
#define PSIZE ((int)(sizeof(Pump) / sizeof(double)))
enum { PM_FREE, PM_BELOW, PM_ABOVE, PM_LEVEL };

typedef struct {
  double p, pk, lg, I, q, mass, iterations, residual, err, osm, ec, ideal, valid, pad[3];
  double extra[8];      /* concentrations of caller-supplied extra rows (organic phase etc.) */
  double c[NS_MAX], a[NS_MAX];
  double s[NP_MAX], si[NP_MAX], ksp[NP_MAX];
  double aqTotals[NB_MAX];
} Result;
#define RSIZE ((int)(sizeof(Result) / sizeof(double)))

typedef struct { int k[MAXNU]; double v[MAXNU]; int len; } Nu;
/* Couple and reaction terms: basis index, metal = TERM_EL + index, gas = TERM_GAS + index. */
#define TERM_EL 1000
#define TERM_GAS 2000

typedef struct { const char *id, *label; int z; double lambda; int trace; /* ABI 3: amounts down to single atoms are kept */ } Basis;
typedef struct { const char *id, *label; Nu nu; double logK, dh, lambda; int z; int water; } Species;
typedef struct {
  const char *id, *label, *color; Nu nu; double logK, mw, dh, oh;
  int hasPoints; double points[11]; int ions; int shift; int hasBulkH; double bulkH;
  /* kinetics and physical data (0 = estimate from the rest) */
  int phantom;        /* undissolved powder of a reagent with no solubility data: never in equilibrium */
  double shiftN;      /* how many times the shift species is formed per formula (default 1) */
  double rho;         /* crystal density, g/cm³ */
  double gamma;       /* crystal–solution interfacial tension, J/m² (0: Mersmann estimate) */
  double kSurf, eaSurf;   /* surface integration rate constant, cm/s at 25 °C, and activation energy kJ/mol */
  double kAcid, eaAcid;   /* acid attack: flux = kAcid·[H⁺] (cm/s at 25 °C), activation energy kJ/mol */
  double size0;       /* particle diameter of the weighed powder, cm */
} Mineral;
/* 0.2.0.0: physical forms of a solid stock (Vessel.form, Vessel.elForm). Sheets (ribbon, foil) and turnings
   take their area from thickness, wire and wool from diameter, everything else from grain diameter. */
enum { VITRA_FORM_AUTO, VITRA_FORM_POWDER, VITRA_FORM_CRYSTALS, VITRA_FORM_GRANULES, VITRA_FORM_PELLETS, VITRA_FORM_FLAKES,
       VITRA_FORM_LUMPS, VITRA_FORM_CUBES, VITRA_FORM_BEADS, VITRA_FORM_SHEET, VITRA_FORM_WIRE, VITRA_FORM_TURNINGS,
       VITRA_FORM_SHOT, VITRA_FORM_MOSSY, VITRA_FORM_WOOL, VITRA_FORM_SPONGE, VITRA_FORM_CHIPS, VITRA_FORM_LIQUID, VITRA_FORM_COUNT };
typedef struct {
  const char *id, *name, *formula, *group, *hue; Nu n; double mw, max; int powder;
  int metal, dye, phase; int hasSolutionH; double solutionH;
  double size;        /* powder particle diameter, cm (0: the solid's default) */
} Reagent;
typedef struct { const char *id; double pKa, acid, base; } Dye;
typedef struct { const char *key, *name, *formula; double mw, pKa, logP, band, ext, max, K, S; int basis; } Probe;
typedef struct {
  const char *id, *name, *label, *color; double mw, eta, passLo, passHi; int particulate;
  double rho;         /* g/cm³ */
  double size;        /* thickness (sheet) or diameter (grains), cm */
  int sheet;          /* 1: ribbon or foil, area from thickness */
  double kH, eaH;     /* hydrogen evolution: flux = kH·[H⁺], cm/s at 25 °C, activation energy kJ/mol */
  /* ABI 3 */
  double kW;          /* direct reaction with water: electron-mmol/cm²/s at 25 °C (alkali metals etc.) */
  int oxPassive;      /* an oxide film stops attack by oxidizing couples (Cr, Al in HNO₃) */
  int trace;          /* amounts down to single atoms are kept */
} ElSolid;
typedef struct {
  const char *id; int n; double E, h; Nu ox, red;
  int oxOnly, redOnly, metalsOnly; double minPH, maxPH, revMinPH;
} Couple;
typedef struct { const char *id, *name; double caps[8]; int ncaps; double area; } VType;
typedef struct { const char *id, *name; double lo, hi, step, e; double fixed[8]; int nfixed; } Meter;
typedef struct { const char *id; double E; int z; double mw; int basis; } Electrode;
typedef struct { const char *id, *label; } Gas;

/* Caller-supplied extra species for one equilibrium solve (for example an organic phase). */
typedef struct { Nu nu; double K; int z; double lambda; double nuScale; } ExtraRow;

/* Literature sources and the values that cite them. Keys: "mineral:ID", "species:ID", "reagent:ID",
   "couple:ID", "metal:ID", "rate:NAME". note says what was taken from the source. */
typedef struct { const char *id, *title, *url, *detail; } Source;
/* ABI 4: a tag group names the components (basis indices), metals (ElSolid indices) and solids (mineral
   indices, by their amount in cake[]) that carry it. */
typedef struct { const char *id; int nb, ne, nm; int basis[4], els[4], mins[4]; } TagGroup;
typedef struct { const char *id, *label; int group; } Tag;
typedef struct { const char *key, *src, *note; } Cite;
/* Named rate laws (parameters as documented by the module that reads them). */
typedef struct { const char *id; double p[8]; int np; } RateLaw;

/* Operations callable from the front end. Arguments: vessels (or pumps) in vs, their front-end
   slots in slots (-1 for scratch vessels), numeric parameters in p. Return the output length. */
typedef int (*VitraOp)(Vessel **vs, int nv, const int *slots, const double *p, int np, double *out, int outCap);
typedef void (*VitraHook)(Vessel *b, int slot);

typedef struct { const char *name, *version, *description; int abi, priority; } VitraModuleInfo;

typedef struct VitraHost VitraHost;
struct VitraHost {
  int abi;
  const char *version;
  /* tables (owned by core; stable addresses) */
  Basis *basis; int *NB;
  Species *spc; int *NS;
  Mineral *mins; int *NP;
  Reagent *rg; int *NR;
  Dye *dyes; int *ND;
  Probe *probes; int *NPROBE;
  ElSolid *els; int *NE;
  Gas *gases; int *NG;
  Couple *cps; int *NCP;
  VType *vtypes; int *NT;
  Meter *meters; int *NM;
  Electrode *electrodes; int *NEL;
  /* registration: an existing id is replaced and the replacement is reported */
  int (*addBasis)(const char *id, const char *label, int z, double lambda);
  int (*addSpecies)(const char *id, const char *label, Nu nu, double logK, double dh, double lambda);
  Mineral *(*addMineral)(const char *id, const char *label, Nu nu, double logK, double mw, const char *color, double dh, double oh);
  Reagent *(*addReagent)(const char *id, const char *name, const char *formula, const char *group, Nu n, double mw, int powder, const char *hue, double max);
  int (*addDye)(const char *id, double pKa, double acid, double base);
  int (*addProbe)(const Probe *p);
  int (*addElSolid)(const ElSolid *e);
  int (*addGas)(const char *id, const char *label);
  int (*addCouple)(const Couple *c);
  int (*addVType)(const VType *t);
  int (*addMeter)(const Meter *m);
  int (*addElectrode)(const char *id, double E, int z, double mw);
  /* lookups (-1 when absent) */
  int (*basisIndex)(const char *id);
  int (*speciesIndex)(const char *id);
  int (*mineralIndex)(const char *id);
  int (*reagentIndex)(const char *id);
  int (*dyeIndex)(const char *id);
  int (*elIndex)(const char *id);
  int (*gasIndex)(const char *id);
  int (*vtypeIndex)(const char *id);
  int (*meterIndex)(const char *id);
  Nu (*nu)(const char *spec);   /* "Cu:1 SO4:1", couple terms "m:Zn:1", "g:H2:1" */
  /* behaviour */
  void (*addOp)(const char *name, VitraOp op);
  void (*provide)(const char *name, void *fn);
  void *(*service)(const char *name);
  void (*addHook)(const char *kind, VitraHook hook);   /* "phase", "settle", "time" (b->step seconds) */
  void (*runHooks)(const char *kind, Vessel *b, int slot);
  /* kernel */
  void (*fail)(const char *fmt, ...);
  double (*oknum)(double x, double lo, double hi, const char *tag);
  void (*fmtnum)(char *out, double x, int d);
  void (*note)(int slot, const char *text);
  double (*waterPK)(double t);
  double (*logGamma)(double I, double t);
  double (*speciesK)(int s, double t);
  void (*equilibrium)(const double *n, double v, double t, int ideal, const ExtraRow *extra, int nextra, Result *R);
  void (*evaluate)(const Vessel *b, int ideal, Result *R);
  const Result *(*read)(const Vessel *b);
  void (*clean)(Vessel *b);
  void (*fresh)(Vessel *b, int type, double cap);
  double (*space)(const Vessel *b);
  void (*reserve)(const Vessel *b, double v);
  void (*log)(const char *fmt, ...);
  /* Run fn(ctx); returns 0 on success or 1 if it called fail(). The failure message is discarded. */
  int (*attempt)(void (*fn)(void *ctx), void *ctx);
  /* ABI 2: time-dependent chemistry and references */
  /* Aqueous speciation only: no solid forms, supersaturation is allowed and reported in si. */
  void (*speciate)(const double *n, double v, double t, int ideal, const ExtraRow *extra, int nextra, Result *R);
  /* Where the vessel is heading: full equilibrium of its totals (read() is the state now). */
  const Result *(*target)(const Vessel *b);
  int (*addSource)(const char *id, const char *title, const char *url, const char *detail);
  void (*cite)(const char *key, const char *src, const char *note);
  const RateLaw *(*addRate)(const char *id, const double *p, int np);
  const RateLaw *(*rate)(const char *id);
  double (*diffusion)(int basis, double t);   /* cm²/s, from the limiting conductivity (Nernst–Einstein) */
  Source *sources; int *NSRC;
  Cite *cites; int *NCITE;
  /* ABI 3: free-form reference tables for the UI ("element" rows etc.). The line is tab separated and is
     written to the catalog as INFO<tab>table<tab>line. */
  void (*addInfo)(const char *table, const char *line);
  /* ABI 4: tags */
  int (*addTagGroup)(const char *id, const int *basis, int nb, const int *els, int ne, const int *mins, int nm);
  int (*addTag)(const char *id, const char *label, int group);
  TagGroup *tagGroups; int *NTG; Tag *tags; int *NTAG;
};

#define need(H, c, ...) do { if (!(c)) (H)->fail(__VA_ARGS__); } while (0)
static inline double vclamp(double x, double l, double h) { return x < l ? l : x > h ? h : x; }
static inline double cval(const Result *r, int s) { return s < 0 || isnan(r->c[s]) ? 0 : r->c[s]; }
#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif
#ifndef M_SQRT2
#define M_SQRT2 1.41421356237309504880
#endif
#endif
