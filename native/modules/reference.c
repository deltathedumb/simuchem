/* reference: literature data and where every number came from.
 *
 * This module loads after the other built-ins. It checks the constants they registered against the
 * sources below and records the outcome as citations: a value within tolerance of its source is cited
 * as verified, one outside is replaced by the source value and the change is noted. It also supplies
 * solubility curves (real saturation and crystallization with temperature), solid densities, kinetic
 * parameters for solids and metals, and the rate laws read by the redox module.
 * Replace this file to update the data; Help › Modules lists what it changed. */
#include <stdarg.h>
#include "mod.h"
MODULE("reference", "Literature constants, solubility curves, kinetic parameters and citations", 95)

static int B_Hh;
static void S(const char *id, const char *title, const char *url, const char *detail) { H->addSource(id, title, url, detail); }
static void C(const char *kind, const char *id, const char *src, const char *fmt, ...) {
  char key[96], note[320]; va_list a; snprintf(key, sizeof key, "%s:%s", kind, id);
  va_start(a, fmt); vsnprintf(note, sizeof note, fmt, a); va_end(a);
  H->cite(key, src, note);
}

/* ---------- checks against a source ---------- */
static void ksp(const char *id, double logK, const char *src, double tol) {
  int m = H->mineralIndex(id); if (m < 0) return;
  Mineral *M = &H->mins[m]; double old = M->logK;
  if (fabs(old - logK) <= tol) C("mineral", id, src, "log Ksp %.2f verified (source %.2f)", old, logK);
  else { M->logK = logK; C("mineral", id, src, "log Ksp corrected from %.2f to %.2f", old, logK); }
}
static void logk(const char *id, double logK, const char *src, double tol) {
  int s = H->speciesIndex(id); if (s < 0) return;
  Species *P = &H->spc[s]; double old = P->logK;
  if (fabs(old - logK) <= tol) C("species", id, src, "log K %.3f verified (source %.3f)", old, logK);
  else { P->logK = logK; C("species", id, src, "log K corrected from %.3f to %.3f", old, logK); }
}
static void e0(const char *id, double E, const char *src, double tol) {
  for (int c = 0; c < NCP; c++) if (!strcmp(H->cps[c].id, id)) {
    double old = H->cps[c].E;
    if (fabs(old - E) <= tol) C("couple", id, src, "E° %.4f V verified (source %.4f V)", old, E);
    else { H->cps[c].E = E; C("couple", id, src, "E° corrected from %.4f to %.4f V", old, E); }
  }
}

/* ---------- solubility curves ---------- */
#define X NAN
static void fill(double *p) {
  int known[11], nk = 0;
  for (int i = 0; i < 11; i++) if (!isnan(p[i])) known[nk++] = i;
  if (!nk) return;
  for (int i = 0; i < 11; i++) {
    if (!isnan(p[i])) continue;
    int lo = -1, hi = -1;
    for (int j = 0; j < nk; j++) { if (known[j] < i) lo = known[j]; if (known[j] > i && hi < 0) hi = known[j]; }
    if (lo >= 0 && hi >= 0) p[i] = p[lo] + (p[hi] - p[lo]) * (i - lo) / (hi - lo);
    else p[i] = p[lo >= 0 ? lo : hi];   /* beyond the data: hold the last value */
  }
}
/* A soluble powder becomes a real solid: it saturates, and crystallizes on cooling or evaporation.
   mw is that of the form the table lists (a hydrate where it says so). */
static void curve(const char *rid, const char *label, double mw, int ions, const char *shift, double shiftN, const double *pts, double rho) {
  int r = H->reagentIndex(rid); if (r < 0) return;
  Reagent *R = &H->rg[r];
  double p[11]; memcpy(p, pts, sizeof p); fill(p);
  Nu nu = R->n; double h = 0;
  for (int i = 0; i < nu.len; i++) if (nu.k[i] < TERM_EL) h -= H->basis[nu.k[i]].z * nu.v[i];
  if (fabs(h) > 1e-9) { if (nu.len >= MAXNU) return; nu.k[nu.len] = B_Hh; nu.v[nu.len] = h; nu.len++; }
  char id[64]; snprintf(id, sizeof id, "sol:%s", rid);
  /* 0.2.0.0: crystal colours of the coloured salts (the form a bottle holds) */
  static const char *COL[][2] = {{"CuSO4", "#3b8fe0"}, {"CuNit", "#3f86d8"}, {"CuCl2", "#3fb0a0"}, {"NiSO4", "#3fae8a"}, {"NiCl2", "#4caf6a"},
    {"CoCl2", "#d0506f"}, {"CoNit", "#c43c5c"}, {"FeSO4", "#a8d8a0"}, {"FeCl3", "#c8902a"}, {"FeNit", "#d8c8e4"}, {"CrNit", "#5a3a7a"},
    {"K2CrO4", "#f0d030"}, {"K2Cr2O7", "#e0602a"}, {"KMnO4", "#4a1050"}, {"MnSO4", "#f2d6d6"}, {"FeCl2", "#9fc8a0"}};
  const char *color = NULL; for (size_t i = 0; i < sizeof COL / sizeof *COL; i++) if (!strcmp(COL[i][0], rid)) color = COL[i][1];
  Mineral *M = H->addMineral(id, label, nu, 0, mw, color, 0, 0);
  M->hasPoints = 1; memcpy(M->points, p, sizeof p); M->ions = ions; M->rho = rho; M->size0 = .03;
  if (h < -1e-9) M->oh = -h;   /* a hydroxide: its ion product is written with H⁺, so it carries pKw */
  if (shift) { M->shift = H->speciesIndex(shift); M->shiftN = shiftN; }
  R->phase = (int)(M - H->mins);
  C("mineral", id, "wiki-sol", "Solubility 0–100 °C, g per 100 mL water (%s)", label);
  C("reagent", rid, "wiki-sol", "Dissolves to saturation along the tabulated solubility curve");
}
static void relink(const char *rid, const char *mid, const double *pts, double rho) {
  int r = H->reagentIndex(rid), m = H->mineralIndex(mid); if (r < 0 || m < 0) return;
  Mineral *M = &H->mins[m];
  if (pts) { double p[11]; memcpy(p, pts, sizeof p); fill(p); memcpy(M->points, p, sizeof p); }
  M->rho = rho; M->size0 = .03; H->rg[r].phase = m;
  C("mineral", mid, "wiki-sol", "Solubility 0–100 °C, g per 100 mL water");
  C("reagent", rid, "wiki-sol", "Dissolves to saturation along the tabulated solubility curve");
}

