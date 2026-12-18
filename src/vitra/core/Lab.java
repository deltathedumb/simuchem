package vitra.core;

import java.util.*;

/** The whole session: vessels on the bench, saved samples, pumps, the manual burette, calibration data,
 *  the activity log and the notebook. Sessions read and write the same JSON as Vitra 0.0.8 for the web. */
public final class Lab {
  public final List<Vessel> b = new ArrayList<>();
  public final List<Vessel> bank = new ArrayList<>();
  public final List<Pump> pumps = new ArrayList<>();
  public final List<LogEntry> log = new ArrayList<>();
  public int sel, protocol = 1;
  public double seconds, ppm = 425;
  public String note = "";
  public Scan scan;
  public Burette burette;
  public Metrology metrology = new Metrology();
  public Map<String, Object> lc;
  /* dispensing preferences, kept for compatibility with the web session format */
  public String stock = "water", meter = "dispenser";
  public double amount = 50, M = 0, temp = 25;

  /** 0.1.4.0: an accelerator beam feeding superheavy atoms into a vessel while the clock runs. */
  public static final class Beam {
    public final char vessel; public final int z; public double secondsLeft, made, delivered;
    public Beam(char vessel, int z, double seconds) { this.vessel = vessel; this.z = z; this.secondsLeft = seconds; }
  }
  public final List<Beam> beams = new ArrayList<>();
  /** 0.1.5.0: a delivery tube from one vessel's stopper to another vessel (bubbling into its liquid, or into its headspace). */
  public record GasLine(char from, char to, boolean intoLiquid) {}
  /** 0.1.5.0: a gas cylinder feeding a vessel through a regulator. */
  public static final class GasFeed { public final char to; public final String gas; public double mlPerMin; public boolean intoLiquid; public double delivered;
    public GasFeed(char to, String gas, double mlPerMin, boolean intoLiquid) { this.to = to; this.gas = gas; this.mlPerMin = mlPerMin; this.intoLiquid = intoLiquid; } }
  /** 0.2.0.0: a process that runs on the bench clock (an addition, a pour, a spin, a distillation…).
   *  step() advances it by sec of bench time and returns true when it has finished. Jobs are not saved. */
  public interface Job {
    char vessel(); String label();
    boolean step(Lab l, double sec);
    default double fraction() { return 0; }
    default String done() { return null; }
  }
  public final List<Job> jobs = new ArrayList<>();
  /** 0.2.0.0: vessels standing in the muffle furnace (their target is the furnace set point). */
  public final Set<Character> furnace = new HashSet<>();
  /** Temperatures at the last tolerance check, and warnings already given (vessel id + kind). */
  public final Map<Character, Double> lastT = new HashMap<>();
  public final Set<String> warned = new HashSet<>();
  /** Vessels lost since the interface last looked (it shows them and clears this). */
  public final List<String> broken = new ArrayList<>();
  /** The bottle chosen on the stockroom shelf for the current stock (its label). */
  public String bottle = "";
  /** A line in a vessel's reaction notes (newest first). */
  public void note(Vessel b, String msg) { b.rx.add(0, msg); while (b.rx.size() > 10) b.rx.remove(b.rx.size() - 1); }
  public Job job(char v) { for (Job j : jobs) if (j.vessel() == v) return j; return null; }
  public final List<GasLine> lines = new ArrayList<>();
  public final List<GasFeed> feeds = new ArrayList<>();
  public GasLine lineFrom(char v) { for (GasLine g : lines) if (g.from() == v) return g; return null; }
  public GasFeed feed(char v) { for (GasFeed f : feeds) if (f.to == v) return f; return null; }
  public Beam beam(char vessel) { for (Beam x : beams) if (x.vessel == vessel) return x; return null; }
  public record LogEntry(String msg, double time, char who, List<double[]> values) {}
  public static final class Burette {
    public Vessel tube, tip; public double delivered; public final List<double[]> history = new ArrayList<>(); public Character receiver;
    public Burette() { tube = new Vessel('T', Sim.cat.glass("cylinder"), 50); tip = new Vessel('U', Sim.cat.glass("vial"), .2); }
  }
  public static final class Metrology {
    public boolean active; public long seed = 34515234; public final Map<String, Double> corrections = new LinkedHashMap<>();
    public final List<Map<String, Object>> results = new ArrayList<>();
  }

