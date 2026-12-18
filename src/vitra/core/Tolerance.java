package vitra.core;

import java.util.*;

/** 0.2.0.0: what the vessels themselves can stand. Each type has a material (equipment module's table) with a
 *  service temperature, a thermal-shock limit and the chemicals that attack it. Glass, quartz, porcelain and
 *  ceramics crack when heated past their limit or changed in temperature too suddenly; plastics soften and
 *  fail; metals scale or warp (a warning). Chemical attack is reported once per vessel. A cracked vessel is
 *  taken off the bench and its contents are lost. */
public final class Tolerance {
  private Tolerance() {}
  private static boolean metal(Catalog.Material m) { String n = m.name(); return n.contains("steel") || n.contains("platinum") || n.contains("nickel"); }
  private static boolean plastic(Catalog.Material m) { String n = m.name(); return n.contains("poly") || n.contains("PTFE"); }
  public static void check(Lab l, double sec) {
    if (Sim.cat.materials.isEmpty()) return;
    for (Vessel v : new ArrayList<>(l.b)) {
      Catalog.Material m = Sim.cat.material(v.glass().id()); if (m == null) continue;
      double t = v.t(); Double last = l.lastT.put(v.id, t);
      String why = null;
      if (t > m.maxT() + 1e-6) {
        if (metal(m)) warn(l, v, "hot", v.glass().name() + " is past its service limit (" + Fmt.num(m.maxT()) + " °C): " + m.name() + " scales and warps up here.");
        else why = plastic(m) ? "softened and collapsed at " + Fmt.num(t, 3) + " °C (" + m.name() + " is good to about " + Fmt.num(m.maxT()) + " °C)"
          : "cracked at " + Fmt.num(t, 3) + " °C (" + m.name() + ", service limit " + Fmt.num(m.maxT()) + " °C)";
      } else if (last != null && sec > 0 && sec <= 30 && Math.abs(t - last) > m.shock() && !metal(m) && !plastic(m)) {
        why = "cracked from thermal shock: " + Fmt.num(last, 3) + " → " + Fmt.num(t, 3) + " °C in " + Fmt.num(sec, 2) + " s (" + m.name() + " stands about " + Fmt.num(m.shock()) + " K)";
      }
      if (why != null) { fail(l, v, why); continue; }
      attack(l, v, m);
    }
    l.lastT.keySet().removeIf(id -> l.vessel(id) == null);
  }
  private static void fail(Lab l, Vessel v, String why) {
    l.b.remove(v); l.furnace.remove(v.id); l.jobs.removeIf(j -> j.vessel() == v.id);
    l.lines.removeIf(g -> g.from() == v.id || g.to() == v.id); l.feeds.removeIf(f -> f.to == v.id);
    if (l.sel >= l.b.size()) l.sel = Math.max(0, l.b.size() - 1);
    l.log.add(new Lab.LogEntry(v.label() + " " + why + "; its contents were lost.", l.seconds, v.id, List.of()));
    l.broken.add(v.label() + " " + why);
  }
  private static void warn(Lab l, Vessel v, String key, String msg) { if (l.warned.add(v.id + key)) l.note(v, msg); }
  private static double conc(Vessel v, String comp) { int k = Sim.cat.component(comp); return k < 0 || !(v.v() > 0) ? 0 : v.n(k) / v.v(); }
  private static void attack(Lab l, Vessel v, Catalog.Material m) {
    if (!(v.v() > 0) || m.attackedBy().isEmpty()) return;
    double pH; try { pH = v.read().pH(); } catch (RuntimeException e) { return; }
    Set<String> a = m.attackedBy(); double t = v.t();
    if (a.contains("hf") && conc(v, "F") > .01 && pH < 5) warn(l, v, "hf", "Hydrofluoric acid etches " + m.name() + ": the walls cloud and thin (silicon goes into solution). Use PTFE or polypropylene for HF.");
    if (a.contains("alkali") && pH > 13 && t > 60) warn(l, v, "alkali", "Hot strong alkali slowly dissolves " + m.name() + "; the surface frosts. Nickel, PTFE or polypropylene stand it.");
    if (a.contains("oxidizer") && (conc(v, "NO3") > 8 && pH < 0 || conc(v, "MnO4") > .5 || conc(v, "Cr6") > 1 && pH < 1)) warn(l, v, "ox", "Strong oxidizers attack " + m.name() + " (it yellows, crazes and embrittles). Use glass or PTFE.");
    if (a.contains("chloride-acid") && conc(v, "Cl") > .1 && pH < 2) warn(l, v, "cl", "Acid chloride solutions pit " + m.name() + "; iron, chromium and nickel go into the liquid.");
    if (a.contains("aqua-regia") && conc(v, "Cl") > 2 && conc(v, "NO3") > 2 && pH < 0) warn(l, v, "ar", "Aqua regia dissolves platinum: the crucible is being eaten.");
    if (a.contains("acid") && pH < 2) warn(l, v, "acid", "Acids attack " + m.name() + ": nickel dissolves (green Ni²⁺).");
    if (a.contains("molten-alkali") && v.v() < 1 && t > 300 && (conc(v, "Na") > 5 || conc(v, "K") > 5)) warn(l, v, "fuse", "Molten alkali attacks " + m.name() + "; fuse hydroxides in nickel instead.");
  }
}
