package vitra.core;

import java.util.Locale;

/** Number formatting shared by every view, matching the messages produced by the core. */
public final class Fmt {
  private Fmt() {}
  /** Up to d decimals with trailing zeros removed; tiny values in exponent form. */
  public static String num(double x, int d) {
    if (Double.isNaN(x)) return "—";
    if (Double.isInfinite(x)) return x > 0 ? "∞" : "−∞";
    if (x != 0 && Math.abs(x) < Math.pow(10, -d)) {
      String s = String.format(Locale.ROOT, "%.2e", x);
      int e = s.indexOf('e'); int ex = Integer.parseInt(s.substring(e + 1));
      return s.substring(0, e) + "e" + (ex < 0 ? "-" : "+") + Math.abs(ex);
    }
    String s = String.format(Locale.ROOT, "%." + d + "f", x);
    if (s.contains(".")) { s = s.replaceAll("0+$", ""); if (s.endsWith(".")) s = s.substring(0, s.length() - 1); }
    if (s.equals("-0")) s = "0";
    return s;
  }
  public static String num(double x) { return num(x, 3); }
  public static String fixed(double x, int d) { return Double.isNaN(x) ? "—" : String.format(Locale.ROOT, "%." + d + "f", x); }
  public static String time(double s) {
    long t = (long) Math.floor(s);
    return String.format(Locale.ROOT, "%02d:%02d:%02d", t / 3600, t / 60 % 60, t % 60);
  }
}