  public Vessel selected() { return b.isEmpty() ? null : b.get(Math.min(sel, b.size() - 1)); }
  public Vessel vessel(char id) { for (Vessel v : b) if (v.id == id) return v; return null; }
  public char nextId() {
    for (char c = 'A'; c <= 'Z'; c++) if (vessel(c) == null) return c;
    throw new VitraException("All 26 rack slots are in use.");
  }
  public Vessel add(String type, double cap, String name) {
    Vessel v = new Vessel(nextId(), Sim.cat.glass(type), cap); v.name = name == null ? "" : name; b.add(v); return v;
  }
  /** Records an action with a reading of every vessel, as the web notebook did. */
  public void log(String msg) {
    List<double[]> values = new ArrayList<>();
    for (Vessel v : b) { Result r = v.read(); values.add(new double[]{v.id, v.v(), r.pH(), v.t(), r.mass(), r.ec(), r.ionic(), v.gas()}); }
    Vessel s = selected();
    log.add(new LogEntry(msg, seconds, s == null ? 'A' : s.id, values));
  }

  /* ---------- JSON ---------- */
  public String toJson() { return Json.write(toMap()); }
  public Map<String, Object> toMap() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("schema", 2.0);
    m.put("kinetics", 1.0);   /* solids are stored as they are; older files stored equilibrium only */
    List<Object> vs = new ArrayList<>(); for (Vessel v : b) vs.add(vesselMap(v)); m.put("b", vs);
    m.put("i", (double) protocol); m.put("seconds", seconds); m.put("ppm", ppm);
    List<Object> lg = new ArrayList<>();
    for (LogEntry e : log) {
      Map<String, Object> x = new LinkedHashMap<>(); x.put("msg", e.msg); x.put("time", e.time); x.put("who", String.valueOf(e.who));
      List<Object> vals = new ArrayList<>();
      for (double[] r : e.values) { List<Object> row = new ArrayList<>(); row.add(String.valueOf((char) r[0])); for (int i = 1; i < r.length; i++) row.add(Double.isNaN(r[i]) ? null : r[i]); vals.add(row); }
      x.put("values", vals); lg.add(x);
    }
    m.put("log", lg); m.put("note", note); m.put("scan", scan == null ? null : scan.toJson()); m.put("sel", (double) sel);
    m.put("stock", stock); m.put("amount", amount); m.put("M", M); m.put("meter", meter); m.put("temp", temp);
    List<Object> bk = new ArrayList<>(); for (Vessel v : bank) bk.add(vesselMap(v)); m.put("bank", bk);
    Map<String, Object> mt = new LinkedHashMap<>(); mt.put("active", metrology.active); mt.put("seed", (double) metrology.seed);
    mt.put("corrections", new LinkedHashMap<>(metrology.corrections)); mt.put("results", metrology.results); m.put("metrology", mt);
    if (lc != null) m.put("lc", lc);
    if (burette != null) {
      Map<String, Object> u = new LinkedHashMap<>(); u.put("tube", vesselMap(burette.tube)); u.put("tip", vesselMap(burette.tip));
      u.put("delivered", burette.delivered);
      List<Object> h = new ArrayList<>();
      for (double[] p : burette.history) { Map<String, Object> q = new LinkedHashMap<>(); for (int i = 0; i < 9; i++) q.put(Scan.SAMPLE_KEYS[i], p[i]); h.add(q); }
      u.put("history", h); u.put("receiver", burette.receiver == null ? null : String.valueOf(burette.receiver)); m.put("burette", u);
    }
    if (!pumps.isEmpty()) { List<Object> ps = new ArrayList<>(); for (Pump p : pumps) ps.add(pumpMap(p)); m.put("pumps", ps); }
    if (!lines.isEmpty()) { List<Object> ls = new ArrayList<>(); for (GasLine g : lines) { Map<String, Object> q = new LinkedHashMap<>();
      q.put("from", String.valueOf(g.from())); q.put("to", String.valueOf(g.to())); q.put("into", g.intoLiquid()); ls.add(q); } m.put("lines", ls); }
    if (!feeds.isEmpty()) { List<Object> fs = new ArrayList<>(); for (GasFeed f : feeds) { Map<String, Object> q = new LinkedHashMap<>();
      q.put("to", String.valueOf(f.to)); q.put("gas", f.gas); q.put("flow", f.mlPerMin); q.put("into", f.intoLiquid); q.put("delivered", f.delivered); fs.add(q); } m.put("feeds", fs); }
    if (!beams.isEmpty()) { List<Object> bs = new ArrayList<>(); for (Beam x : beams) { Map<String, Object> q = new LinkedHashMap<>();
      q.put("vessel", String.valueOf(x.vessel)); q.put("z", (double) x.z); q.put("left", x.secondsLeft); q.put("made", x.made); q.put("delivered", x.delivered); bs.add(q); } m.put("beams", bs); }
    Map<String, Object> pos = new LinkedHashMap<>();
    for (Vessel v : b) if (!Double.isNaN(v.x)) pos.put(String.valueOf(v.id), List.of(v.x, v.y));
    m.put("desktop", Map.of("positions", pos));
    return m;
  }
  private static Map<String, Object> keyed(double[] s, int base, int count, java.util.function.IntFunction<String> id) {
    Map<String, Object> m = new LinkedHashMap<>();
    for (int i = 0; i < count; i++) if (s[base + i] != 0) m.put(id.apply(i), s[base + i]);
    return m;
  }
  public static Map<String, Object> vesselMap(Vessel v) {
    Catalog c = Sim.cat; Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", String.valueOf(v.id)); m.put("type", c.glass.get(v.type()).id()); m.put("cap", v.cap()); m.put("name", v.name);
    m.put("v", v.v()); m.put("t", v.t());
    m.put("n", keyed(v.s, c.V.get("n"), c.components.size(), i -> c.components.get(i).id()));
    m.put("dye", keyed(v.s, c.V.get("dye"), c.dyes.size(), i -> c.dyes.get(i).id()));
    m.put("cake", keyed(v.s, c.V.get("cake"), c.phases.size(), i -> c.phases.get(i).id()));
    m.put("nuc", keyed(v.s, c.V.get("nuc"), c.phases.size(), i -> c.phases.get(i).id()));
    m.put("size", keyed(v.s, c.V.get("size"), c.phases.size(), i -> c.phases.get(i).id()));
    m.put("el", keyed(v.s, c.V.get("el"), c.metals.size(), i -> c.metals.get(i).id()));
    m.put("gasOut", keyed(v.s, c.V.get("gasOut"), c.gases.size(), i -> c.gases.get(i).id()));
    if (c.V.containsKey("head")) { m.put("head", keyed(v.s, c.V.get("head"), c.gases.size(), i -> c.gases.get(i).id())); m.put("closure", (double) v.closure()); m.put("heater", v.heater()); }
    if (c.V.containsKey("hxN")) { m.put("hxN", v.s[c.V.get("hxN")]); m.put("hxK", v.s[c.V.get("hxK")]); }
    if (c.V.containsKey("tag") && !c.tags.isEmpty()) m.put("tag", keyed(v.s, c.V.get("tag"), c.tags.size(), i -> c.tags.get(i).id()));
    m.put("rx", new ArrayList<>(v.rx)); m.put("fizz", v.fizz()); m.put("susp", v.susp()); m.put("rpm", v.rpm());
    m.put("target", Double.isNaN(v.target()) ? null : v.target()); m.put("air", v.air()); m.put("gas", v.gas()); m.put("q", v.q());
    if (v.orgKind() != 0) {
      Map<String, Object> o = new LinkedHashMap<>(); o.put("kind", v.orgKind() == 2 ? "Tol" : "Oct"); o.put("v", v.orgV());
      if (v.orgKind() == 2) o.put("water", v.orgWater());
      o.put("n", keyed(v.s, c.V.get("orgN"), c.markers.size(), i -> c.markers.get(i).key())); m.put("org", o);
    }
    return m;
  }
  private static Map<String, Object> pumpMap(Pump p) {
    Catalog c = Sim.cat; Map<String, Object> m = new LinkedHashMap<>();
    m.put("from", String.valueOf(p.from)); m.put("to", String.valueOf(p.to));
    for (String k : new String[]{"d", "length", "rate", "press", "target", "limit", "total"}) m.put(k, p.get(k));
    m.put("mode", Pump.MODES[(int) p.get("mode")]); m.put("on", p.on());
    List<Object> plugs = new ArrayList<>();
    int base = c.P.get("plugs");
    for (int i = 0; i < p.plugs(); i++) {
      int o = base + i * c.plugSize; Map<String, Object> q = new LinkedHashMap<>();
      q.put("v", p.s[o + c.P.get("plugV")]); q.put("t", p.s[o + c.P.get("plugT")]);
      q.put("n", keyed(p.s, o + c.P.get("plugN"), c.components.size(), k -> c.components.get(k).id()));
      q.put("dye", keyed(p.s, o + c.P.get("plugDye"), c.dyes.size(), k -> c.dyes.get(k).id()));
      plugs.add(q);
    }
    m.put("plugs", plugs); return m;
  }

  private static final String BAD = "Invalid Simuchem session.";
  private static void need(boolean c, String msg) { if (!c) throw new VitraException(msg); }
  private static void fill(Object src, double[] s, int base, java.util.function.ToIntFunction<String> index, String what) {
    if (src == null) return;
    for (var e : Json.obj(src).entrySet()) {
      int k = index.applyAsInt(e.getKey());
      need(k >= 0, "This session uses " + what + " " + e.getKey() + ", which no loaded module provides.");
      double v = Json.num(e.getValue()); need(Double.isFinite(v) && v >= 0 && v <= 1e7, BAD); s[base + k] = v;
    }
  }
  public static Vessel vesselFrom(Object o) {
    Catalog c = Sim.cat; var m = Json.obj(o);
    String id = Json.str(m.get("id"), ""); need(id.matches("[A-Z]"), BAD);
    int type = c.glass(Json.str(m.get("type"), "")); need(type >= 0, BAD);
    double cap = Json.num(m.get("cap"));
    boolean capOk = false; for (double x : c.glass.get(type).caps()) capOk |= x == cap; need(capOk, BAD);
    Vessel v = new Vessel(id.charAt(0), type, cap);
    v.name = Json.str(m.get("name"), "");
    v.set("v", Json.num(m.get("v"))); v.set("t", Json.num(m.get("t")));
    need(v.v() >= 0 && v.v() <= cap + 1e-9 && v.t() >= 1 && v.t() <= 100, BAD);
    fill(m.get("n"), v.s, c.V.get("n"), k -> k.equals("H") ? -1 : c.component(k), "component");
    fill(m.get("dye"), v.s, c.V.get("dye"), c::dye, "indicator");
    fill(m.get("cake"), v.s, c.V.get("cake"), c::phase, "solid");
    fill(m.get("nuc"), v.s, c.V.get("nuc"), c::phase, "solid");
    fill(m.get("size"), v.s, c.V.get("size"), c::phase, "solid");
    v.set("kin", 1);
    fill(m.get("el"), v.s, c.V.get("el"), c::metal, "metal");
    fill(m.get("gasOut"), v.s, c.V.get("gasOut"), c::gas, "gas");
    if (c.V.containsKey("head") && m.get("head") != null) fill(m.get("head"), v.s, c.V.get("head"), c::gas, "gas");
    if (c.V.containsKey("closure")) { v.set("closure", Json.num(m.get("closure"), 0)); v.set("heater", Json.num(m.get("heater"), 0)); }
    if (c.V.containsKey("hxN")) { v.set("hxN", Json.num(m.get("hxN"), 0)); v.set("hxK", Json.num(m.get("hxK"), 0)); }
    if (c.V.containsKey("tag") && m.get("tag") != null) fill(m.get("tag"), v.s, c.V.get("tag"), c::tag, "nuclide");
    if (m.get("rx") instanceof List<?> l) for (Object x : l) if (x instanceof String s && v.rx.size() < 10) v.rx.add(s);
    v.set("fizz", Json.num(m.get("fizz"), 0)); v.set("susp", Json.num(m.get("susp"), 0)); v.set("rpm", Json.num(m.get("rpm"), 0));
    v.set("target", m.get("target") == null ? Double.NaN : Json.num(m.get("target")));
    v.set("air", Boolean.TRUE.equals(m.get("air")) ? 1 : 0); v.set("gas", Json.num(m.get("gas"), 0)); v.set("q", Json.num(m.get("q"), 0));
    need(v.susp() >= 0 && v.susp() <= 1 && v.rpm() >= 0 && v.rpm() <= 1800, BAD);
    if (m.get("org") != null) {
      var org = Json.obj(m.get("org"));
      v.set("orgKind", "Tol".equals(org.get("kind")) ? 2 : 1); v.set("orgV", Json.num(org.get("v"))); v.set("orgWater", Json.num(org.get("water"), 0));
      fill(org.get("n"), v.s, c.V.get("orgN"), k -> { for (var x : c.markers) if (x.key().equals(k)) return x.index(); return -1; }, "marker");
    }
    Sim.op("clean", null, new Object[]{v});   /* the core validates the composition */
    return v;
  }
  public static Lab fromJson(String text) {
    Lab l = new Lab(); var m = Json.obj(Json.parse(text)); Catalog c = Sim.cat;
    need(Json.num(m.get("schema"), 0) == 2, BAD);
    for (Object o : Json.arr(m.get("b"))) l.b.add(vesselFrom(o));
    need(!l.b.isEmpty() && l.b.size() <= 26, BAD);
    Set<Character> ids = new HashSet<>(); for (Vessel v : l.b) need(ids.add(v.id), BAD);
    l.sel = (int) Json.num(m.get("sel"), 0); need(l.sel >= 0 && l.sel < l.b.size(), BAD);
    l.protocol = (int) Json.num(m.get("i"), 1); l.seconds = Json.num(m.get("seconds"), 0); l.ppm = Json.num(m.get("ppm"), 425);
    l.note = Json.str(m.get("note"), "");
    l.stock = Json.str(m.get("stock"), "water"); if (c.reagent(l.stock) < 0) l.stock = "water";
    l.meter = Json.str(m.get("meter"), "dispenser"); l.amount = Json.num(m.get("amount"), 50); l.M = Json.num(m.get("M"), 0); l.temp = Json.num(m.get("temp"), 25);
    if (m.get("log") != null) for (Object o : Json.arr(m.get("log"))) {
      var e = Json.obj(o); List<double[]> vals = new ArrayList<>();
      for (Object row : Json.arr(e.get("values"))) {
        var r = Json.arr(row); double[] d = new double[8]; d[0] = Json.str(r.get(0), "A").charAt(0);
        for (int i = 1; i < 8 && i < r.size(); i++) d[i] = Json.num(r.get(i), Double.NaN);
        vals.add(d);
      }
      l.log.add(new LogEntry(Json.str(e.get("msg"), ""), Json.num(e.get("time"), 0), Json.str(e.get("who"), "A").charAt(0), vals));
    }
    l.scan = Scan.fromJson(m.get("scan"));
    if (m.get("bank") != null) for (Object o : Json.arr(m.get("bank"))) { Vessel v = vesselFrom(o); l.bank.add(v); }
    if (m.get("metrology") != null) {
      var mt = Json.obj(m.get("metrology"));
      l.metrology.active = Boolean.TRUE.equals(mt.get("active")); l.metrology.seed = (long) Json.num(mt.get("seed"), 34515234);
      if (mt.get("corrections") != null) for (var e : Json.obj(mt.get("corrections")).entrySet()) l.metrology.corrections.put(e.getKey(), Json.num(e.getValue()));
      if (mt.get("results") != null) for (Object o : Json.arr(mt.get("results"))) l.metrology.results.add(Json.obj(o));
    }
    if (m.get("lc") != null) l.lc = Json.obj(m.get("lc"));
    if (m.get("burette") != null) {
      var u = Json.obj(m.get("burette")); Burette bu = new Burette();
      bu.tube = vesselFrom(u.get("tube")); bu.tip = vesselFrom(u.get("tip")); bu.delivered = Json.num(u.get("delivered"), 0);
      if (u.get("history") != null) for (Object o : Json.arr(u.get("history"))) {
        var q = Json.obj(o); double[] p = new double[12];
        for (int i = 0; i < 12; i++) p[i] = Json.num(q.get(Scan.SAMPLE_KEYS[i]), Double.NaN);
        bu.history.add(p);
      }
      String r = Json.str(u.get("receiver"), null); bu.receiver = r == null || r.isEmpty() ? null : r.charAt(0);
      l.burette = bu;
    }
    if (m.get("lines") != null) for (Object o : Json.arr(m.get("lines"))) { var q = Json.obj(o);
      char a = Json.str(q.get("from"), "A").charAt(0), b = Json.str(q.get("to"), "B").charAt(0);
      if (l.vessel(a) != null && l.vessel(b) != null) l.lines.add(new GasLine(a, b, Boolean.TRUE.equals(q.get("into")))); }
    if (m.get("feeds") != null) for (Object o : Json.arr(m.get("feeds"))) { var q = Json.obj(o);
      char t = Json.str(q.get("to"), "A").charAt(0); String g = Json.str(q.get("gas"), "N2");
      if (l.vessel(t) == null || c.gas(g) < 0) continue;
      GasFeed f = new GasFeed(t, g, Json.num(q.get("flow"), 0), Boolean.TRUE.equals(q.get("into"))); f.delivered = Json.num(q.get("delivered"), 0); l.feeds.add(f); }
    if (m.get("beams") != null) for (Object o : Json.arr(m.get("beams"))) {
      var q = Json.obj(o); char id = Json.str(q.get("vessel"), "A").charAt(0); int z = (int) Json.num(q.get("z"), 0);
      if (l.vessel(id) == null || !c.production.containsKey(z)) continue;
      Beam x = new Beam(id, z, Json.num(q.get("left"), 0)); x.made = Json.num(q.get("made"), 0); x.delivered = Json.num(q.get("delivered"), 0); l.beams.add(x);
    }
    if (m.get("pumps") != null) for (Object o : Json.arr(m.get("pumps"))) {
      var q = Json.obj(o); Pump p = new Pump(Json.str(q.get("from"), "A").charAt(0), Json.str(q.get("to"), "B").charAt(0));
      need(l.vessel(p.from) != null && l.vessel(p.to) != null && p.from != p.to, BAD);
      for (String k : new String[]{"d", "length", "rate", "press", "target", "limit", "total"}) p.set(k, Json.num(q.get(k), p.get(k)));
      p.set("mode", Arrays.asList(Pump.MODES).indexOf(Json.str(q.get("mode"), "free"))); need(p.get("mode") >= 0, BAD);
      p.set("on", Boolean.TRUE.equals(q.get("on")) ? 1 : 0);
      int base = c.P.get("plugs"), n = 0;
      if (q.get("plugs") != null) for (Object po : Json.arr(q.get("plugs"))) {
        need(n < c.plugMax, BAD); var pl = Json.obj(po); int off = base + n * c.plugSize;
        p.s[off + c.P.get("plugV")] = Json.num(pl.get("v")); p.s[off + c.P.get("plugT")] = Json.num(pl.get("t"), 25);
        fill(pl.get("n"), p.s, off + c.P.get("plugN"), c::component, "component");
        fill(pl.get("dye"), p.s, off + c.P.get("plugDye"), c::dye, "indicator");
        n++;
      }
      p.set("nplugs", n); l.pumps.add(p);
    }
    if (m.get("desktop") instanceof Map<?, ?> dk && dk.get("positions") instanceof Map<?, ?> pos)
      for (Vessel v : l.b) if (pos.get(String.valueOf(v.id)) instanceof List<?> xy && xy.size() == 2) { v.x = Json.num(xy.get(0), Double.NaN); v.y = Json.num(xy.get(1), Double.NaN); }
    /* Files from before time-dependent chemistry hold equilibrium only: settle their solids. */
    if (m.get("kinetics") == null) { for (Vessel v : l.b) if (v.v() > 0) Ops.equilibrate(v); for (Vessel v : l.bank) if (v.v() > 0) Ops.equilibrate(v); }
    return l;
  }
}
