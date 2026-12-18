package vitra.core;

import java.util.*;

/**
 * 0.2.0.0: display and entry units. Every quantity keeps one base unit inside the simulator (mg, mL,
 * mmol, mol/L, °C, atm, J, Bq, mS/cm); views convert to the unit chosen for that quantity. "Auto" picks
 * the magnitude that keeps the number readable (850 mg, 2.4 g, 12 kg).
 */
public final class Units {
  private Units() {}
  /** A unit: value in this unit = base · factor + offset. */
  public record U(String sym, double factor, double offset) {
    public double from(double base) { return base * factor + offset; }
    public double to(double shown) { return (shown - offset) / factor; }
  }
  public enum Q {
    MASS("Mass", "mg", true, new U("µg", 1e3, 0), new U("mg", 1, 0), new U("g", 1e-3, 0), new U("kg", 1e-6, 0)),
    VOLUME("Volume", "mL", true, new U("µL", 1e3, 0), new U("mL", 1, 0), new U("L", 1e-3, 0)),
    AMOUNT("Amount of substance", "mmol", true, new U("nmol", 1e6, 0), new U("µmol", 1e3, 0), new U("mmol", 1, 0), new U("mol", 1e-3, 0)),
    CONC("Concentration", "M", true, new U("nM", 1e9, 0), new U("µM", 1e6, 0), new U("mM", 1e3, 0), new U("M", 1, 0)),
    TEMP("Temperature", "°C", false, new U("°C", 1, 0), new U("K", 1, 273.15), new U("°F", 1.8, 32)),
    PRESSURE("Pressure", "atm", false, new U("atm", 1, 0), new U("kPa", 101.325, 0), new U("bar", 1.01325, 0), new U("mmHg", 760, 0), new U("psi", 14.6959, 0)),
    ENERGY("Energy", "J", true, new U("J", 1, 0), new U("kJ", 1e-3, 0), new U("cal", 1 / 4.184, 0), new U("kcal", 1 / 4184.0, 0)),
    ACTIVITY("Radioactivity", "Bq", true, new U("Bq", 1, 0), new U("kBq", 1e-3, 0), new U("MBq", 1e-6, 0), new U("GBq", 1e-9, 0), new U("µCi", 1 / 3.7e4, 0), new U("mCi", 1 / 3.7e7, 0)),
    CONDUCTIVITY("Conductivity", "mS/cm", true, new U("µS/cm", 1e3, 0), new U("mS/cm", 1, 0), new U("S/m", .1, 0));
    public final String title, base; public final boolean ladder; public final U[] units;
    Q(String title, String base, boolean ladder, U... units) { this.title = title; this.base = base; this.ladder = ladder; this.units = units; }
    public U unit(String sym) { for (U u : units) if (u.sym().equals(sym)) return u; return null; }
    public U baseUnit() { return unit(base); }
  }
  /** "auto" or a unit symbol, per quantity, for display; and the unit each entry field starts in. */
  private static final Map<Q, String> show = new EnumMap<>(Q.class), entry = new EnumMap<>(Q.class);
  public static final List<Runnable> listeners = new ArrayList<>();
  static { reset(); }
  public static void reset() {
    for (Q q : Q.values()) { show.put(q, q.ladder ? "auto" : q.base); entry.put(q, q.base); }
    /* fixed units read more naturally than a ladder for the radioactivity of laboratory samples */
  }
  public static String shown(Q q) { return show.get(q); }
  public static String entered(Q q) { return entry.get(q); }
  public static void setShown(Q q, String sym) { if (sym.equals("auto") && q.ladder || q.unit(sym) != null) show.put(q, sym); changed(); }
  public static void setEntered(Q q, String sym) { if (q.unit(sym) != null) entry.put(q, sym); }
  private static void changed() { for (Runnable r : listeners) r.run(); }

  /** The unit a base value is shown in. "Auto" walks the quantity's magnitude ladder (only the
   *  power-of-ten units: µg/mg/g/kg, not cal or µCi). */
  public static U pick(double base, Q q) {
    String s = show.get(q);
    if (!s.equals("auto")) return q.unit(s);
    double a = Math.abs(base); if (Double.isNaN(a) || a == 0) return q.baseUnit();
    U best = null;
    for (U u : q.units) {
      if (!isDecimal(q, u)) continue;
      double v = a * u.factor();
      if (v >= 1 && v < 1000) { if (best == null || u.factor() > best.factor()) best = u; }
    }
    if (best != null) return best;
    /* outside the ladder: the smallest unit for tiny values, the largest for huge ones */
    U lo = null, hi = null; for (U u : q.units) if (isDecimal(q, u)) { if (lo == null || u.factor() > lo.factor()) lo = u; if (hi == null || u.factor() < hi.factor()) hi = u; }
    return a * hi.factor() >= 1000 ? hi : lo;
  }
  private static boolean isDecimal(Q q, U u) {
    if (u.offset() != 0) return false;
    double l = Math.log10(u.factor()); return Math.abs(l - Math.rint(l)) < 1e-9 && !(q == Q.CONDUCTIVITY && u.sym().equals("S/m"));
  }
  /** "2.4 g" for 2400 mg. */
  public static String fmt(double base, Q q, int digits) {
    if (Double.isNaN(base)) return "—";
    U u = pick(base, q); return Fmt.num(u.from(base), digits) + " " + u.sym();
  }
  public static String fmt(double base, Q q) { return fmt(base, q, 4); }
  /** Value without the unit, in the unit pick() would choose. */
  public static String num(double base, Q q, int digits) { return Fmt.num(pick(base, q).from(base), digits); }

  public static Map<String, Object> save() {
    Map<String, Object> m = new LinkedHashMap<>();
    for (Q q : Q.values()) { m.put("show." + q.name(), show.get(q)); m.put("entry." + q.name(), entry.get(q)); }
    return m;
  }
  public static void load(Map<String, Object> m) {
    if (m == null) return;
    for (Q q : Q.values()) {
      Object a = m.get("show." + q.name()), b = m.get("entry." + q.name());
      if (a != null && (a.equals("auto") && q.ladder || q.unit(String.valueOf(a)) != null)) show.put(q, String.valueOf(a));
      if (b != null && q.unit(String.valueOf(b)) != null) entry.put(q, String.valueOf(b));
    }
  }
}
