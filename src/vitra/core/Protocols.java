package vitra.core;

import java.util.*;
import java.util.function.Predicate;

/** Guided experiments: starting setup, objective, method and a success check on vessels A and B. */
public final class Protocols {
  private Protocols() {}
  public record Aliquot(String reagent, double v, double M) {}
  public record Protocol(String title, String domain, String objective, String method, List<Aliquot> aliquots,
                         String stock, double amount, double M, Predicate<Lab> check) {}
  private static Aliquot a(String r, double v, double M) { return new Aliquot(r, v, M); }
  private static Vessel A(Lab l) { return l.b.get(0); }
  private static Vessel B(Lab l) { return l.b.size() > 1 ? l.b.get(1) : l.b.get(0); }
  private static double pH(Vessel v) { return v.read().pH(); }
  private static double c(Vessel v, String s) { return v.v() > 0 ? v.read().c(s) : 0; }
  private static double solid(Vessel v, String p) { int i = Sim.cat.phase(p); return i < 0 ? 0 : v.read().solid(i); }
  private static double el(Vessel v, String m) { int i = Sim.cat.metal(m); return i < 0 ? 0 : v.el(i); }
  private static double gasOut(Vessel v, String g) { int i = Sim.cat.gas(g); return i < 0 ? 0 : v.gasOut(i); }
  private static double orgN(Vessel v, String key) { for (var m : Sim.cat.markers) if (m.key().equals(key)) return v.orgN(m.index()); return 0; }
  private static double sumN(Vessel v) { double s = 0; for (int k = 0; k < Sim.cat.components.size(); k++) s += v.n(k); return s; }
  public static double spectrumAt(Vessel v, double nm) { return Sim.op("spectrum", null, new Object[]{v}, 1, 1, 1, nm)[0]; }
  public static double rotation(Vessel v, double path) { return Sim.op("rotation", null, new Object[]{v}, path)[0]; }

