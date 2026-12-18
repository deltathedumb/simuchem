/* optics: synthetic absorption spectra, the visible color of a sample, the UV–Vis spectrometer and
 * polarimetry. Band centres in nm, Gaussian widths in nm, extinction estimates in L/(mol cm). These
 * are teaching approximations, not calibrated library spectra. */
#include "mod.h"
MODULE("optics", "Absorption spectra, sample color, spectrometer and polarimeter", 70)

static int S_Suc, S_Glc, S_Fru, D_Starch;
typedef struct { int n; double amp[256], at[256], w[256], scatter; } Bands;
static double C_(const Result *r, const char *id) { return cval(r, H->speciesIndex(id)); }
static void peak(Bands *B, double m, double amp, double at, double w) { if (m && !isnan(m) && at && B->n < 256) { B->amp[B->n] = m * amp; B->at[B->n] = at; B->w[B->n] = w; B->n++; } }
/* 0.2.0.0: bands registered by other modules (service "optics.band": species id, ε M⁻¹cm⁻¹, centre nm, width nm). */
static struct { int sp; double eps, nm, w; } XB[1024]; static int NXB;
static void addBand(const char *speciesId, double eps, double nm, double w) {
  int s = H->speciesIndex(speciesId); if (s < 0 || NXB >= 1024 || !(eps > 0 && nm > 0 && w > 0)) return;
  XB[NXB].sp = s; XB[NXB].eps = eps; XB[NXB].nm = nm; XB[NXB].w = w; NXB++;
}
static void bandsFor(const Vessel *b, Bands *B) {
  B->n = 0; B->scatter = 0;
  if (!b->v) return;
  const Result *r = READ(b);
  peak(B, C_(r, "Cu") + C_(r, "CuSO41") + C_(r, "CuCl1") + C_(r, "CuAc1") + C_(r, "CuAc2"), 12, 805, 128);
  for (int n = 1; n <= 4; n++) { char id[8]; snprintf(id, sizeof id, "CuN%d", n); peak(B, C_(r, id), 24 + 9 * n, 790 - 46 * n, 85); }
  peak(B, C_(r, "FeSCN"), 4700, 447, 46); peak(B, C_(r, "FeSCN"), 850, 520, 63);
  peak(B, C_(r, "Fe3") + C_(r, "Fe3OH1") + C_(r, "Fe3Cl1") + C_(r, "Fe3SO41"), 180, 362, 55);
  peak(B, C_(r, "Fe"), 2.4, 707, 75); peak(B, C_(r, "Mn"), 1.2, 530, 45);
  peak(B, C_(r, "MnO4"), 2400, 528, 32); peak(B, C_(r, "MnO4"), 1300, 556, 16);
  peak(B, C_(r, "Cr6"), 4800, 372, 45); peak(B, C_(r, "HCr6"), 1500, 350, 45); peak(B, C_(r, "Cr2O7"), 3000, 352, 50); peak(B, C_(r, "Cr2O7"), 370, 445, 60);
  double cr = C_(r, "Cr") + C_(r, "CrOH1"); peak(B, cr, 14, 575, 55); peak(B, cr, 16, 408, 45);
  /* Ions of the elements module. Band positions and molar absorptivities are approximate literature
     values chosen to give the right colour (vitra-model), not fitted spectra. */
  peak(B, C_(r, "Br2aq"), 170, 393, 45); peak(B, C_(r, "Cl2aq"), 70, 325, 35);
  peak(B, C_(r, "AuCl4"), 5400, 313, 35);
  peak(B, C_(r, "PdCl4"), 160, 474, 50); peak(B, C_(r, "PdCl4"), 9500, 279, 25); peak(B, C_(r, "Pd"), 100, 380, 50);
  peak(B, C_(r, "IrCl6"), 4000, 488, 30); peak(B, C_(r, "IrCl6"), 3800, 434, 25);
  peak(B, C_(r, "PtCl4"), 60, 390, 40); peak(B, C_(r, "PtCl4"), 18, 475, 40);
  peak(B, C_(r, "Nd"), 7, 575, 8); peak(B, C_(r, "Nd"), 4, 520, 10); peak(B, C_(r, "Nd"), 6, 740, 10);
  peak(B, C_(r, "Pr"), 10, 444, 6); peak(B, C_(r, "Pr"), 4, 469, 6); peak(B, C_(r, "Pr"), 4.5, 482, 6); peak(B, C_(r, "Pr"), 2, 589, 6);
  peak(B, C_(r, "Er"), 3, 523, 6); peak(B, C_(r, "Er"), 2, 488, 6); peak(B, C_(r, "Ho"), 4, 450, 6); peak(B, C_(r, "Ho"), 3, 537, 8);
  peak(B, C_(r, "Pu"), 55, 470, 30); peak(B, C_(r, "Pu"), 30, 655, 30); peak(B, C_(r, "Pu3"), 35, 600, 30); peak(B, C_(r, "Pu3"), 38, 560, 25);
  peak(B, C_(r, "PuO22"), 550, 830, 4); peak(B, C_(r, "PuO22"), 15, 505, 60);
  peak(B, C_(r, "Np4"), 127, 723, 8); peak(B, C_(r, "Np3"), 45, 552, 40); peak(B, C_(r, "NpO22"), 20, 476, 50);
  peak(B, C_(r, "VO2") + C_(r, "H2VO4"), 3000, 310, 40); peak(B, C_(r, "V10"), 15000, 360, 40);
  peak(B, C_(r, "I3"), 26400, 353, 40); peak(B, C_(r, "I3"), 1100, 460, 60); peak(B, C_(r, "I2"), 750, 460, 50);
  peak(B, C_(r, "Ni"), 2.2, 720, 80); peak(B, C_(r, "Ni"), 5.2, 395, 45);
  for (int n = 3; n <= 6; n++) { char id[8]; snprintf(id, sizeof id, "NiN%d", n); peak(B, C_(r, id), 6, 580, 60); }
  peak(B, C_(r, "Co"), 4.8, 510, 50); peak(B, C_(r, "CuEDTA"), 90, 735, 110);
  peak(B, C_(r, "H2EBT"), 15000, 530, 60); peak(B, C_(r, "MgEBT") + C_(r, "CaEBT"), 15000, 530, 60); peak(B, C_(r, "HEBT"), 15000, 615, 65); peak(B, C_(r, "EBT"), 12000, 470, 60);
  for (int i = 0; i < NXB; i++) peak(B, cval(r, XB[i].sp), XB[i].eps, XB[i].nm, XB[i].w);
  if (D_Starch >= 0 && b->dye[D_Starch] > 0) peak(B, C_(r, "I3") + C_(r, "I2") * .3, 40000, 600, 85);
  for (int k = 0; k < ND; k++) {
    const Dye *dy = &H->dyes[k];
    if (!(b->dye[k] > 0) || isnan(dy->pKa)) continue;
    double baseFrac = 1 / (1 + pow(10, dy->pKa - r->p)), c = b->dye[k] / b->v;
    peak(B, c * (1 - baseFrac), 32500, dy->acid, 37); peak(B, c * baseFrac, 39000, dy->base, 42);
  }
  B->scatter = r->mass * b->susp / b->v * .38;
}
static double bandsAt(const Bands *B, double nm, double path, int haze) {
  double sum = haze ? B->scatter * pow(550 / nm, 1.6) : 0;
  for (int i = 0; i < B->n; i++) sum += B->amp[i] * exp(-.5 * pow((nm - B->at[i]) / B->w[i], 2));
  return sum * path;
}
static int hexc(const char *c, int i) { char t[3] = {c[1 + i * 2], c[2 + i * 2], 0}; return (int)strtol(t, NULL, 16); }
/* out: r, g, b (0–255), opacity, solid r, g, b */
OP(opShade) {
  UNUSED_OP; const Vessel *b = vs[0]; const Result *r = READ(b); Bands B; bandsFor(b, &B);
  double path = vclamp(cbrt(b->cap) * .54, .5, 5), absorb[3], wl[3] = {654, 536, 446}, base[3] = {172, 219, 251}, mx = -INFINITY;
  for (int i = 0; i < 3; i++) { absorb[i] = bandsAt(&B, wl[i], path, 0); mx = fmax(mx, absorb[i]); }
  double haze = b->v ? 1 - exp(-r->mass * b->susp / b->v) : 0;
  int main = -1; double best = 0;
  for (int m = 0; m < NP; m++) if (r->s[m] > 0 && (main < 0 || r->s[m] * H->mins[m].mw > best)) { main = m; best = r->s[m] * H->mins[m].mw; }
  const char *solid = main >= 0 ? H->mins[main].color : "#e9f0fc";
  int metal = -1; double mb = 0;
  for (int k = 0; k < NE; k++) if (b->el[k] > 0 && (metal < 0 || b->el[k] * H->els[k].mw > mb)) { metal = k; mb = b->el[k] * H->els[k].mw; }
  if (metal >= 0 && mb > (main >= 0 ? best : 0)) solid = H->els[metal].color;
  for (int i = 0; i < 3; i++) {
    double c = round(base[i] * pow(10, -.56 * absorb[i]));
    out[i] = round(c * (1 - haze) + hexc(solid, i) * haze); out[4 + i] = hexc(solid, i);
  }
  out[3] = vclamp(.2 + mx * .9 + haze * .75, .22, .98);
  return 7;
}
/* Spectrometer: sample and optional blank. p: nm, path cm, blank?. out: A, %T, peak nm, n, (nm, A, %T)… */
OP(opOptics) {
  UNUSED_OP; const Vessel *b = vs[0], *blank = p[2] ? vs[1] : NULL; double nm = p[0], path = p[1];
  NEED(b->v > 0, "Load the sample first.");
  H->oknum(nm, 380, 900, "Wavelength"); H->oknum(path, .1, 10, "Optical path");
  static Bands S, Z; bandsFor(b, &S); Z.n = 0; Z.scatter = 0; if (blank) bandsFor(blank, &Z);
  int n = 0; double peakX = 380, peakA = -INFINITY;
  for (int w = 380; w <= 900; w += 2) {
    double A = bandsAt(&S, w, path, 1) - bandsAt(&Z, w, path, 1);
    double *o = out + 4 + n * 3; o[0] = w; o[1] = A; o[2] = 100 * pow(10, -A); n++;
    if (!(peakA > A)) { peakA = A; peakX = w; }
  }
  double A = bandsAt(&S, nm, path, 1) - bandsAt(&Z, nm, path, 1);
  out[0] = A; out[1] = 100 * pow(10, -A); out[2] = peakX; out[3] = n;
  return 4 + n * 3;
}
/* Absorbance at listed wavelengths. p: path, haze, count, wavelengths… */
OP(opSpectrum) {
  UNUSED_OP; static Bands B; bandsFor(vs[0], &B); int c = (int)p[2];
  for (int i = 0; i < c && i < cap; i++) out[i] = bandsAt(&B, p[3 + i], p[0], (int)p[1]);
  return c;
}
/* Sodium D-line reference values; no mutarotation or temperature dependence. */
static double rotation(const Vessel *b, double path) {
  if (!b->v) return 0;
  const Result *r = READ(b);
  return path * (66.45 * cval(r, S_Suc) * .34230 + 52.5 * cval(r, S_Glc) * .18016 - 92.4 * cval(r, S_Fru) * .18016);
}
OP(opRotation) { UNUSED_OP; out[0] = rotation(vs[0], p[0]); return 1; }

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->provide("optics.rotation", (void *)rotation);
  H->provide("optics.band", (void *)addBand);
  H->addOp("shade", opShade); H->addOp("optics", opOptics); H->addOp("spectrum", opSpectrum); H->addOp("rotation", opRotation);
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  H = host;
  S_Suc = H->speciesIndex("Suc"); S_Glc = H->speciesIndex("Glc"); S_Fru = H->speciesIndex("Fru"); D_Starch = H->dyeIndex("Starch");
}
