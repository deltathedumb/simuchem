package vitra.core;

import java.nio.file.*;
import java.util.*;

/** Typed access to the simulation core. All calls are serialized; operations change the arrays passed
 *  in only when they succeed. Notes from the core (redox reactions) are attached to the lab's vessels. */
public final class Sim {
  private Sim() {}
  public static Catalog cat;
  public static String bootError;
  public static Path simDir;

  public static String libraryName(String base) {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    return base + (os.contains("win") ? ".dll" : os.contains("mac") ? ".dylib" : ".so");
  }
  /** Loads sim/core, which loads every module in sim/. Returns null or a fatal message. */
  public static synchronized String boot(Path dir, boolean safeMode) {
    simDir = dir;
    Path core = Files.exists(dir.resolve("base").resolve(libraryName("core"))) ? dir.resolve("base").resolve(libraryName("core")) : dir.resolve(libraryName("core"));
    if (!Files.exists(core)) return bootError = "The simulation core was not found at " + core + ". The installation is damaged; reinstall Simuchem.";
    try { System.load(core.toAbsolutePath().toString()); }
    catch (Throwable t) { return bootError = "The simulation core could not be loaded: " + t.getMessage(); }
    String err = Native.boot(dir.toAbsolutePath().toString(), safeMode);
    cat = new Catalog(Native.catalog());
    return bootError = err;
  }
  public static synchronized double[] op(String name, Lab lab, Object[] args, double... params) {
    Catalog.Op o = cat.ops.get(name);
    if (o == null) throw new VitraException("The operation " + name + " is not provided by any loaded module.");
    double[][] vs = new double[args.length][];
    double[] p = new double[args.length + params.length];
    for (int i = 0; i < args.length; i++) {
      if (args[i] instanceof Vessel v) { vs[i] = v.s; p[i] = lab == null ? -1 : lab.b.indexOf(v); }
      else if (args[i] instanceof Pump pu) { vs[i] = pu.s; p[i] = -1; }
      else throw new IllegalArgumentException();
    }
    System.arraycopy(params, 0, p, args.length, params.length);
    double[] out;
    double[][] before = name.equals("solve") || name.equals("radiation") ? null : tagsBefore(args);
    try { out = Native.call(o.index(), vs, p); }
    finally { attachNotes(lab); }
    if (before != null) tagsAfter(args, before);
    return out;
  }

  /* ---- tags: amounts (nuclides) that ride along with an element when material moves ---- */
  private static double carrier(double[] s, Catalog.TagGroup g) {
    double c = 0; int n = cat.V.get("n"), el = cat.V.get("el"), cake = cat.V.get("cake");
    for (int k : g.basis()) c += Math.max(0, s[n + k]);
    for (int k : g.els()) c += Math.max(0, s[el + k]);
    for (int k : g.mins()) c += Math.max(0, s[cake + k]);
    return c;
  }
  /** Carrier amounts per vessel and group before an operation, or null when no tag is in play. */
  private static double[][] tagsBefore(Object[] args) {
    if (cat.tags.isEmpty() || !cat.V.containsKey("tag")) return null;
    int ti = cat.V.get("tagInt"), tg = cat.V.get("tag"), G = cat.tagGroups.size();
    boolean any = false;
    for (Object a : args) if (a instanceof Vessel v) {
      for (int g = 0; g < G; g++) v.s[ti + g] = 0;
      for (int t = 0; t < cat.tags.size() && !any; t++) if (v.s[tg + t] > 0) any = true;
    }
    double[][] b = new double[args.length][];
    for (int i = 0; i < args.length; i++) if (args[i] instanceof Vessel v) {
      b[i] = new double[G];
      for (int g = 0; g < G; g++) b[i][g] = carrier(v.s, cat.tagGroups.get(g));
    }
    return b;   /* even with no tags yet: decay inside this op may create them */
  }
  /** Moves tags from vessels that lost carrier to vessels that gained it, in proportion. */
  private static void tagsAfter(Object[] args, double[][] before) {
    int ti = cat.V.get("tagInt"), tg = cat.V.get("tag"), G = cat.tagGroups.size(), NT = cat.tags.size();
    for (int g = 0; g < G; g++) {
      Catalog.TagGroup grp = cat.tagGroups.get(g);
      double D = 0, Gain = 0; double[] delta = new double[args.length], after = new double[args.length];
      boolean any = false;
      for (int i = 0; i < args.length; i++) if (args[i] instanceof Vessel v) {
        after[i] = carrier(v.s, grp);
        delta[i] = after[i] - before[i][g] - v.s[ti + g];   /* change not explained by decay in place */
        if (delta[i] < 0) D -= delta[i]; else Gain += delta[i];
        for (var t : cat.tags) if (t.group() == g && v.s[tg + t.index()] > 0) any = true;
      }
      if (!any) continue;
      double[] moved = new double[NT];
      for (int i = 0; i < args.length; i++) if (args[i] instanceof Vessel v && delta[i] < 0 && before[i][g] > 0) {
        double f = Math.min(1, -delta[i] / before[i][g]);
        for (var t : cat.tags) if (t.group() == g) { double x = v.s[tg + t.index()] * f; moved[t.index()] += x; v.s[tg + t.index()] -= x; }
      }
      double T = Math.min(D, Gain);
      if (T > 0) for (int i = 0; i < args.length; i++) if (args[i] instanceof Vessel v && delta[i] > 0) {
        double share = (T / D) * (delta[i] / Gain);
        for (var t : cat.tags) if (t.group() == g) v.s[tg + t.index()] += moved[t.index()] * share;
      }
      for (int i = 0; i < args.length; i++) if (args[i] instanceof Vessel v) {   /* tags never exceed their carrier */
        double sum = 0; for (var t : cat.tags) if (t.group() == g) sum += Math.max(0, v.s[tg + t.index()]);
        if (sum > after[i] && sum > 0) { double f = after[i] / sum; for (var t : cat.tags) if (t.group() == g) v.s[tg + t.index()] = Math.max(0, v.s[tg + t.index()]) * f; }
      }
    }
  }
  private static void attachNotes(Lab lab) {
    String notes = Native.takeNotes();
    if (lab == null || notes.isEmpty()) return;
    for (String line : notes.split("\n")) {
      int tab = line.indexOf('\t'); if (tab < 0) continue;
      int slot = Integer.parseInt(line.substring(0, tab));
      if (slot < 0 || slot >= lab.b.size()) continue;
      List<String> rx = lab.b.get(slot).rx;
      rx.add(0, line.substring(tab + 1));
      while (rx.size() > 6) rx.remove(rx.size() - 1);
    }
  }
  public static Result solve(Vessel v, boolean ideal) { return new Result(cat, op("solve", null, new Object[]{v}, ideal ? 1 : 0)); }
  public static boolean has(String op) { return cat.ops.containsKey(op); }
}
