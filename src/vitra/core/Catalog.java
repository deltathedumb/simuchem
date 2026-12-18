package vitra.core;

import java.util.*;

/** Everything the simulation core registered: tables, array layouts, modules and operations.
 *  Parsed once from {@link Native#catalog()}; no index is ever hard-coded on the Java side. */
public final class Catalog {
  public record Term(int k, double v) {}
  public record Component(int index, String id, String label, int z) {}
  public record SpeciesInfo(int index, String id, String label, int z, double logK, double dh, Term[] nu) {}
  /** phantom: undissolved powder of a reagent with no solubility data (never in equilibrium). */
  public record Phase(int index, String id, String label, String color, double mw, double oh, double logK, boolean curve, Term[] nu, boolean phantom, double dh) {}
  public record Source(String id, String title, String url, String detail) {}
  /** One element of the periodic table as the elements module stocks it. half = 0 for stable elements. */
  public record Element(int z, String sym, String name, String group, String period, String block, String mwText, double mw,
                        String density, String mp, String bp, String en, String origin, char kind, String form,
                        String ion, int charge, double e0, String e0Src, double hyd, String solid, String solidSrc, double ks,
                        String cpdName, String cpdFormula, double availMmol, String availText, String hazard, String note,
                        int isotope, double half, String mode, String daughter, double branch, String mode2, String daughter2, double q,
                        String natural, String reagent, String compound, String cpdHazard, double cpdMw, double cpdPer) {
    public boolean radioactive() { return half > 0; }
    /** Elements that exist only as counted atoms (no weighable sample ever made). */
    public boolean atomScale() { return availMmol * mw < 1e-9; }
    public String category() {
      int Z = z;
      if (Z == 1) return "Nonmetal";
      if (Z >= 104) return "Superheavy (transactinide)";
      if (group.equals("18")) return "Noble gas";
      if (group.equals("1")) return "Alkali metal";
      if (group.equals("2")) return "Alkaline earth metal";
      if (Z >= 57 && Z <= 71) return "Lanthanide";
      if (Z >= 89 && Z <= 103) return "Actinide";
      if (Z >= 104) return "Superheavy (transactinide)";
      if (group.equals("17")) return "Halogen";
      if (List.of(5, 14, 32, 33, 51, 52).contains(Z)) return "Metalloid";
      if (List.of(6, 7, 8, 15, 16, 34).contains(Z)) return "Nonmetal";
      if (List.of(13, 31, 49, 50, 81, 82, 83, 84).contains(Z)) return "Post-transition metal";
      return "Transition metal";
    }
  }
  private static double dnum(String s) { try { return s.isEmpty() || s.equalsIgnoreCase("nan") ? Double.NaN : Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; } }
  public record Cite(String key, String source, String note) {}
  public record Reagent(int index, String id, String name, String formula, String group, String hue, double mw, double max, boolean powder,
                        int metal, int dye, int phase, Term[] n) {
    public boolean liquid() { return max > 0 || id.equals("water"); }
    public boolean indicator() { return group.equals("Indicators"); }
  }
  public record Dye(int index, String id, double pKa, double acid, double base) {}
  public record Metal(int index, String id, String name, String label, double mw, String color, boolean particulate) {}
  public record Gas(int index, String id, String label) {}
  public record Couple(int index, String id, int n, double E, double h, Term[] ox, Term[] red) {}
  public record Glass(int index, String id, String name, double area, double[] caps) {}
  public record Meter(int index, String id, String name, double lo, double hi, double step, double e, double[] fixed) {}
  public record Electrode(int index, String id, double E, int z, double mw, int basis) {}
  public record Marker(int index, String key, String name, String formula, double mw, double pKa, double logP, int basis) {}
  /** pack: the include/ folder the library came from ("base" for the built-in pack, else the addon's folder). */
  public record Module(String name, String version, String kind, String status, String file, String description, String pack) {
    public boolean builtin() { return kind.equals("builtin"); }
    public boolean loaded() { return status.equals("loaded"); }
  }
  public record Op(String name, int index, String module) {}