/* A sparingly soluble solid keeps its 25 °C log Ksp (ion pairs and hydrolysis stay with the solver) and
   takes its temperature dependence from the tabulated solubility: log K(T) = log K(25) + ν·log(s(T)/s(25)).
   This follows real curvature (heat capacity) that one ΔH cannot, such as gypsum's maximum near 40 °C. */
static void shape(const char *mid, int ions, const double *pts) {
  int m = H->mineralIndex(mid); if (m < 0) return;
  Mineral *M = &H->mins[m]; double p[11]; memcpy(p, pts, sizeof p); fill(p);
  memcpy(M->points, p, sizeof p); M->hasPoints = 2; M->ions = ions;
  C("mineral", mid, "wiki-sol", "Temperature dependence from the tabulated solubility, 0–100 °C (log Ksp at 25 °C unchanged)");
}

static void data(void);
VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  B_Hh = H->basisIndex("H");
  /* ---------- sources ---------- */
  S("harvey-ksp", "Harvey, Analytical Chemistry 2.1, Appendix 16.10 Solubility Products (Martell & Smith, Critical Stability Constants)",
    "https://chem.libretexts.org/Bookshelves/Analytical_Chemistry/Analytical_Chemistry_2.1_(Harvey)/16%3A_Appendix/16.10%3A_Solubility_Products", "pKsp at 25 °C and zero ionic strength");
  S("harvey-ka", "Harvey, Analytical Chemistry 2.1, Appendix 16.11 Acid Dissociation Constants (Martell & Smith)",
    "https://chem.libretexts.org/Bookshelves/Analytical_Chemistry/Analytical_Chemistry_2.1_by_David_Harvey/Analytical_Chemistry_2.1_(Harvey)/16%3A_Appendix/16.11%3A__Acid_Dissociation_Constants", "pKa at 25 °C and zero ionic strength");
  S("harvey-e", "Harvey, Analytical Chemistry 2.1, Appendix 16.13 Standard Reduction Potentials",
    "https://chem.libretexts.org/Bookshelves/Analytical_Chemistry/Analytical_Chemistry_2.1_(Harvey)/16%3A_Appendix/16.13%3A_Standard_Reduction_Potentials", "E° at 25 °C");
  S("openstax-ksp", "Solubility Products, General Chemistry: Lecture and Lab (Lumen Learning, LibreTexts)",
    "https://chem.libretexts.org/Courses/Lumen_Learning/Book%3A_General_Chemistry__Lecture_and_Lab_(Lumen)/10%3A_Appendices/10.10%3A_Solubility_Products", "Ksp at 25 °C");
  S("wisc-ksp", "Solubility product constants, University of Wisconsin–Madison Chemistry", "https://www2.chem.wisc.edu/deptfiles/genchem/tables/KspTable.htm", "Ksp at 25 °C");
  S("wiki-sol", "Solubility table, Wikipedia", "https://en.wikipedia.org/wiki/Solubility_table", "g per 100 mL water at 0–100 °C");
  S("pwp1978", "Plummer, Wigley & Parkhurst (1978) The kinetics of calcite dissolution in CO₂–water systems at 5–60 °C and 0.0–1.0 atm CO₂. Am. J. Sci. 278, 179–216", "",
    "log k₁ = 0.198 − 444/T (cm/s), log k₃ = −5.86 − 317/T (mmol cm⁻² s⁻¹)");
  S("liebhafsky1933", "Liebhafsky & Mohammad (1933) The kinetics of the reduction, in acid solution, of hydrogen peroxide by iodide ion. J. Am. Chem. Soc. 55, 3977", "",
    "k₀ = 4×10⁹·e^(−13400/RT), k₁ = 4×10⁸·e^(−10450/RT) (L, mol, min, cal)");
  S("schmitz2000", "Schmitz (2000) Kinetics of the Dushman reaction at low I⁻ concentrations. Phys. Chem. Chem. Phys. 2, 4041", "", "k = 4.2×10⁸ M⁻⁴ s⁻¹ at 25 °C, I = 0.2 M");
  S("do2009", "Do, Batchelor, Lee & Kong (2009) Hydrogen peroxide decomposition on manganese oxide (pyrolusite): kinetics, intermediates, and mechanism. Chemosphere 75, 8–12", "",
    "k = 0.025 min⁻¹ mM⁻¹ of MnO₂");
  S("moelwyn", "Moelwyn-Hughes, Kinetics of Reactions in Solution: activation energies of catalysed H₂O₂ decomposition", "", "56 kJ/mol with iodide, 58 kJ/mol on MnO₂");
  S("zn-hcl", "Zinc in 1 M HCl, uninhibited corrosion current density 163.5 mA cm⁻² (potentiodynamic polarization blank), RSC Advances (2025)", "",
    "i/(2F) = 8.5×10⁻⁴ mmol cm⁻² s⁻¹ at [H⁺] = 1 M");
  S("zn-leach", "Leaching of zinc ash in hydrochloric acid, apparent activation energy 25.96 kJ/mol (University of Ilorin repository)", "", "");
  S("srep2016", "Mild steel in 1 M HCl: blank corrosion current 667 µA cm⁻². Scientific Reports 6, 19890 (2016)", "https://www.nature.com/articles/srep19890", "");
  S("roald-beck", "Roald & Beck (1951) The dissolution of magnesium in hydrochloric acid. J. Electrochem. Soc. 98, 277", "", "Diffusion-controlled; rate proportional to acid concentration");
  S("al-hcl", "Hydrogen evolution on aluminium in hydrochloric acid (Metikoš-Huković and coworkers)", "", "Activation energy 50 ± 5 kJ/mol");
  S("he1995", "He, Oddo & Tomson (1995) The nucleation kinetics of barium sulfate in NaCl solutions up to 6 m and 90 °C. J. Colloid Interface Sci. 174, 319", "", "Interfacial tension 93 mJ m⁻²");
  S("lancia1999", "Lancia, Musmarra & Prisciandaro (1999) Measuring induction period for calcium sulfate dihydrate precipitation. AIChE J. 45, 390", "", "Activation energy 30 kJ/mol");
  S("mersmann1990", "Mersmann (1990) Calculation of interfacial tensions. J. Cryst. Growth 102, 841", "", "γ = 0.414·kT/d²·ln(c_solid/c*)");
  S("nbs1935", "Fowler & Bright (1935) Standardization of permanganate solutions with sodium oxalate. J. Res. NBS 15, 493", "", "Titrate at 55–60 °C; Mn²⁺ catalyses the reaction");
  S("walling1975", "Walling (1975) Fenton's reagent revisited. Acc. Chem. Res. 8, 125", "", "k(Fe²⁺ + H₂O₂) = 76 M⁻¹ s⁻¹");
  S("crc", "CRC Handbook of Chemistry and Physics, physical constants of inorganic compounds", "", "Densities (standard handbook values, not individually re-checked)");
  S("nernst-einstein", "Nernst–Einstein relation D = RTλ/(z²F²)", "", "Diffusion coefficients from the limiting conductivities in the model; T/η scaling with the Vogel equation for water");
  S("vitra-model", "Vitra model estimate", "", "No literature value was found; chosen to reproduce common laboratory behaviour");

  /* ---------- new reagents ---------- */
  { Reagent *r = H->addReagent("NaBr", "Sodium bromide", "NaBr", "Salts", H->nu("Na:1 Br:1"), 102.894, 1, NULL, 0); (void)r; }
  { int m = H->mineralIndex("CaC");
    if (m >= 0) { Reagent *r = H->addReagent("Marble", "Marble chips", "CaCO₃", "Minerals", H->nu("Ca:1 C:1"), 100.087, 1, "#ece8df", 0); r->phase = m; r->size = .5;
      C("reagent", "Marble", "vitra-model", "Chips about 5 mm across: the same calcite as the powder with about 250× less surface per gram"); } }
  data();
}

