# Simuchem 0.2.0.0

Simuchem (called Vitra up to 0.1.4) is a desktop analytical chemistry bench. The interface is Java and Swing. The simulation is C,
split into modules that are loaded from the `include/` folder when Simuchem starts.

## What 0.2.0.0 brings

- **New name:** Simuchem (formerly Vitra). Internal package and library names keep `vitra` so addons keep working.
- **Addons:** libraries now live in `include/base/` (the built-in pack) and `include/<addon>/` (one folder per addon). Mods are now called addons.
- **Stockroom shelves:** Solids, Liquids and Gases, with a cylinder rack; bromine and mercury are measured by volume.
- **Stock forms:** powders, crystals, granules, pellets, flakes, beads, cubes; metals as powder, mossy, foil, ribbon, wire, turnings, shot, wool. Particle size and metal surface area set dissolution and reaction rates, and each form is drawn as itself.
- **Faster weighed delivery:** precision balance, top-loader straight into the vessel, bench and platform scales.
- **Recipe book:** plans a preparation of any substance the simulation knows from stock reagents, simulates every route, and runs the best on the bench.
- **Vessel materials:** polypropylene, PTFE, quartz, steel, porcelain, alumina, nickel and platinum ware, each with temperature, thermal-shock and chemical tolerances and a volume tolerance; a muffle furnace to 1200 °C.
- **Gases are gases.** Headspaces, closures (watch glass, cork, rubber or glass stopper, septum, screw cap)
  with burst pressures, delivery tubes between vessels, gas cylinders, bubbling, fumes and smoke
  (`phases` module).
- **Stockroom bottles.** Solids (pellets, powders, hydrates with their crystal water), concentrated
  reagents with density, % w/w and heat of dilution, bench solutions, and a prep-room custom order
  (`stockroom` module).
- **Everything takes time.** Only the bench clock moves time. Additions, pours and instruments run on
  it at realistic rates. Speeds go from 0.1× to 120×.
- **Units.** View › Units chooses a fixed unit or Auto magnitude for each quantity, and every entry
  field has its own unit picker.
- **No artificial caps.** Solutions boil at their own boiling point and freeze to ice below their
  freezing point. Dry solids heat on the hot plate (to about 500 °C), and baths run from −196 to
  600 °C. Dispense limits are gone, and refillable devices repeat their fills.
- **Dry solids and heating** (`pyrolysis` module): hydrates dehydrate, NaHCO₃ → Na₂CO₃,
  NH₄Cl sublimes, Cu(OH)₂ → CuO, UO₂ → U₃O₈ in air.
- **Delivery methods.**
  - Solids: analytical or top-loading balance, spatula, scoop, pouring from the bottle.
  - Liquids between vessels: pour from the lip, down a rod, through a funnel, Pasteur pipette,
    syringe, siphon. Rates depend on the glassware.
- **Uranium in depth.** Complexes and solids such as diuranates, studtite and uranyl phosphate.
  U(IV)/U(III) with slow air oxidation. UO₂ and U₃O₈ dissolve by surface oxidation. Depleted or
  natural isotope mix.
- **The element pass.**
  - New oxidation states: V(II–V), Cr(II), Ce(IV), Eu(II).
  - 37 precipitates from the CRC Ksp table, plus Hg(II) iodo complexes.
  - Absorption bands registered as data, with rate laws for any redox pair.
- **Glassware:** gas syringe, gas-washing bottle, three-neck and flat-bottom flasks, crucible,
  crystallizing dish. Tubes can be lifted out of the liquid or pulled out, and any vessel can be
  removed.
- **Errors with recovery.** Numerical failures are retried automatically in smaller steps. Other
  failures offer buttons such as "add what fits", "use a larger vessel", "let it overflow", retry
  and undo.
- The superheavy elements as made at accelerators (previously planned as 0.1.4.0, below), and
  glycerol (with borate esters).

0.1.0.0 moved Simuchem from the web version (0.0.8.1) to a desktop architecture with a new interface.
0.1.1.0 makes chemistry take time, and checks the data against published sources:

- **Reactions take time.** Acid–base and complex formation stay instantaneous. Precipitates
  nucleate (classical nucleation theory) and grow, and powders dissolve at rates set by surface area,
  temperature and stirring. Supersaturated solutions can wait or stay metastable. Metals dissolve at
  measured corrosion rates, and slow redox reactions follow literature rate laws: peroxide with
  iodide, permanganate with oxalate, MnO₂ catalysis, and iodate with iodide. Heat is released as
  each reaction proceeds. Given time, every vessel reaches the same equilibrium the instant solver
  gives.
- **Sourced data.** The `reference` module checks every Ksp, pKa and E° against published tables
  (Martell & Smith via Harvey, OpenStax, UW–Madison). It corrects 15 values and cites 79 as
  verified. It also adds solubility curves for 59 salts from 0 to 100 °C, and densities, rate
  constants and kinetic parameters with their sources. Reagent details and **Help › Data sources**
  show where each number comes from; values without a source are labelled model estimates.
- **0.1.1.1:** fixes instruments (most visibly the circulating bath) silently doing nothing after
  a reaction or CO₂ loss had taken material held in a solid. Solids are now always kept within
  the vessel's contents, redox draws only on dissolved material, and a rejected action shows its
  reason in red inside the instrument window.
- **0.1.4.0: the superheavy elements, as they are really made.**
  - Rf to Og can no longer be "stocked": you order **beam time** at a heavy-ion accelerator. Each
    element is made by the reaction used in practice (for example ²⁴⁸Cm(¹⁸O,5n)²⁶¹Rf at 13 nb,
    ²⁴⁴Pu(⁴⁸Ca,3–4n)²⁸⁸⁻²⁸⁹Fl at a few pb, ²⁴⁹Cf(⁴⁸Ca,3n)²⁹⁴Og at 0.5 pb), with Poisson statistics,
    a 40 % separator/gas-jet efficiency and a 2 s transfer (standard facility, model values).
    Every atom follows its own decay chain on the way and in the vessel, so what arrives is
    whatever survived: about 4 Rf atoms are present at any moment under a steady beam; no Og atom
    ever reaches a beaker; the Mc → Nh route leaves 16-hour ²⁶⁸Db at the end of its chain.
  - Two ways to use the beam: **collect, then deliver** (a run of N hours, then the survivors), or
    an **online beam** that feeds atoms into the vessel while the clock runs, the way real
    superheavy chemistry is done. The planner shows the expected yield and how many atoms can be
    present at any moment. Beams are saved with the session.
  - Nuclear data for the isotopes really used in chemistry: ²⁶¹ᵐRf (74 s), ²⁶²⁻²⁶³Db, ²⁶⁵Sg and
    its isomer, ²⁶⁷Bh, ²⁶⁹⁻²⁷⁰Hs, ²⁸³Cn, ²⁸⁸⁻²⁸⁹Fl, ²⁸⁸Mc → ²⁸⁴Nh, ²⁹²⁻²⁹³Lv, and their daughters
    down to long-lived Fm, Es and Cf isotopes (51 new nuclides, 138 in all; NUBASE2020 half-lives).
  - **Decay-event detector** (Instruments › Analysis): every α decay and fission of the atoms in a
    vessel, with energy and time, as superheavy atoms are actually identified (correlated α chains
    ending in fission). Liquid scintillation for solutions (α σ 0.12 MeV, so lines overlap) or a
    silicon detector for dry deposits (σ 25 keV, 45 % of α).
  - Aqueous chemistry by homologue, labelled as such: Rf hydrolyses like Hf, Db is a neutral
    Db(OH)₅ like Ta(V), Sg protonates like tungstate, HsO₄ deprotonates like OsO₄, Fl²⁺ follows
    Pb²⁺, Nh⁺ and Mc⁺ follow Tl⁺, Cn is held as the neutral atom. Each card says what experiments
    actually showed.