  public final String version;
  public final int vsize, psize, rsize, plugSize, plugMax;
  public final Map<String, Integer> V = new HashMap<>(), P = new HashMap<>(), R = new HashMap<>();
  public final List<Component> components = new ArrayList<>();
  public final List<SpeciesInfo> species = new ArrayList<>();
  public final List<Phase> phases = new ArrayList<>();
  public final List<Reagent> reagents = new ArrayList<>();
  public final List<Dye> dyes = new ArrayList<>();
  public final List<Metal> metals = new ArrayList<>();
  public final List<Gas> gases = new ArrayList<>();
  public final List<Couple> couples = new ArrayList<>();
  public final List<Glass> glass = new ArrayList<>();
  public final List<Meter> meters = new ArrayList<>();
  public final List<Electrode> electrodes = new ArrayList<>();
  public final List<Marker> markers = new ArrayList<>();
  public final List<Module> modules = new ArrayList<>();
  public final List<String> report = new ArrayList<>();
  public final Map<String, Op> ops = new LinkedHashMap<>();
  public final Map<String, String> services = new LinkedHashMap<>();
  public final Map<String, Source> sources = new LinkedHashMap<>();
  public final List<Element> elements = new ArrayList<>();
  /** A nuclide the decay model follows; modes as (kind, branch, daughter nuclide id or "", daughter Z, decay energy MeV). */
  public record Nuclide(String id, int z, int a, double half, boolean ref, List<String[]> modes) {}
  public final Map<String, Nuclide> nuclides = new LinkedHashMap<>();
  /** 0.2.0.0: isotopic compositions an element can be ordered in (index 0 is the stockroom default). */
  public final Map<Integer, List<String>> isotopes = new HashMap<>();
  /** One production channel of an accelerator run: the nuclide made, its cross section (pb) and atoms made per hour in the target. */
  public record Channel(String nuclide, double pb, double perHour) {}
  /** 0.1.4.0: how a superheavy element is made (heavy-ion fusion at a standard facility). */
  public record Production(int z, String reaction, int targetA, String src, double beamPps, double targetMg, double efficiency, double transferS, double maxHours, List<Channel> channels) {
    /** Expected atoms of channel nuclides present at the end of a run of the given length (each decaying with its own half-life). */
    public double expectedPresent(double hours, Map<String, Nuclide> nuc) {
      double T = hours * 3600, sum = 0;
      for (Channel c : channels) { Nuclide n = nuc.get(c.nuclide()); if (n == null) continue;
        double lam = Math.log(2) / n.half(), R = c.perHour() / 3600 * efficiency;
        if (T > transferS) sum += R * Math.exp(-lam * transferS) * -Math.expm1(-lam * (T - transferS)) / lam; }
      return sum;
    }
    /** Atoms of the channel nuclides present at any moment once delivery and decay balance (steady state). */
    public double steadyState(Map<String, Nuclide> nuc) { return expectedPresent(1e9, nuc); }
    public double madePerHour() { double s = 0; for (Channel c : channels) s += c.perHour(); return s; }
  }
  public final Map<Integer, Production> production = new HashMap<>();
  /** 0.2.0.0: a container on the stockroom shelf. kind: solid | conc | bench | prep | neat (a pure liquid measured by
   *  volume) | gas (a cylinder). M for liquids; waters of hydration and assay for solids; heat of dilution (kJ/mol, negative
   *  releases heat) for concentrated liquids; size (particle diameter, sheet thickness or wire diameter, cm, 0: default) and
   *  form (one of {@link #FORMS}) for solids. */
  public record Bottle(String reagent, String kind, String label, double M, double density, double pct, double waters, double assay, double dilH, String look, String hazard, double size, int form) {
    public Bottle(String reagent, String kind, String label, double M, double density, double pct, double waters, double assay, double dilH, String look, String hazard) {
      this(reagent, kind, label, M, density, pct, waters, assay, dilH, look, hazard, 0, 0); }
    public boolean solid() { return kind.equals("solid"); }
    public boolean custom() { return kind.equals("prep"); }
    public boolean neat() { return kind.equals("neat"); }
    public boolean gas() { return kind.equals("gas"); }
    public double mw(Reagent r) { return (r.mw() + 18.015 * waters) / assay; }   /* mass taken per mmol of reagent */
  }
  /** Form codes shared with the core (VITRA_FORM_* in vitra.h). */
  public static final String[] FORMS = {"auto", "powder", "crystals", "granules", "pellets", "flakes", "lumps", "cubes", "beads",
    "sheet", "wire", "turnings", "shot", "mossy", "wool", "sponge", "chips", "liquid"};
  public static int form(String name) { return Arrays.asList(FORMS).indexOf(name); }
  /** Stockroom shelves: how each stock is kept. */
  public enum State { SOLID("Solids"), LIQUID("Liquids"), GAS("Gases"); public final String label; State(String l) { label = l; } }
  public final Map<String, State> states = new HashMap<>();
  public State state(Reagent r) {
    State s = states.get(r.id()); if (s != null) return s;
    return r.powder() || r.metal() >= 0 ? State.SOLID : State.LIQUID;
  }
  /** 0.2.0.0: what a vessel type is made of and what it stands: highest service temperature, the largest sudden
   *  temperature change (thermal shock), whether the walls hide the contents, graduation tolerance (% of
   *  capacity) and what attacks it (hf, alkali, molten-alkali, oxidizer, chloride-acid, aqua-regia, acid, solvent, reducing). */
  public record Material(String type, String name, double maxT, double shock, boolean opaque, String color, double tolerance, Set<String> attackedBy, String note) {}
  public final Map<String, Material> materials = new HashMap<>();
  public Material material(String type) { return materials.get(type); }
  /** A gas cylinder on the rack. */
  public record Cylinder(String gas, String name, String grade, String look, String hazard) {}
  public final List<Cylinder> cylinders = new ArrayList<>();
  /** What heating a solid makes: from and to are mineral ids ("s:id" for a redox-active solid); onset in °C. */
  public record Pyro(String from, String to, double ratio, double onset, boolean wet, boolean air, String note) {}
  public final List<Pyro> pyro = new ArrayList<>();
  public final Map<String, List<Bottle>> bottleRows = new HashMap<>();
  /** The shelf for a stock: explicit bottles first, then the forms every lab has (powder, bench solutions, a prep-room order). */
  public List<Bottle> bottles(Reagent r) {
    List<Bottle> out = new ArrayList<>(bottleRows.getOrDefault(r.id(), List.of()));
    boolean hasSolid = out.stream().anyMatch(Bottle::solid), formed = out.stream().anyMatch(b -> b.solid() && (b.form() > 0 || b.size() > 0));
    boolean solidShelf = state(r) == State.SOLID;
    if (r.powder() && !hasSolid && solidShelf) out.add(0, new Bottle(r.id(), "solid", r.metal() >= 0 ? "As stocked" : "Powder / crystals", 0, 0, 0, 0, 1, 0, "", ""));
    /* every powder can be ground finer or bought coarser (finer grains dissolve and react faster) */
    if (r.powder() && solidShelf && !formed && r.dye() < 0) {
      if (r.metal() >= 0) { if (!r.name().contains("under ")) out.add(new Bottle(r.id(), "solid", "Powder (filed or ground, about 50 µm)", 0, 0, 0, 0, 1, 0, "", "Fine metal powders can be pyrophoric", .005, 1)); }
      else { out.add(new Bottle(r.id(), "solid", "Ground fine (mortar, about 30 µm)", 0, 0, 0, 0, 1, 0, "", "", .003, 1));
             out.add(new Bottle(r.id(), "solid", "Coarse crystals (about 2 mm)", 0, 0, 0, 0, 1, 0, "", "", .2, 2)); }
    }
    if (r.id().equals("water")) { out.add(new Bottle(r.id(), "bench", "Deionized water", 0, 1, 0, 0, 1, 0, "", "")); return out; }
    if (r.max() > 0 && r.dye() < 0 && !r.indicator() && !r.id().equals("Tol")) {
      for (double M : new double[]{6, 2, 1, .5, .1, .01}) if (M <= r.max() + 1e-9 && out.stream().noneMatch(b -> Math.abs(b.M() - M) < 1e-9))
        out.add(new Bottle(r.id(), "bench", (M >= 1 ? Fmt.num(M) : Fmt.num(M, 2)) + " M solution", M, 1, 0, 0, 1, 0, "", ""));
      out.add(new Bottle(r.id(), "prep", "Custom concentration (prep room)", 0, 1, 0, 0, 1, 0, "", ""));
      out.sort(Comparator.comparingInt(b -> List.of("gas", "neat", "solid", "conc", "bench", "prep").indexOf(b.kind())));
    } else if (r.max() > 0 && out.stream().noneMatch(b -> !b.solid())) out.add(new Bottle(r.id(), "bench", r.dye() >= 0 ? "Dropper bottle" : "Stock bottle", r.dye() >= 0 ? .001 : r.max(), 1, 0, 0, 1, 0, "", ""));
    return out;
  }
  /** ABI 4 tags: amounts carried along with a group of components/metals (nuclides of an element). */
  public record TagGroup(String id, int[] basis, int[] els, int[] mins) {}
  public record Tag(String id, String label, int group, int index) {}
  public final List<TagGroup> tagGroups = new ArrayList<>();
  public final List<Tag> tags = new ArrayList<>();
  public int tag(String id) { for (var t : tags) if (t.id().equals(id)) return t.index(); return -1; }
  private static int[] ints(String s) { return s.isEmpty() ? new int[0] : Arrays.stream(s.split(",")).mapToInt(Integer::parseInt).toArray(); }
  public Element element(int z) { for (var e : elements) if (e.z() == z) return e; return null; }
  public Element element(String sym) { for (var e : elements) if (e.sym().equals(sym)) return e; return null; }
  public final Map<String, List<Cite>> cites = new LinkedHashMap<>();
  /** Citations for a key such as "reagent:NaCl", "mineral:CaC", "metal:Zn" or "rate:redox.H2O2+I". */
  public List<Cite> cites(String key) { return cites.getOrDefault(key, List.of()); }

