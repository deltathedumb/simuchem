package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Radiation counting: a Geiger–Müller pancake probe held over the open sample, or a liquid
 *  scintillation counter for a 1 mL aliquot. Counts are Poisson-distributed around the expected
 *  rate; efficiencies follow how each kind of radiation escapes the sample and reaches the detector.
 *
 *  Model (vitra-model, documented in the window):
 *  - GM probe: 15 cm² window, 1.7 mg/cm² mica plus 1 cm of air, 35 % of the decays that reach it are
 *    counted (geometry and intrinsic efficiency). α particles from a liquid never leave it (range
 *    about 40 µm); from a dry deposit 15 % of α decays count. β particles count if they leave the
 *    liquid (self-absorption factor (1 − e^(−μd))/(μd) with μ = 17·E⁻¹·¹⁴ cm²/g) and pass the window.
 *    Dead time 100 µs. Background 50 counts/min.
 *  - LSC: α and fission 100 %, β⁻ 1 − e^(−Emax/0.05 MeV) of decays (tritium-like spectra count
 *    poorly), electron capture 30 % (Auger electrons). Background 25 counts/min.
 *  γ rays are not counted (gamma emission is not in the nuclide table). */
final class RadiationCounter extends Instruments.Window {
  private final JComboBox<String> detector = new JComboBox<>(new String[]{"Geiger–Müller pancake probe over the sample", "Liquid scintillation counter (1 mL aliquot)"});
  private final JComboBox<String> time = new JComboBox<>(new String[]{"10 s", "60 s", "300 s", "1000 s"});
  private final JLabel rate = Theme.label("—", Theme.MONO.deriveFont(30f), Theme.INK);
  private final JLabel unit = Theme.label("counts/min (ratemeter)", Theme.SMALL, Theme.DIM);
  private final JEditorPane result = new JEditorPane("text/html", "");
  private final JButton count = Theme.button("Count", 1);
  private final Random rng = new Random();
  private double shown = Double.NaN;

  RadiationCounter(Workbench app) {
    super(app, "counter");
    result.setEditable(false); result.setOpaque(false); result.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
    result.setFont(Theme.SMALL); result.setForeground(Theme.INK);
    count.addActionListener(e -> doCount());
    detector.addActionListener(e -> { shown = Double.NaN; live(true); });
    time.setSelectedIndex(1);
  }

