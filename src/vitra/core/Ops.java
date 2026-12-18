package vitra.core;

import java.util.*;

/** Laboratory operations, one method per core operation, with the lab supplying vessel slots. */
public final class Ops {
  private Ops() {}
  public static final int MIX = 0, CLEAR = 1, DECANT = 2, FILTER = 3;
  private static Object[] v(Object... a) { return a; }
  private static int reagent(String id) {
    int r = Sim.cat.reagent(id);
    if (r < 0) throw new VitraException("The reagent " + id + " is not provided by any loaded module.");
    return r;
  }
  public static void dose(Lab l, Vessel b, String id, double vol, double M, double t) { int r = reagent(id); portions(b, vol, x -> Sim.op("dose", l, v(b), r, x, M, t)); }
  /** 0.2.0.0 automatic recovery: an addition the numerics cannot take in one step is made in 4, 16 or 64
   *  portions (smaller jumps in composition), each settled before the next. */
  static void portions(Vessel b, double total, java.util.function.DoubleConsumer add) {
    try { add.accept(total); return; }
    catch (VitraException e) { if (!VitraException.numerical(e.getMessage())) throw e; }
    double[] save = b.s.clone(); VitraException last = null;
    for (int n : new int[]{4, 16, 64}) {
      try { for (int i = 0; i < n; i++) add.accept(total / n); return; }
      catch (VitraException e) { b.s = save.clone(); if (!VitraException.numerical(e.getMessage())) throw e; last = e; }
    }
    throw last;
  }
  /** Dispenses an element from the stockroom: form 0 as stocked, 1 as its compound; amount in mmol of the element. */
  public static void element(Lab l, Vessel b, int z, int form, double mmol) { portions(b, mmol, x -> Sim.op("element", l, v(b), z, form, x)); }
  public static void element(Lab l, Vessel b, int z, int form, double mmol, int isotopes) { portions(b, mmol, x -> Sim.op("element", l, v(b), z, form, x, isotopes)); }
  /** A superheavy element from an accelerator run of the given beam time. Returns {mmol delivered, atoms made, atoms transferred, atoms of the element present, mmol}. */
  public static double[] beam(Lab l, Vessel b, int z, double hours) { return Sim.op("element", l, v(b), z, 2, hours); }
  /** [total Bq, decay heat W, n, then (Z, Bq, mmol) per radioelement]. */
  public static double[] radiation(Vessel b) { return Sim.op("radiation", null, v(b)); }
  public static void weigh(Lab l, Vessel b, String id, double mg) { int r = reagent(id); portions(b, mg, x -> Sim.op("weigh", l, v(b), r, x)); }
  /** A hydrate or a reagent of less than 100 % assay: the crystal water and moisture go into the sample too. */
  public static void weigh(Lab l, Vessel b, String id, double mg, double waters, double assay) { int r = reagent(id); portions(b, mg, x -> Sim.op("weigh", l, v(b), r, x, waters, assay)); }
  /** 0.2.0.0: weighs a solid in a given physical form: size is the particle diameter, sheet thickness or wire diameter (cm,
   *  0: the stock's default), form a code from {@link Catalog#FORMS}. */
  public static void weigh(Lab l, Vessel b, String id, double mg, double waters, double assay, double size, int form) {
    int r = reagent(id); portions(b, mg, x -> Sim.op("weigh", l, v(b), r, x, waters, assay > 0 ? assay : 1, size, form)); }
  /** A concentrated stock: dilH (kJ/mol, negative) is released as it mixes. */
  public static void dose(Lab l, Vessel b, String id, double vol, double M, double t, double dilH) { int r = reagent(id); portions(b, vol, x -> Sim.op("dose", l, v(b), r, x, M, t, dilH)); }
  public static void transfer(Lab l, Vessel b, Vessel d, double vol, int mode, double retention) { Sim.op("transfer", l, v(b, d), vol, mode, retention); }
  public static void moveCake(Lab l, Vessel b, Vessel d, double fraction) { Sim.op("moveCake", l, v(b, d), fraction); }
  public static void evaporate(Lab l, Vessel b, Vessel d, double vol) { if (d == null) Sim.op("evaporate", l, v(b), vol, 0); else Sim.op("evaporate", l, v(b, d), vol, 1); }
  public static double delivered(String meter, double vol) { return Sim.op("delivered", null, v(), Sim.cat.meter(meter), vol)[0]; }
  /** Applies the optional delivery error model; advances the lab's seeded random state. */
  public static double metered(Lab l, String meter, double vol, double t) {
    var st = l.metrology; double corr = st.corrections.getOrDefault(machineKey(meter, vol), 0.0);
    double[] o = Sim.op("metered", null, v(), Sim.cat.meter(meter), vol, t, st.active ? 1 : 0, st.seed, corr);
    if (st.active) st.seed = (long) o[1];
    return o[0];
  }
  public static String machineKey(String meter, double vol) { return meter + ":" + Fmt.num(vol, 5); }
  public static double[] replicate(Lab l, String meter, double vol, double t, int count, double readability) {
    double[] o = Sim.op("replicate", null, v(), Sim.cat.meter(meter), vol, t, count, readability, l.metrology.seed);
    l.metrology.seed = (long) o[0]; return o;
  }
  public static double openValve(Lab l, Lab.Burette u, Vessel b, double amount) { return Sim.op("openValve", l, v(u.tube, u.tip, b), amount)[0]; }
  public static double[] titrate(Lab l, Vessel b, String id, double M, double total, double step, double t, boolean apply) { return titrate(l, b, id, M, total, step, t, apply, 10); }
  /** wait: seconds after each increment while reactions continue (the bench clock advances when applied). */
  public static double[] titrate(Lab l, Vessel b, String id, double M, double total, double step, double t, boolean apply, double wait) {
    double[] o = Sim.op("titrate", l, v(b), reagent(id), M, total, step, t, apply ? 1 : 0, wait);
    if (apply && l != null) l.seconds += Math.ceil(total / step - 1e-10) * wait;
    return o;
  }
  /** Settle every solid at its equilibrium amount at once. */
  public static void equilibrate(Vessel b) { Sim.op("equilibrate", null, v(b)); }
  /** Solids still changing: per entry phase, amount now, target, seconds to go, nucleation 0..1, kind (1 growth, 2 dissolution, 3 waiting to nucleate). */
  public static double[] solids(Vessel b) { return Sim.has("solids") ? Sim.op("solids", null, v(b)) : new double[0]; }
  /** Slow reactions running: per entry oxidant couple, reductant couple, electron-mmol/s, electrons per equation, seconds to finish. */
  public static double[] reactions(Vessel b) { return Sim.has("reactions") ? Sim.op("reactions", null, v(b)) : new double[0]; }
  public static double[] samplePoint(Vessel b, double x, double path) { return Sim.op("samplePoint", null, v(b), x, path); }
  /** Advances every vessel (and pump) by seconds. Returns recorded points of the watched vessel, or null. */
  public static double[] timedRun(Lab l, double sec, Vessel watch, double path) {
    Object[] args = new Object[l.b.size() + l.pumps.size()];
    int i = 0; for (Vessel x : l.b) args[i++] = x;
    for (Pump p : l.pumps) { p.set("from", l.b.indexOf(l.vessel(p.from))); p.set("to", l.b.indexOf(l.vessel(p.to))); args[i++] = p; }
    double[] o;
    try { o = Sim.op("timedRun", l, args, l.b.size(), l.pumps.size(), sec, l.ppm, watch == null ? 0 : l.b.indexOf(watch), watch == null ? 0 : 1, path); }
    catch (VitraException e) {
      /* automatic recovery: a clock step the numerics cannot take is retried as 4, 16 or 64 shorter steps */
      if (!VitraException.numerical(e.getMessage())) throw e;
      List<double[]> save = new ArrayList<>(); for (Vessel x : l.b) save.add(x.s.clone()); for (Pump p : l.pumps) save.add(p.s.clone());
      o = null; VitraException last = e;
      for (int n : new int[]{4, 16, 64}) {
        try { for (int k = 0; k < n; k++) o = Sim.op("timedRun", l, args, l.b.size(), l.pumps.size(), sec / n, l.ppm, watch == null ? 0 : l.b.indexOf(watch), watch == null ? 0 : 1, path); last = null; break; }
        catch (VitraException e2) { int j = 0; for (Vessel x : l.b) x.s = save.get(j++).clone(); for (Pump p : l.pumps) p.s = save.get(j++).clone(); if (!VitraException.numerical(e2.getMessage())) throw e2; last = e2; }
      }
      if (last != null) throw last;
    }
    if (!l.beams.isEmpty()) runBeams(l, sec);
    if (!l.lines.isEmpty() || !l.feeds.isEmpty()) runGas(l, sec);
    if (!l.jobs.isEmpty()) runJobs(l, sec);
    Tolerance.check(l, sec);
    return watch == null ? null : o;
  }
  /** Clock-driven processes. A job that fails stops, and says why in its vessel's notes. */
  static void runJobs(Lab l, double sec) {
    for (Lab.Job j : new ArrayList<>(l.jobs)) {
      Vessel b = l.vessel(j.vessel());
      if (b == null) { l.jobs.remove(j); continue; }
      try { if (j.step(l, sec)) { l.jobs.remove(j); String d = j.done(); if (d != null) l.note(b, d); } }
      catch (VitraException e) { l.jobs.remove(j); l.note(b, j.label() + " stopped: " + e.getMessage()); }
    }
  }
  /** Delivery rates of the measuring devices (mL/s): ISO 648 pipette drain times, ISO 385 burettes, bench practice otherwise. */
  /** 0.2.0.0: ways of getting a solid into glassware: id, name, readability or scatter, rate (mg/s). */
  public record SolidMethod(String id, String name, boolean weighed, double readabilityMg, double scatter, double mgPerSec, String note) {}
  public static final java.util.List<SolidMethod> SOLID_METHODS = java.util.List.of(
    new SolidMethod("balance", "Analytical balance", true, .1, 0, 500, "0.1 mg readability; weighed in a boat, then tipped in"),
    new SolidMethod("precision", "Precision balance (1 mg)", true, 1, 0, 1500, "1 mg readability; weighed in a boat, settles quickly"),
    new SolidMethod("toploader", "Top-loading balance", true, 10, 0, 2000, "0.01 g readability; quick, for larger amounts"),
    new SolidMethod("tared", "Top-loader, straight into the vessel", true, 10, 0, 8000, "the vessel sits tared on a 0.01 g balance and the solid is scooped or poured in until it reads right"),
    new SolidMethod("bench", "Bench scale (1 g), poured", true, 1000, 0, 50000, "1 g readability; poured from the jar onto a tared scale"),
    new SolidMethod("platform", "Platform scale (10 g), from the sack", true, 10000, 0, 300000, "10 g readability; kilograms at a time"),
    new SolidMethod("spatula", "Spatula (unweighed)", false, 0, .30, 300, "a spatula tip at a time: the amount is a guess, ±30 %"),
    new SolidMethod("scoop", "Scoop (unweighed)", false, 0, .20, 2000, "heaped scoops: ±20 %"),
    new SolidMethod("pour", "Pour from the bottle (unweighed)", false, 0, .25, 20000, "fast and rough: ±25 %"));
  public static SolidMethod solidMethod(String id) { for (SolidMethod m : SOLID_METHODS) if (m.id().equals(id)) return m; return null; }
  public static boolean isSolidMethod(String id) { return solidMethod(id) != null; }
  private static final java.util.Random SCOOP = new java.util.Random();
  /** The mass a method really delivers when asked for mg: weighed methods to their readability, unweighed
   *  ones scattered (normal, clipped to stay positive). */
  public static double solidDelivered(String method, double mg) {
    SolidMethod m = solidMethod(method); if (m == null || m.weighed()) return m == null ? mg : Math.max(m.readabilityMg(), Math.round(mg / m.readabilityMg()) * m.readabilityMg());
    return mg * Math.max(.2, 1 + m.scatter() * SCOOP.nextGaussian());
  }
  public static double deliveryRate(String meter, double vol) {
    return switch (meter) {
      case "dispenser" -> 4; case "cylinder" -> 8; case "burette" -> .6; case "drop" -> .1;
      case "bulb" -> vol <= 2 ? .25 : vol <= 10 ? .5 : vol <= 25 ? .8 : 1.2;
      case "p20", "p200", "p1000" -> vol / 1.5;   /* a plunger stroke takes about a second and a half */
      default -> 2;
    };
  }
  /** An addition from a stock bottle that flows in as the clock runs. powder: mass in mg; else volume in mL. */
  public static final class Addition implements Lab.Job {
    final char to; final String stock, what; final double total, M, T, rate; final boolean powder; double done;
    double waters, assay = 1, dilH, size; int form;   /* bottle details: hydrate water, assay and form for solids, heat of dilution for concentrates */
    boolean spill; double spilled;      /* 0.2.0.0: keep pouring once the vessel is full; the excess runs over the rim */
    public Addition overflowing() { spill = true; return this; }
    public Addition(char to, String stock, double total, double M, double T, double rate, boolean powder, String what) {
      this.to = to; this.stock = stock; this.total = total; this.M = M; this.T = T; this.rate = rate; this.powder = powder; this.what = what; }
    public Addition bottle(Catalog.Bottle b) { if (b != null) { waters = b.waters(); assay = b.assay() > 0 && !b.neat() ? b.assay() : 1; dilH = b.dilH(); size = b.size(); form = b.form(); } return this; }
    public char vessel() { return to; }
    public String label() { return "Adding " + what; }
    public double fraction() { return total > 0 ? done / total : 1; }
    public boolean powder() { return powder; }
    public double left() { return total - done; }
    public boolean step(Lab l, double sec) {
      Vessel b = l.vessel(to); double part = Math.min(total - done, rate * sec);
      if (spill && !powder && part > b.space()) { double over = part - Math.max(0, b.space()); spilled += over; done += over; part -= over; }
      if (part > 1e-12) {
        if (powder) { if (size > 0 || form > 0) weigh(l, b, stock, part, waters, assay, size, form); else if (waters > 0 || assay < 1) weigh(l, b, stock, part, waters, assay); else weigh(l, b, stock, part); }
        else if (dilH < 0) dose(l, b, stock, part, M, T, dilH); else dose(l, b, stock, part, M, T);
        done += part; }
      return done >= total - 1e-12;
    }
    public String done() { return spilled > 1e-9 ? Fmt.num(spilled, 4) + " mL ran over the rim and was lost." : null; }
  }
  /** An element (or its stocked compound) tipped in at about half a gram a second. */
  public static final class ElementAddition implements Lab.Job {
    final char to; final int z, form, isotopes; final double total, perSec; final String what; double done;
    public ElementAddition(char to, int z, int form, double mmol, double gramsPerMmol, String what) { this(to, z, form, mmol, gramsPerMmol, what, 0); }
    public ElementAddition(char to, int z, int form, double mmol, double gramsPerMmol, String what, int isotopes) {
      this.to = to; this.z = z; this.form = form; this.total = mmol; this.what = what; this.isotopes = isotopes;
      this.perSec = Math.max(mmol, 1e-30) / Math.max(1, mmol * gramsPerMmol / .5); }
    public char vessel() { return to; }
    public String label() { return "Adding " + what; }
    public double fraction() { return total > 0 ? done / total : 1; }
    public boolean step(Lab l, double sec) {
      double part = Math.min(total - done, perSec * sec);
      if (part > 0) { element(l, l.vessel(to), z, form, part, isotopes); done += part; }
      return done >= total * (1 - 1e-9);
    }
  }
  /** A pour that runs as the clock runs (about 10 mL/s from a beaker). */
  /** 0.2.0.0: ways of moving liquid between vessels, and how fast each goes. */
  public record PourMethod(String id, String name, String note) {}
  public static final java.util.List<PourMethod> POUR_METHODS = java.util.List.of(
    new PourMethod("lip", "Pour from the lip", "as fast as the source's mouth allows; splashes a little"),
    new PourMethod("rod", "Pour down a glass rod", "slower and controlled, no drips down the outside"),
    new PourMethod("funnel", "Through a funnel", "into narrow necks; limited by the funnel stem"),
    new PourMethod("pasteur", "Transfer (Pasteur) pipette", "about 1 mL per squeeze"),
    new PourMethod("syringe", "Syringe", "steady, about 2 mL/s"),
    new PourMethod("cannula", "Siphon / cannula", "slow and closed, about 1 mL/s"));
  /** Free-pouring speed (mL/s) from a vessel's mouth: wide beakers pour fast, narrow necks slowly. */
  public static double mouthRate(String glass) {
    return switch (glass) {
      case "beaker", "crystal", "dish" -> 15; case "cylinder" -> 10; case "flask", "florence", "sidearm" -> 7; case "round", "threeneck" -> 5;
      case "volumetric" -> 4; case "tube", "cone", "vial", "crucible" -> 3; case "funnel" -> 4; case "cell" -> .5; case "drechsel" -> 3; default -> 6;
    };
  }
  /** Narrow mouths take liquid in slowly unless a funnel is used. */
  public static double intakeRate0(String glass) { return intakeRate(glass); }
  static double intakeRate(String glass) {
    return switch (glass) { case "volumetric" -> 2; case "tube", "cone", "vial", "cell" -> 1.5; case "round", "threeneck" -> 3; case "flask", "florence", "sidearm", "drechsel" -> 6; default -> 50; };
  }
  public static double pourRate(String method, String srcGlass, String dstGlass, int mode) {
    double r = switch (method) {
      case "rod" -> .4 * mouthRate(srcGlass); case "funnel" -> Math.min(mouthRate(srcGlass), 5);
      case "pasteur" -> .5; case "syringe" -> 2; case "cannula" -> 1;
      default -> Math.min(mouthRate(srcGlass), intakeRate(dstGlass));
    };
    if (method.equals("lip") || method.equals("rod")) r = Math.min(r, method.equals("rod") ? Math.max(intakeRate(dstGlass), .4 * mouthRate(srcGlass)) : intakeRate(dstGlass));
    return mode == DECANT ? r * .4 : r;   /* decanting goes slowly so the settled solid stays behind */
  }
  public static final class Pour implements Lab.Job {
    final char from, to; final int mode; final double total, rate; double done; final String what;
    public Pour(char from, char to, double total, int mode, String what) { this(from, to, total, mode, what, 10); }
    public Pour(char from, char to, double total, int mode, String what, double rate) { this.from = from; this.to = to; this.total = total; this.mode = mode; this.what = what; this.rate = rate; }
    public char vessel() { return to; }
    public String label() { return what; }
    public double fraction() { return total > 0 ? done / total : 1; }
    public boolean step(Lab l, double sec) {
      Vessel a = l.vessel(from), b = l.vessel(to); if (a == null) return true;
      double part = Math.min(Math.min(total - done, rate * sec), a.v());
      if (part > 1e-9) { transfer(l, a, b, part, mode, 1); done += part; }
      return done >= total - 1e-9 || a.v() <= 1e-9;
    }
  }
  /** Gas lines carry what each source vented through its tube during the step; cylinders feed their vessels. */
  static void runGas(Lab l, double sec) {
    l.lines.removeIf(g -> l.vessel(g.from()) == null || l.vessel(g.to()) == null);
    for (Lab.GasLine g : l.lines) Sim.op("gasline", l, new Object[]{l.vessel(g.from()), l.vessel(g.to())}, g.intoLiquid() ? 1 : 0, sec);
    l.feeds.removeIf(f -> l.vessel(f.to) == null);
    for (Lab.GasFeed f : l.feeds) if (f.mlPerMin > 0) f.delivered += Sim.op("gasfeed", l, v(l.vessel(f.to)), Sim.cat.gas(f.gas), f.mlPerMin, sec, f.intoLiquid ? 1 : 0)[0];
  }
  /** Fits a closure (Vessel.CLOSURES index); a delivery tube through it vents the vessel into a gas line. */
  public static void close(Lab l, Vessel b, int closure, boolean tube) { Sim.op("close", l, v(b), closure, tube ? 1 : 0); }
  /** Joins two vessels with a delivery tube: the source is stoppered (rubber stopper with a tube) if it is open. */
  public static void connect(Lab l, Vessel from, Vessel to, boolean intoLiquid) {
    if (from == to) throw new VitraException("Choose two different vessels.");
    if (l.lineFrom(from.id) != null) throw new VitraException(from.id + " already has a delivery tube.");
    close(l, from, from.sealed() ? from.closure() : 3, true);
    l.lines.add(new Lab.GasLine(from.id, to.id, intoLiquid && to.v() > 0));
  }
  public static void disconnect(Lab l, Vessel from) {
    Lab.GasLine g = l.lineFrom(from.id); if (g == null) throw new VitraException(from.id + " has no delivery tube.");
    l.lines.remove(g); close(l, from, from.closure(), false);
  }
  /** Headspace: {pressure atm, volume mL, partial pressure of every gas (atm)}. */
  public static double[] head(Vessel b) { return Sim.op("head", null, v(b)); }
  /** Online beams: atoms made during the step arrive (after the gas-jet transfer) in their vessels. */
  static void runBeams(Lab l, double sec) {
    for (var it = l.beams.iterator(); it.hasNext(); ) {
      Lab.Beam x = it.next(); Vessel b = l.vessel(x.vessel);
      if (b == null || x.secondsLeft <= 0) { it.remove(); continue; }
      double dt = Math.min(sec, x.secondsLeft); x.secondsLeft -= dt;
      if (b.v() > 0) { double[] r = Sim.op("element", l, v(b), x.z, 3, dt / 3600); x.made += r[1]; x.delivered += r[2]; }
      if (x.secondsLeft <= 0) it.remove();
    }
  }
  public static double[] lineInfo(Lab l, Pump p) { return Sim.op("lineInfo", null, v(l.vessel(p.from), l.vessel(p.to), p)); }
  public static double drain(Lab l, Pump p, Vessel d, double vol) { return Sim.op("drain", l, v(p, d), vol)[0]; }
  public static double[] centrifuge(Lab l, Vessel b, double rpm, double radius, double sec, double diameter, double contrast) {
    return Sim.op("centrifuge", l, v(b), rpm, radius, sec, diameter, contrast);
  }
  public static double[] filtration(Lab l, Vessel b, Vessel d, boolean vacuum, double pore, double particle, double dp, double area, double vol) {
    return Sim.op("filtration", l, v(b, d), vacuum ? 1 : 0, pore, particle, dp, area, vol);
  }
  public static double[] heatRun(Lab l, Vessel b, Vessel receiver, double sec, double power, double eff, double loss, double coolant, double inlet, double hold) {
    return receiver == null ? Sim.op("heatRun", l, v(b), sec, power, eff, loss, 0, 0, 25, hold)
        : Sim.op("heatRun", l, v(b, receiver), sec, power, eff, loss, 1, coolant, inlet, hold);
  }
  public static double[] calorimetry(Lab l, Vessel a, Vessel src, int mode, String salt, double mg, double ml, double cup, double loss,
                                     double ambient, double lag, double delay, double sec, double power) {
    int r = salt == null ? -1 : reagent(salt);
    Object[] args = src == null ? v(a) : v(a, src);
    return Sim.op("calorimetry", l, args, mode, r, mg, ml, cup, loss, ambient, lag, delay, sec, power);
  }
  public static double[] cellRun(Lab l, Vessel left, Vessel right, String L, String R, double load, double internal, double sec) {
    return Sim.op("cellRun", l, v(left, right), Sim.cat.electrode(L), Sim.cat.electrode(R), load, internal, sec, left.id, right.id);
  }
  public static double potential(Vessel b, String electrode) { return Sim.op("potential", null, v(b), Sim.cat.electrode(electrode), b.id)[0]; }
  public static double[] optics(Vessel b, Vessel blank, double nm, double path) {
    return blank == null ? Sim.op("optics", null, v(b), nm, path, 0) : Sim.op("optics", null, v(b, blank), nm, path, 1);
  }
  /** r, g, b (0–255), opacity, and the color of the dominant solid. */
  public static double[] shade(Vessel b) { return Sim.op("shade", null, v(b)); }
  public static double rotation(Vessel b, double path) { return Sim.op("rotation", null, v(b), path)[0]; }
  public static void addTol(Lab l, Vessel b, double ml, double t) { Sim.op("addTol", l, v(b), ml, t); }
  public static void addSolvent(Lab l, Vessel b, double ml) { Sim.op("addSolvent", l, v(b), ml); }
  public static double[] extract(Lab l, Vessel b, double sec, double rate) { return Sim.op("extract", l, v(b), sec, rate); }
  public static void moveOrganic(Lab l, Vessel b, Vessel d, double ml) { Sim.op("moveOrganic", l, v(b, d), ml); }
  public static double[] tolInfo(Vessel b) { return Sim.op("tolInfo", null, v(b)); }
  public static double[] tolCurves() { return Sim.op("tolCurves", null, v()); }
  public static final String[] LC_KEYS = {"length", "diam", "particle", "flow", "phi0", "phi1", "ramp", "ph", "run", "volume", "wave", "plates", "stationary"};
  public static final double[] LC_DEFAULTS = {150, 4.6, 5, 1, 15, 75, 10, 3, 15, 10, 260, 1, 1};
  public static double[] lcRun(Vessel b, double[] method) { return Sim.op("lcRun", null, v(b), method); }
  public static double[] collectLC(Lab l, Vessel b, Vessel d, double[] method, double start, double end) {
    double[] p = Arrays.copyOf(method, 15); p[13] = start; p[14] = end; return Sim.op("collectLC", l, v(b, d), p);
  }
  public static double[] couples(Vessel b) { return Sim.op("couples", null, v(b)); }
  public static void scale(Vessel b, double f) { Sim.op("scale", null, v(b), f); }
  public static double[] binding(Vessel b) { return Sim.op("binding", null, v(b)); }
  public static double[] vle(double x) { return Sim.op("vle", null, v(), x); }
}