  public Catalog(String text) {
    String ver = "?"; int vs = 0, ps = 0, rs = 0, plug = 0, pmax = 0;
    for (String line : text.split("\n")) {
      if (line.isEmpty()) continue;
      String[] f = line.split("\t", -1);
      switch (f[0]) {
        case "VERSION" -> ver = f[1];
        case "VESSEL" -> { vs = Integer.parseInt(f[1]); layout(f, V); }
        case "PUMP" -> { ps = Integer.parseInt(f[1]); layout(f, P); plug = P.get("plug"); pmax = P.get("plugMax"); }
        case "RESULT" -> { rs = Integer.parseInt(f[1]); layout(f, R); }
        case "MODULE" -> modules.add(new Module(f[1], f[2], f[3], f[4], f[5], f[6], f.length > 7 ? f[7] : ""));
        case "REPORT" -> report.add(line.substring(7));
        case "OP" -> ops.put(f[1], new Op(f[1], Integer.parseInt(f[2]), f[3]));
        case "SERVICE" -> services.put(f[1], f[2]);
        case "B" -> components.add(new Component(components.size(), f[1], f[2], Integer.parseInt(f[3])));
        case "S" -> species.add(new SpeciesInfo(species.size(), f[1], f[2], Integer.parseInt(f[3]), d(f[4]), d(f[5]), terms(f[6])));
        case "M" -> phases.add(new Phase(phases.size(), f[1], f[2], f[3], d(f[4]), d(f[5]), d(f[6]), f[7].equals("1"), terms(f[8]), f.length > 9 && f[9].equals("1"), f.length > 11 ? d(f[11]) : 0));
        case "TAGGROUP" -> tagGroups.add(new TagGroup(f[1], ints(f.length > 2 ? f[2] : ""), ints(f.length > 3 ? f[3] : ""), ints(f.length > 4 ? f[4] : "")));
        case "TAG" -> tags.add(new Tag(f[1], f[2], Integer.parseInt(f[3]), tags.size()));
        case "INFO" -> { if (f[1].equals("nuclide") && f.length >= 7) {
            List<String[]> ms = new ArrayList<>(); for (int j = 7; j + 5 <= f.length; j += 5) ms.add(Arrays.copyOfRange(f, j, j + 5));
            nuclides.put(f[2], new Nuclide(f[2], Integer.parseInt(f[3]), Integer.parseInt(f[4]), dnum(f[5]), f[6].equals("1"), ms)); }
          if (f[1].equals("isotopes") && f.length >= 4) isotopes.put(Integer.parseInt(f[2]), List.of(Arrays.copyOfRange(f, 3, f.length)));
          if (f[1].equals("bottle") && f.length >= 11) bottleRows.computeIfAbsent(f[2], k -> new ArrayList<>()).add(new Bottle(f[2], f[3], f[4], dnum(f[5]), dnum(f[6]), dnum(f[7]), dnum(f[8]), dnum(f[9]), dnum(f[10]), f.length > 11 ? f[11] : "", f.length > 12 ? f[12] : "",
              f.length > 13 ? dnum(f[13]) : 0, f.length > 14 ? Integer.parseInt(f[14].trim()) : 0));
          if (f[1].equals("state") && f.length >= 4) states.put(f[2], switch (f[3]) { case "gas" -> State.GAS; case "liquid" -> State.LIQUID; default -> State.SOLID; });
          if (f[1].equals("material") && f.length >= 10) materials.put(f[2], new Material(f[2], f[3], dnum(f[4]), dnum(f[5]), f[6].equals("1"), f[7], dnum(f[8]),
              f[9].isEmpty() ? Set.of() : Set.of(f[9].split(",")), f.length > 10 ? f[10] : ""));
          if (f[1].equals("cylinder") && f.length >= 7) cylinders.add(new Cylinder(f[2], f[3], f[4], f[5], f[6]));
          if (f[1].equals("pyro") && f.length >= 8) pyro.add(new Pyro(f[2], f[3], dnum(f[4]), dnum(f[5]), f[6].equals("1"), f[7].equals("1"), f.length > 8 ? f[8] : ""));
          if (f[1].equals("production") && f.length >= 11) {
            List<Channel> ch = new ArrayList<>(); for (int j = 11; j + 3 <= f.length; j += 3) ch.add(new Channel(f[j], dnum(f[j + 1]), dnum(f[j + 2])));
            int z = Integer.parseInt(f[2]);
            production.put(z, new Production(z, f[3], Integer.parseInt(f[4]), f[5], dnum(f[6]), dnum(f[7]), dnum(f[8]), dnum(f[9]), dnum(f[10]), ch)); }
          if (f[1].equals("element") && f.length >= 43) { String[] g = Arrays.copyOfRange(f, 2, f.length);
            elements.add(new Element(Integer.parseInt(g[0]), g[1], g[2], g[3], g[4], g[5], g[6], dnum(g[7]), g[8], g[9], g[10], g[11], g[12], g[13].charAt(0), g[14],
              g[15], Integer.parseInt(g[16]), dnum(g[17]), g[18], dnum(g[19]), g[20], g[21], dnum(g[22]), g[23], g[24], dnum(g[25]), g[26], g[27], g[28],
              Integer.parseInt(g[29]), dnum(g[30]), g[31], g[32], dnum(g[33]), g[34], g[35], dnum(g[36]), g[37], g[38], g[39], g[40],
              g.length > 41 ? dnum(g[41]) : Double.NaN, g.length > 42 ? dnum(g[42]) : Double.NaN)); } }
        case "SRC" -> sources.put(f[1], new Source(f[1], f[2], f[3], f[4]));
        case "CITE" -> cites.computeIfAbsent(f[1], k -> new ArrayList<>()).add(new Cite(f[1], f[2], f[3]));
        case "R" -> reagents.add(new Reagent(reagents.size(), f[1], f[2], f[3], f[4], f[5].isEmpty() ? null : f[5], d(f[6]), d(f[7]),
            f[8].equals("1"), Integer.parseInt(f[9]), Integer.parseInt(f[10]), Integer.parseInt(f[11]), terms(f[13])));
        case "D" -> dyes.add(new Dye(dyes.size(), f[1], d(f[2]), d(f[3]), d(f[4])));
        case "E" -> metals.add(new Metal(metals.size(), f[1], f[2], f[3], d(f[4]), f[5], f[6].equals("1")));
        case "G" -> gases.add(new Gas(gases.size(), f[1], f[2]));
        case "C" -> couples.add(new Couple(couples.size(), f[1], Integer.parseInt(f[2]), d(f[3]), d(f[4]), terms(f[5]), terms(f[6])));
        case "T" -> glass.add(new Glass(glass.size(), f[1], f[2], d(f[3]), nums(f[4])));
        case "MT" -> meters.add(new Meter(meters.size(), f[1], f[2], d(f[3]), d(f[4]), d(f[5]), d(f[6]), nums(f[7])));
        case "L" -> electrodes.add(new Electrode(electrodes.size(), f[1], d(f[2]), Integer.parseInt(f[3]), d(f[4]), Integer.parseInt(f[5])));
        case "X" -> markers.add(new Marker(markers.size(), f[1], f[2], f[3], d(f[4]), d(f[5]), d(f[6]), Integer.parseInt(f[7])));
        default -> {}
      }
    }
    version = ver; vsize = vs; psize = ps; rsize = rs; plugSize = plug; plugMax = pmax;
  }
  private static void layout(String[] f, Map<String, Integer> m) {
    for (int i = 2; i < f.length; i++) { int e = f[i].indexOf('='); m.put(f[i].substring(0, e), Integer.parseInt(f[i].substring(e + 1))); }
  }
  private static double d(String s) { return s.equals("NaN") ? Double.NaN : Double.parseDouble(s); }
  private static double[] nums(String s) {
    if (s.isEmpty()) return new double[0];
    return Arrays.stream(s.split(",")).mapToDouble(Catalog::d).toArray();
  }
  private static Term[] terms(String s) {
    if (s == null || s.isEmpty()) return new Term[0];
    String[] p = s.split(","); Term[] t = new Term[p.length];
    for (int i = 0; i < p.length; i++) { int c = p[i].indexOf(':'); t[i] = new Term(Integer.parseInt(p[i].substring(0, c)), d(p[i].substring(c + 1))); }
    return t;
  }

