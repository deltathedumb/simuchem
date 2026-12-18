package vitra.core;

import java.util.*;
import java.util.function.*;

/** 0.2.0.0 recipe book: works out how to make any substance the loaded modules know (a solid, a stock, a
 *  dissolved species, a gas or a metal) from what the stockroom holds, and runs the preparation on the bench.
 *
 *  <p>Nothing is written per substance. A target's formula is read as components (Na, SO₄, …) with the
 *  proton balance the core keeps by electroneutrality: a bottle of "NaOH" is sodium balanced by hydroxide,
 *  "HCl" is chloride balanced by protons. The planner pairs sources: a base or carbonate of the cation with
 *  an acid of the anion (the by-product is water or CO₂, so the salt is left clean), a metal with an acid,
 *  two soluble salts when the product is the least soluble thing in the beaker, a metal salt with a base for
 *  a hydroxide, a more active metal for a metal, the classic generators for a gas, and a bake of a parent
 *  solid (from the pyrolysis table the core publishes) for oxides and anhydrous salts.
 *
 *  <p>Every candidate is carried out on a scratch bench — the same simulation the user sees — and ranked by
 *  what it actually recovers, so yields and purities are simulated, not estimated. A route the chemistry
 *  does not support scores zero and is dropped. */
public final class Recipes {
  private Recipes() {}
  public static boolean DEBUG = Boolean.getBoolean("vitra.recipes.debug");

  /** Something that can be made. kind: phase | reagent | species | gas | metal. */
  public record Target(String kind, String id, String name, String formula, double mw) {
    public boolean solid() { return kind.equals("phase"); }
    public boolean mass() { return !kind.equals("species") && !kind.equals("gas"); }   /* amounts in mg, else mmol */
    public String kindLabel() { return switch (kind) { case "phase" -> "solid"; case "reagent" -> "stock"; case "species" -> "in solution"; case "gas" -> "gas"; default -> "metal"; }; }
    @Override public String toString() { return name + (formula.isEmpty() || formula.equals(name) ? "" : "  ·  " + formula) + "  ·  " + kindLabel(); }
  }
  public enum Kind { WATER, DOSE, WEIGH, STIR, WAIT, BATH, FILTER, WASH, EVAPORATE, BAKE, COOL, STOPPER }
  /** One step. a and b carry its numbers (volume, mass, concentration, temperature, seconds); form/size for solids. */
  public record Step(Kind kind, String reagent, double a, double b, String text) {}
  /** A worked-out preparation with its simulated outcome. Amounts are mmol. */
  public record Plan(Target target, String route, String equation, List<Step> steps, double wantMmol,
                     double gotMmol, double purity, double vessel, String vesselType, String note, int cost) {
    public Plan(Target target, String route, String equation, List<Step> steps, double wantMmol, double gotMmol, double purity, double vessel, String vesselType, String note) {
      this(target, route, equation, steps, wantMmol, gotMmol, purity, vessel, vesselType, note, 0); }
    public double gotMg() { return gotMmol * target.mw(); }
    public double yield() { return wantMmol > 0 ? Math.min(1.5, gotMmol / wantMmol) : 0; }
    public boolean works() { return gotMmol > 1e-6 || steps.isEmpty() && route.startsWith("Straight"); }
  }

