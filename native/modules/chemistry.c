/* chemistry: the base database. Components, aqueous species, solid phases, indicators, markers and
 * the reagent shelf. Entries and their order follow Vitra 0.0.8.1. Constants: log10 formation
 * constants from the free-ion basis, enthalpies in kJ/mol, limiting conductivities in S cm²/mol.
 * Heat data live in thermal, metals and redox couples in redox, glassware in equipment. */
#include "mod.h"
MODULE("chemistry", "Components, species, solid phases and the reagent shelf", 0)

static int B_H, B_C;
static int B(const char *id) { int i = H->basisIndex(id); if (i < 0) H->fail("Unknown component %s.", id); return i; }
static Nu NU(const char *s) { return H->nu(s); }
static Nu NUE(void) { Nu n = {{0}, {0}, 0}; return n; }
static Nu nu1(int k, double v) { Nu n = {{k}, {v}, 1}; return n; }
static Nu nu2(int k, double v, int k2, double v2) { Nu n = {{k, k2}, {v, v2}, 2}; return n; }
static const char *SUB[] = {"₀", "₁", "₂", "₃", "₄", "₅", "₆", "₇", "₈", "₉"};
static const char *SUPD[] = {"⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"};
static void subs(char *o, int n) { char t[16]; snprintf(t, sizeof t, "%d", n); o[0] = 0; for (char *c = t; *c; c++) strcat(o, SUB[*c - '0']); }
static void sups(char *o, int z) { o[0] = 0; if (!z) return; if (abs(z) > 1) strcat(o, SUPD[abs(z)]); strcat(o, z > 0 ? "⁺" : "⁻"); }
/* m.replace('3','') for Fe3 -> Fe */
static void metalName(char *o, const char *m) { strcpy(o, m); char *p = strchr(o, '3'); if (p) memmove(p, p + 1, strlen(p)); }
static int speciesIndex(const char *id) { return H->speciesIndex(id); }
static int mineralIndex(const char *id) { return H->mineralIndex(id); }
static int reagentIndex(const char *id) { return H->reagentIndex(id); }
static void species(const char *id, const char *label, Nu nu, double logK, double dh, double lambda) { H->addSpecies(id, label, nu, logK, dh, lambda); }
static int addBasis(const char *id, const char *label, int z, double lambda) { return H->addBasis(id, label, z, lambda); }
typedef struct { const char *id, *name; double pKa, dh, l; } AcidRow;
static void acid(const char *key, const AcidRow *rows, int n) {
  double k = 0, h = 0; int kb = B(key);
  for (int i = 0; i < n; i++) { k += rows[i].pKa; h += rows[i].dh; species(rows[i].id, rows[i].name, nu2(kb, 1, B_H, i + 1), k, h, rows[i].l); }
}
static void ligand(const char *m, const char *l, const char *tag, const double *logs, int n, const double *hs, int nh) {
  int OH = !strcmp(l, "OH"), km = B(m), kl = OH ? B_H : B(l);
  for (int i = 0; i < n; i++) {
    int count = i + 1, z = H->basis[km].z + count * (OH ? -1 : H->basis[kl].z);
    char id[64], lab[128], mn[16], sb[32], sp[16];
    snprintf(id, sizeof id, "%s%s%d", m, l, count); metalName(mn, m); subs(sb, count); sups(sp, z);
    if (count > 1) snprintf(lab, sizeof lab, "%s(%s)%s%s", mn, tag, sb, sp); else snprintf(lab, sizeof lab, "%s%s%s", mn, tag, sp);
    species(id, lab, nu2(km, 1, kl, OH ? -count : count), logs[i], i < nh ? hs[i] : 0, NAN);
  }
}
#define LIG(m, l, tag, ...) do { static const double ks_[] = {__VA_ARGS__}; ligand(m, l, tag, ks_, sizeof ks_ / sizeof *ks_, NULL, 0); } while (0)
#define LIGH(m, l, tag, KS, HS) do { static const double ks_[] = KS, hs_[] = HS; ligand(m, l, tag, ks_, sizeof ks_ / sizeof *ks_, hs_, sizeof hs_ / sizeof *hs_); } while (0)
#define A_(...) {__VA_ARGS__}
static Mineral *solid(const char *id, const char *label, Nu nu, double logK, double mw, const char *color, double dh, double oh) { return H->addMineral(id, label, nu, logK, mw, color, dh, oh); }
static void hydrox(const char *m, int n, double logK, double mw, const char *color, double dh) {
  char id[32], lab[64], mn[16], sb[16];
  snprintf(id, sizeof id, "%sHyd", m); metalName(mn, m); subs(sb, n); snprintf(lab, sizeof lab, "%s(OH)%s", mn, sb);
  solid(id, lab, nu2(B(m), 1, B_H, -n), logK, mw, color, dh, n);
}
static void curve(const char *id, const char *label, Nu nu, double mw, const double *pts) {
  Mineral *m = solid(id, label, nu, 0, mw, NULL, 0, 0); m->hasPoints = 1; memcpy(m->points, pts, sizeof m->points);
}
static Reagent *reagent(const char *id, const char *name, const char *formula, const char *g, Nu n, double mw, int powder, const char *hue, double max) {
  return H->addReagent(id, name, formula, g, n, mw, powder, hue, max);
}
static void fmtnum(char *o, double x, int d) { H->fmtnum(o, x, d); }

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  int probeBasis[NPR];
  /* --- analytical components --- */
  static const struct { const char *id, *label; int z; double l; } B0[] = {
    {"Tol", "Toluene", 0, 0}, {"Fru", "Fructose", 0, 0}, {"Et", "Ethanol", 0, 0},
    {"H", "H⁺", 1, 349.65}, {"Na", "Na⁺", 1, 50.1}, {"K", "K⁺", 1, 73.5}, {"Li", "Li⁺", 1, 38.7},
    {"Ca", "Ca²⁺", 2, 119}, {"Mg", "Mg²⁺", 2, 106.1}, {"Sr", "Sr²⁺", 2, 119}, {"Ba", "Ba²⁺", 2, 127.2},
    {"Cu", "Cu²⁺", 2, 107}, {"Ag", "Ag⁺", 1, 61.9}, {"Zn", "Zn²⁺", 2, 105.6}, {"Al", "Al³⁺", 3, 189},
    {"Fe", "Fe²⁺", 2, 108}, {"Fe3", "Fe³⁺", 3, 204}, {"Mn", "Mn²⁺", 2, 107},
    {"Cl", "Cl⁻", -1, 76.35}, {"Br", "Br⁻", -1, 78.1}, {"I", "I⁻", -1, 76.8}, {"NO3", "NO₃⁻", -1, 71.45},
    {"SO4", "SO₄²⁻", -2, 160}, {"C", "CO₃²⁻", -2, 138.6}, {"N", "NH₃", 0, 0}, {"P", "PO₄³⁻", -3, 207},
    {"Ac", "CH₃COO⁻", -1, 40.9}, {"Cit", "Cit³⁻", -3, 210}, {"Lac", "Lac⁻", -1, 38.8},
    {"Fm", "HCOO⁻", -1, 54.6}, {"B", "B(OH)₄⁻", -1, 44}, {"Tart", "Tar²⁻", -2, 109},
    {"SCN", "SCN⁻", -1, 66}, {"Glc", "Glucose", 0, 0}, {"Suc", "Sucrose", 0, 0}, {"Urea", "Urea", 0, 0},
    {"Gly", "Gly⁻", -1, 40}, {"Ox", "C₂O₄²⁻", -2, 148}};
  for (size_t i = 0; i < sizeof B0 / sizeof *B0; i++) addBasis(B0[i].id, B0[i].label, B0[i].z, B0[i].l);
  B_H = B("H"); B_C = B("C");
  for (int i = 0; i < NB; i++) species(H->basis[i].id, H->basis[i].label, nu1(i, 1), 0, 0, H->basis[i].lambda);
  species("OH", "OH⁻", nu1(B_H, -1), -14, 55.91, 198.5);
  { AcidRow r[] = {{"HC", "HCO₃⁻", 10.329, -14.9, 44.5}, {"CO2", "CO₂*", 6.352, -9.11, NAN}}; acid("C", r, 2); }
  { AcidRow r[] = {{"HP", "HPO₄²⁻", 12.346, -14.77, 114}, {"H2P", "H₂PO₄⁻", 7.207, -4.14, 33}, {"H3P", "H₃PO₄", 2.148, 8, NAN}}; acid("P", r, 3); }
  { AcidRow r[] = {{"HSO4", "HSO₄⁻", 1.988, 16.11, 50}}; acid("SO4", r, 1); }
  { AcidRow r[] = {{"NH4", "NH₄⁺", 9.252, -52.22, 73.5}}; acid("N", r, 1); }
  { AcidRow r[] = {{"HAc", "CH₃COOH", 4.756, .4, NAN}}; acid("Ac", r, 1); }
  { AcidRow r[] = {{"HCit", "HCit²⁻", 6.4, 0, NAN}, {"H2Cit", "H₂Cit⁻", 4.76, 0, NAN}, {"H3Cit", "H₃Cit", 3.13, 0, NAN}}; acid("Cit", r, 3); }
  { AcidRow r[] = {{"HLac", "Lactic acid", 3.86, 0, NAN}}; acid("Lac", r, 1); }
  { AcidRow r[] = {{"HTart", "HTar⁻", 4.34, 0, NAN}, {"H2Tart", "Tartaric acid", 3.04, 0, NAN}}; acid("Tart", r, 2); }
  { AcidRow r[] = {{"HFm", "HCOOH", 3.75, 0, NAN}}; acid("Fm", r, 1); }
  { AcidRow r[] = {{"HB", "B(OH)₃", 9.24, -13.49, NAN}}; acid("B", r, 1); }
  { AcidRow r[] = {{"HGly", "Glycine", 9.6, 0, NAN}, {"H2Gly", "GlyH⁺", 2.34, 0, NAN}}; acid("Gly", r, 2); }
  { AcidRow r[] = {{"HOx", "HC₂O₄⁻", 4.27, 0, NAN}, {"H2Ox", "H₂C₂O₄", 1.25, 0, NAN}}; acid("Ox", r, 2); }
  /* 0.2.0.0: glycerol, a neutral fully water-miscible solute. With borate it forms the 1:1 and 1:2
     esters B(OH)₂(C₃H₆O₃)⁻ and B(C₃H₆O₃)₂⁻, which is why boric acid can be titrated in excess glycerol
     (apparent pKa near 7 instead of 9.24). Constants are estimates by analogy with the 1,2-diols
     (log K₁ ≈ 1.8–2.3 for B(OH)₄⁻ + diol at I = 0.5 M, IUPAC compilation); glycerol binds a little less. */
  { int kG = addBasis("Glyc", "Glycerol", 0, 0); species("Glyc", "Glycerol", nu1(kG, 1), 0, 0, 0);
    species("BGlyc", "B(OH)₂(C₃H₆O₃)⁻", nu2(B("B"), 1, kG, 1), 1.5, 0, NAN);
    species("BGlyc2", "B(C₃H₆O₃)₂⁻", nu2(B("B"), 1, kG, 2), 2.3, 0, NAN);
    H->cite("species:BGlyc", "vitra-model", "Borate–glycerol 1:1 ester, log K ≈ 1.5 (estimate by analogy with 1,2-diols; Dawber et al. 1982, J. Chem. Soc. Faraday Trans. 1, 78, 2521)");
    H->cite("species:BGlyc2", "vitra-model", "Borate–glycerol 1:2 ester, log β₂ ≈ 2.3 (estimate; 1:1 and 1:2 complexes shown by ¹¹B NMR, J. Chem. Soc. Faraday Trans. 1, 82, 3407 (1986))"); }
  /* hydroxo complexes */
  LIG("Cu", "OH", "OH", -7.95, -13.68, -26.9, -39.6);
  LIG("Ca", "OH", "OH", -12.78);
  LIGH("Mg", "OH", "OH", A_(-11.44), A_(66.75));
  LIGH("Fe", "OH", "OH", A_(-9.5), A_(55.23));
  LIGH("Fe3", "OH", "OH", A_(-2.19, -5.67, -12.56, -21.6), A_(43.51, 71.55, 103.76, 133.47));
  LIGH("Zn", "OH", "OH", A_(-8.96, -16.9, -28.4, -41.2), A_(56.07));
  LIGH("Al", "OH", "OH", A_(-5, -10.1, -16.9, -22.7), A_(48.08, 112.55, 166.9, 176.99));
  LIG("Mn", "OH", "OH", -10.59); LIG("Sr", "OH", "OH", -13.29); LIG("Ba", "OH", "OH", -13.47);
  LIG("Cu", "N", "NH₃", 4.04, 7.47, 10.27, 11.75); LIG("Ag", "N", "NH₃", 3.31, 7.22); LIG("Zn", "N", "NH₃", 2.21, 4.5, 6.86, 8.89);
  LIG("Cu", "Cl", "Cl", .4); LIG("Fe3", "Cl", "Cl", 1.48, 2.13); LIG("Zn", "Cl", "Cl", .43, .61, .5, .2); LIG("Ag", "Cl", "Cl", 3.3, 5.25);
  {
    static const struct { const char *m; double k, h; } S[] = {{"Na", .7, 4.69}, {"K", .85, 9.41}, {"Ca", 2.3, 6.9}, {"Mg", 2.37, 19.04}, {"Fe", 2.25, 13.51},
      {"Cu", 2.31, 5.1}, {"Zn", 2.37, 5.69}, {"Mn", 2.25, 0}, {"Sr", 2.29, 0}, {"Ba", 2.7, 0}};
    for (size_t i = 0; i < sizeof S / sizeof *S; i++) ligand(S[i].m, "SO4", "SO₄", &S[i].k, 1, &S[i].h, 1);
  }
  LIGH("Fe3", "SO4", "SO₄", A_(4.04, 5.38), A_(16.36, 19.25));
  LIGH("Al", "SO4", "SO₄", A_(3.5, 5), A_(9.58, 13.01));
  LIG("Ca", "Ac", "Ac", 1.18); LIG("Mg", "Ac", "Ac", 1.27); LIG("Cu", "Ac", "Ac", 2.22, 3.63); LIG("Fe", "Ac", "Ac", 1.4); LIG("Zn", "Ac", "Ac", 1.57);
  {
    static const struct { const char *m; double k, h; } S[] = {{"Ca", 3.224, 14.83}, {"Mg", 2.98, 11.35}, {"Na", 1.27, 37.28}, {"Fe", 4.38, 0}, {"Zn", 5.3, 0}, {"Cu", 6.73, 0}};
    for (size_t i = 0; i < sizeof S / sizeof *S; i++) ligand(S[i].m, "C", "CO₃", &S[i].k, 1, &S[i].h, 1);
  }
  {
    static const struct { const char *m; double k, h; } S[] = {{"Ca", 11.435, -3.64}, {"Mg", 11.399, -11.6}, {"Na", 10.079, -14.9}};
    for (size_t i = 0; i < 3; i++) {
      char id[16], lab[48], sp[16]; int km = B(S[i].m);
      snprintf(id, sizeof id, "%sHC", S[i].m); sups(sp, H->basis[km].z - 1); snprintf(lab, sizeof lab, "%sHCO₃%s", S[i].m, sp);
      Nu n = {{km, B_H, B_C}, {1, 1, 1}, 3};
      species(id, lab, n, S[i].k, S[i].h, NAN);
    }
  }
  {
    static const struct { const char *m; double a, b, c; } S[] = {{"Ca", 6.459, 2.739, 1.408}, {"Mg", 6.589, 2.87, 1.513}};
    int kP = B("P");
    for (int i = 0; i < 2; i++) {
      int km = B(S[i].m); char id[16], lab[48];
      snprintf(id, sizeof id, "%sP", S[i].m); snprintf(lab, sizeof lab, "%sPO₄⁻", S[i].m); species(id, lab, nu2(km, 1, kP, 1), S[i].a, 0, NAN);
      Nu n1 = {{km, kP, B_H}, {1, 1, 1}, 3}, n2 = {{km, kP, B_H}, {1, 1, 2}, 3};
      snprintf(id, sizeof id, "%sHP", S[i].m); snprintf(lab, sizeof lab, "%sHPO₄", S[i].m); species(id, lab, n1, S[i].b + 12.346, 0, NAN);
      snprintf(id, sizeof id, "%sH2P", S[i].m); snprintf(lab, sizeof lab, "%sH₂PO₄⁺", S[i].m); species(id, lab, n2, S[i].c + 19.553, 0, NAN);
    }
  }
  species("FeSCN", "FeSCN²⁺", NU("Fe3:1 SCN:1"), 2.95, 0, NAN);
  /* --- 0.0.8 expansion: heavy metals, chromium, redox titrants, sulfide, fluoride, chelators --- */
  {
    static const struct { const char *id, *label; int z; double l; } X[] = {{"Pb", "Pb²⁺", 2, 139.5}, {"Ni", "Ni²⁺", 2, 108}, {"Co", "Co²⁺", 2, 110}, {"Cr", "Cr³⁺", 3, 201},
      {"Cr6", "CrO₄²⁻", -2, 170}, {"MnO4", "MnO₄⁻", -1, 61.3}, {"I2", "I₂", 0, 0}, {"IO3", "IO₃⁻", -1, 40.5}, {"S2O3", "S₂O₃²⁻", -2, 170},
      {"S4O6", "S₄O₆²⁻", -2, 165}, {"H2O2", "H₂O₂", 0, 0}, {"S", "S²⁻", -2, 160}, {"F", "F⁻", -1, 55.4}, {"EDTA", "Y⁴⁻ (EDTA)", -4, 140}, {"EBT", "In³⁻ (EBT)", -3, 90}};
    for (size_t i = 0; i < sizeof X / sizeof *X; i++) { int k = H->addBasis(X[i].id, X[i].label, X[i].z, X[i].l); species(X[i].id, X[i].label, nu1(k, 1), 0, 0, X[i].l); }
  }
  { AcidRow r[] = {{"HS", "HS⁻", 12.918, -49.4, 65}, {"H2S", "H₂S", 7.02, -22.2, NAN}}; acid("S", r, 2); }
  { AcidRow r[] = {{"HF", "HF", 3.17, 13.3, NAN}}; acid("F", r, 1); }
  { AcidRow r[] = {{"HEDTA", "HY³⁻", 10.17, -23.2, NAN}, {"H2EDTA", "H₂Y²⁻", 6.11, -18, NAN}, {"H3EDTA", "H₃Y⁻", 2.69, 0, NAN}, {"H4EDTA", "H₄Y", 2, 0, NAN}}; acid("EDTA", r, 4); }
  { AcidRow r[] = {{"HEBT", "HIn²⁻ (EBT)", 11.6, 0, NAN}, {"H2EBT", "H₂In⁻ (EBT)", 6.3, 0, NAN}}; acid("EBT", r, 2); }
  { AcidRow r[] = {{"HCr6", "HCrO₄⁻", 6.51, 2.9, NAN}}; acid("Cr6", r, 1); }
  { AcidRow r[] = {{"HIO3", "HIO₃", .79, 0, NAN}}; acid("IO3", r, 1); }
  { AcidRow r[] = {{"HS2O3", "HS₂O₃⁻", 1.6, 0, NAN}}; acid("S2O3", r, 1); }
  species("Cr2O7", "Cr₂O₇²⁻", NU("Cr6:2 H:2"), 14.56, -15, NAN);
  species("I3", "I₃⁻", NU("I2:1 I:1"), 2.87, -17, NAN);
  species("HO2", "HO₂⁻", NU("H2O2:1 H:-1"), -11.65, 34, NAN);
  LIG("Pb", "OH", "OH", -7.71, -17.12, -28.06); LIG("Ni", "OH", "OH", -9.86, -19, -30);
  LIG("Co", "OH", "OH", -9.65, -18.8, -31.5); LIG("Cr", "OH", "OH", -3.57, -9.84, -16.19, -27.65);
  LIG("Ni", "N", "NH₃", 2.8, 5.04, 6.77, 7.96, 8.71, 8.74); LIG("Co", "N", "NH₃", 2.11, 3.74, 4.79, 5.55, 5.73, 5.11);
  LIG("Pb", "Cl", "Cl", 1.6, 1.8, 1.7); LIG("Ni", "Cl", "Cl", .4); LIG("Co", "Cl", "Cl", .54);
  LIG("Pb", "SO4", "SO₄", 2.75); LIG("Ni", "SO4", "SO₄", 2.3); LIG("Co", "SO4", "SO₄", 2.36);
  LIG("Pb", "Ac", "Ac", 2.52, 4);
  LIG("Ag", "S2O3", "S₂O₃", 8.82, 13.46);
  LIG("Al", "F", "F", 6.11, 11.12, 15, 17.74); LIG("Fe3", "F", "F", 5.28, 9.3, 12.06); LIG("Mg", "F", "F", 1.82); LIG("Ca", "F", "F", .94);
  {
    static const struct { const char *m; double k; } E[] = {{"Ca", 10.65}, {"Mg", 8.79}, {"Sr", 8.73}, {"Ba", 7.86}, {"Mn", 13.89}, {"Fe", 14.3}, {"Fe3", 25.1},
      {"Co", 16.45}, {"Ni", 18.4}, {"Cu", 18.78}, {"Zn", 16.5}, {"Pb", 18}, {"Al", 16.4}};
    for (size_t i = 0; i < sizeof E / sizeof *E; i++) {
      int km = B(E[i].m); char id[24], lab[48], mn[16], sp[16];
      snprintf(id, sizeof id, "%sEDTA", E[i].m); metalName(mn, E[i].m); sups(sp, H->basis[km].z - 4);
      snprintf(lab, sizeof lab, "%sY%s", mn, sp);
      species(id, lab, nu2(km, 1, B("EDTA"), 1), E[i].k, 0, NAN);
    }
  }
  species("MgEBT", "MgIn⁻ (EBT)", NU("Mg:1 EBT:1"), 7, 0, NAN);
  species("CaEBT", "CaIn⁻ (EBT)", NU("Ca:1 EBT:1"), 5.4, 0, NAN);

  /* --- solid phases --- */
  hydrox("Cu", 2, -19.658, 97.56, "#48c5ff", 0); hydrox("Ca", 2, -5.26, 74.09, NULL, 0); hydrox("Mg", 2, -11.25, 58.32, NULL, 0);
  hydrox("Fe", 2, -16.31, 89.86, "#87ad94", 0); hydrox("Zn", 2, -16.52, 99.39, NULL, 0); hydrox("Mn", 2, -12.8, 88.95, "#f0d9c9", 0);
  solid("AlHyd", "Al(OH)₃", NU("Al:1 H:-3"), 10.8, 78, NULL, -110.88, 0);
  solid("Fe3Hyd", "Fe(OH)₃", NU("Fe3:1 H:-3"), 4.89, 106.87, "#bd6238", 0, 0);
  solid("AgO", "Ag₂O", NU("Ag:2 H:-2"), -15.42, 231.74, "#6e4832", 0, 2);
  {
    static const struct { const char *m; double k, mw; const char *col; double h; } C[] = {{"Ca", -8.48, 100.087, NULL, -9.61}, {"Mg", -5.17, 84.31, NULL, 0},
      {"Cu", -9.6, 123.55, "#46cfa9", 0}, {"Sr", -9.27, 147.63, NULL, 0}, {"Fe", -10.89, 115.85, "#aebf95", 0}, {"Zn", -10, 125.39, NULL, 0},
      {"Ba", -8.562, 197.34, NULL, 0}, {"Mn", -11.13, 114.95, "#efb1ad", 0}};
    for (size_t i = 0; i < sizeof C / sizeof *C; i++) {
      char id[16], lab[32]; snprintf(id, sizeof id, "%sC", C[i].m); snprintf(lab, sizeof lab, "%sCO₃", C[i].m);
      solid(id, lab, nu2(B(C[i].m), 1, B_C, 1), C[i].k, C[i].mw, C[i].col, C[i].h, 0);
    }
  }
  solid("AgC", "Ag₂CO₃", NU("Ag:2 C:1"), -11.07, 275.75, "#ffe585", 0, 0);
  solid("AgCl", "AgCl", NU("Ag:1 Cl:1"), -9.752, 143.32, NULL, 65.5, 0);
  solid("AgBr", "AgBr", NU("Ag:1 Br:1"), -12.27, 187.77, "#fff1bd", 0, 0);
  solid("AgI", "AgI", NU("Ag:1 I:1"), -16.08, 234.77, "#ffe049", 0, 0);
  solid("AgSCN", "AgSCN", NU("Ag:1 SCN:1"), -11.98, 165.95, NULL, 0, 0);
  solid("AgS", "Ag₂SO₄", NU("Ag:2 SO4:1"), -4.92, 311.8, NULL, 0, 0);
  solid("Gypsum", "CaSO₄·2H₂O", NU("Ca:1 SO4:1"), -4.58, 172.17, NULL, -.456, 0);
  solid("Barite", "BaSO₄", NU("Ba:1 SO4:1"), -9.97, 233.39, NULL, 26.57, 0);
  solid("Celestite", "SrSO₄", NU("Sr:1 SO4:1"), -6.63, 183.68, NULL, -4.34, 0);
  solid("CaOx", "CaC₂O₄·H₂O", NU("Ca:1 Ox:1"), -8.64, 146.11, NULL, 0, 0);
  solid("AgP", "Ag₃PO₄", NU("Ag:3 P:1"), -16.05, 418.58, "#ffe658", 0, 0);
  {
    static const struct { const char *m; double k, mw; const char *col; } P[] = {{"Ca", -32.68, 310.18, NULL}, {"Mg", -23.98, 262.86, NULL}, {"Cu", -36.85, 380.58, "#63d7ee"}, {"Zn", -32.04, 386.08, NULL}};
    for (int i = 0; i < 4; i++) {
      char id[24], lab[32]; snprintf(id, sizeof id, "%sPsolid", P[i].m); snprintf(lab, sizeof lab, "%s₃(PO₄)₂", P[i].m);
      solid(id, lab, nu2(B(P[i].m), 3, B("P"), 2), P[i].k, P[i].mw, P[i].col, 0, 0);
    }
  }
  solid("AlP", "AlPO₄", NU("Al:1 P:1"), -20, 121.95, NULL, 0, 0);
  solid("FeP", "FePO₄", NU("Fe3:1 P:1"), -21.95, 150.82, "#f8e69c", 0, 0);
  solid("Struvite", "MgNH₄PO₄·6H₂O", NU("Mg:1 N:1 H:1 P:1"), -13.26 - 9.252, 245.41, NULL, 0, 0);
  hydrox("Pb", 2, -19.85, 241.21, NULL, 0); hydrox("Ni", 2, -17.2, 92.71, "#7fbf7a", 0);
  hydrox("Co", 2, -15.7, 92.95, "#d98a9a", 0); hydrox("Cr", 3, -32.24, 103.02, "#6f8f6a", 0);
  {
    static const struct { const char *id, *label, *nu; double k, mw; const char *col; double dh; } X[] = {
      {"PbCl2", "PbCl₂", "Pb:1 Cl:2", -4.78, 278.1, NULL, 26}, {"PbBr2", "PbBr₂", "Pb:1 Br:2", -5.3, 367, NULL, 0},
      {"PbI2", "PbI₂", "Pb:1 I:2", -8.1, 461, "#ffd629", 46}, {"PbSO4", "PbSO₄", "Pb:1 SO4:1", -7.79, 303.26, NULL, 0},
      {"PbCO3", "PbCO₃", "Pb:1 C:1", -13.13, 267.21, NULL, 0}, {"PbCrO4", "PbCrO₄", "Pb:1 Cr6:1", -12.6, 323.19, "#ffcf1a", 0},
      {"BaCrO4", "BaCrO₄", "Ba:1 Cr6:1", -9.67, 253.32, "#fff06a", 0}, {"AgCrO4", "Ag₂CrO₄", "Ag:2 Cr6:1", -11.92, 331.73, "#a83c25", 0},
      {"NiCO3", "NiCO₃", "Ni:1 C:1", -6.87, 118.7, "#9fd39a", 0}, {"CoCO3", "CoCO₃", "Co:1 C:1", -9.98, 118.94, "#e7a0b5", 0},
      {"CuS", "CuS", "Cu:1 S:1", -36.1, 95.61, "#1d1d1f", 0}, {"ZnS", "ZnS", "Zn:1 S:1", -24.7, 97.47, "#f2f2ea", 0},
      {"PbS", "PbS", "Pb:1 S:1", -27.5, 239.27, "#1a1a1c", 0}, {"FeS", "FeS", "Fe:1 S:1", -18.1, 87.91, "#25272a", 0},
      {"AgS2", "Ag₂S", "Ag:2 S:1", -50.1, 247.8, "#151516", 0}, {"MnS", "MnS", "Mn:1 S:1", -13.5, 87, "#e7b9a8", 0},
      {"NiS", "NiS", "Ni:1 S:1", -19.4, 90.76, "#202022", 0}, {"CoS", "CoS", "Co:1 S:1", -21.3, 91, "#1f1f22", 0},
      {"CaF2", "CaF₂", "Ca:1 F:2", -10.5, 78.07, NULL, 0}, {"MgF2", "MgF₂", "Mg:1 F:2", -8.18, 62.3, NULL, 0},
      {"SrF2", "SrF₂", "Sr:1 F:2", -8.54, 125.62, NULL, 0}, {"BaF2", "BaF₂", "Ba:1 F:2", -5.76, 175.32, NULL, 0},
      {"PbF2", "PbF₂", "Pb:1 F:2", -7.44, 245.2, NULL, 0}};
    for (size_t i = 0; i < sizeof X / sizeof *X; i++) solid(X[i].id, X[i].label, NU(X[i].nu), X[i].k, X[i].mw, X[i].col, X[i].dh, 0);
  }
  /* Empirical solubility curves, grams per 100 g water at 0, 10, ... 100 °C */
  { static const double p[] = {13.3, 20.9, 31.6, 45.8, 63.9, 85.5, 110, 138, 169, 202, 246}; curve("Niter", "KNO₃", NU("K:1 NO3:1"), 101.103, p); }
  { static const double p[] = {35.7, 35.8, 36, 36.3, 36.6, 37, 37.3, 37.8, 38.4, 39, 39.8}; curve("Halite", "NaCl", NU("Na:1 Cl:1"), 58.44, p); }
  { static const double p[] = {27.6, 31, 34, 37, 40, 42.6, 45.5, 48.3, 51.1, 54, 56.7}; curve("Sylvite", "KCl", NU("K:1 Cl:1"), 74.55, p); }
  { static const double p[] = {118.3, 150, 192, 242, 297, 344, 421, 499, 580, 740, 871}; curve("AmmNit", "NH₄NO₃", NU("N:1 H:1 NO3:1"), 80.043, p);
    { Mineral *m = &H->mins[H->mineralIndex("AmmNit")]; m->ions = 2; m->shift = H->speciesIndex("NH4"); } }
  { static const double p[] = {179, 190, 204, 220, 238, 260, 287, 321, 362, 416, 487}; curve("Sugar", "C₁₂H₂₂O₁₁", NU("Suc:1"), 342.3, p); }

  /* --- probes: add their basis components and species (the JS adds these after the reagent shelf) --- */
  {
    static const Probe P[NPR] = {
      {"Bz", "Benzoic acid", "C₇H₆O₂", 122.12, 4.207, 1.87, 230, 11000, .02, 2.02, 3.3, 0},
      {"Sal", "Salicylic acid", "C₇H₆O₃", 138.12, 2.98, 2.26, 297, 3450, .012, 2.3, 3.6, 0},
      {"Van", "Vanillin", "C₈H₈O₃", 152.15, 7.4, 1.21, 280, 10100, .04, 1.71, 3.1, 0},
      {"Caf", "Caffeine", "C₈H₁₀N₄O₂", 194.19, NAN, -.07, 273, 9700, .09, 1.05, 2.5, 0},
      {"MP", "Methylparaben", "C₈H₈O₃", 152.15, 8.4, 1.96, 256, 15000, .012, 2.35, 3.82, 0}};
    static const char *L[NPR] = {"Benzoate⁻", "Salicylate⁻", "Vanillin anion", "Caffeine", "Methylparaben anion"};
    for (int i = 0; i < NPR; i++) {
      Probe pr = P[i];
      int has = !isnan(P[i].pKa);
      int k = addBasis(P[i].key, L[i], has ? -1 : 0, has ? 38 : 0);
      pr.basis = k; H->addProbe(&pr); probeBasis[i] = k;
      species(P[i].key, L[i], nu1(k, 1), 0, 0, H->basis[k].lambda);
      if (has) { char id[16]; snprintf(id, sizeof id, "H%s", P[i].key); species(id, P[i].name, nu2(k, 1, B_H, 1), P[i].pKa, 0, NAN); }
    }
  }

  /* --- reagent shelf --- */
  reagent("water", "Deionized water", "H₂O", "Solvents", NUE(), 18.015, 0, "#a3dfff", 0);
  reagent("Tol", "Toluene", "C₇H₈", "Solvents", NU("Tol:1"), 92.1384, 0, "#c5dbfa", 9.36);
  reagent("CuSO4", "Copper(II) sulfate", "CuSO₄", "Salts", NU("Cu:1 SO4:1"), 159.61, 1, "#22b6fe", 1);
  reagent("NaOH", "Sodium hydroxide", "NaOH", "Bases", NU("Na:1"), 40, 0, "#bc9cff", 6);
  reagent("HCl", "Hydrochloric acid", "HCl", "Acids", NU("Cl:1"), 36.46, 0, "#ff796d", 6);
  reagent("HAc", "Acetic acid", "CH₃COOH", "Acids", NU("Ac:1"), 60.052, 0, NULL, 1);
  reagent("NH3", "Ammonia", "NH₃", "Bases", NU("N:1"), 17.031, 0, NULL, 6);
  reagent("Na2CO3", "Sodium carbonate", "Na₂CO₃", "Bases", NU("Na:2 C:1"), 105.99, 1, NULL, 1);
  reagent("CaCl2", "Calcium chloride", "CaCl₂", "Salts", NU("Ca:1 Cl:2"), 110.98, 1, NULL, 1);
  reagent("AgNO3", "Silver nitrate", "AgNO₃", "Salts", NU("Ag:1 NO3:1"), 169.87, 1, NULL, 1);
  reagent("NaCl", "Sodium chloride", "NaCl", "Salts", NU("Na:1 Cl:1"), 58.44, 1, NULL, 1);
  reagent("KOH", "Potassium hydroxide", "KOH", "Bases", NU("K:1"), 56.11, 0, NULL, 6);
  reagent("LiOH", "Lithium hydroxide", "LiOH", "Bases", NU("Li:1"), 23.95, 0, NULL, 1);
  reagent("HNO3", "Nitric acid", "HNO₃", "Acids", NU("NO3:1"), 63.01, 0, NULL, 6);
  reagent("H2SO4", "Sulfuric acid", "H₂SO₄", "Acids", NU("SO4:1"), 98.079, 0, NULL, 3);
  reagent("H3PO4", "Phosphoric acid", "H₃PO₄", "Acids", NU("P:1"), 97.994, 0, NULL, 1);
  reagent("H3Cit", "Citric acid", "C₆H₈O₇", "Acids", NU("Cit:1"), 192.12, 1, NULL, 1);
  reagent("H2Tart", "Tartaric acid", "C₄H₆O₆", "Acids", NU("Tart:1"), 150.09, 1, NULL, 1);
  reagent("HLac", "Lactic acid", "C₃H₆O₃", "Acids", NU("Lac:1"), 90.08, 0, NULL, 1);
  reagent("HCOOH", "Formic acid", "HCOOH", "Acids", NU("Fm:1"), 46.025, 0, NULL, 1);
  reagent("Boric", "Boric acid", "B(OH)₃", "Acids", NU("B:1"), 61.83, 1, NULL, .5);
  reagent("H2Ox", "Oxalic acid", "H₂C₂O₄", "Acids", NU("Ox:1"), 90.03, 1, NULL, .5);
  reagent("CO2", "Carbonated water", "CO₂*", "Solvents", NU("C:1"), 44.01, 0, "#aee0ed", .1);
  reagent("Gly", "Glycine", "C₂H₅NO₂", "Organics", NU("Gly:1"), 75.07, 1, NULL, 1);
  reagent("Glc", "Glucose", "C₆H₁₂O₆", "Organics", NU("Glc:1"), 180.16, 1, NULL, 1);
  reagent("Suc", "Sucrose", "C₁₂H₂₂O₁₁", "Organics", NU("Suc:1"), 342.3, 1, NULL, 1);
  reagent("Urea", "Urea", "CO(NH₂)₂", "Organics", NU("Urea:1"), 60.06, 1, NULL, 1);
  {
    static const struct { const char *id, *name, *f, *nu; double mw; const char *hue; double max; const char *g; } S[] = {
      {"MgCl2", "Magnesium chloride", "MgCl₂", "Mg:1 Cl:2", 95.21, NULL, 1, 0}, {"NaAc", "Sodium acetate", "CH₃COONa", "Na:1 Ac:1", 82.034, NULL, 1, 0},
      {"KAc", "Potassium acetate", "CH₃COOK", "K:1 Ac:1", 98.14, NULL, 1, 0}, {"NaHCO3", "Sodium bicarbonate", "NaHCO₃", "Na:1 C:1", 84.01, NULL, 1, 0},
      {"NH4Cl", "Ammonium chloride", "NH₄Cl", "N:1 Cl:1", 53.49, NULL, 1, 0}, {"NH4NO3", "Ammonium nitrate", "NH₄NO₃", "N:1 NO3:1", 80.043, NULL, 5, 0},
      {"AmmS", "Ammonium sulfate", "(NH₄)₂SO₄", "N:2 SO4:1", 132.14, NULL, 1, 0}, {"KNO3", "Potassium nitrate", "KNO₃", "K:1 NO3:1", 101.103, NULL, 1, 0},
      {"NaNO3", "Sodium nitrate", "NaNO₃", "Na:1 NO3:1", 84.995, NULL, 1, 0}, {"CuNit", "Copper(II) nitrate", "Cu(NO₃)₂", "Cu:1 NO3:2", 187.56, "#41acff", 1, 0},
      {"CuCl2", "Copper(II) chloride", "CuCl₂", "Cu:1 Cl:2", 134.45, "#61dbc5", 1, 0}, {"CaNit", "Calcium nitrate", "Ca(NO₃)₂", "Ca:1 NO3:2", 164.09, NULL, 1, 0},
      {"KCl", "Potassium chloride", "KCl", "K:1 Cl:1", 74.55, NULL, 1, 0}, {"LiCl", "Lithium chloride", "LiCl", "Li:1 Cl:1", 42.39, NULL, 1, 0},
      {"KBr", "Potassium bromide", "KBr", "K:1 Br:1", 119, NULL, 1, 0}, {"KI", "Potassium iodide", "KI", "K:1 I:1", 166, NULL, 1, 0},
      {"Na2SO4", "Sodium sulfate", "Na₂SO₄", "Na:2 SO4:1", 142.04, NULL, 1, 0}, {"K2SO4", "Potassium sulfate", "K₂SO₄", "K:2 SO4:1", 174.26, NULL, .5, 0},
      {"MgSO4", "Magnesium sulfate", "MgSO₄", "Mg:1 SO4:1", 120.37, NULL, 1, 0}, {"ZnSO4", "Zinc sulfate", "ZnSO₄", "Zn:1 SO4:1", 161.44, NULL, 1, 0},
      {"ZnCl2", "Zinc chloride", "ZnCl₂", "Zn:1 Cl:2", 136.32, NULL, 1, 0}, {"SrCl2", "Strontium chloride", "SrCl₂", "Sr:1 Cl:2", 158.53, NULL, 1, 0},
      {"BaCl2", "Barium chloride", "BaCl₂", "Ba:1 Cl:2", 208.23, NULL, 1, 0}, {"FeSO4", "Iron(II) sulfate", "FeSO₄", "Fe:1 SO4:1", 151.91, "#94d9aa", 1, 0},
      {"FeCl3", "Iron(III) chloride", "FeCl₃", "Fe3:1 Cl:3", 162.2, "#f7aa48", 1, 0}, {"FeNit", "Iron(III) nitrate", "Fe(NO₃)₃", "Fe3:1 NO3:3", 241.86, "#ffc34f", 1, 0},
      {"AlCl3", "Aluminum chloride", "AlCl₃", "Al:1 Cl:3", 133.34, NULL, 1, 0}, {"AlS", "Aluminum sulfate", "Al₂(SO₄)₃", "Al:2 SO4:3", 342.15, NULL, 1, 0},
      {"MnSO4", "Manganese(II) sulfate", "MnSO₄", "Mn:1 SO4:1", 151, "#f4b4bc", 1, 0}, {"KSCN", "Potassium thiocyanate", "KSCN", "K:1 SCN:1", 97.18, NULL, 1, 0},
      {"NaH2P", "Sodium dihydrogen phosphate", "NaH₂PO₄", "Na:1 P:1", 119.98, NULL, 1, 0}, {"Na2HP", "Disodium hydrogen phosphate", "Na₂HPO₄", "Na:2 P:1", 141.96, NULL, .35, 0},
      {"Na3P", "Trisodium phosphate", "Na₃PO₄", "Na:3 P:1", 163.94, NULL, .4, 0}, {"KH2P", "Potassium dihydrogen phosphate", "KH₂PO₄", "K:1 P:1", 136.09, NULL, 1, 0},
      {"K2HP", "Dipotassium hydrogen phosphate", "K₂HPO₄", "K:2 P:1", 174.18, NULL, 1, 0}, {"NaCit", "Trisodium citrate", "Na₃C₆H₅O₇", "Na:3 Cit:1", 258.07, NULL, 1, 0},
      {"NaFm", "Sodium formate", "HCOONa", "Na:1 Fm:1", 68.01, NULL, 1, 0}, {"NaLac", "Sodium lactate", "NaC₃H₅O₃", "Na:1 Lac:1", 112.06, NULL, 1, 0},
      {"NaOx", "Sodium oxalate", "Na₂C₂O₄", "Na:2 Ox:1", 134, NULL, .2, 0}, {"NaHS", "Sodium bisulfate", "NaHSO₄", "Na:1 SO4:1", 120.06, NULL, 1, 0},
      {"K2CO3", "Potassium carbonate", "K₂CO₃", "K:2 C:1", 138.21, NULL, 1, 0},
      {"PbNit", "Lead(II) nitrate", "Pb(NO₃)₂", "Pb:1 NO3:2", 331.2, NULL, 1, 0}, {"PbAc", "Lead(II) acetate", "Pb(CH₃COO)₂", "Pb:1 Ac:2", 325.29, NULL, 1, 0},
      {"NiSO4", "Nickel(II) sulfate", "NiSO₄", "Ni:1 SO4:1", 154.75, "#7ed99a", 1, 0}, {"NiCl2", "Nickel(II) chloride", "NiCl₂", "Ni:1 Cl:2", 129.6, "#7ed99a", 1, 0},
      {"CoCl2", "Cobalt(II) chloride", "CoCl₂", "Co:1 Cl:2", 129.84, "#f08bb0", 1, 0}, {"CoNit", "Cobalt(II) nitrate", "Co(NO₃)₂", "Co:1 NO3:2", 182.94, "#f08bb0", 1, 0},
      {"CrNit", "Chromium(III) nitrate", "Cr(NO₃)₃", "Cr:1 NO3:3", 238.01, "#8a7fd6", .5, 0}, {"FeCl2", "Iron(II) chloride", "FeCl₂", "Fe:1 Cl:2", 126.75, "#94d9aa", 1, 0},
      {"ZnNit", "Zinc nitrate", "Zn(NO₃)₂", "Zn:1 NO3:2", 189.36, NULL, 1, 0}, {"BaNit", "Barium nitrate", "Ba(NO₃)₂", "Ba:1 NO3:2", 261.34, NULL, .3, 0},
      {"Na2S", "Sodium sulfide", "Na₂S", "Na:2 S:1", 78.04, "#f0e68c", .5, 0}, {"NaF", "Sodium fluoride", "NaF", "Na:1 F:1", 41.99, NULL, .9, 0},
      {"Na2EDTA", "Disodium EDTA", "Na₂H₂Y", "Na:2 EDTA:1", 336.2, NULL, .25, 0},
      {"K2CrO4", "Potassium chromate", "K₂CrO₄", "K:2 Cr6:1", 194.19, "#ffd23f", 1, "Redox"}, {"K2Cr2O7", "Potassium dichromate", "K₂Cr₂O₇", "K:2 Cr6:2", 294.18, "#ff8a2a", .4, "Redox"},
      {"KMnO4", "Potassium permanganate", "KMnO₄", "K:1 MnO4:1", 158.03, "#b23ad6", .2, "Redox"}, {"KIO3", "Potassium iodate", "KIO₃", "K:1 IO3:1", 214, NULL, .3, "Redox"},
      {"Na2S2O3", "Sodium thiosulfate", "Na₂S₂O₃", "Na:2 S2O3:1", 158.11, NULL, 1, "Redox"}};
    for (size_t i = 0; i < sizeof S / sizeof *S; i++) reagent(S[i].id, S[i].name, S[i].f, S[i].g ? S[i].g : "Salts", NU(S[i].nu), S[i].mw, 1, S[i].hue, S[i].max);
  }
  reagent("H2O2", "Hydrogen peroxide", "H₂O₂", "Redox", NU("H2O2:1"), 34.015, 0, "#d8ecff", 3);
  reagent("I2sol", "Iodine solution in KI", "I₂ · 3 KI", "Redox", NU("I2:1 K:3 I:3"), 253.81, 0, "#b5651d", .05);
  {
    static const char *M[][2] = {{"CaC", "Calcite"}, {"CuHyd", "Copper(II) hydroxide"}, {"MgHyd", "Magnesium hydroxide"}, {"CaHyd", "Calcium hydroxide"},
      {"Gypsum", "Gypsum"}, {"AlHyd", "Aluminum hydroxide"}, {"ZnHyd", "Zinc hydroxide"}, {"CaOx", "Calcium oxalate monohydrate"}};
    for (int i = 0; i < 8; i++) {
      int p = mineralIndex(M[i][0]); Nu n = {{0}, {0}, 0};
      for (int j = 0; j < H->mins[p].nu.len; j++) if (H->mins[p].nu.k[j] != B_H) { n.k[n.len] = H->mins[p].nu.k[j]; n.v[n.len] = H->mins[p].nu.v[j]; n.len++; }
      Reagent *r = reagent(M[i][0], M[i][1], H->mins[p].label, "Minerals", n, H->mins[p].mw, 1, H->mins[p].color, 0); r->phase = p;
    }
  }
  {
    static const struct { const char *id, *name; double pKa, acid, base; const char *hue; } I[] = {
      {"BTB", "Bromothymol blue", 7.1, 430, 615, "#6de287"}, {"PP", "Phenolphthalein", 9.4, 0, 553, "#ff7fbc"}, {"MO", "Methyl orange", 3.47, 508, 464, "#ff935f"},
      {"MR", "Methyl red", 5.1, 520, 430, "#ff7163"}, {"BCG", "Bromocresol green", 4.66, 445, 618, "#54c59f"}, {"PR", "Phenol red", 7.9, 433, 558, "#ee6263"},
      {"BPB", "Bromophenol blue", 4, 436, 592, "#9276ed"}, {"TB", "Thymol blue", 8.9, 430, 596, "#5b8de0"}, {"TP", "Thymolphthalein", 9.9, 0, 595, "#4a7bd8"},
      {"CR", "Cresol red", 8.3, 434, 572, "#e05a7a"}};
    for (size_t i = 0; i < sizeof I / sizeof *I; i++) {
      int di = H->addDye(I[i].id, I[i].pKa, I[i].acid, I[i].base);
      char f[64]; char num[24]; fmtnum(num, I[i].pKa, 3); snprintf(f, sizeof f, "pKₐ ≈ %s", num);
      Reagent *r = reagent(I[i].id, I[i].name, f, "Indicators", NUE(), 0, 0, I[i].hue, .001); r->dye = di;
    }
  }
  int di = H->addDye("Starch", NAN, 0, 0);
  { Reagent *r = reagent("Starch", "Starch indicator", "(C₆H₁₀O₅)ₙ", "Indicators", NUE(), 0, 0, "#e8e2cf", .001); r->dye = di; }
  reagent("EBTind", "Eriochrome Black T", "C₂₀H₁₂N₃NaO₇S", "Indicators", NU("EBT:1"), 461.38, 0, "#3b3f8f", .002);
  reagent("Et", "Ethanol", "C₂H₅OH", "Solvents", NU("Et:1"), 46.07, 0, "#8bd1e0", 17.13);
  reagent("Glyc", "Glycerol", "C₃H₅(OH)₃", "Organics", NU("Glyc:1"), 92.094, 0, "#e9f3f7", 13.7);
  reagent("Fru", "Fructose", "C₆H₁₂O₆", "Organics", NU("Fru:1"), 180.16, 1, NULL, 1);
  for (int i = 0; i < NPR; i++) { const Probe *P = &H->probes[i]; reagent(P->key, P->name, P->formula, "Organics", nu1(probeBasis[i], 1), P->mw, 1, "#d3adff", P->max); }
  reagent("NaBz", "Sodium benzoate", "C₇H₅NaO₂", "Salts", NU("Na:1 Bz:1"), 144.11, 1, NULL, 1);
  reagent("NaSal", "Sodium salicylate", "C₇H₅NaO₃", "Salts", NU("Na:1 Sal:1"), 160.10, 1, NULL, 1);
}