  /* lookups */
  private final Map<String, Integer> cIdx = new HashMap<>(), sIdx = new HashMap<>(), pIdx = new HashMap<>(), rIdx = new HashMap<>(), dIdx = new HashMap<>(),
      mIdx = new HashMap<>(), gIdx = new HashMap<>(), glIdx = new HashMap<>(), meIdx = new HashMap<>(), eIdx = new HashMap<>();
  private static <T> int find(Map<String, Integer> cache, List<T> list, java.util.function.Function<T, String> id, String key) {
    if (cache.isEmpty()) for (int i = 0; i < list.size(); i++) cache.put(id.apply(list.get(i)), i);
    return cache.getOrDefault(key, -1);
  }
  public int component(String id) { return find(cIdx, components, Component::id, id); }
  public int species(String id) { return find(sIdx, species, SpeciesInfo::id, id); }
  public int phase(String id) { return find(pIdx, phases, Phase::id, id); }
  public int reagent(String id) { return find(rIdx, reagents, Reagent::id, id); }
  public int dye(String id) { return find(dIdx, dyes, Dye::id, id); }
  public int metal(String id) { return find(mIdx, metals, Metal::id, id); }
  public int gas(String id) { return find(gIdx, gases, Gas::id, id); }
  public int glass(String id) { return find(glIdx, glass, Glass::id, id); }
  public int meter(String id) { return find(meIdx, meters, Meter::id, id); }
  public int electrode(String id) { return find(eIdx, electrodes, Electrode::id, id); }
  public Reagent reagentOf(String id) { int i = reagent(id); return i < 0 ? null : reagents.get(i); }

  /** Label of a couple term (component, metal or escaping gas). */
  public String termLabel(int k) {
    if (k >= 2000) return gases.get(k - 2000).label();
    if (k >= 1000) return metals.get(k - 1000).label();
    return components.get(k).label();
  }
  public String halfReaction(Couple c) {
    return side(c.ox()) + " + " + c.n() + "e⁻ → " + (c.red().length == 0 ? "H₂O" : side(c.red()));
  }
  private String side(Term[] t) {
    StringBuilder b = new StringBuilder();
    for (Term x : t) { if (b.length() > 0) b.append(" + "); if (x.v() != 1) b.append(Fmt.num(x.v(), 3)); b.append(termLabel(x.k())); }
    return b.toString();
  }
  public int glassIndex(String id) { return glass(id); }
  public List<String> groups() {
    List<String> g = new ArrayList<>();
    for (Reagent r : reagents) if (!g.contains(r.group())) g.add(r.group());
    return g;
  }
}
