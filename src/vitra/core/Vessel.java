package vitra.core;

import java.util.*;

/** A sample in a piece of glassware. The chemistry lives in {@link #s}, a block laid out by the core. */
public final class Vessel {
  public char id;
  public String name = "";
  public double[] s;
  public final List<String> rx = new ArrayList<>();
  /** Position on the bench in bench units; NaN lets the bench place it. */
  public double x = Double.NaN, y = Double.NaN;
  private double[] cachedKey; private Result cached;

  public Vessel(char id, int type, double cap) {
    Catalog c = Sim.cat; this.id = id; s = new double[c.vsize];
    set("type", type); set("cap", cap); set("t", 25); set("target", Double.NaN);
  }
  public Vessel copy() {
    Vessel v = new Vessel(id, type(), cap()); v.name = name; v.s = s.clone(); v.rx.addAll(rx); v.x = x; v.y = y; return v;
  }
  public double get(String k) { return s[Sim.cat.V.get(k)]; }
  public void set(String k, double v) { s[Sim.cat.V.get(k)] = v; }
  public int type() { return (int) get("type"); }
  public double cap() { return get("cap"); }
  public double v() { return get("v"); }
  public double t() { return get("t"); }
  public double susp() { return get("susp"); }
  public double rpm() { return get("rpm"); }
  public double target() { return get("target"); }
  public boolean air() { return get("air") != 0; }
  public double gas() { return get("gas"); }
  public double q() { return get("q"); }
  public double fizz() { return get("fizz"); }
  public int orgKind() { return (int) get("orgKind"); }
  public boolean hasOrg() { return orgKind() != 0 && orgV() > 0; }
  public boolean toluene() { return orgKind() == 2; }
  public double orgV() { return get("orgV"); }
  public double orgWater() { return get("orgWater"); }
  public double orgN(int marker) { return s[Sim.cat.V.get("orgN") + marker]; }
  public double n(int comp) { return s[Sim.cat.V.get("n") + comp]; }
  public double n(String id) { int k = Sim.cat.component(id); return k < 0 ? 0 : n(k); }
  public double dye(int d) { return s[Sim.cat.V.get("dye") + d]; }
  public double cake(int p) { return s[Sim.cat.V.get("cake") + p]; }
  public double el(int m) { return s[Sim.cat.V.get("el") + m]; }
  public double gasOut(int g) { return s[Sim.cat.V.get("gasOut") + g]; }
  /* ABI 5: gas phase and visible effects (0 when the native layer is older) */
  private double opt(String k) { Integer i = Sim.cat.V.get(k); return i == null ? 0 : s[i]; }
  private double optAt(String k, int i) { Integer o = Sim.cat.V.get(k); return o == null ? 0 : s[o + i]; }
  public double head(int g) { return optAt("head", g); }
  public double fume(int g) { return optAt("fume", g); }
  public int closure() { return (int) opt("closure"); }
  public boolean sealed() { return closure() >= 2; }
  public double pHead() { double p = opt("pHead"); return p > 0 ? p : 1; }
  public double bubble() { return opt("bubble"); }
  public double steam() { return opt("steam"); }
  public double smoke() { return opt("smoke"); }
  public double heater() { return opt("heater"); }
  public static final String[] CLOSURES = {"Open", "Watch glass", "Cork", "Rubber stopper", "Glass stopper", "Septum", "Screw cap"};
  public double space() { return Math.max(0, cap() - v() - (orgKind() != 0 ? orgV() : 0)); }
  public double elMass() { double m = 0; for (var e : Sim.cat.metals) m += el(e.index()) * e.mw(); return m; }
  public Catalog.Glass glass() { return Sim.cat.glass.get(type()); }
  public String label() { return id + " · " + (name.isEmpty() ? glass().name() : name); }
  public boolean empty() { return v() == 0 && !hasOrg() && read().mass() == 0 && elMass() == 0; }
  /** Equilibrium of the current contents; cached until the contents change. */
  public Result read() {
    if (cached != null && Arrays.equals(cachedKey, s)) return cached;
    cached = Sim.solve(this, false); cachedKey = s.clone(); return cached;
  }
  public double totalMass() { return read().mass() + elMass(); }
}