/* Runs at init (this module loads after every other built-in), so the curves are linked before core
   gives unlinked powders their placeholder phase and before thermal assigns heats of solution. */
static void data(void) {
  /* ---------- solubility products (log Ksp, 25 °C) ---------- */
  static const struct { const char *id; double k; } HK[] = {
    {"CuHyd", -19.32}, {"CaHyd", -5.19}, {"MgHyd", -11.15}, {"FeHyd", -15.1}, {"ZnHyd", -15.52}, {"MnHyd", -12.8}, {"AgO", -15.42},
    {"CaC", -8.35}, {"SrC", -9.03}, {"FeC", -10.68}, {"ZnC", -10.0}, {"BaC", -8.3}, {"MnC", -9.3}, {"AgC", -11.09},
    {"AgCl", -9.74}, {"AgBr", -12.3}, {"AgI", -16.08}, {"AgSCN", -11.97}, {"AgS", -4.83}, {"Gypsum", -4.62}, {"Barite", -9.96}, {"Celestite", -6.5},
    {"AgP", -17.55}, {"ZnPsolid", -35.3}, {"PbHyd", -15.1}, {"NiHyd", -15.2}, {"CoHyd", -14.9},
    {"PbCl2", -4.78}, {"PbI2", -8.1}, {"PbSO4", -7.79}, {"PbCO3", -13.13}, {"BaCrO4", -9.67}, {"AgCrO4", -11.92}, {"NiCO3", -6.87}, {"CoCO3", -9.98},
    {"CuS", -36.1}, {"ZnS", -24.7}, {"PbS", -27.5}, {"FeS", -18.1}, {"AgS2", -50.1}, {"MnS", -13.5},
    {"CaF2", -10.41}, {"MgF2", -8.18}, {"SrF2", -8.54}, {"BaF2", -5.76}, {"PbF2", -7.44}};
  for (size_t i = 0; i < sizeof HK / sizeof *HK; i++) ksp(HK[i].id, HK[i].k, "harvey-ksp", .15);
  static const struct { const char *id; double k; } WK[] = {{"CaPsolid", -32.68}, {"MgPsolid", -23.98}, {"CuPsolid", -36.85}, {"AlP", -19.89}, {"FeP", -21.89}};
  for (size_t i = 0; i < sizeof WK / sizeof *WK; i++) ksp(WK[i].id, WK[i].k, "wisc-ksp", .15);
  ksp("CrHyd", -30.17, "openstax-ksp", .15); C("mineral", "CrHyd", "wisc-ksp", "Ksp 6.7×10⁻³¹ agrees with the OpenStax value");
  ksp("NiS", -19.4, "openstax-ksp", .15); ksp("CoS", -21.3, "openstax-ksp", .15);
  C("mineral", "PbCrO4", "wisc-ksp", "Sources disagree (log Ksp −12.6 to −15.7); the model keeps −12.6, the CRC-type value");
  C("mineral", "MgC", "harvey-ksp", "Model uses the hydrated carbonate that forms at room temperature (log Ksp ≈ −5); anhydrous magnesite is −7.46");
  C("mineral", "AlHyd", "harvey-ksp", "Model uses freshly precipitated amorphous Al(OH)₃; crystalline forms are about 2 log units less soluble");
  C("mineral", "Fe3Hyd", "harvey-ksp", "Model uses freshly precipitated amorphous Fe(OH)₃ (ferrihydrite); crystalline forms are less soluble");

  /* ---------- acid constants (cumulative log K of protonated species) ---------- */
  static const struct { const char *id; double k; } KA[] = {
    {"HC", 10.329}, {"CO2", 16.681}, {"HP", 12.35}, {"H2P", 19.549}, {"H3P", 21.697}, {"NH4", 9.244}, {"HTart", 4.366}, {"H2Tart", 7.402},
    {"HGly", 9.778}, {"H2Gly", 12.128}, {"HAc", 4.757}, {"HFm", 3.745}, {"HB", 9.236}, {"HOx", 4.266}, {"H2Ox", 5.518},
    {"HCit", 6.396}, {"H2Cit", 11.157}, {"H3Cit", 14.285}, {"HSO4", 1.99}, {"HBz", 4.202}, {"HSal", 2.97}, {"HF", 3.17}};
  for (size_t i = 0; i < sizeof KA / sizeof *KA; i++) logk(KA[i].id, KA[i].k, "harvey-ka", .05);

  /* ---------- standard potentials ---------- */
  static const struct { const char *id; double e; } E0[] = {
    {"Mg", -2.356}, {"Al", -1.676}, {"Zn", -.7618}, {"FeM", -.44}, {"Ni", -.257}, {"Pb", -.126}, {"H2", 0}, {"S4O6", .08}, {"Cu", .3419},
    {"I2", .5355}, {"O2", .695}, {"Fe3", .771}, {"Ag", .7996}, {"IO3", 1.195}, {"MnO2", 1.23}, {"MnO4", 1.51}, {"MnO4b", 1.70}, {"H2O2", 1.763}};
  for (size_t i = 0; i < sizeof E0 / sizeof *E0; i++) e0(E0[i].id, E0[i].e, "harvey-e", .03);
  C("couple", "Ox", "harvey-ka", "E° 0.334 V derived from 2CO₂/H₂C₂O₄ (−0.49 V) with the carbonate and oxalate pKa values");

  /* ---------- solubility curves (g per 100 mL water at 0, 10 … 100 °C) ---------- */
  static const double NaCl[] = {35.65, 35.72, 35.89, 36.09, 36.37, 36.69, 37.04, 37.46, 37.93, 38.47, 38.99};
  static const double KCl[] = {28, 31.2, 34.2, 37.2, 40.1, 42.6, 45.8, X, 51.3, 53.9, 56.3};
  static const double Suc[] = {181.9, 190.6, 201.9, 216.7, 235.6, 259.6, 288.8, 323.7, 365.1, 414.9, 476.0};
  { static const double gyp[11] = {.223, .244, .255, .264, .265, X, .244, X, .234, X, .205};
    static const double portl[11] = {.189, .182, .173, .16, .141, X, .121, X, .086, .076, .068};
    static const double ag2so4[11] = {.57, .7, .8, .89, .98, X, 1.15, X, 1.3, 1.36, 1.41};
    shape("Gypsum", 2, gyp); shape("CaHyd", 3, portl); shape("AgS", 3, ag2so4); }
  relink("NaCl", "Halite", NaCl, 2.165); relink("KCl", "Sylvite", KCl, 1.984); relink("KNO3", "Niter", NULL, 2.109);
  relink("NH4NO3", "AmmNit", NULL, 1.725); relink("Suc", "Sugar", Suc, 1.587);
  static const struct { const char *rid, *label; double mw; int ions; const char *shift; double shiftN; double p[11]; double rho; } CV[] = {
    {"CuSO4", "CuSO₄·5H₂O", 249.69, 2, NULL, 1, {23.1, 27.5, 32, 37.8, 44.6, X, 61.8, X, 83.8, X, 114}, 2.286},
    {"Na2CO3", "Na₂CO₃", 105.99, 3, NULL, 1, {7, 12.5, 21.5, 39.7, 49, X, 46, X, 43.9, 43.9, 45.5}, 2.54},
    {"CaCl2", "CaCl₂", 110.98, 3, NULL, 1, {59.5, 64.7, 74.5, 100, 128, X, 137, X, 147, 154, 159}, 2.15},
    {"AgNO3", "AgNO₃", 169.87, 2, NULL, 1, {122, 167, 216, 265, 311, X, 440, X, 585, 652, 733}, 4.35},
    {"H3Cit", "C₆H₈O₇", 192.12, 1, "H3Cit", 1, {X, 54, 59.2, 64.3, 68.6, 70.9, 73.5, 76.2, 78.8, 81.4, 84}, 1.665},
    {"Boric", "H₃BO₃", 61.83, 1, "HB", 1, {2.59, 3.62, 4.95, 6.64, 8.79, 11.45, 14.90, 18.69, 23.61, 30.33, 37.99}, 1.435},
    {"H2Ox", "H₂C₂O₄·2H₂O", 126.07, 1, "H2Ox", 1, {4.96, 8.51, 13.3, 19.9, 30.1, X, 62.1, X, 118, 168, X}, 1.653},
    {"Urea", "CO(NH₂)₂", 60.06, 1, NULL, 1, {66.7, X, 108, X, 167, X, 251, X, 400, X, 733}, 1.32},
    {"MgCl2", "MgCl₂", 95.21, 3, NULL, 1, {52.9, 53.6, 54.6, 55.8, 57.5, X, 61, X, 66.1, 69.5, 73.3}, 2.32},
    {"NaAc", "NaC₂H₃O₂", 82.03, 2, NULL, 1, {36.2, 40.8, 46.4, 54.6, 65.6, X, 139, X, 153, 161, 170}, 1.53},
    {"KAc", "KC₂H₃O₂", 98.14, 2, NULL, 1, {216, 233, 256, 283, 324, X, 350, X, 381, 398, X}, 1.57},
    {"NaHCO3", "NaHCO₃", 84.01, 2, "HC", 1, {7, 8.1, 9.6, 11.1, 12.7, X, 16, X, X, X, X}, 2.20},
    {"NH4Cl", "NH₄Cl", 53.49, 2, "NH4", 1, {29.4, 33.2, 37.2, 41.4, 45.8, 50.4, 55.3, 60.2, 65.6, 71.2, 77.3}, 1.527},
    {"AmmS", "(NH₄)₂SO₄", 132.14, 3, "NH4", 2, {70.6, 73, 75.4, 78.1, 81.2, 84.3, 87.4, X, 94.1, X, 103}, 1.77},
    {"NaNO3", "NaNO₃", 84.995, 2, NULL, 1, {73, 80.8, 87.6, 94.9, 102, X, 122, X, 148, X, 180}, 2.26},
    {"CuNit", "Cu(NO₃)₂", 187.56, 3, NULL, 1, {83.5, 100, 125, 156, 163, X, 182, X, 208, 222, 247}, 3.05},
    {"CuCl2", "CuCl₂", 134.45, 3, NULL, 1, {68.6, 70.9, 73, 77.3, 87.6, X, 96.5, X, 104, 108, 120}, 3.39},
    {"CaNit", "Ca(NO₃)₂·4H₂O", 236.15, 3, NULL, 1, {102, 115, 129, 152, 191, X, X, X, 358, X, 363}, 1.90},
    {"LiCl", "LiCl", 42.39, 2, NULL, 1, {69.2, 74.5, 83.5, 86.2, 89.8, X, 98.4, X, 112, 121, 128}, 2.07},
    {"KBr", "KBr", 119.0, 2, NULL, 1, {53.6, 59.5, 65.3, 70.7, 75.4, X, 85.5, X, 94.9, 99.2, 104}, 2.74},
    {"KI", "KI", 166.0, 2, NULL, 1, {128, 136, 144, 153, 162, X, 176, X, 192, 198, 206}, 3.12},
    {"Na2SO4", "Na₂SO₄", 142.04, 3, NULL, 1, {4.9, 9.1, 19.5, 40.8, 48.8, X, 45.3, X, 43.7, 42.7, 42.5}, 2.66},
    {"K2SO4", "K₂SO₄", 174.26, 3, NULL, 1, {7.4, 9.3, 11.1, 13, 14.8, X, 18.2, X, 21.4, 22.9, 24.1}, 2.66},
    {"MgSO4", "MgSO₄", 120.37, 2, NULL, 1, {25.5, 30.4, 35.1, 39.7, 44.7, 50.4, 54.8, 59.2, 54.8, 52.9, 50.2}, 2.66},
    {"ZnSO4", "ZnSO₄", 161.44, 2, NULL, 1, {41.6, 47.2, 53.8, 61.3, 70.5, X, 75.4, X, 71.1, X, 60.5}, 3.54},
    {"ZnCl2", "ZnCl₂", 136.32, 3, NULL, 1, {342, 363, 395, 437, 452, X, 488, X, 541, X, 614}, 2.91},
    {"SrCl2", "SrCl₂", 158.53, 3, NULL, 1, {43.5, 47.7, 52.9, 58.7, 65.3, X, 81.8, X, 90.5, X, 101}, 3.05},
    {"BaCl2", "BaCl₂", 208.23, 3, NULL, 1, {31.2, 33.5, 35.8, 38.1, 40.8, X, 46.2, X, 52.5, 55.8, 59.4}, 3.86},
    {"FeSO4", "FeSO₄", 151.91, 2, NULL, 1, {X, X, 28.8, X, 40, 48, 60, 73.3, X, 101, 79.9}, 3.65},
    {"FeCl3", "FeCl₃·6H₂O", 270.30, 4, NULL, 1, {74.4, X, 91.8, 107, X, X, X, X, X, X, X}, 1.82},
    {"FeNit", "Fe(NO₃)₃·9H₂O", 404.0, 4, NULL, 1, {112, X, 138, X, 175, X, X, X, X, X, X}, 1.68},
    {"AlCl3", "AlCl₃", 133.34, 4, NULL, 1, {43.9, 44.9, 45.8, 46.6, 47.3, X, 48.1, X, 48.6, X, 49.0}, 2.48},
    {"AlS", "Al₂(SO₄)₃", 342.15, 5, NULL, 1, {31.2, 33.5, 36.4, 40.4, 45.8, 52.2, 59.2, 66.2, 73, 80.8, 89.0}, 2.67},
    {"MnSO4", "MnSO₄", 151.0, 2, NULL, 1, {52.9, 59.7, 62.9, 62.9, 60, X, 53.6, X, 45.6, 40.9, 35.3}, 3.25},
    {"KSCN", "KSCN", 97.18, 2, NULL, 1, {177, 198, 224, 255, 289, X, 372, X, 492, 571, 675}, 1.89},
    {"NaH2P", "NaH₂PO₄", 119.98, 2, "H2P", 1, {56.5, 69.8, 86.9, 107, 133, X, 172, X, 211, 234, X}, 2.36},
    {"Na3P", "Na₃PO₄", 163.94, 4, NULL, 1, {4.5, 8.2, 12.1, 16.3, 20.2, X, 20.9, X, 60, 68.1, 77}, 2.54},
    {"KH2P", "KH₂PO₄", 136.09, 2, "H2P", 1, {14.8, 18.3, 22.6, 28, 35.5, 41, 50.2, X, 70.4, 83.5, X}, 2.34},
    {"NaFm", "HCO₂Na", 68.01, 2, NULL, 1, {43.9, 62.5, 81.2, 102, 108, X, 122, X, 138, 147, 160}, 1.92},
    {"NaOx", "Na₂C₂O₄", 134.0, 3, NULL, 1, {2.69, 3.05, 3.41, 3.81, 4.18, X, 4.93, X, 5.71, X, 6.5}, 2.34},
    {"K2CO3", "K₂CO₃", 138.21, 3, NULL, 1, {105, 109, 111, 114, 117, 121.2, 127, X, 140, 148, 156}, 2.43},
    {"PbNit", "Pb(NO₃)₂", 331.2, 3, NULL, 1, {37.5, 46.2, 54.3, 63.4, 72.1, X, 91.6, X, 111, X, 133}, 4.53},
    {"PbAc", "Pb(C₂H₃O₂)₂", 325.29, 3, NULL, 1, {19.8, 29.5, 44.3, 69.8, 116, X, X, X, X, X, X}, 3.25},
    {"NiSO4", "NiSO₄·6H₂O", 262.85, 2, NULL, 1, {X, X, 44.4, 46.6, 49.2, X, 55.6, X, 64.5, 70.1, 76.7}, 2.07},
    {"NiCl2", "NiCl₂", 129.6, 3, NULL, 1, {53.4, 56.3, 66.8, 70.6, 73.2, X, 81.2, X, 86.6, X, 87.6}, 3.55},
    {"CoCl2", "CoCl₂", 129.84, 3, NULL, 1, {43.5, 47.7, 52.9, 59.7, 69.5, X, 93.8, X, 97.6, 101, 106}, 3.36},
    {"CoNit", "Co(NO₃)₂", 182.94, 3, NULL, 1, {84, 89.6, 97.4, 111, 125, X, 174, X, 204, 300, X}, 2.49},
    {"CrNit", "Cr(NO₃)₃", 238.01, 4, NULL, 1, {108, 124, 130, 152, X, X, X, X, X, X, X}, 1.85},
    {"FeCl2", "FeCl₂", 126.75, 3, NULL, 1, {49.7, 59, 62.5, 66.7, 70, X, 78.3, X, 88.7, 92.3, 94.9}, 3.16},
    {"ZnNit", "Zn(NO₃)₂", 189.36, 3, NULL, 1, {98, X, X, 138, 211, X, X, X, X, X, X}, 2.07},
    {"BaNit", "Ba(NO₃)₂", 261.34, 3, NULL, 1, {4.95, 6.77, 9.02, 11.5, 14.1, X, 20.4, X, 27.2, X, 34.4}, 3.24},
    {"NaF", "NaF", 41.99, 2, NULL, 1, {3.66, X, 4.06, 4.22, 4.4, X, 4.68, X, 4.89, X, 5.08}, 2.56},
    {"K2CrO4", "K₂CrO₄", 194.19, 3, NULL, 1, {56.3, 60, 63.7, 66.7, 67.8, X, 70.1, X, X, 74.5, X}, 2.73},
    {"K2Cr2O7", "K₂Cr₂O₇", 294.18, 3, "Cr2O7", 1, {4.7, 7, 12.3, 18.1, 26.3, 34, 45.6, X, 73, X, X}, 2.68},
    {"KMnO4", "KMnO₄", 158.03, 2, NULL, 1, {2.83, 4.31, 6.34, 9.03, 12.6, 16.9, 22.1, X, X, X, X}, 2.70},
    {"KIO3", "KIO₃", 214.0, 2, NULL, 1, {4.6, 6.27, 8.08, 10.3, 12.6, 14, 18.3, X, 24.8, X, 32.3}, 3.89},
    {"Na2S2O3", "Na₂S₂O₃", 158.11, 3, NULL, 1, {71.5, X, 73, X, 77.6, X, X, X, 90.8, X, 97.2}, 1.67},
    {"NaBr", "NaBr", 102.894, 2, NULL, 1, {80.2, 85.2, 90.8, 98.4, 107, X, 118, X, 120, 121, 121}, 3.21},
    {"Fru", "C₆H₁₂O₆ (fructose)", 180.16, 1, NULL, 1, {X, X, 375.0, X, 538.0, X, X, X, X, X, X}, 1.69},
    /* 0.2.0.0: the hydroxides as solids (pellets that take time to dissolve; residue when dried) */
    {"NaOH", "NaOH", 40.00, 2, NULL, 1, {42, 51.5, 109, 119, 129, 145, 174, X, 313, X, 347}, 2.13},
    {"KOH", "KOH", 56.11, 2, NULL, 1, {97, 103, 112, 126, 134, 140, 154, X, 160, X, 178}, 2.12},
    {"LiOH", "LiOH", 23.95, 2, NULL, 1, {12.7, 12.7, 12.8, 12.9, 13.0, X, 13.8, X, 15.3, X, 17.5}, 1.46}};
  for (size_t i = 0; i < sizeof CV / sizeof *CV; i++) curve(CV[i].rid, CV[i].label, CV[i].mw, CV[i].ions, CV[i].shift, CV[i].shiftN, CV[i].p, CV[i].rho);

  /* ---------- crystal densities (g/cm³) ---------- */
  static const struct { const char *id; double rho; } RHO[] = {
    {"AgCl", 5.56}, {"AgBr", 6.47}, {"AgI", 5.68}, {"Barite", 4.50}, {"CaC", 2.71}, {"Gypsum", 2.32}, {"Celestite", 3.96}, {"CaOx", 2.2},
    {"CuHyd", 3.37}, {"MgHyd", 2.34}, {"CaHyd", 2.21}, {"FeHyd", 3.4}, {"ZnHyd", 3.05}, {"MnHyd", 3.26}, {"AlHyd", 2.42}, {"Fe3Hyd", 3.4},
    {"AgO", 7.14}, {"MgC", 1.84}, {"CuC", 4.0}, {"SrC", 3.5}, {"FeC", 3.96}, {"ZnC", 4.4}, {"BaC", 4.29}, {"MnC", 3.7}, {"AgC", 6.08},
    {"AgSCN", 3.75}, {"AgS", 5.45}, {"AgP", 6.37}, {"CaPsolid", 3.14}, {"MgPsolid", 2.74}, {"CuPsolid", 3.7}, {"ZnPsolid", 3.04}, {"AlP", 2.56},
    {"FeP", 2.87}, {"Struvite", 1.71}, {"PbHyd", 7.6}, {"NiHyd", 4.1}, {"CoHyd", 3.6}, {"CrHyd", 3.1}, {"PbCl2", 5.85}, {"PbBr2", 6.66},
    {"PbI2", 6.16}, {"PbSO4", 6.29}, {"PbCO3", 6.6}, {"PbCrO4", 6.12}, {"BaCrO4", 4.5}, {"AgCrO4", 5.63}, {"NiCO3", 4.39}, {"CoCO3", 4.13},
    {"CuS", 4.6}, {"ZnS", 4.09}, {"PbS", 7.6}, {"FeS", 4.84}, {"AgS2", 7.23}, {"MnS", 4.0}, {"NiS", 5.5}, {"CoS", 5.45},
    {"CaF2", 3.18}, {"MgF2", 3.15}, {"SrF2", 4.24}, {"BaF2", 4.89}, {"PbF2", 8.44}};
  for (size_t i = 0; i < sizeof RHO / sizeof *RHO; i++) { int m = H->mineralIndex(RHO[i].id); if (m >= 0) H->mins[m].rho = RHO[i].rho; }

  /* ---------- kinetics of solids ---------- */
  { int m = H->mineralIndex("CaC");
    if (m >= 0) { Mineral *M = &H->mins[m]; M->kAcid = .0511; M->eaAcid = 8.5; M->kSurf = 8.5e-4; M->eaSurf = 6.1; M->size0 = .002;
      C("mineral", "CaC", "pwp1978", "Acid attack k₁ = 0.051 cm/s at 25 °C (Ea 8.5 kJ/mol); neutral rate k₃ gives k_surf ≈ 8.5×10⁻⁴ cm/s"); } }
  static const char *CARB[] = {"SrC", "BaC", "CuC", "PbCO3", "AgC", "MgC", "ZnC"};
  for (size_t i = 0; i < sizeof CARB / sizeof *CARB; i++) { int m = H->mineralIndex(CARB[i]); if (m < 0) continue;
    H->mins[m].kAcid = .05; H->mins[m].eaAcid = 8.5; C("mineral", CARB[i], "vitra-model", "Acid attack taken as calcite-like (k ≈ 0.05 cm/s)"); }
  static const struct { const char *id; double k; } SLOWC[] = {{"FeC", 6.4e-5}, {"MnC", 5e-3}, {"NiCO3", 5e-3}, {"CoCO3", 5e-3}};
  for (size_t i = 0; i < sizeof SLOWC / sizeof *SLOWC; i++) { int m = H->mineralIndex(SLOWC[i].id); if (m < 0) continue;
    H->mins[m].kAcid = SLOWC[i].k; H->mins[m].eaAcid = 40; C("mineral", SLOWC[i].id, "vitra-model", "Acid attack slower than calcite (k ≈ %.1e cm/s)", SLOWC[i].k); }
  static const char *HYD[] = {"CuHyd", "CaHyd", "MgHyd", "FeHyd", "ZnHyd", "MnHyd", "AlHyd", "Fe3Hyd", "AgO", "PbHyd", "NiHyd", "CoHyd", "CrHyd"};
  for (size_t i = 0; i < sizeof HYD / sizeof *HYD; i++) { int m = H->mineralIndex(HYD[i]); if (m < 0) continue;
    H->mins[m].kAcid = 1; H->mins[m].eaAcid = 20; C("mineral", HYD[i], "vitra-model", "Dissolves in acid as fast as H⁺ can reach the surface"); }
  static const char *SULF[] = {"ZnS", "FeS", "MnS"};
  for (size_t i = 0; i < sizeof SULF / sizeof *SULF; i++) { int m = H->mineralIndex(SULF[i]); if (m < 0) continue; H->mins[m].kAcid = 1e-3; H->mins[m].eaAcid = 50; }
  { int m = H->mineralIndex("Barite"); if (m >= 0) { H->mins[m].gamma = .093; H->mins[m].kSurf = 1e-3; C("mineral", "Barite", "he1995", "Interfacial tension 0.093 J/m² for nucleation");
      C("mineral", "Barite", "vitra-model", "Surface-controlled growth, k ≈ 10⁻³ cm/s"); } }
  { int m = H->mineralIndex("Gypsum"); if (m >= 0) { H->mins[m].eaSurf = 30; H->mins[m].kSurf = 1e-3; C("mineral", "Gypsum", "lancia1999", "Activation energy 30 kJ/mol");
      C("mineral", "Gypsum", "vitra-model", "Surface-controlled growth, k ≈ 10⁻³ cm/s"); } }
  { int r = H->reagentIndex("CaC"); if (r >= 0) { H->rg[r].size = .002; C("reagent", "CaC", "vitra-model", "Precipitated powder, particles about 20 µm"); } }
  for (int m = 0; m < NP; m++) {
    char key[80]; snprintf(key, sizeof key, "%s", H->mins[m].id);
    if (H->mins[m].rho > 0) C("mineral", key, "crc", "Density %.2f g/cm³ (sets the surface area per gram)", H->mins[m].rho);
    if (!H->mins[m].gamma && H->mins[m].hasPoints != 1 && !H->mins[m].phantom) {
      C("mineral", key, "mersmann1990", "Interfacial tension estimated from solubility and density for nucleation");
      C("mineral", key, "vitra-model", "Heterogeneous nucleation on glass and dust: barrier × 0.156 (contact angle 60°)"); }
    C("mineral", key, "nernst-einstein", "Mass transfer from the diffusion coefficients of its ions");
    if (!H->mins[m].kSurf) C("mineral", key, "vitra-model", "Surface integration taken as fast (0.5 cm/s): growth and dissolution limited by diffusion");
  }

  /* ---------- metals ---------- */
  static const struct { const char *id; double rho, size; int sheet; double kH, eaH; const char *src, *note; } MET[] = {
    {"Zn", 7.14, .3, 0, 8.5e-4, 26, "zn-hcl", "Granules about 3 mm; hydrogen evolution k_H = 8.5×10⁻⁴ cm/s (corrosion current in 1 M HCl), Ea 26 kJ/mol"},
    {"Fe", 7.874, .05, 0, 3.46e-6, 47, "srep2016", "Filings about 0.5 mm; k_H = 3.5×10⁻⁶ cm/s from 667 µA cm⁻² in 1 M HCl, Ea 47 kJ/mol"},
    {"Mg", 1.738, .02, 1, 1, 15, "roald-beck", "Ribbon 0.2 mm thick; dissolution limited by H⁺ diffusion to the surface"},
    {"Al", 2.70, .0016, 1, 1.1e-4, 50, "al-hcl", "Foil 16 µm thick; Ea 50 kJ/mol"},
    {"Ni", 8.908, .001, 0, 1e-7, 50, "vitra-model", "Powder about 10 µm; hydrogen evolution very slow"},
    {"Pb", 11.34, .3, 0, 1e-8, 50, "vitra-model", "Shot about 3 mm; practically inert to non-oxidizing acids"},
    {"Cu", 8.96, .05, 0, 0, 0, "vitra-model", "Turnings about 0.5 mm; reacts only with oxidants (mass-transfer controlled)"},
    {"Ag", 10.49, .01, 0, 0, 0, "vitra-model", "Powder about 0.1 mm"},
    {"MnO2", 5.03, .001, 0, 0, 0, "vitra-model", "Powder about 10 µm"}};
  for (size_t i = 0; i < sizeof MET / sizeof *MET; i++) { int e = H->elIndex(MET[i].id); if (e < 0) continue;
    ElSolid *E = &H->els[e]; E->rho = MET[i].rho; E->size = MET[i].size; E->sheet = MET[i].sheet; E->kH = MET[i].kH; E->eaH = MET[i].eaH;
    C("metal", MET[i].id, MET[i].src, "%s", MET[i].note); C("metal", MET[i].id, "crc", "Density %.3f g/cm³", MET[i].rho); }
  C("metal", "Zn", "zn-leach", "Activation energy of acid attack");

  /* ---------- rate laws read by the redox module ---------- */
  { double p[] = {.0115, 56.1, .167, 43.7}; H->addRate("redox.H2O2+I", p, 4);
    C("rate", "redox.H2O2+I", "liebhafsky1933", "k₀ = 0.0115 M⁻¹ s⁻¹ (Ea 56.1 kJ/mol), k₁ = 0.167 M⁻² s⁻¹ (Ea 43.7 kJ/mol) at 25 °C");
    C("rate", "redox.H2O2+I", "moelwyn", "Ea 56 kJ/mol for iodide-catalysed decomposition agrees"); }
  { double p[] = {4.17e-4, 58}; H->addRate("redox.MnO2+H2O2", p, 2);
    C("rate", "redox.MnO2+H2O2", "do2009", "k = 0.025 min⁻¹ mM⁻¹ = 4.17×10⁻⁴ s⁻¹ mM⁻¹ of MnO₂");
    C("rate", "redox.MnO2+H2O2", "moelwyn", "Ea 58 kJ/mol"); }
  { double p[] = {4.2e8, 21}; H->addRate("redox.Dushman", p, 2);
    C("rate", "redox.Dushman", "schmitz2000", "k = 4.2×10⁸ M⁻⁴ s⁻¹ at 25 °C (I = 0.2 M)");
    C("rate", "redox.Dushman", "vitra-model", "Ea 21 kJ/mol (apparent value reported in the Dushman literature)"); }
  { double p[] = {.5, 1000, 70}; H->addRate("redox.MnO4+Ox", p, 3);
    C("rate", "redox.MnO4+Ox", "nbs1935", "Slow at room temperature, fast at 55–60 °C, autocatalysed by Mn²⁺");
    C("rate", "redox.MnO4+Ox", "vitra-model", "k₀ = 0.5 M⁻¹ s⁻¹, k_c = 1000 M⁻² s⁻¹, Ea 70 kJ/mol chosen to reproduce that behaviour"); }
  { double p[] = {.01, 70}; H->addRate("redox.Cr6+Ox", p, 2); C("rate", "redox.Cr6+Ox", "vitra-model", "Slow at room temperature"); }
  { double p[] = {76, 39}; H->addRate("redox.Fenton", p, 2);
    C("rate", "redox.Fenton", "walling1975", "k = 76 M⁻¹ s⁻¹ at 25 °C"); C("rate", "redox.Fenton", "vitra-model", "Ea 39 kJ/mol"); }
  { double p[] = {.1}; H->addRate("redox.NO3+metal", p, 1); C("rate", "redox.NO3+metal", "vitra-model", "Nitric acid attack at 10% of the mass-transfer limit"); }
}
