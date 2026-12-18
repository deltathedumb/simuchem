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

/* size: particle diameter, sheet thickness or wire diameter of the form (cm, 0: the stock's default); form: VITRA_FORM_*.
   kind neat: a pure liquid measured by volume (rho, g/mL); kind gas: a cylinder (M unused). */
typedef struct { const char *rg, *kind, *label; double M, rho, pct, waters, assay, dilH; const char *look, *hazard; double size; int form; } Bottle;
#define F(form) VITRA_FORM_##form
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
  {"NaOH", "solid", "Pellets (≥ 98 %)", 0, 0, 0, 0, .98, 0, "White pellets; absorb water and CO₂ from the air", "Corrosive; dissolves with much heat", .6, F(PELLETS)},
  {"NaOH", "solid", "Flakes (≥ 98 %)", 0, 0, 0, 0, .98, 0, "White flakes; dissolve faster than pellets", "Corrosive; dissolves with much heat", .08, F(FLAKES)},
  {"NaOH", "solid", "Microprills (≥ 98 %)", 0, 0, 0, 0, .98, 0, "Small white beads, about 1 mm; pour freely", "Corrosive; dissolves with much heat", .1, F(BEADS)},
  {"KOH", "solid", "Pellets (≈ 85 %, rest water)", 0, 0, 0, 0, .85, 0, "White pellets; deliquescent", "Corrosive; dissolves with much heat", .6, F(PELLETS)},
  {"KOH", "solid", "Flakes (≈ 90 %)", 0, 0, 0, 0, .90, 0, "White flakes; deliquescent", "Corrosive; dissolves with much heat", .08, F(FLAKES)},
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
  /* the same substance in different grain sizes: finer grains dissolve faster (kinetics module) */
  {"NaCl", "solid", "Crystalline (ACS)", 0, 0, 0, 0, 1, 0, "Colourless cubic crystals, about 0.5 mm", "", .05, F(CRYSTALS)},
  {"NaCl", "solid", "Fine powder (milled)", 0, 0, 0, 0, 1, 0, "White powder, about 30 µm", "", .003, F(POWDER)},
  {"NaCl", "solid", "Rock salt (lumps)", 0, 0, 0, 0, .99, 0, "Coarse lumps, about 5 mm", "", .5, F(LUMPS)},
  {"KCl", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals", "", .05, F(CRYSTALS)},
  {"KCl", "solid", "Fine powder", 0, 0, 0, 0, 1, 0, "White powder", "", .003, F(POWDER)},
  {"KNO3", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless prisms", "Oxidizer", .08, F(CRYSTALS)},
  {"KNO3", "solid", "Prills (fertilizer grade)", 0, 0, 0, 0, .99, 0, "White beads, about 2 mm", "Oxidizer", .2, F(BEADS)},
  {"NaNO3", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals", "Oxidizer", .05, F(CRYSTALS)},
  {"NH4NO3", "solid", "Prills", 0, 0, 0, 0, 1, 0, "White beads, about 2 mm", "Oxidizer", .2, F(BEADS)},
  {"NH4NO3", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals", "Oxidizer", .05, F(CRYSTALS)},
  {"NH4Cl", "solid", "Granular", 0, 0, 0, 0, 1, 0, "White granules", "Harmful", .1, F(GRANULES)},
  {"NH4Cl", "solid", "Fine powder", 0, 0, 0, 0, 1, 0, "White powder", "Harmful", .005, F(POWDER)},
  {"AmmS", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals", "", .08, F(CRYSTALS)},
  {"NaHCO3", "solid", "Powder", 0, 0, 0, 0, 1, 0, "White powder, about 80 µm", "", .008, F(POWDER)},
  {"NaHCO3", "solid", "Granular", 0, 0, 0, 0, 1, 0, "White granules", "", .05, F(GRANULES)},
  {"K2CO3", "solid", "Granular (anhydrous)", 0, 0, 0, 0, 1, 0, "White granules; hygroscopic", "Irritant", .08, F(GRANULES)},
  {"KI", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals; yellow with age (iodine)", "", .05, F(CRYSTALS)},
  {"KI", "solid", "Fine powder", 0, 0, 0, 0, 1, 0, "White powder", "", .004, F(POWDER)},
  {"KBr", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals", "", .05, F(CRYSTALS)},
  {"KBr", "solid", "FT-IR grade powder", 0, 0, 0, 0, 1, 0, "Fine white powder (keep dry)", "", .002, F(POWDER)},
  {"AgNO3", "solid", "Crystals", 0, 0, 0, 0, 1, 0, "Colourless crystals; darken in light", "Corrosive; stains skin black; oxidizer", .1, F(CRYSTALS)},
  {"AgNO3", "solid", "Fine crystals", 0, 0, 0, 0, 1, 0, "Small colourless crystals", "Corrosive; stains skin black; oxidizer", .01, F(CRYSTALS)},
  {"KMnO4", "solid", "Crystals", 0, 0, 0, 0, 1, 0, "Dark purple needles with a metallic sheen", "Oxidizer; harmful", .05, F(CRYSTALS)},
  {"KMnO4", "solid", "Fine powder", 0, 0, 0, 0, 1, 0, "Purple-black powder", "Oxidizer; harmful", .004, F(POWDER)},
  {"K2Cr2O7", "solid", "Crystals", 0, 0, 0, 0, 1, 0, "Orange-red crystals", "Carcinogen; oxidizer", .08, F(CRYSTALS)},
  {"K2CrO4", "solid", "Crystals", 0, 0, 0, 0, 1, 0, "Yellow crystals", "Carcinogen", .05, F(CRYSTALS)},
  {"KIO3", "solid", "Crystalline powder", 0, 0, 0, 0, 1, 0, "White powder (primary standard)", "Oxidizer", .01, F(POWDER)},
  {"KSCN", "solid", "Crystals", 0, 0, 0, 0, 1, 0, "Colourless crystals; deliquescent; dissolve with cooling", "Harmful", .05, F(CRYSTALS)},
  {"BaNit", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "White crystals", "Toxic; oxidizer", .05, F(CRYSTALS)},
  {"PbNit", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "White crystals", "Toxic; oxidizer", .05, F(CRYSTALS)},
  {"CuSO4", "solid", "Pentahydrate, large crystals", 0, 0, 0, 5, 1, 0, "Blue crystals up to 1 cm", "Harmful; toxic to aquatic life", .6, F(CRYSTALS)},
  {"CuSO4", "solid", "Pentahydrate, fine powder", 0, 0, 0, 5, 1, 0, "Pale blue powder", "Harmful; toxic to aquatic life", .005, F(POWDER)},
  {"H3Cit", "solid", "Fine granular", 0, 0, 0, 0, 1, 0, "White granules, about 0.3 mm", "Eye irritant", .03, F(GRANULES)},
  {"H2Tart", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals", "Eye irritant", .05, F(CRYSTALS)},
  {"Boric", "solid", "Powder", 0, 0, 0, 0, 1, 0, "White powder", "Reproductive hazard", .005, F(POWDER)},
  {"Boric", "solid", "Crystals (flakes)", 0, 0, 0, 0, 1, 0, "Colourless pearly flakes", "Reproductive hazard", .1, F(FLAKES)},
  {"Urea", "solid", "Prills", 0, 0, 0, 0, 1, 0, "White beads, about 2 mm", "", .2, F(BEADS)},
  {"Urea", "solid", "Crystalline", 0, 0, 0, 0, 1, 0, "Colourless crystals; dissolve with cooling", "", .05, F(CRYSTALS)},
  {"Suc", "solid", "Granulated", 0, 0, 0, 0, 1, 0, "White crystals, about 0.5 mm", "", .05, F(CRYSTALS)},
  {"Suc", "solid", "Powdered (icing)", 0, 0, 0, 0, .97, 0, "Fine white powder (3 % starch)", "", .003, F(POWDER)},
  {"Suc", "solid", "Cubes", 0, 0, 0, 0, 1, 0, "Pressed cubes, 1.2 cm", "", 1.2, F(CUBES)},
  {"Gly", "solid", "Crystalline powder", 0, 0, 0, 0, 1, 0, "White powder", "", .01, F(POWDER)},
  {"Caf", "solid", "Powder (anhydrous)", 0, 0, 0, 0, 1, 0, "White powder; bitter", "Harmful if swallowed", .005, F(POWDER)},
  {"Bz", "solid", "Flakes", 0, 0, 0, 0, 1, 0, "Colourless flakes", "Irritant", .1, F(FLAKES)},
  {"Sal", "solid", "Crystalline powder", 0, 0, 0, 0, 1, 0, "White needles", "Harmful", .01, F(CRYSTALS)},
  {"CaC", "solid", "Precipitated powder", 0, 0, 0, 0, 1, 0, "White powder, about 20 µm", "", .002, F(POWDER)},
  {"CaC", "solid", "Calcite crystals", 0, 0, 0, 0, 1, 0, "Clear rhombohedral pieces, about 5 mm", "", .5, F(CRYSTALS)},
  {"Marble", "solid", "Chips", 0, 0, 0, 0, 1, 0, "White chips, about 5 mm", "", 0, F(CHIPS)},
  {"Marble", "solid", "Powder (ground marble)", 0, 0, 0, 0, 1, 0, "Off-white powder", "", .005, F(POWDER)},
  {"CaHyd", "solid", "Powder (slaked lime)", 0, 0, 0, 0, 1, 0, "White powder", "Irritant", 0, F(POWDER)},
  {"MgHyd", "solid", "Powder", 0, 0, 0, 0, 1, 0, "White powder", "", 0, F(POWDER)},
  /* metals: the area of the pieces sets how fast they react (redox module) */
  {"mZn", "solid", "Granules (3 mm)", 0, 0, 0, 0, 1, 0, "Grey granules", "", .3, F(GRANULES)},
  {"mZn", "solid", "Mossy", 0, 0, 0, 0, 1, 0, "Crinkled grey crusts; much more surface than granules", "", .05, F(MOSSY)},
  {"mZn", "solid", "Dust (< 10 µm)", 0, 0, 0, 0, 1, 0, "Grey powder", "Flammable solid; reacts briskly with acid", .0008, F(POWDER)},
  {"mZn", "solid", "Foil (0.25 mm)", 0, 0, 0, 0, 1, 0, "Grey foil", "", .025, F(SHEET)},
  {"mCu", "solid", "Turnings", 0, 0, 0, 0, 1, 0, "Curled copper strips", "", .05, F(TURNINGS)},
  {"mCu", "solid", "Wire (1 mm)", 0, 0, 0, 0, 1, 0, "Bare copper wire", "", .1, F(WIRE)},
  {"mCu", "solid", "Foil (0.1 mm)", 0, 0, 0, 0, 1, 0, "Bright copper foil", "", .01, F(SHEET)},
  {"mCu", "solid", "Powder (45 µm)", 0, 0, 0, 0, 1, 0, "Red-brown powder", "", .0045, F(POWDER)},
  {"mCu", "solid", "Shot (2 mm)", 0, 0, 0, 0, 1, 0, "Copper beads", "", .2, F(SHOT)},
  {"mFe", "solid", "Filings", 0, 0, 0, 0, 1, 0, "Grey filings, about 0.5 mm", "", .05, F(GRANULES)},
  {"mFe", "solid", "Powder (reduced, 10 µm)", 0, 0, 0, 0, 1, 0, "Dark grey powder", "Flammable solid", .001, F(POWDER)},
  {"mFe", "solid", "Steel wool (fine)", 0, 0, 0, 0, .98, 0, "Fine fibres about 50 µm", "Burns in air when lit", .005, F(WOOL)},
  {"mFe", "solid", "Nails", 0, 0, 0, 0, .98, 0, "Bright steel nails, 3 mm", "", .3, F(WIRE)},
  {"mMg", "solid", "Ribbon", 0, 0, 0, 0, 1, 0, "Silvery ribbon, 0.2 mm × 3 mm", "Flammable; burns with blinding light", .02, F(SHEET)},
  {"mMg", "solid", "Turnings", 0, 0, 0, 0, 1, 0, "Silvery curls", "Flammable", .03, F(TURNINGS)},
  {"mMg", "solid", "Powder (100 µm)", 0, 0, 0, 0, 1, 0, "Grey powder", "Flammable solid; keep away from water and acids", .01, F(POWDER)},
  {"mAl", "solid", "Foil (16 µm)", 0, 0, 0, 0, 1, 0, "Thin shiny foil", "", .0016, F(SHEET)},
  {"mAl", "solid", "Granules", 0, 0, 0, 0, 1, 0, "Grey granules, about 3 mm", "", .3, F(GRANULES)},
  {"mAl", "solid", "Powder (20 µm)", 0, 0, 0, 0, 1, 0, "Grey powder", "Flammable solid", .002, F(POWDER)},
  {"mAl", "solid", "Wire (1 mm)", 0, 0, 0, 0, 1, 0, "Aluminium wire", "", .1, F(WIRE)},
  {"mAg", "solid", "Powder (100 µm)", 0, 0, 0, 0, 1, 0, "Grey powder", "", .01, F(POWDER)},
  {"mAg", "solid", "Wire (0.5 mm)", 0, 0, 0, 0, 1, 0, "Silver wire", "", .05, F(WIRE)},
  {"mAg", "solid", "Foil (0.025 mm)", 0, 0, 0, 0, 1, 0, "Silver foil", "", .0025, F(SHEET)},
  {"mPb", "solid", "Shot (3 mm)", 0, 0, 0, 0, 1, 0, "Dull grey beads", "Toxic", .3, F(SHOT)},
  {"mPb", "solid", "Foil (0.3 mm)", 0, 0, 0, 0, 1, 0, "Soft grey sheet", "Toxic", .03, F(SHEET)},
  {"mPb", "solid", "Granules", 0, 0, 0, 0, 1, 0, "Grey granules", "Toxic", .15, F(GRANULES)},
  {"mNi", "solid", "Powder (10 µm)", 0, 0, 0, 0, 1, 0, "Grey powder", "Carcinogen; sensitizer", .001, F(POWDER)},
  {"mNi", "solid", "Wire (0.5 mm)", 0, 0, 0, 0, 1, 0, "Nickel wire", "Sensitizer", .05, F(WIRE)},
  {"mNi", "solid", "Foil (0.1 mm)", 0, 0, 0, 0, 1, 0, "Nickel foil", "Sensitizer", .01, F(SHEET)},
  {"mMnO2", "solid", "Powder (activated)", 0, 0, 0, 0, 1, 0, "Black powder", "Harmful; oxidizer", .001, F(POWDER)},
  {"mMnO2", "solid", "Granular (1 mm)", 0, 0, 0, 0, 1, 0, "Black granules; far less surface, so slower catalysis", "Harmful; oxidizer", .1, F(GRANULES)},
  /* liquid elements: measured by volume, poured or pipetted */
  {"el:Br", "neat", "Liquid bromine (≥ 99.5 %)", 19.42, 3.1028, 99.5, 0, 1, 0, "Dark red-brown liquid; red-brown vapour", "Very toxic; severe burns; handle in a fume hood", 0, F(LIQUID)},
  {"el:Hg", "neat", "Mercury (triple-distilled)", 67.47, 13.534, 99.99, 0, 1, 0, "Silvery liquid", "Toxic vapour; clean spills at once", 0, F(LIQUID)},
  /* gases: compressed or liquefied in cylinders, fed through a regulator (Workbench gas line) */
  {"HCl", "gas", "Cylinder, anhydrous (≥ 99.8 %)", 0, 0, 0, 0, 1, 0, "Colourless gas; fumes in moist air", "Toxic; corrosive", 0, 0},
  {"NH3", "gas", "Cylinder, anhydrous (≥ 99.98 %)", 0, 0, 0, 0, 1, 0, "Colourless gas; pungent", "Toxic; corrosive", 0, 0},
  {"CO2", "gas", "Cylinder (≥ 99.8 %)", 0, 0, 0, 0, 1, 0, "Colourless gas", "Asphyxiant in quantity", 0, 0},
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
    if (!strcmp(b->kind, "solid") && !a->powder) a->powder = 1;   /* sold as a solid too (a solubility curve gives it a solid phase) */
    char line[640];
    snprintf(line, sizeof line, "%s\t%s\t%s\t%.6g\t%.6g\t%.6g\t%.6g\t%.6g\t%.6g\t%s\t%s\t%.6g\t%d", b->rg, b->kind, b->label, b->M, b->rho, b->pct, b->waters, b->assay, b->dilH, b->look, b->hazard, b->size, b->form);
    H->addInfo("bottle", line);
  }
  /* How each stock is kept (the stockroom's Solids / Liquids / Gases shelves). Unlisted stocks: powders and
     metals are solids, the rest liquids. Gases are listed with their solutions. */
  static const char *STATE[][2] = {{"HCl", "gas"}, {"NH3", "gas"}, {"CO2", "gas"}, {"el:Br", "liquid"}, {"el:Hg", "liquid"}};
  for (size_t i = 0; i < sizeof STATE / sizeof *STATE; i++) if (H->reagentIndex(STATE[i][0]) >= 0) {
    char line[96]; snprintf(line, sizeof line, "%s\t%s", STATE[i][0], STATE[i][1]); H->addInfo("state", line); }
  /* Gas cylinders on the rack: gas, name, grade, appearance, hazard. */
  static const char *CYL[][5] = {
    {"N2", "Nitrogen", "≥ 99.998 % (oxygen-free)", "Colourless, odourless", "Asphyxiant"},
    {"O2", "Oxygen", "≥ 99.5 %", "Colourless, odourless", "Oxidizer: keep oil and grease away"},
    {"H2", "Hydrogen", "≥ 99.999 %", "Colourless, odourless", "Extremely flammable"},
    {"Ar", "Argon", "≥ 99.998 %", "Colourless, odourless", "Asphyxiant"},
    {"He", "Helium", "≥ 99.996 %", "Colourless, odourless", "Asphyxiant"},
    {"Ne", "Neon", "≥ 99.99 %", "Colourless, odourless", "Asphyxiant"},
    {"Kr", "Krypton", "≥ 99.99 % (lecture bottle)", "Colourless, odourless", "Asphyxiant"},
    {"Xe", "Xenon", "≥ 99.99 % (lecture bottle)", "Colourless, odourless", "Asphyxiant"},
    {"CO2", "Carbon dioxide", "≥ 99.8 %", "Colourless; faintly acidic odour", "Asphyxiant in quantity"},
    {"NH3", "Ammonia, anhydrous", "≥ 99.98 % (liquefied)", "Colourless; pungent", "Toxic; corrosive"},
    {"HCl", "Hydrogen chloride", "≥ 99.8 % (liquefied)", "Colourless; fumes in moist air", "Toxic; corrosive"},
    {"Cl2", "Chlorine", "≥ 99.5 % (liquefied)", "Yellow-green; choking odour", "Very toxic; oxidizer"},
    {"H2S", "Hydrogen sulfide", "≥ 99.5 % (lecture bottle)", "Colourless; rotten-egg odour that fades as it poisons", "Very toxic; flammable"},
    {"NO", "Nitric oxide", "≥ 99.5 % (lecture bottle)", "Colourless; turns brown in air", "Very toxic; oxidizer"},
    {"NO2", "Nitrogen dioxide", "≥ 99.5 % (lecture bottle)", "Red-brown", "Very toxic; oxidizer"}};
  for (size_t i = 0; i < sizeof CYL / sizeof *CYL; i++) if (H->gasIndex(CYL[i][0]) >= 0) {
    char line[400]; snprintf(line, sizeof line, "%s\t%s\t%s\t%s\t%s", CYL[i][0], CYL[i][1], CYL[i][2], CYL[i][3], CYL[i][4]); H->addInfo("cylinder", line); }
}