- **0.1.3.3: temperature.**
  - 93 more complexation, hydrolysis and acid–base equilibria and 40 more solids now shift with
    temperature (van 't Hoff), using reaction enthalpies from the MINTEQA2 v4 database (NIST
    Critical Stability Constants). Before this, about 85% of complexes had a fixed constant.
    Heating a nickel, copper or zinc salt solution now makes it more acidic, as hydrolysis is
    endothermic. Silver halides and metal sulfides become more soluble when hot.
  - Gypsum, calcium hydroxide and silver sulfate follow their measured solubility curves from 0 to
    100 °C, including features one enthalpy cannot give: Ca(OH)₂ is about half as soluble at
    80 °C as at 20 °C, and gypsum peaks near 40 °C.
  - Reactions with no published enthalpy (most lanthanide and actinide hydrolysis, ammine
    complexes) still use their 25 °C constant at every temperature; Details › Sources lists
    which ones were updated.
- **0.1.3.2: counting and the Winkler method.**
  - **Radiation counter** (Instruments › Analysis): a Geiger–Müller pancake probe held over the
    sample, or a liquid scintillation counter for a 1 mL aliquot. Counts are Poisson-random with
    background and GM dead time. α particles cannot leave a liquid; β particles escape by their
    energy (self-absorption) and must pass the mica window, so aged uranyl nitrate reads mostly
    from its Pa-234m daughter. The window lists which nuclides the counts come from.
  - **Mn(II) is oxidized by dissolved O₂** at Morgan's rate (−d[Mn(II)]/dt = k[Mn(II)][O₂][OH⁻]²):
    days below pH 9, seconds in strong base. With iodide and acid this makes the classic Winkler
    determination of dissolved oxygen work end to end; see the new protocol "Measure dissolved
    oxygen". An open beaker keeps absorbing O₂, so slow work reads high, as it does in real labs.
