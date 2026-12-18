/* Simuchem built-in module: stockroom (0.2.0.0).
   What a teaching or research laboratory actually keeps on its shelves: each substance as the bottles,
   jars and cylinders it is sold or prepared in. Solids carry their real form (pellets, powder, crystals,
   the usual hydrate) and assay; concentrated liquids their % w/w, density and molarity; bench solutions
   their fixed concentration. A bottle row is published as INFO "bottle":
     reagent, kind (solid | conc | bench | gas), label, M, density g/mL, % w/w, waters of hydration,
     assay (mass fraction), heat of dilution to infinite dilution (kJ/mol, conc only), appearance, hazard.
   Concentrated-reagent data are the usual supplier specifications (assay, density at 20 °C); molarity
   = 10·%·density/M. Heats of dilution are approximate integral values (NBS tables, Wagman et al. 1982)
   and are marked as such. */
#include "mod.h"
#include <math.h>
#include <stdio.h>
#include <string.h>

MODULE("stockroom", "Bottles, jars and cylinders: physical forms, assays, hydrates and concentrated reagents", 15)

typedef struct { const char *rg, *kind, *label; double M, rho, pct, waters, assay, dilH; const char *look, *hazard; } Bottle;
static const Bottle B[] = {
  /* concentrated acids and bases (supplier specifications) */
  {"HCl", "conc", "Concentrated, 37 %", 12.1, 1.18, 37, 0, 1, -17, "Colourless; fumes in moist air", "Corrosive; irritating vapour"},
  {"HNO3", "conc", "Concentrated, 70 %", 15.8, 1.41, 70, 0, 1, -14, "Colourless to pale yellow; fumes", "Corrosive; oxidizer"},
  {"H2SO4", "conc", "Concentrated, 96 %", 18.0, 1.84, 96, 0, 1, -80, "Colourless, oily; add acid to water, never the reverse", "Corrosive; dilution releases much heat"},
  {"H3PO4", "conc", "Syrupy, 85 %", 14.7, 1.69, 85, 0, 1, -10, "Colourless, viscous", "Corrosive"},
  {"HAc", "conc", "Glacial (≥ 99.7 %)", 17.4, 1.05, 99.8, 0, 1, -1.5, "Colourless; vinegar odour; freezes at 16 °C", "Corrosive; flammable"},
  {"HCOOH", "conc", "98 %", 25.9, 1.22, 98, 0, 1, -0.9, "Colourless; pungent", "Corrosive"},
  {"HLac", "conc", "88 %", 11.8, 1.21, 88, 0, 1, -0.5, "Colourless to yellowish, viscous", "Irritant"},
  {"NH3", "conc", "Concentrated, 28 % NH₃", 14.8, 0.90, 28, 0, 1, -2, "Colourless; strong ammonia odour", "Corrosive; irritating vapour"},
  {"NaOH", "conc", "50 % w/w solution", 19.1, 1.52, 50, 0, 1, -13, "Colourless, viscous", "Corrosive"},
  {"KOH", "conc", "45 % w/w solution", 11.7, 1.46, 45, 0, 1, -15, "Colourless, viscous", "Corrosive"},
  {"H2O2", "conc", "30 % (stabilized)", 9.8, 1.11, 30, 0, 1, 0, "Colourless", "Oxidizer; corrosive"},
  {"H2O2", "bench", "3 %", .88, 1.0, 3, 0, 1, 0, "Colourless", "Irritant"},
  {"Et", "conc", "Absolute ethanol (99.8 %)", 17.1, .789, 99.8, 0, 1, 0, "Colourless", "Flammable"},
  {"Et", "conc", "Ethanol 95 %", 16.3, .812, 95, 0, 1, 0, "Colourless", "Flammable"},
  /* glycerol mixes with water with a little heat (about −5.8 kJ/mol at infinite dilution) */
  {"Glyc", "conc", "Glycerol, 99.5 %", 13.66, 1.261, 99.5, 0, 1, -5.8, "Colourless, viscous, sweet-tasting; hygroscopic", "Low hazard"},
  /* solids that are only liquids in older versions */
  {"NaOH", "solid", "Pellets (≥ 98 %)", 0, 0, 0, 0, .98, 0, "White pellets; absorb water and CO₂ from the air", "Corrosive; dissolves with much heat"},
  {"KOH", "solid", "Pellets (≈ 85 %, rest water)", 0, 0, 0, 0, .85, 0, "White pellets; deliquescent", "Corrosive; dissolves with much heat"},
  {"LiOH", "solid", "Monohydrate, LiOH·H₂O", 0, 0, 0, 1, 1, 0, "White crystals", "Corrosive"},
  /* hydrates: the form most labs keep (anhydrous kept where it is common too) */
  {"CuSO4", "solid", "Pentahydrate, CuSO₄·5H₂O", 0, 0, 0, 5, 1, 0, "Blue crystals", "Harmful; toxic to aquatic life"},
  {"CuSO4", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "Greyish-white powder; turns blue with water", "Harmful"},
  {"MgSO4", "solid", "Heptahydrate (Epsom salt)", 0, 0, 0, 7, 1, 0, "Colourless crystals", ""},
  {"MgSO4", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "White powder; drying agent", ""},
  {"Na2SO4", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "White powder; drying agent", ""},
  {"Na2SO4", "solid", "Decahydrate (Glauber's salt)", 0, 0, 0, 10, 1, 0, "Colourless crystals; effloresce", ""},
  {"Na2CO3", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "White powder", "Irritant"},
  {"Na2CO3", "solid", "Decahydrate (washing soda)", 0, 0, 0, 10, 1, 0, "Colourless crystals", "Irritant"},
  {"CaCl2", "solid", "Anhydrous granules", 0, 0, 0, 0, 1, 0, "White granules; desiccant; dissolve with heat", "Irritant"},
  {"CaCl2", "solid", "Dihydrate", 0, 0, 0, 2, 1, 0, "White flakes", "Irritant"},
  {"FeSO4", "solid", "Heptahydrate, FeSO₄·7H₂O", 0, 0, 0, 7, 1, 0, "Pale green crystals; air slowly turns them brown", "Harmful"},
  {"ZnSO4", "solid", "Heptahydrate", 0, 0, 0, 7, 1, 0, "Colourless crystals", "Harmful"},
  {"NiSO4", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "Green-blue crystals", "Carcinogen; sensitizer"},
  {"NiCl2", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "Green crystals", "Carcinogen; sensitizer"},
  {"CoCl2", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "Pink-red crystals (blue when dry)", "Carcinogen"},
  {"CoNit", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "Red crystals", "Carcinogen; oxidizer"},
  {"CuCl2", "solid", "Dihydrate", 0, 0, 0, 2, 1, 0, "Blue-green crystals", "Harmful"},
  {"CuNit", "solid", "Trihydrate", 0, 0, 0, 3, 1, 0, "Blue crystals", "Oxidizer; harmful"},
  {"FeCl3", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "Yellow-brown lumps; deliquescent", "Corrosive"},
  {"FeNit", "solid", "Nonahydrate", 0, 0, 0, 9, 1, 0, "Pale violet crystals", "Oxidizer"},
  {"AlCl3", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "White crystals", "Corrosive"},
  {"AlS", "solid", "Hydrate, Al₂(SO₄)₃·18H₂O", 0, 0, 0, 18, 1, 0, "White crystals", "Irritant"},
  {"MgCl2", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "Colourless crystals; deliquescent", ""},
  {"BaCl2", "solid", "Dihydrate", 0, 0, 0, 2, 1, 0, "White crystals", "Toxic if swallowed"},
  {"SrCl2", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "White crystals", ""},
  {"CrNit", "solid", "Nonahydrate", 0, 0, 0, 9, 1, 0, "Dark violet crystals", "Oxidizer"},
  {"ZnNit", "solid", "Hexahydrate", 0, 0, 0, 6, 1, 0, "White crystals", "Oxidizer"},
  {"CaNit", "solid", "Tetrahydrate", 0, 0, 0, 4, 1, 0, "White crystals", "Oxidizer"},
  {"MnSO4", "solid", "Monohydrate", 0, 0, 0, 1, 1, 0, "Pale pink powder", "Harmful"},
  {"Na2S2O3", "solid", "Pentahydrate", 0, 0, 0, 5, 1, 0, "Colourless crystals", ""},
  {"NaAc", "solid", "Trihydrate", 0, 0, 0, 3, 1, 0, "Colourless crystals", ""},
  {"NaAc", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "White powder", ""},
  {"Na3P", "solid", "Dodecahydrate", 0, 0, 0, 12, 1, 0, "Colourless crystals", "Irritant"},
  {"Na2HP", "solid", "Heptahydrate", 0, 0, 0, 7, 1, 0, "Colourless crystals", ""},
  {"Na2HP", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "White powder", ""},
  {"NaH2P", "solid", "Monohydrate", 0, 0, 0, 1, 1, 0, "White crystals", ""},
  {"NaCit", "solid", "Dihydrate (trisodium citrate)", 0, 0, 0, 2, 1, 0, "White granules", ""},
  {"H3Cit", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "White crystalline powder", "Eye irritant"},
  {"H3Cit", "solid", "Monohydrate", 0, 0, 0, 1, 1, 0, "Colourless crystals", "Eye irritant"},
  {"H2Ox", "solid", "Dihydrate (primary standard)", 0, 0, 0, 2, 1, 0, "Colourless crystals", "Harmful"},
  {"Na2S", "solid", "Nonahydrate", 0, 0, 0, 9, 1, 0, "Colourless crystals; smell of H₂S", "Corrosive; releases H₂S with acid"},
  {"Na2EDTA", "solid", "Dihydrate (primary standard)", 0, 0, 0, 2, 1, 0, "White powder", ""},
  {"PbAc", "solid", "Trihydrate", 0, 0, 0, 3, 1, 0, "White crystals; sweet (toxic)", "Toxic; reproductive hazard"},
  {"Glc", "solid", "Anhydrous", 0, 0, 0, 0, 1, 0, "White powder", ""},
  {"Glc", "solid", "Monohydrate", 0, 0, 0, 1, 1, 0, "White powder", ""},
};
#define NB_ ((int)(sizeof B / sizeof *B))

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->addSource("supplier-specs", "Concentrated reagents: typical supplier assay and density at 20 °C (e.g. ACS reagent grade)", "", "Molarity = 10 × % × density / molar mass");
}
VITRA_EXPORT void vitra_module_ready(VitraHost *host) {
  (void)host;
  for (int i = 0; i < NB_; i++) {
    const Bottle *b = &B[i]; int r = H->reagentIndex(b->rg); if (r < 0) continue;
    Reagent *a = &H->rg[r];
    if (!strcmp(b->kind, "conc") && b->M > a->max) a->max = b->M;               /* the concentrated bottle sets the limit */
    if (!strcmp(b->kind, "solid") && !a->powder) { a->powder = 1; a->phase = -1; } /* pellets dissolve as they land (with their heat) */
    char line[640];
    snprintf(line, sizeof line, "%s\t%s\t%s\t%.6g\t%.6g\t%.6g\t%.6g\t%.6g\t%.6g\t%s\t%s", b->rg, b->kind, b->label, b->M, b->rho, b->pct, b->waters, b->assay, b->dilH, b->look, b->hazard);
    H->addInfo("bottle", line);
  }
}