  @Override void rebuild() {
    body.removeAll();
    JPanel top = new JPanel(new GridLayout(0, 1, 0, 6)); top.setOpaque(false);
    top.add(detector);
    JPanel meter = Theme.card(new BorderLayout()); meter.add(rate, BorderLayout.CENTER); meter.add(unit, BorderLayout.SOUTH);
    top.add(meter);
    JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); row.setOpaque(false);
    row.add(Theme.label("Counting time", Theme.SMALL, Theme.DIM)); row.add(time); row.add(count);
    top.add(row);
    body.add(top, BorderLayout.NORTH);
    JScrollPane sp = Theme.scroll(result); sp.setPreferredSize(new Dimension(520, 260));
    body.add(sp, BorderLayout.CENTER);
    result.setText(html(null, 0, 0));
    live(false);
  }

  /** The ratemeter needle: expected rate with the jitter of a 2 s time constant. */
  @Override void live(boolean tick) {
    Vessel v = b(); if (v == null) { rate.setText("—"); return; }
    double cps = observed(expected(v, null) + background() / 60);
    double n = poisson(cps * 2) / 2.0 * 60;   /* counts in the last 2 s, as counts/min */
    shown = Double.isNaN(shown) ? n : shown + (n - shown) * .5;
    rate.setText(Fmt.num(Math.max(0, Math.round(shown))));
    count.setText("Count " + v.id);
  }

  /** A GM tube is blind for 100 µs after each count, so high rates read low. */
  private double observed(double cps) { return lsc() ? cps : cps / (1 + cps * 1e-4); }
  private boolean lsc() { return detector.getSelectedIndex() == 1; }
  private double background() { return lsc() ? 25 : 50; }
  private int seconds() { return Integer.parseInt(((String) time.getSelectedItem()).replace(" s", "")); }

  /** Expected detector counts per second from the sample (no background); fills per-nuclide shares. */
  private double expected(Vessel v, List<double[]> parts) {
    if (!Sim.has("radiation")) return 0;
    double[] r = Ops.radiation(v); int n = (int) r[2]; double tot = 0;
    double vol = v.v(), area = 35 * Math.pow(Math.max(1, v.cap()) / 250, .66), depth = vol > 0 ? vol / area : 0;
    for (int i = 0; i < n; i++) {
      int Z = (int) r[3 + 4 * i], A = (int) r[4 + 4 * i]; double bq = r[5 + 4 * i];
      var e = Sim.cat.element(Z); if (e == null) continue;
      Catalog.Nuclide u = nuclide(Z, A);
      double eff = 0;
      if (u == null) eff = efficiency("β⁻", Z == 19 ? 1.31 : 0.28, depth, vol);   /* natural ⁴⁰K, ⁸⁷Rb */
      else for (String[] m : u.modes()) eff += Double.parseDouble(m[1]) * efficiency(m[0], m.length > 4 ? Double.parseDouble(m[4]) : 1, depth, vol);
      double share = lsc() ? (vol > 0 ? bq / vol : 0) * eff : bq * eff;   /* LSC counts a 1 mL aliquot */
      tot += share;
      if (parts != null && share * 60 >= .01) parts.add(new double[]{Z, A, bq, share});
    }
    return tot;
  }
  static Catalog.Nuclide nuclide(int Z, int A) { for (var u : Sim.cat.nuclides.values()) if (u.z() == Z && u.a() == A) return u; return null; }
  static String nuclideName(int Z, int A) { var u = nuclide(Z, A); if (u != null) return u.id(); var e = Sim.cat.element(Z); return (e == null ? "?" : e.sym()) + "-" + A; }
  private static String cpm(double x) { return x >= 100 ? Fmt.num(Math.round(x)) : Fmt.num(x, 2); }
  private double efficiency(String kind, double E, double depth, double vol) {
    if (lsc()) return switch (kind) { case "α", "SF" -> 1.0; case "β⁻" -> 1 - Math.exp(-E / 0.05); case "EC" -> 0.3; default -> 0.5; };
    final double probe = 0.35;
    switch (kind) {
      case "α": return vol > 0 ? 0 : 0.15;
      case "SF": return vol > 0 ? 0 : 0.15;
      case "β⁻": {
        double Emax = Math.max(1e-3, E);
        /* β absorption coefficient μ = 17·E⁻¹·¹⁴ cm²/g; a uniform layer of thickness d lets out
           (1 − e^(−μd))/(μd) of its β particles; half of them head upward. */
        double mu = 17 * Math.pow(Emax, -1.14), x = vol > 0 ? mu * Math.max(1e-3, depth) : 0;
        double escape = 0.5 * (x > 1e-6 ? -Math.expm1(-x) / x : 1);
        double window = Math.exp(-mu * 2.9e-3);   /* 1.7 mg/cm² mica + 1 cm of air */
        return probe * escape * window;
      }
      case "EC": return 0.002;
      default: return 0;
    }
  }

  private void doCount() {
    Vessel v = b(); if (v == null) return;
    int s = seconds(); List<double[]> parts = new ArrayList<>();
    double cps = expected(v, parts), bgCps = background() / 60;
    double seen = observed(cps + bgCps);
    long gross = poisson(seen * s), bg = poisson(bgCps * s);
    result.setText(html(parts, gross, bg));
    shown = gross * 60.0 / s;
    rate.setText(Fmt.num(Math.round(shown)));
  }

  private String html(List<double[]> parts, long gross, long bg) {
    StringBuilder h = new StringBuilder("<html><body style='font-family:sans-serif;font-size:11pt;color:#ecf3fa'>");
    if (parts == null) {
      h.append("<p>Choose a counting time and press <b>Count</b>. ")
       .append(lsc() ? "The scintillation counter measures a 1 mL aliquot mixed with cocktail: α and most β particles are counted."
                     : "The GM probe is held over the open sample: α particles cannot leave a liquid, and only β particles from near the surface reach the window.")
       .append("</p><p><font color='#9daebf'>Counts are random (Poisson): the uncertainty of N counts is about √N.</font></p></body></html>");
      return h.toString();
    }
    int s = seconds(); double net = (gross - bg) * 60.0 / s, sigma = Math.sqrt(gross + bg) * 60.0 / s;
    h.append("<p style='font-size:13pt'><b>").append(Fmt.num(gross)).append("</b> counts in ").append(s).append(" s &nbsp;·&nbsp; ")
     .append(Fmt.num(Math.round(gross * 60.0 / s))).append(" counts/min</p>");
    h.append("<p>Background (").append(Fmt.num(bg)).append(" counts in a separate ").append(s).append(" s count): net <b>")
     .append(Fmt.num(Math.round(net))).append(" ± ").append(Fmt.num(Math.round(sigma))).append(" counts/min</b>")
     .append(lsc() ? " per mL" : "").append("</p>");
    if (!parts.isEmpty()) {
      parts.sort((x, y) -> Double.compare(y[3], x[3]));
      h.append("<p><b>Where the counts come from</b> (expected)</p><table cellpadding='1'>");
      for (double[] p : parts.subList(0, Math.min(8, parts.size()))) {
        h.append("<tr><td>").append(nuclideName((int) p[0], (int) p[1])).append("</td><td style='padding-left:12px'>")
         .append(PeriodicTable.bq(p[2])).append("</td><td style='padding-left:12px'>").append(cpm(p[3] * 60)).append(" counts/min</td></tr>");
      }
      h.append("</table>");
    } else h.append("<p><font color='#9daebf'>Nothing radioactive enough to count above background.</font></p>");
    h.append("<p><font color='#9daebf'>Detector model: ").append(lsc() ? "LSC, α 100 %, β by energy, background 25 counts/min."
      : "GM pancake probe, β must escape the liquid and pass the mica window; α absorbed in liquids; dead time 100 µs; background 50 counts/min.")
     .append(" γ rays are not counted.</font></p></body></html>");
    return h.toString();
  }

  private long poisson(double mean) {
    if (!(mean > 0)) return 0;
    if (mean > 500) return Math.max(0, Math.round(mean + Math.sqrt(mean) * rng.nextGaussian()));
    double L = Math.exp(-mean), p = 1; long k = 0;
    do { k++; p *= rng.nextDouble(); } while (p > L);
    return k - 1;
  }
}