  /* ---------- names ---------- */
  private static final Map<String, String[]> NAMES = new HashMap<>();
  static {
    String[][] n = {{"H", "hydrogen", ""}, {"Na", "sodium", ""}, {"K", "potassium", ""}, {"Li", "lithium", ""}, {"Ca", "calcium", ""}, {"Mg", "magnesium", ""},
      {"Sr", "strontium", ""}, {"Ba", "barium", ""}, {"Cu", "copper(II)", "cupric"}, {"Ag", "silver", ""}, {"Zn", "zinc", ""}, {"Al", "aluminium", "aluminum"},
      {"Fe", "iron(II)", "ferrous"}, {"Fe3", "iron(III)", "ferric"}, {"Mn", "manganese(II)", ""}, {"Pb", "lead(II)", "lead"}, {"Ni", "nickel(II)", "nickel"},
      {"Co", "cobalt(II)", "cobalt"}, {"Cr", "chromium(III)", "chromium"}, {"Cd", "cadmium", ""}, {"Hg", "mercury(II)", "mercuric"}, {"Sn", "tin(II)", "stannous"},
      {"Bi", "bismuth", ""}, {"Tl", "thallium(I)", "thallium"}, {"Ra", "radium", ""}, {"UO2", "uranyl", ""}, {"Be", "beryllium", ""},
      {"Cl", "chloride", ""}, {"Br", "bromide", ""}, {"I", "iodide", ""}, {"F", "fluoride", ""}, {"NO3", "nitrate", ""}, {"SO4", "sulfate", "sulphate"},
      {"C", "carbonate", ""}, {"P", "phosphate", ""}, {"Ac", "acetate", "ethanoate"}, {"Cit", "citrate", ""}, {"Lac", "lactate", ""}, {"Fm", "formate", ""},
      {"Tart", "tartrate", ""}, {"SCN", "thiocyanate", ""}, {"Ox", "oxalate", ""}, {"Cr6", "chromate", ""}, {"MnO4", "permanganate", ""}, {"IO3", "iodate", ""},
      {"S2O3", "thiosulfate", ""}, {"S", "sulfide", "sulphide"}, {"Bz", "benzoate", ""}, {"Sal", "salicylate", ""}, {"EDTA", "EDTA", ""}, {"B", "borate", ""},
      {"MoO4", "molybdate", ""}, {"WO4", "tungstate", ""}, {"SeO3", "selenite", ""}, {"N", "ammonium", ""}};
    for (String[] x : n) NAMES.put(x[0], new String[]{x[1], x[2]});
  }
  /** A systematic English name for a phase from its components ("barium sulfate", "copper(II) hydroxide"). */
  private static String systematic(Catalog.Phase p) {
    List<String> cat = new ArrayList<>(), an = new ArrayList<>(); double h = 0;
    for (var t : p.nu()) {
      if (t.k() >= Sim.cat.components.size()) return null;
      var c = Sim.cat.components.get(t.k()); if (c.id().equals("H")) { h += t.v(); continue; }
      String[] nm = NAMES.get(c.id()); if (nm == null) return null;
      if (t.v() <= 0) continue;
      (c.z() > 0 || c.id().equals("N") ? cat : an).add(nm[0]);
    }
    if (cat.isEmpty()) return null;
    if (an.isEmpty() && h < 0) an.add(p.label().contains("OH") || p.label().contains("·") ? "hydroxide" : p.label().contains("O") ? "oxide" : "hydroxide");
    if (an.isEmpty()) return null;
    if (h < 0 && !an.contains("hydroxide") && !an.contains("oxide")) an.add(0, "hydroxide");
    String s = String.join(" ", cat) + " " + String.join(" ", an);
    if (p.label().contains("H₂O") || p.label().contains("H2O")) s += " hydrate";
    return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
  }
  private static String norm(String s) {
    return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKD).replaceAll("\\p{M}", "")
      .toLowerCase(Locale.ROOT).replace("sulph", "sulf").replace("aluminium", "aluminum")
      .replace('₀', '0').replace('₁', '1').replace('₂', '2').replace('₃', '3').replace('₄', '4')
      .replace('₅', '5').replace('₆', '6').replace('₇', '7').replace('₈', '8').replace('₉', '9')
      .replaceAll("[\\s·.,'’\\-()\\[\\]]", "");
  }
  private static String phaseName(Catalog.Phase p) {
    for (var r : Sim.cat.reagents) if (r.phase() == p.index() && !r.id().startsWith("pw:")) return r.name();
    String s = systematic(p); if (s != null) return s;
    String id = p.id(); return id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
  }
  private static List<Target> ALL;
  /** Everything the loaded modules can name. */
  public static List<Target> all() {
    if (ALL != null) return ALL;
    List<Target> t = new ArrayList<>();
    for (var p : Sim.cat.phases) if (!p.phantom() && p.mw() > 0) t.add(new Target("phase", p.id(), phaseName(p), p.label(), p.mw()));
    for (var r : Sim.cat.reagents) if (r.dye() < 0 && !r.indicator() && r.mw() > 0 && r.phase() < 0 && r.metal() < 0) t.add(new Target("reagent", r.id(), r.name(), r.formula(), r.mw()));
    for (var m : Sim.cat.metals) t.add(new Target("metal", m.id(), m.name().replaceAll(" \\(.*", "") + " metal", m.label(), m.mw()));
    for (var g : Sim.cat.gases) t.add(new Target("gas", g.id(), gasName(g.id()), g.label(), 0));
    for (var s : Sim.cat.species) if (s.nu().length > 1 && Math.abs(s.logK()) > 1e-9) t.add(new Target("species", s.id(), s.label(), s.label(), 0));
    return ALL = t;
  }
  private static String gasName(String id) {
    for (var c : Sim.cat.cylinders) if (c.gas().equals(id)) return c.name();
    return switch (id) { case "Br2" -> "Bromine vapour"; case "I2" -> "Iodine vapour"; case "Rn" -> "Radon"; case "SO2" -> "Sulfur dioxide"; default -> id; };
  }
  /** Targets matching a query by name, formula or id; every word must match ("copper sulfate"). */
  public static List<Target> search(String query) {
    String q = norm(query); if (q.isEmpty()) return List.of();
    String[] words = query.trim().toLowerCase(Locale.ROOT).split("[\\s,]+");
    List<Target> out = new ArrayList<>();
    for (Target t : all()) {
      String hay = norm(t.name() + " " + t.formula() + " " + t.id());
      boolean ok = hay.contains(q); if (!ok) { ok = true; for (String w : words) { String n = norm(w); if (!n.isEmpty() && !hay.contains(n)) ok = false; } }
      if (ok) out.add(t);
    }
    out.sort(Comparator.comparingInt((Target t) -> norm(t.name()).equals(q) || norm(t.formula()).equals(q) ? 0 : norm(t.name()).startsWith(q) ? 1 : 2)
      .thenComparingInt(t -> List.of("phase", "reagent", "metal", "gas", "species").indexOf(t.kind()))
      .thenComparingInt(t -> t.name().length()));
    return out.size() > 60 ? out.subList(0, 60) : out;
  }

  /* ---------- composition and sources ---------- */
  private static int hIndex() { return Sim.cat.component("H"); }
  private static Catalog.Term[] nuOf(Target t) {
    return switch (t.kind()) {
      case "phase" -> Sim.cat.phases.get(Sim.cat.phase(t.id())).nu();
      case "species" -> Sim.cat.species.get(Sim.cat.species(t.id())).nu();
      default -> Sim.cat.reagentOf(t.id()).n();
    };
  }
  /** Components of the target per formula unit, and the proton coefficient that goes with them. */
  private static Map<Integer, Double> comps(Catalog.Term[] nu, double[] hCoef) {
    Map<Integer, Double> m = new LinkedHashMap<>();
    for (var term : nu) {
      if (term.k() >= Sim.cat.components.size()) return null;      /* an element term: not made from solutions */
      if (term.k() == hIndex()) { hCoef[0] += term.v(); continue; }
      m.merge(term.k(), term.v(), Double::sum);
    }
    m.values().removeIf(v -> v < 1e-9);
    return m;
  }
  private static Map<Integer, Double> comps(Catalog.Reagent r) {
    Map<Integer, Double> m = new LinkedHashMap<>();
    for (var term : r.n()) if (term.k() < Sim.cat.components.size() && term.k() != hIndex()) m.merge(term.k(), term.v(), Double::sum);
    m.values().removeIf(v -> Math.abs(v) < 1e-9);
    return m;
  }
  private static int z(int comp) { return Sim.cat.components.get(comp).z(); }
  private record Source(Catalog.Reagent r, double per, boolean solid, double M, int spectators) {}
  private static boolean usable(Catalog.Reagent r) {
    return r.dye() < 0 && !r.indicator() && r.mw() > 0 && !r.id().equals("water") && !r.id().startsWith("cpd:") && !r.id().startsWith("el:") && r.metal() < 0;
  }
  /** Bottles that supply component k, best first. clean: only acids, bases and carbonates (the counter-ion leaves as water or CO₂). */
  private static List<Source> sources(int k, boolean clean) {
    List<Source> out = new ArrayList<>();
    for (var r : Sim.cat.reagents) {
      if (!usable(r)) continue;
      Map<Integer, Double> m = comps(r); Double per = m.get(k); if (per == null || per <= 0) continue;
      boolean carb = carbonate(m, k); int spect = carb ? 0 : m.size() - 1;
      if (clean && spect > 0) continue;
      double M = r.max() > 0 ? Math.min(r.max(), 2) : 0;
      boolean solid = !(M > 0) && r.powder();
      if (!solid && !(M > 0)) continue;
      out.add(new Source(r, per, solid, M, spect));
    }
    out.sort(Comparator.comparingInt(Source::spectators).thenComparing(s -> s.r().name().length()));
    return out;
  }
  private static boolean carbonate(Map<Integer, Double> m, int k) {
    int c = Sim.cat.component("C"); return c >= 0 && c != k && m.containsKey(c) && m.containsKey(k) && m.size() == 2 && z(k) > 0;
  }
  /** The metal stock for component k (zinc granules for Zn), if the lab keeps it. */
  private static Catalog.Reagent metalOf(int k) {
    String id = Sim.cat.components.get(k).id();
    for (var r : Sim.cat.reagents) if (r.metal() >= 0 && Sim.cat.metals.get(r.metal()).id().equals(id) && !r.name().contains("under ") && !r.name().contains("ampoule")) return r;
    return null;
  }

  /* ---------- planning ---------- */
  private record Ing(Catalog.Reagent r, double mmol, boolean solid, double M) {}
  private record Route(String name, List<Ing> in, String note, Target bakeFrom, double bakeTo, String gas) {
    /** How awkward the route is: spectator ions, reactive metals, bakes (ties in yield go to the simpler route). */
    int cost() { int c = bakeFrom != null ? 2 : 0; for (Ing i : in) { c += comps(i.r()).size() - 1; if (i.r().metal() >= 0) c += 2; } return c; } }

  /** Every route tried for amount (mg, or mmol for species and gases), best first; each carried out on a scratch bench. */
  public static List<Plan> plans(Target t, double amount) {
    double want = t.mass() ? amount / t.mw() : amount;
    List<Plan> out = new ArrayList<>();
    switch (t.kind()) {
      case "gas" -> out.addAll(gasPlans(t, want));
      case "metal" -> out.addAll(metalPlans(t, want));
      default -> { for (Route rc : routes(t, want)) { Plan p = simulate(t, rc, want); if (p != null) out.add(p); } }
    }
    Catalog.Reagent self = selfBottle(t);
    out.removeIf(p -> !p.works());
    out.sort(Comparator.comparingDouble((Plan p) -> -Math.round(20 * Math.min(1, p.yield()) * (.4 + .6 * p.purity())) / 20.0).thenComparingInt(Plan::cost));
    if (self != null) out.add(0, new Plan(t, "Straight from the bottle", "", List.of(), want, want, 1, 0, "", "The stockroom keeps " + self.name() + " (" +
      Sim.cat.state(self).label.toLowerCase(Locale.ROOT) + " shelf). Weighing or measuring it out is the whole preparation; the routes below make it from other reagents."));
    if (out.isEmpty()) out.add(new Plan(t, "No route", "", List.of(), want, 0, 0, 0, "", "Nothing on the shelves supplies every part of this formula in a way the simulation can carry out. Make one of its parts first, or add an addon with the missing reagent."));
    return out;
  }
  private static Catalog.Reagent selfBottle(Target t) {
    if (t.kind().equals("reagent")) return Sim.cat.reagentOf(t.id());
    if (t.kind().equals("phase")) { int ph = Sim.cat.phase(t.id()); for (var r : Sim.cat.reagents) if (r.phase() == ph && r.dye() < 0) return r; }
    if (t.kind().equals("metal")) for (var r : Sim.cat.reagents) if (r.metal() >= 0 && Sim.cat.metals.get(r.metal()).id().equals(t.id())) return r;
    return null;
  }
  private static Ing ing(Source s, double mmol) { return new Ing(s.r(), mmol, s.solid(), s.M()); }

  private static List<Source> sources(int k, boolean clean, Catalog.Reagent not) { List<Source> s = new ArrayList<>(sources(k, clean)); s.removeIf(x -> x.r() == not); return s; }
  private static List<Route> routes(Target t, double want) {
    List<Route> out = new ArrayList<>(); double[] h = new double[1];
    Catalog.Reagent self = selfBottle(t);
    Map<Integer, Double> need = comps(nuOf(t), h); if (need == null || need.isEmpty()) return out;
    double hCoef = h[0];
    List<Integer> cations = new ArrayList<>(), anions = new ArrayList<>();
    for (int k : need.keySet()) (z(k) > 0 || z(k) == 0 && cations.isEmpty() ? cations : anions).add(k);
    /* heat a parent solid (the pyrolysis table) */
    if (t.solid()) for (var py : Sim.cat.pyro) {
      if (!py.to().equals(t.id()) || !(py.ratio() > 0)) continue;
      int from = Sim.cat.phase(py.from()); if (from < 0) continue;
      var fp = Sim.cat.phases.get(from);
      out.add(new Route("Make " + phaseName(fp).toLowerCase(Locale.ROOT) + ", then heat it", List.of(), py.note(), new Target("phase", fp.id(), phaseName(fp), fp.label(), fp.mw()), py.onset() + 90, null));
    }
    if (cations.size() == 1 && anions.size() <= 1) {
      int c = cations.get(0);
      if (!anions.isEmpty()) {
        int a = anions.get(0);
        /* acid + base or carbonate: water and CO₂ are the only by-products */
        int tries = 0;
        for (Source p : sources(c, true, self)) for (Source q : sources(a, true, self)) {
          if (p.r() == q.r() || tries++ > 5) break;
          out.add(new Route(p.r().name() + " + " + q.r().name(), List.of(ing(p, want * need.get(c) / p.per()), ing(q, want * need.get(a) / q.per())),
            "The counter-ions are protons and hydroxide or carbonate: they leave as water and carbon dioxide, so the salt is left on its own.", null, 0, null));
        }
        /* metal + acid */
        Catalog.Reagent met = metalOf(c);
        if (met != null) for (Source q : sources(a, true, self)) {
          out.add(new Route(met.name() + " + " + q.r().name(), List.of(new Ing(met, want * need.get(c), true, 0), ing(q, want * need.get(a) / q.per() * 1.15)),
            "The metal dissolves in the acid and hydrogen bubbles off; a little excess acid finishes it and boils off with the water.", null, 0, null));
          break;
        }
      }
      /* hydroxide or oxide: a soluble salt of the metal and a base */
      if (anions.isEmpty() && hCoef < -1e-9) {
        var b = Sim.cat.reagentOf("NaOH");
        int n = 0;
        for (Source p : sources(c, false, self)) { if (p.r() == b || n++ >= 3) continue;
          out.add(new Route(p.r().name() + " + " + b.name(), List.of(ing(p, want * need.get(c) / p.per()), new Ing(b, want * -hCoef, false, 1)),
            "The base precipitates the hydroxide; the spectator salt stays in solution and washes out.", null, 0, null)); }
        var nh3 = Sim.cat.reagentOf("NH3");
        if (nh3 != null) for (Source p : sources(c, false, self)) { out.add(new Route(p.r().name() + " + " + nh3.name(), List.of(ing(p, want * need.get(c) / p.per()), new Ing(nh3, want * -hCoef, false, 1)),
            "Aqueous ammonia as the base: gentler, but an excess dissolves metals that form ammine complexes.", null, 0, null)); break; }
      }
    }
    /* soluble salts: the product is the least soluble thing in the beaker; or, for a dissolved species, its parts in proportion */
    if (!cations.isEmpty() && (anions.size() == 1 || t.kind().equals("species")) && need.size() <= 3) {
      List<List<Source>> opts = new ArrayList<>();
      for (int k : need.keySet()) { var s = sources(k, false, self); if (s.isEmpty()) return out; opts.add(s.size() > 3 ? s.subList(0, 3) : s); }
      List<List<Source>> combos = new ArrayList<>(); combos.add(new ArrayList<>());
      for (var o : opts) { List<List<Source>> next = new ArrayList<>(); for (var base : combos) for (var s : o) { var cc = new ArrayList<>(base); cc.add(s); next.add(cc); } combos = next; }
      int n = 0; List<Integer> keys = new ArrayList<>(need.keySet());
      int lead = keys.get(0); for (int k : keys) if (Math.abs(z(k)) > Math.abs(z(lead))) lead = k;
      for (var combo : combos) {
        if (n >= 6) break;
        Map<Catalog.Reagent, Ing> m = new LinkedHashMap<>(); boolean dup = false;
        for (int i = 0; i < keys.size(); i++) { Source s = combo.get(i); double excess = t.kind().equals("species") && keys.get(i) != lead ? 2.5 : 1;
          double mm = want * need.get(keys.get(i)) / s.per() * excess; if (m.containsKey(s.r())) { dup = true; mm = Math.max(mm, m.get(s.r()).mmol()); } m.put(s.r(), ing(s, mm)); }
        if (dup && m.size() == 1 && t.solid()) continue;
        List<Ing> ins = new ArrayList<>(m.values());
        if (t.kind().equals("species") && hCoef < -1e-9) ins.add(new Ing(Sim.cat.reagentOf("NaOH"), want * -hCoef, false, 1));
        String name = String.join(" + ", ins.stream().map(i -> i.r().name()).toList());
        if (out.stream().anyMatch(r -> r.name().equals(name))) continue;
        out.add(new Route(name, ins, t.solid() ? "The product is the least soluble thing in the beaker, so it drops out and the rest stays dissolved." : "Its parts in proportion, the ligands in excess.", null, 0, null));
        n++;
      }
    }
    return out;
  }

  /* ---------- carrying it out on a scratch bench ---------- */
  private static int productPhase(Target t) {
    if (t.solid()) return Sim.cat.phase(t.id());
    if (t.kind().equals("reagent")) { var r = Sim.cat.reagentOf(t.id()); return r == null ? -1 : r.phase(); }
    return -1;
  }
  private static double solidAmt(Vessel v, int ph) {
    if (ph < 0) return 0;
    try { return Math.max(0, v.read().solid(ph)); } catch (RuntimeException e) { return Math.max(0, v.cake(ph)); }
  }
  private static double product(Vessel v, Target t, int ph) {
    if (t.kind().equals("species")) { try { return Math.max(0, v.read().c(Sim.cat.species(t.id())) * v.v()); } catch (RuntimeException e) { return 0; } }
    if (ph >= 0) return solidAmt(v, ph);
    double[] h = new double[1]; Map<Integer, Double> need = comps(nuOf(t), h); if (need == null) return 0;
    double min = Double.MAX_VALUE; for (var e : need.entrySet()) min = Math.min(min, v.n(e.getKey()) / e.getValue());
    return min == Double.MAX_VALUE ? 0 : Math.max(0, min);
  }
  private static Plan simulate(Target t, Route rc, double want) {
    List<Step> steps = new ArrayList<>(); int ph = productPhase(t);
    try {
      Lab l = new Lab();
      double mmolIn = 0; for (Ing i : rc.in()) mmolIn += i.mmol();
      double water = Math.max(25, Math.min(400, mmolIn * 2.2));
      double cap = cap(water * 1.6 + 40);
      Vessel v = l.add("beaker", cap, ""), rec = l.add("beaker", cap, "");
      if (rc.bakeFrom() != null) {                     /* make the parent (or take it from the shelf), then bake it */
        Catalog.Reagent shelf = selfBottle(rc.bakeFrom());
        if (shelf != null && shelf.powder()) {
          Step w = new Step(Kind.WEIGH, shelf.id(), want * bottleMw(shelf), 0, "Weigh " + Fmt.num(want * bottleMw(shelf), 4) + " mg of " + shelf.name() + " into a dry dish");
          steps.add(w); apply(l, v, rec, w);
        } else {
          Plan parent = null;
          for (Plan p : plans(rc.bakeFrom(), want * rc.bakeFrom().mw())) if (!p.steps().isEmpty() && p.works()) { parent = p; break; }
          if (parent == null) return null;
          l = new Lab(); cap = parent.vessel(); v = l.add("beaker", cap, ""); rec = l.add("beaker", cap, "");
          for (Step s : parent.steps()) { steps.add(s); apply(l, v, rec, s); }
        }
        Step b = new Step(Kind.BAKE, "", rc.bakeTo(), 1800, "Heat the dry solid to " + Fmt.num(rc.bakeTo()) + " °C for 30 min (hot plate or furnace)"); steps.add(b); apply(l, v, rec, b);
      } else {
        Step w0 = new Step(Kind.WATER, "water", water, 0, "Put " + Fmt.num(water) + " mL of deionized water in a " + Fmt.num(cap) + " mL beaker"); steps.add(w0); apply(l, v, rec, w0);
        Step st = new Step(Kind.STIR, "", 400, 0, "Start the stirrer at 400 rpm"); steps.add(st); apply(l, v, rec, st);
        for (Ing i : rc.in()) {
          Step s = i.solid() || !(i.M() > 0)
            ? new Step(Kind.WEIGH, i.r().id(), i.mmol() * bottleMw(i.r()), 0, "Weigh " + Fmt.num(i.mmol() * bottleMw(i.r()), 4) + " mg of " + i.r().name() + " (" + Fmt.num(i.mmol(), 4) + " mmol) into the beaker")
            : new Step(Kind.DOSE, i.r().id(), i.mmol() / i.M(), i.M(), "Add " + Fmt.num(i.mmol() / i.M(), 4) + " mL of " + Fmt.num(i.M()) + " M " + i.r().name() + " (" + Fmt.num(i.mmol(), 4) + " mmol)");
          steps.add(s); apply(l, v, rec, s);
          Step w = new Step(Kind.WAIT, "", 180, 0, "Stir for 3 min"); steps.add(w); apply(l, v, rec, w);
        }
        if (!t.kind().equals("species")) {
          /* work-up: a solid that has come out is filtered and washed; anything still dissolved is taken to dryness */
          if (solidAmt(v, ph) > want * .35) {
            for (Step s : List.of(new Step(Kind.WAIT, "", 600, 0, "Let the precipitate settle and ripen for 10 min"),
                new Step(Kind.FILTER, "", 0, 0, "Filter; the product stays on the paper, the filtrate runs into the second beaker"),
                new Step(Kind.WASH, "", Math.max(10, water * .15), 0, "Wash with " + Fmt.num(Math.max(10, water * .15)) + " mL of cold water and filter again"),
                new Step(Kind.BAKE, "", 80, 1200, "Dry at 80 °C for 20 min"))) { steps.add(s); apply(l, v, rec, s); }
          } else {
            /* boil down and cool; if nothing crystallizes yet (a supersaturated liquor), boil down further */
            for (double f : new double[]{.9, .7, .6}) {
              for (Step s : List.of(new Step(Kind.EVAPORATE, "", f, 0, f == .9 ? "Boil the solution down to about a tenth of its volume" : "Boil the liquor down further (to about " + Fmt.num(100 * (1 - f)) + " % of what is left)"),
                  new Step(Kind.COOL, "", 15, 900, "Cool to 15 °C and let the crystals grow (15 min)"))) { steps.add(s); apply(l, v, rec, s); }
              if (solidAmt(v, ph) > want * .3 || v.v() < .3) break;
            }
            for (Step s : List.of(new Step(Kind.FILTER, "", 0, 0, "Filter off the crystals; the mother liquor runs into the second beaker"),
                new Step(Kind.BAKE, "", 60, 1200, "Dry the crystals at 60 °C for 20 min"))) { steps.add(s); apply(l, v, rec, s); }
          }
        }
      }
      double got = product(v, t, ph), total = v.read().mass() + v.elMass();
      double purity = t.kind().equals("species") ? 1 : total > 1e-9 ? Math.min(1, got * t.mw() / total) : 0;
      return new Plan(t, rc.name(), equation(rc, t), steps, want, got, purity, cap, "beaker", rc.note(), rc.cost());
    } catch (RuntimeException e) { if (DEBUG) { System.err.println("route " + rc.name() + ": " + e + " at step " + steps.size() + " " + (steps.isEmpty() ? "" : steps.get(steps.size() - 1).text())); } return null; }
  }
  private static double bottleMw(Catalog.Reagent r) { for (var b : Sim.cat.bottles(r)) if (b.solid()) return b.mw(r); return r.mw(); }
  private static Catalog.Bottle solidBottle(Catalog.Reagent r) { for (var b : Sim.cat.bottles(r)) if (b.solid()) return b; return null; }
  private static double cap(double need) {
    double best = 5000; for (var g : Sim.cat.glass) if (g.id().equals("beaker")) for (double c : g.caps()) if (c >= need && c < best) best = c; return best;
  }
  private static String equation(Route rc, Target t) {
    if (rc.bakeFrom() != null) return rc.bakeFrom().formula() + "  →(heat)  " + t.formula();
    StringBuilder sb = new StringBuilder();
    for (Ing i : rc.in()) { if (sb.length() > 0) sb.append("  +  "); sb.append(i.r().formula().isEmpty() ? i.r().name() : i.r().formula()); }
    return sb + "  →  " + t.formula();
  }

  /* ---------- gases: the classic generators ---------- */
  private record Gen(String gas, String solid, double mgPerMmol, String liquid, double M, double mlPerMmol, String text) {}
  private static final List<Gen> GENS = List.of(
    new Gen("H2", "mZn", 65.38 * 1.1, "HCl", 2, 1.2, "zinc granules and 2 M hydrochloric acid"),
    new Gen("H2", "mMg", 24.31 * 1.1, "HCl", 2, 1.2, "magnesium ribbon and 2 M hydrochloric acid"),
    new Gen("CO2", "Marble", 100.09 * 1.2, "HCl", 2, 1.2, "marble chips and 2 M hydrochloric acid"),
    new Gen("CO2", "NaHCO3", 84.01 * 1.1, "HAc", 2, .7, "baking soda and 2 M acetic acid"),
    new Gen("O2", "mMnO2", 30, "H2O2", 9.8, .25, "30 % hydrogen peroxide dripped onto manganese dioxide"),
    new Gen("NH3", "NH4Cl", 53.49 * 1.1, "NaOH", 6, .2, "ammonium chloride warmed with 6 M sodium hydroxide"),
    new Gen("Cl2", "KMnO4", 158.03 / 2.5 * 1.1, "HCl", 12.1, .35, "potassium permanganate and concentrated hydrochloric acid (fume hood)"),
    new Gen("H2S", "Na2S", 240.18 * 1.1, "HCl", 2, 1.2, "sodium sulfide and 2 M hydrochloric acid (fume hood)"),
    new Gen("NO", "mCu", 63.55 * 1.6, "HNO3", 6, .8, "copper turnings and 6 M nitric acid"),
    new Gen("NO2", "mCu", 63.55 / 2 * 1.1, "HNO3", 15.8, .3, "copper turnings and concentrated nitric acid (fume hood)"));
  private static List<Plan> gasPlans(Target t, double want) {
    List<Plan> out = new ArrayList<>(); int g = Sim.cat.gas(t.id());
    for (Gen gen : GENS) {
      if (!gen.gas().equals(t.id())) continue;
      Catalog.Reagent s = Sim.cat.reagentOf(gen.solid()), liq = Sim.cat.reagentOf(gen.liquid()); if (s == null || liq == null || g < 0) continue;
      double mg = gen.mgPerMmol() * want, ml = Math.max(2, gen.mlPerMmol() * want);
      List<Step> steps = List.of(
        new Step(Kind.WEIGH, s.id(), mg, 0, "Put " + Fmt.num(mg, 4) + " mg of " + s.name() + " in a side-arm flask"),
        new Step(Kind.STOPPER, "", 0, 0, "Stopper the flask; lead a tube from the side arm to where the gas is wanted (or a gas syringe)"),
        new Step(Kind.DOSE, liq.id(), ml, gen.M(), "Add " + Fmt.num(ml, 4) + " mL of " + Fmt.num(gen.M()) + " M " + liq.name() + " through a dropping funnel"),
        new Step(Kind.WAIT, "", 600, 0, "Let it run for 10 min" + (gen.gas().equals("NH3") ? " on a warm hot plate" : "")));
      try {
        Lab l = new Lab(); Vessel v = l.add("sidearm", cap(ml * 3 + 50), ""), rec = l.add("syringe", 100, "");
        double before = 0;
        for (Step st : steps) { if (st.kind() == Kind.STOPPER) { Ops.close(l, v, 3, true); continue; }
          if (st.kind() == Kind.WAIT && gen.gas().equals("NH3")) { v.set("target", 70); v.set("kin", 1); } apply(l, v, rec, st); }
        double got = v.gasOut(g) + v.head(g) + v.fume(g) - before;
        out.add(new Plan(t, "From " + gen.text(), gen.solid() + " + " + gen.liquid() + "  →  " + t.formula() + "↑", steps, want, Math.max(0, got), 1, cap(ml * 3 + 50), "sidearm",
          String.format("About %s of gas in 10 min (%s at 25 °C, 1 atm). Lead it off through a tube, or collect it in a gas syringe.", Units.fmt(got, Units.Q.AMOUNT, 3), Units.fmt(got * 24.47, Units.Q.VOLUME, 3))));
      } catch (RuntimeException e) { /* route not possible */ }
    }
    for (var c : Sim.cat.cylinders) if (c.gas().equals(t.id()))
      out.add(new Plan(t, "Straight from the cylinder", "", List.of(), want, want, 1, 0, "", c.name() + " is on the cylinder rack (" + c.grade() + "): Stockroom › Gases › Cylinders."));
    return out;
  }

  /* ---------- metals: displaced from a solution of their salt by a more active metal ---------- */
  private static List<Plan> metalPlans(Target t, double want) {
    List<Plan> out = new ArrayList<>(); int k = Sim.cat.component(t.id()), mi = -1;
    for (var m : Sim.cat.metals) if (m.id().equals(t.id())) mi = m.index();
    if (k < 0 || mi < 0) return out;
    int tried = 0;
    for (Source salt : sources(k, false)) {
      if (salt.solid() || tried++ >= 2) continue;
      for (String red : new String[]{"mZn", "mFe"}) {
        Catalog.Reagent R = Sim.cat.reagentOf(red); if (R == null || R.metal() == mi) continue;
        double ml = want / salt.per() / salt.M(), redMg = R.mw() * want * 1.3, acid = Math.max(5, want * 1.2);
        List<Step> steps = List.of(
          new Step(Kind.DOSE, salt.r().id(), ml, salt.M(), "Put " + Fmt.num(ml, 4) + " mL of " + Fmt.num(salt.M()) + " M " + salt.r().name() + " in a beaker"),
          new Step(Kind.STIR, "", 400, 0, "Start the stirrer at 400 rpm"),
          new Step(Kind.WEIGH, red, -redMg, 0, "Add " + Fmt.num(redMg, 4) + " mg of " + R.name().toLowerCase(Locale.ROOT) + " as fine powder, a little at a time"),
          new Step(Kind.WAIT, "", 900, 0, "Stir for 15 min while the metal comes out"),
          new Step(Kind.DOSE, "HCl", acid, 1, "Add " + Fmt.num(acid, 3) + " mL of 1 M hydrochloric acid to dissolve the excess " + R.name().toLowerCase(Locale.ROOT)),
          new Step(Kind.WAIT, "", 600, 0, "Stir for 10 min"),
          new Step(Kind.FILTER, "", 0, 0, "Filter off the metal"),
          new Step(Kind.WASH, "", 10, 0, "Wash with 10 mL of water and filter again"),
          new Step(Kind.BAKE, "", 80, 1200, "Dry at 80 °C for 20 min"));
        try {
          Lab l = new Lab(); double cap = cap(ml + acid + 40); Vessel v = l.add("beaker", cap, ""), rec = l.add("beaker", cap(ml + acid + 60), "");
          for (Step s : steps) apply(l, v, rec, s);
          double got = v.el(mi), total = v.read().mass() + v.elMass();
          if (!(got > 1e-6)) continue;
          out.add(new Plan(t, "Displace it from " + salt.r().name() + " with " + R.name().toLowerCase(Locale.ROOT), salt.r().formula() + "  +  " + R.formula() + "  →  " + t.formula() + "  +  …",
            steps, want, got, Math.min(1, got * Sim.cat.metals.get(mi).mw() / Math.max(1e-9, total)), cap, "beaker", "The more active metal goes into solution and the target metal comes out as a powder."));
        } catch (RuntimeException e) { /* skip */ }
      }
    }
    return out;
  }

  /** Carries out one step on vessel v of lab l (rec receives filtrate). */
  public static void apply(Lab l, Vessel v, Vessel rec, Step s) { apply(l, v, rec, s, false); }
  /** live: on the bench, where the clock is already running (so no clock is run from inside a step). */
  static void apply(Lab l, Vessel v, Vessel rec, Step s, boolean live) {
    switch (s.kind()) {
      case WATER -> Ops.dose(l, v, "water", s.a(), 0, 25);
      case DOSE -> Ops.dose(l, v, s.reagent(), s.a(), s.b(), 25);
      case WEIGH -> { var r = Sim.cat.reagentOf(s.reagent()); double mg = Math.abs(s.a());
        Catalog.Bottle bt = solidBottle(r);
        if (s.a() < 0) Ops.weigh(l, v, s.reagent(), mg, 0, 1, .001, 1);                       /* fine powder */
        else if (bt != null) Ops.weigh(l, v, s.reagent(), mg, bt.waters(), bt.assay(), bt.size(), bt.form());
        else Ops.weigh(l, v, s.reagent(), mg); }
      case STIR -> { v.set("rpm", s.a()); v.set("kin", 1); }
      case WAIT -> Ops.timedRun(l, s.a(), null, 1);
      case BATH, COOL, BAKE -> { v.set("target", s.a()); v.set("kin", 1); if (s.b() > 0) Ops.timedRun(l, s.b(), null, 1); v.set("target", Double.NaN); }
      case FILTER -> filter(l, v, rec);
      case WASH -> { Ops.dose(l, v, "water", s.a(), 0, 20); if (!live) Ops.timedRun(l, 20, null, 1); filter(l, v, rec); }
      case EVAPORATE -> { double take = Math.min(v.v() - .06, s.a() >= 1 ? v.v() : v.v() * s.a()); if (take > .002) Ops.evaporate(l, v, null, take); }
      case STOPPER -> Ops.close(l, v, 3, true);
    }
  }

  /** Filters the liquid off into rec (the solid stays); a hair less if the core counts the volume a little differently. */
  private static void filter(Lab l, Vessel v, Vessel rec) {
    double vol = Math.min(v.v(), rec.space()); if (!(vol > 1e-6)) return;
    try { Ops.transfer(l, v, rec, vol, 3, 1); } catch (VitraException e) { Ops.transfer(l, v, rec, vol * .999, 3, 1); }
  }
  /** Runs a plan on the bench as a job on the clock, one step at a time (waits run with the clock). */
  public static final class Job implements Lab.Job {
    private final char to, receiver; private final Plan plan; private int at; private double left; private boolean started;
    public Job(char to, char receiver, Plan plan) { this.to = to; this.receiver = receiver; this.plan = plan; }
    public char vessel() { return to; }
    public String label() { return "Making " + plan.target().name() + " · " + Math.min(at + 1, plan.steps().size()) + "/" + plan.steps().size() + " · " + current(); }
    public double fraction() { return plan.steps().isEmpty() ? 1 : (at + (started && hold(plan.steps().get(Math.min(at, plan.steps().size() - 1))) > 0 ? 1 - left / hold(plan.steps().get(Math.min(at, plan.steps().size() - 1))) : 0)) / plan.steps().size(); }
    public String current() { return at < plan.steps().size() ? plan.steps().get(at).text() : ""; }
    private static double hold(Step s) { return switch (s.kind()) { case WAIT -> s.a(); case BATH, COOL, BAKE -> s.b(); default -> 0; }; }
    public boolean step(Lab l, double sec) {
      Vessel v = l.vessel(to), rec = l.vessel(receiver);
      if (v == null || rec == null) return true;
      while (at < plan.steps().size()) {
        Step s = plan.steps().get(at); double h = hold(s);
        if (h > 0) {
          if (!started) { started = true; left = h; if (s.kind() != Kind.WAIT) { v.set("target", s.a()); v.set("kin", 1); } }
          double d = Math.min(left, sec); left -= d; sec -= d;   /* the bench clock itself runs the vessels on */
          if (left > 1e-9) return false;
          if (s.kind() != Kind.WAIT) v.set("target", Double.NaN);
          started = false; at++; continue;
        }
        at++; apply(l, v, rec, s, true);   /* advance first: a step must never run twice */
      }
      return true;
    }
    public String done() { return "Preparation finished: " + plan.target().name() + " by " + plan.route().toLowerCase(Locale.ROOT) + "."; }
  }
}