  public static final List<Protocol> ALL = List.of(
    new Protocol("Open bench", "Sandbox", "Explore the three prepared samples.", "A contains copper sulfate, B contains bromothymol blue in a phosphate buffer, and C contains phenolphthalein in base. Try sodium hydroxide in A. Open Instruments for more tools.",
      List.of(a("CuSO4", 120, .06), a("NaH2P", 45, .05), a("NaOH", 70, .03)), "NaOH", 10, .1, null),
    new Protocol("Clean bench", "Sandbox", "Start a new investigation.", "Add glassware from the Bench menu. Search the stockroom by name or formula, then drag a reagent onto a vessel.",
      List.of(), "water", 50, 0, null),
    new Protocol("Find the endpoint", "Titrimetry", "Bring A to pH 7.00 ± 0.03.", "Use the burette on the 25 mL, 0.100 M acid sample. Inspect the derivative curve. Heat of neutralization shifts the endpoint slightly.",
      List.of(a("HCl", 25, .1)), "NaOH", 25, .1, l -> A(l).n("Cl") > 2.49 && Math.abs(pH(A(l)) - 7) < .03 && A(l).n("Na") > 2.49),
    new Protocol("Build an acetate buffer", "Acid–base", "Prepare a buffer in A with pH 4.75 ± 0.03.", "Start with 25 mL of 0.1 M acetic acid. Try half-neutralization, then compensate for activity. Compare ideal and corrected pH in the analysis.",
      List.of(a("HAc", 25, .1)), "NaOH", 12.5, .1, l -> A(l).n("Ac") >= 2.49 && c(A(l), "HAc") > .01 && Math.abs(pH(A(l)) - 4.75) < .03),
    new Protocol("Recover chalk", "Gravimetry", "Isolate 490–501 mg of calcium carbonate in A.", "Combine carbonate with calcium chloride in A. Filter the full slurry into an empty receiver. The retained solids stay in A. Check the dry mass.",
      List.of(a("CaCl2", 50, .1)), "Na2CO3", 50, .1, l -> A(l).v() == 0 && solid(A(l), "CaC") > 4.89 && A(l).read().mass() <= 501),
    new Protocol("Dissolve the precipitate", "Coordination", "Bind over 65% of the copper in A as tetraammine.", "Begin with copper sulfate. Add ammonia in stages. Follow the hydroxide suspension, then inspect the dissolved ammine complexes at high ligand concentration.",
      List.of(a("CuSO4", 20, .005)), "NH3", 10, 1, l -> A(l).n("Cu") > .099 && c(A(l), "CuN4") * A(l).v() / A(l).n("Cu") > .65),
    new Protocol("Amphoteric aluminum", "Speciation", "Convert over 95% of Al in A to Al(OH)₄⁻.", "Add base in small portions and inspect the phases after each dose. A solid forms at intermediate pH and dissolves in excess base.",
      List.of(a("AlCl3", 25, .02)), "NaOH", 5, .1, l -> A(l).n("Al") > .49 && c(A(l), "AlOH4") * A(l).v() / A(l).n("Al") > .95),
    new Protocol("Grow crystals", "Crystallization", "Produce 1–3 g of niter in A at 20 °C.", "Weigh 5 g KNO₃ into 10 mL of water. Use a bath to reach 50 °C, then cool to 20 °C. Watch the saturation change.",
      List.of(a("water", 10, 0)), "KNO3", 10, .1, l -> solid(A(l), "Niter") > 10 && solid(A(l), "Niter") < 29.7 && Math.abs(A(l).t() - 20) < .15),
    new Protocol("Collect a fraction", "Distillation", "Collect 10–30 mL in B, enriched to at least 25% ethanol by volume.", "The round-bottom flask holds 100 mL of a 2 M ethanol solution. Use the still, set coolant flow and heat input, then look at the head temperature and distillate.",
      List.of(a("Et", 100, 2)), "water", 20, 0, l -> B(l).v() >= 10 && B(l).v() <= 30 && B(l).n("Et") * .05837 / B(l).v() > .25 && A(l).v() < 91),
    new Protocol("Build a Daniell cell", "Electrochemistry", "Deposit at least 5 mg of Cu from B.", "A contains zinc sulfate. B contains copper sulfate. Connect zinc on the left and copper on the right. Set the load and run a discharge. Watch the ion balances and cell potential.",
      List.of(a("ZnSO4", 100, .1), a("CuSO4", 100, .1)), "ZnSO4", 10, .1, l -> A(l).n("Zn") > 10.0787 && B(l).n("Cu") < 9.9213 && B(l).n("K") > .157),
    new Protocol("Pellet a suspension", "Centrifugation", "Recover a pellet with over 99% of solids settled in A.", "Add 5 mL of 0.1 M carbonate to the calcium solution. Use a centrifuge to separate the suspension. Decant the supernatant into B.",
      List.of(a("CaCl2", 5, .1)), "Na2CO3", 5, .1, l -> A(l).susp() < .01 && A(l).read().mass() > 40 && B(l).v() > 5),
    new Protocol("Dilute a standard", "Volumetry", "Make exactly 100 mL of 10.00 mM NaCl in B.", "Use the Class A pipette to transfer an aliquot from the 0.1 M standard in A. Bring B to its calibration line with water.",
      List.of(a("NaCl", 50, .1)), "water", 10, 0, l -> Math.abs(B(l).v() - 100) < 1e-6 && Math.abs(B(l).n("Na") - 1) < .001 && Math.abs(B(l).n("Cl") - 1) < .001),
    new Protocol("Red complex", "Spectrophotometry", "Reach an absorbance of 0.55 ± 0.05 at 447 nm, 1 cm in A.", "The cuvette contains dilute acidified ferric nitrate. Dose thiocyanate with a micropipette. Use the spectrometer to read the simulated band.",
      List.of(a("FeNit", 2, .002)), "KSCN", .03, .01, l -> c(A(l), "FeSCN") > 0 && Math.abs(spectrumAt(A(l), 447) - .55) < .05),
    new Protocol("Degas a sample", "Gas transfer", "Release at least 1 mmol of CO₂ from A.", "Enable exchange with room air and stir the carbonated sample. Advance time and compare pH with the covered sample B.",
      List.of(a("CO2", 100, .025), a("CO2", 100, .025)), "water", 10, 0, l -> A(l).gas() >= 1),
    new Protocol("Invert sugar", "Kinetics", "Bring the rotation of A below zero at 1 dm.", "A contains acidified sucrose. Set the bath to 60 °C, then use the polarimeter to monitor rotation over 1800 seconds. B is a control with no added acid.",
      List.of(a("Suc", 50, .2), a("Suc", 50, .2)), "Suc", 10, .1, l -> A(l).n("Fru") > 7 && rotation(A(l), 1) < 0),
    new Protocol("Prime a transfer line", "Flow systems", "Deliver 20.00 ± 0.01 mL of the saline feed into B.", "Connect A to B with a pump. Select Fill to target mL and set 20. Advance time far enough to fill the tubing and the receiver. Inspect the tubing inventory before draining.",
      List.of(a("NaCl", 50, .1)), "NaCl", 10, .1, l -> Math.abs(B(l).v() - 20) < .01 && A(l).v() < 29.99 && Math.abs(B(l).n("Cl") - 2) < .001),
    new Protocol("Hand titration", "Volumetric analysis", "Place A within ± 0.05 pH of neutral by manual addition.", "A contains 0.100 M acid. Fill the burette with the solution in B. The tip starts empty. Prime it before resetting the counter. Deliver in coarse strokes and step down near the transition.",
      List.of(a("HCl", 10, .1), a("NaOH", 50, .1)), "NaOH", 10, .1, l -> B(l).v() < 40 && Math.abs(pH(A(l)) - 7) < .05 && A(l).n("Na") > .99),
    new Protocol("Partition a mixture", "Solvent extraction", "Extract at least 88% of benzoic acid while leaving at least 80% of caffeine in A’s water phase.", "A contains 25 mL each of 5 mM benzoic acid and caffeine. Add octanol with Liquid extraction. Compare the aqueous and upper-layer inventories, then change pH and repeat.",
      List.of(a("Bz", 25, .005)), "NaOH", 2, .1, l -> orgN(A(l), "Bz") > .11 && A(l).n("Caf") >= .1),
    new Protocol("Collect the first peak", "Chromatography", "Isolate over 2 nmol of caffeine in B at over 99% marker purity.", "A contains a four-component marker standard. Preview Liquid chromatography and use the fraction valve to collect the first peak in B. Inspect B afterwards.",
      List.of(a("Caf", 10, .001)), "Caf", 1, .001, l -> B(l).n("Caf") > 2e-6 && B(l).n("Caf") / sumN(B(l)) > .99 && A(l).v() < 40),
    new Protocol("Explore toluene", "Phase equilibrium", "Transfer 35–40% of the benzoic acid into the upper layer.", "A is a separatory funnel with 100 mL of 0.010 M benzoic acid. Add toluene from the solvent shelf, then use Liquid extraction to mix and settle. Inspect both phases and the vapor pressure curve.",
      List.of(a("Bz", 100, .01)), "Tol", 10, 9.358, l -> A(l).toluene() && orgN(A(l), "Bz") > .35 && orgN(A(l), "Bz") < .40),
    new Protocol("Resolve a heat pulse", "Calorimetry", "Transfer 275–285 J to the cup in A, keeping the final temperature above 25.5 °C.", "A and B hold 50 mL of 0.1 M acid and base respectively. Use Mix solutions in the calorimeter. Compare probe lag, thermal leakage and the adiabatic prediction.",
      List.of(a("HCl", 50, .1), a("NaOH", 50, .1)), "water", 10, 0, l -> A(l).q() > 275 && A(l).q() < 285 && A(l).t() > 25.5),
    new Protocol("Cool by dissolution", "Calorimetry", "Measure a cooling pulse of at least 100 J from the salt in A.", "Select Dissolve salt in the calorimeter and use potassium chloride in the water sample. Inspect the negative heat pulse and the temperature trace.",
      List.of(a("water", 50, 0)), "KCl", 10, .1, l -> A(l).q() < -100 && A(l).n("K") > 6),
    new Protocol("Silver tree", "Redox", "Deposit at least 200 mg of silver metal in A.", "A holds 50 mL of 0.05 M silver nitrate. Weigh copper turnings into it. The solution turns blue as copper(II) forms and silver deposits.",
      List.of(a("AgNO3", 50, .05)), "mCu", 150, 0, l -> el(A(l), "Ag") * 107.868 >= 200),
    new Protocol("Zinc meets acid", "Redox", "Release at least 5 mmol of hydrogen from A.", "A holds 50 mL of 1 M hydrochloric acid. Weigh zinc granules into it. Watch the temperature, pH and gas evolved. Granules react slowly at room temperature (about 1.5 mmol of H₂ an hour): warm the acid in the bath, stir, add more zinc, or advance the clock. Magnesium ribbon finishes in a minute. Try copper too: it stays unreacted.",
      List.of(a("HCl", 50, 1)), "mZn", 400, 0, l -> gasOut(A(l), "H2") >= 5),
    new Protocol("Permanganate titration", "Redox titration", "Oxidize over 99.9% of the iron(II) in A with less than 0.01 mmol excess permanganate.", "A holds 25 mL of 0.1 M iron(II) sulfate acidified with sulfuric acid. Titrate with 0.02 M KMnO₄. The first lasting pink marks the end point. Confirm with the spectrometer at 528 nm.",
      List.of(a("FeSO4", 25, .1)), "KMnO4", 25, .02, l -> A(l).n("Fe3") > 2.4975 && A(l).n("Fe") < .0025 && A(l).n("MnO4") < .01),
    new Protocol("Iodometric titration", "Redox titration", "Reduce over 99.9% of the iodine in A with less than 0.05 mmol excess thiosulfate.", "A holds 20 mL of 0.05 M iodine in potassium iodide with starch. Titrate with 0.1 M sodium thiosulfate until the blue-black color disappears.",
      List.of(a("I2sol", 20, .05)), "Na2S2O3", 20, .1, l -> A(l).n("I2") < .001 && A(l).n("S2O3") < .05 && A(l).n("S4O6") > .99),
    new Protocol("Water hardness", "Complexometry", "Reach the EBT end point in A: over 90% of the indicator free, with less than 0.01 mmol excess EDTA.", "A holds hard water with calcium and magnesium, buffered near pH 10 with ammonia, plus Eriochrome Black T. Titrate with 0.01 M EDTA until wine red turns blue.",
      List.of(a("CaCl2", 50, .002)), "Na2EDTA", 15, .01, l -> {
        Vessel v = A(l); double free = (c(v, "HEBT") + c(v, "EBT") + c(v, "H2EBT")) * v.v();
        return v.n("EBT") > 0 && free / v.n("EBT") > .9 && v.n("EDTA") > 0 && v.n("EDTA") - v.n("Ca") - v.n("Mg") < .01; }),
    new Protocol("Mohr titration", "Precipitation titration", "Precipitate over 99% of the chloride in A and stop once red Ag₂CrO₄ appears, with less than 0.05 mmol excess silver.", "A holds 25 mL of 0.05 M sodium chloride with potassium chromate indicator. Titrate with 0.05 M silver nitrate. White AgCl forms first, then red-brown silver chromate marks the end point.",
      List.of(a("NaCl", 25, .05)), "AgNO3", 25, .05, l -> solid(A(l), "AgCrO4") > 0 && solid(A(l), "AgCl") > .99 * A(l).n("Cl") && A(l).n("Ag") - A(l).n("Cl") < .05),
    new Protocol("Catalytic decomposition", "Redox", "Release at least 2 mmol of oxygen from the peroxide in A.", "A holds 50 mL of 0.1 M hydrogen peroxide, which is stable on its own. Weigh in a little manganese dioxide. The catalyst stays unchanged while oxygen bubbles off.",
      List.of(a("H2O2", 50, .1)), "mMnO2", 50, 0, l -> gasOut(A(l), "O2") >= 2),
    new Protocol("Measure dissolved oxygen", "Winkler titration", "Fix the oxygen in A as MnO₂, release it as iodine, and titrate the iodine away with thiosulfate.",
      "A holds 100 mL of air-saturated water (about 8.4 mg/L O₂ at 25 °C). Add 2 mL of 1 M MnSO₄, then 2 mL of 5 M NaOH and 2 mL of 1 M KI: brown MnO(OH)₂ forms as Mn(OH)₂ takes up the oxygen. "
      + "Work quickly, because the open beaker keeps taking oxygen from the air. Acidify with 2 mL of 3 M H₂SO₄ to release I₂, add starch near the end, and titrate with 0.0125 M thiosulfate. Each mL corresponds to 0.1 mg O₂.",
      List.of(a("water", 100, 0)), "Na2S2O3", 1, .0125,
      l -> A(l).n("Mn") > 1.9 && A(l).n("I2") < 2e-4 && A(l).n("S4O6") > .045 && A(l).n("S4O6") < .07 && el(A(l), "MnO2") < 1e-4)
  );

