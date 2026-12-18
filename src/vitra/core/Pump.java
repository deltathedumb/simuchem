package vitra.core;

/** One channel of the pump manifold, with its tubing inventory, in the core's pump layout. */
public final class Pump {
  public static final String[] MODES = {"free", "below", "above", "level"};
  public char from, to;
  public double[] s;
  public Pump(char from, char to) { this.from = from; this.to = to; s = new double[Sim.cat.psize];
    set("d", 1.6); set("length", 400); set("rate", 5); set("press", 100); set("target", 7); set("on", 1); }
  public Pump copy() { Pump p = new Pump(from, to); p.s = s.clone(); return p; }
  public double get(String k) { return s[Sim.cat.P.get(k)]; }
  public void set(String k, double v) { s[Sim.cat.P.get(k)] = v; }
  public boolean on() { return get("on") != 0; }
  public int plugs() { return (int) get("nplugs"); }
  public double tubeVolume() { double d = get("d"); return Math.PI * d * d / 4 * get("length") / 1000; }
  public double held() { double h = 0; int base = Sim.cat.P.get("plugs"); for (int i = 0; i < plugs(); i++) h += s[base + i * Sim.cat.plugSize + Sim.cat.P.get("plugV")]; return h; }
}