- **0.1.3.1: air.** Solutions hold dissolved O₂ (Henry's law, Sander 2023: 8.4 mg/L at 25 °C) and
  exchange it with the room. Dissolved O₂ reacts only where a measured rate law exists: Fe(II) is
  oxidized at −d[Fe(II)]/dt = k[Fe(II)]pO₂[OH⁻]² (Davison & Seed 1983), so ferrous solutions keep
  in acid, last minutes near pH 8 and turn brown within minutes as Fe(OH)₂. Element cards show
  the decay chain the simulator follows, with half-lives. Lanthanide, uranyl, U(IV), Np and Pu
  ions, bromine and chlorine water, AuCl₄⁻, PdCl₄²⁻ and IrCl₆²⁻ have colours (approximate bands).
  Potassium, rubidium and caesium on water ignite their hydrogen.
- **0.1.3.0: verified data and real decay chains.**
  - **Values checked against sources.** Hydrolysis and solubility constants for about 55 elements
    now come from the COST Action compilation (Brown & Ekberg 2016, Baes & Mesmer 1976, NEA-TDB,
    IUPAC), with the full set of hydroxo species, so Be(OH)₂, Ga, In, Sn, Bi and Zr are amphoteric
    as they should be, and uranyl, thorium and the lanthanides hydrolyse with the measured
    constants. Mercury, cadmium and palladium chloride complexes use IUPAC and Cruywagen & Kriek
    values; ion enthalpies use the CODATA key values; actinide potentials use the IUPAC evaluation.
    Values still taken from memory are labelled "recalled" in the element card.
  - **Chlorine and bromine water hydrolyse.** Cl₂ dissolves to its Henry's-law limit and gives
    HOCl, H⁺ and Cl⁻ (20 mM chlorine water has pH 1.9); bromine gives HOBr and Br₃⁻.
  - **Actinide oxidation states.** U(IV)/U(VI), Np(III)–Np(VI) and Pu(III)–Pu(VI) with their
    couples: Pu(IV) is stable in 1 M HNO₃ and disproportionates as the acid is diluted.
  - **Nuclide-level decay chains.** 87 nuclides with half-lives and branchings from Wikipedia's
    decay-chain and isotope tables. Radium-226 grows in radon-222 and its progeny (Po-218,
    Pb-214, Bi-214, Po-214, then Pb-210, Bi-210, Po-210); uranyl nitrate grows in Th-234 and
    Pa-234m over months; actinium-227 grows in Th-227 and Ra-223. Nuclides travel with their
    element when you pour, filter or transfer. Short-lived progeny sit at their secular-equilibrium
    amount even on long clock steps.
  - **Radium co-precipitates with barite** (partition coefficient 1.8), the Curies' carrier method.
  - **Salts are weighed as salts.** In the periodic table, a stock held as a compound (uranyl
    nitrate, radium chloride) is weighed and limited by the compound's mass.
- **0.1.2.0: the whole periodic table.** All 118 elements are in the stockroom (**Instruments ›
  Periodic table**, Ctrl+Shift+E, or the button above the stockroom), each in the form a
  laboratory really holds it: sodium under oil, chlorine and noble gases in cylinders, uranyl
  nitrate, a few micrograms of radium chloride, 1 atom of oganesson from an accelerator. Each
  dispense is capped at a realistic amount (from 100 g down to single atoms), shown with the
  element's hazards.
  - **Aqueous chemistry for each element:** its main aqueous form, first hydrolysis constant,
    hydroxide or oxide solid and its redox couple, from Baes & Mesmer / Brown & Ekberg, the
    standard-potential tables and the NBS enthalpies. Alkali and alkaline-earth metals react
    with water (K in about a second, Na in seconds, Li and Ca over minutes) with the right heat.
    Gold and platinum dissolve only in aqua regia, mercury and bismuth only in HNO₃, while Ti, Zr,
    Nb, Ta, W, Rh, Ir and the like stay passive. F₂ turns water into HF and O₂, Cl₂ oxidizes iodide,
    and TiCl₄ hydrolyses to hydrous TiO₂ and HCl.
  - **Radioactive decay** with real half-lives of the isotope each lab holds (Po-210, Ra-226,
    Am-241, Cf-252…, and the longest-lived isotope of every superheavy element). Daughters appear
    in solution, α decay releases helium, decay heat warms the sample, and dissolved radon escapes
    from open vessels. Below a few hundred atoms each atom decays or not at random, so superheavy
    chains play out in whole atoms. The inspector shows activity (Bq, µCi), decay
    heat and what is decaying; natural ⁴⁰K and ⁸⁷Rb count towards activity.
  - Every value carries its source in the element card. Values recalled from standard compilations
    rather than checked against a fetched copy, and estimates by analogy across a series, are
    labelled as such.
  - Known simplifications: fission fragments are counted as stable isotopes; decay branches below
    1 % are folded into the main branch; a daughter missing from the nuclide table (e.g. U-235
    from Pu-239) is counted as its element's stocked isotope; nuclides inside pump tubing lose
    their isotope identity; Ra in barite is counted as Ra-226; nuclides follow at most two decay
    modes (Db-263's 7 % EC is dropped); superheavy α energies are from approximate Q values (±0.2 MeV);
    a single accelerator facility (1 pµA, 40 %, 2 s) is assumed for every element; dissolved O₂ oxidizes only Fe(II) and metals (other O₂ reactions are treated as too slow).
- **Equipment can be removed.** The inspector lists each attachment (bath, stirrer, open to air,
  pump lines) with a Remove button; the vessel menu has **Remove equipment**.

## Release layout

    Simuchem.bat / run.sh  launcher (or simuchem.exe for a GraalVM native release)
    simuchem.jar
    include/
      base/                  the built-in module pack
        core.dll             kernel: tables, equilibrium solver, module loader, Java bridge
        chemistry.dll        components, species, minerals, reagents, indicators
        thermal.dll          heats of reaction and solution, boiling and freezing, calorimetry
        handling.dll         dosing, mixing, transfers, metered delivery, titration
        kinetics.dll         gas exchange, nucleation, timed relaxation, dry vessels
        redox.dll            metals, gases, redox couples and their rates
        solvents.dll         toluene and octanol phases, extraction
        equipment.dll        glassware, pumps and lines, centrifuge, filtration
        optics.dll           colour, absorbance spectra, polarimetry
        chromatography.dll   HPLC
        electrochem.dll      electrodes, galvanic cells
        reference.dll        literature constants, solubility curves, rate data, citations
        elements.dll         all 118 elements, their aqueous chemistry, radioactive decay
        phases.dll           gas headspace, bubbling, powders and suspensions
        stockroom.dll        stock bottles, grades and forms
        pyrolysis.dll        heating dry solids: dehydration, decomposition, sublimation
      myaddon/               an addon: any libraries in one folder
    addon-sdk/               vitra.h, the addon guide and an example addon

The built-in pack is `include/base/`. Its sixteen libraries are hardcoded in core, load first in a
fixed order, and are all required: a missing or failing built-in stops startup with an
"installation damaged" message. Every other folder in `include/` is an **addon**. Addons load
afterwards, folder by folder in alphabetical order, and the libraries inside each folder
alphabetically. Each library is isolated: one that fails is rolled back and skipped, and one that
tries to take a built-in's name is refused. **Help › Modules** lists what loaded, from which pack,
and what each addon replaced. `--safe` starts without addons. See `addons/README.md` to write one;
`addons/example` adds sodium iodide. A pre-0.2 flat `sim/` folder is still read if `include/` is absent.

## Building

You need a JDK 21+ and a C compiler (gcc/clang, MSVC or MinGW). `JAVA_HOME` must point to the JDK,
because core includes `jni.h`.

| Task | Linux / macOS | Windows |
|---|---|---|
| Development build (`build/simuchem.jar` + `build/include/base/`) | `./build.sh` | `build.bat` |
| Run it | `./run.sh` | `run.bat` |
| Native release in `dist/vitra/` (needs `GRAALVM_HOME`) | `./release.sh` | `release.bat` |
| Collect Swing metadata, then release | `./release.sh --trace` | `release.bat --trace` |
| Fallback app image with a bundled JVM | `./package-jpackage.sh` | — |

Windows DLLs can also be cross-compiled on Linux with clang and lld-link, without Visual Studio:
`native/build-windows-cross.sh` writes them to `build/include-win/base/`. They depend only on `kernel32.dll`
and `ucrtbase.dll`, using the small runtime shim in `native/win/`.

The C libraries alone can also be built with CMake: `cmake -S native -B build/cmake && cmake --build build/cmake --config Release`.

**About native-image and Swing.** AWT and Swing use reflection and JNI that native-image cannot see
by itself. `packaging/graal/META-INF/native-image/vitra/` already declares the JNI entry that core
uses to raise errors. For Swing, run `release --trace` once on each OS: the tracing agent records
what Swing uses while you open each window, and later builds reuse it. Repeat it after UI changes.

Options: `--safe` skips addons. `--include DIR` (or `-Dvitra.sim=DIR`; `--sim` still works) uses another include folder.

## Data

The session autosaves every 5 seconds and on exit to:
- `%APPDATA%\Simuchem` on Windows
- `~/Library/Application Support/Simuchem` on macOS
- `$XDG_DATA_HOME/vitra` (or `~/.local/share/vitra`) on Linux

Session files use the 0.0.8 web format, so saves move both ways between versions. Desktop vessel
positions are an extra field, which the web version ignores.

## Using the bench

- **Stockroom** (left): drag a reagent onto a vessel, or double-click it to dispense into the
  selected vessel.
- **Bench**: drag vessels to arrange them, or drop one vessel onto another to pour. Right-click for
  the vessel menu. Double-click a vessel for its full analysis, or empty bench space to add
  glassware. Delete empties the selected vessel; F2 renames it.
- **Inspector** (right): the pH meter, measurements, notes, and tabs for species, phases, redox and
  history.
- **Instruments** open in separate windows that stay live while the clock runs.
- **Ctrl+K** opens the command palette. Ctrl+Z and Ctrl+Y undo and redo. F5 pauses or resumes the clock. F1 opens the manual.

## Source layout

    native/include/vitra.h    module ABI (ABI 4)
    native/core/              kernel and JNI bridge
    native/modules/           the twelve built-in modules
    native/data/              stored source data and elements_chem.py (generates elements_data.h)
    src/vitra/core/           Java model: catalog, lab, typed operations, protocols, JSON
    src/vitra/ui/             Swing interface
    test/                     C vs JS fidelity harness, smoke and UI tests