  public static int index(String title) { for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).title().equals(title)) return i; return -1; }
  public static boolean met(Lab lab) {
    if (lab.protocol < 0 || lab.protocol >= ALL.size()) return false;
    Protocol p = ALL.get(lab.protocol);
    if (p.check() == null) return false;
    try { return p.check().test(lab); } catch (RuntimeException e) { return false; }
  }

  /** A fresh lab for protocol i, prepared exactly as in the web version. */
  public static Lab setup(int i) {
    Protocol p = ALL.get(i); Lab l = new Lab(); l.protocol = i;
    String[][] types = {{"beaker", "250"}, {"flask", "250"}, {"beaker", "250"}};
    String t = p.title();
    if (t.equals("Explore toluene")) types[0] = new String[]{"funnel", "250"};
    if (t.equals("Partition a mixture")) types[0] = new String[]{"funnel", "125"};
    if (t.equals("Collect the first peak")) types[1] = new String[]{"vial", "5"};
    if (t.equals("Collect a fraction")) types[0] = new String[]{"round", "250"};
    if (t.equals("Pellet a suspension")) types[0] = new String[]{"cone", "15"};
    if (t.equals("Dilute a standard")) types[1] = new String[]{"volumetric", "100"};
    if (t.equals("Red complex")) types[0] = new String[]{"cell", "4"};
    for (String[] ty : types) l.add(ty[0], Double.parseDouble(ty[1]), "");
    Vessel A = l.b.get(0), B = l.b.get(1), C = l.b.get(2);
    for (int j = 0; j < p.aliquots().size(); j++) { Aliquot q = p.aliquots().get(j); Ops.dose(l, l.b.get(j), q.reagent(), q.v(), q.M(), 25); }
    switch (t) {
      case "Open bench" -> { Ops.dose(l, B, "Na2HP", 65, .05, 25); Ops.dose(l, B, "BTB", .7, .001, 25); Ops.dose(l, C, "PP", .4, .001, 25); }
      case "Find the endpoint" -> Ops.dose(l, A, "BTB", .15, .001, 25);
      case "Partition a mixture" -> Ops.dose(l, A, "Caf", 25, .005, 25);
      case "Collect the first peak" -> { for (String k : new String[]{"Bz", "Van", "MP"}) Ops.dose(l, A, k, 10, .001, 25); }
      case "Invert sugar" -> { Ops.dose(l, A, "HCl", 50, .2, 25); Ops.dose(l, B, "water", 50, 0, 25); }
      case "Hand titration" -> Ops.dose(l, A, "BTB", .05, .001, 25);
      case "Red complex" -> Ops.dose(l, A, "HNO3", .1, .5, 25);
      case "Permanganate titration" -> Ops.dose(l, A, "H2SO4", 10, 1, 25);
      case "Iodometric titration" -> Ops.dose(l, A, "Starch", .5, .001, 25);
      case "Water hardness" -> { Ops.dose(l, A, "MgCl2", 1, .05, 25); Ops.dose(l, A, "NH4Cl", 5, 1, 25); Ops.dose(l, A, "NH3", 5, 6, 25); Ops.dose(l, A, "EBTind", .5, .002, 25); }
      case "Mohr titration" -> Ops.dose(l, A, "K2CrO4", .5, .1, 25);
      default -> {}
    }
    l.stock = p.stock(); l.amount = p.amount(); l.M = p.M();
    Catalog.Reagent r = Sim.cat.reagentOf(p.stock());
    l.meter = t.equals("Red complex") ? "p200" : r != null && r.metal() >= 0 ? "balance" : "dispenser";
    for (Vessel v : l.b) { if (v.v() > 0) Ops.equilibrate(v); v.rx.clear(); }   /* prepared solutions start settled */
    l.log(i == 0 ? "A · Copper sulfate   /   B · Phosphate buffer + BTB   /   C · NaOH + phenolphthalein" : p.objective());
    return l;
  }
}
