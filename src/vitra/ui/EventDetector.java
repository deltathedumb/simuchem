package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Atom-at-a-time decay detection: every α decay and spontaneous fission of the atoms in the vessel,
 *  one event at a time, with its energy and time. This is how superheavy atoms are identified: a
 *  correlated chain of α decays of known energies ending in fission.
 *
 *  Model (vitra-model, documented in the window):
 *  - A solution is read by liquid scintillation of the whole sample: α and fission 100 % efficient,
 *    α energy resolution σ = 0.12 MeV (scintillators resolve α energies poorly).
 *  - A dry deposit is read by a silicon detector facing it (2π): 45 % of α particles, σ = 25 keV;
 *    90 % of fissions (one of the two fragments).
 *  - β⁻ and electron-capture decays are not recorded (they leave no α or fission signal).
 *  - Decays are logged only while fewer than about 500 atoms of a nuclide are present, which is the
 *    atom-at-a-time regime this instrument is for. */
final class EventDetector extends Instruments.Window {
  private record Ev(double t, int z, int a, int kind, double e, double eTrue) {}
  private final List<Ev> events = new ArrayList<>();
  private final JEditorPane table = new JEditorPane("text/html", "");
  private final JCheckBox truth = new JCheckBox("Show the true source of each event");
  private final JButton clear = Theme.button("Clear", 0);
  private final JLabel status = Theme.label(" ", Theme.SMALL, Theme.DIM);
  private final Random rng = new Random();
  private long next = -1; private char watching = 0; private int sig = -1;

  EventDetector(Workbench app) {
    super(app, "events");
    table.setEditable(false); table.setOpaque(false); table.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
    table.setFont(Theme.SMALL); table.setForeground(Theme.INK);
    truth.setOpaque(false); truth.setForeground(Theme.INK); truth.setFont(Theme.SMALL);
    truth.addActionListener(e -> render());
    clear.addActionListener(e -> { events.clear(); render(); });
  }

  @Override void rebuild() {
    body.removeAll();
    JPanel top = new JPanel(new BorderLayout(8, 4)); top.setOpaque(false);
    top.add(status, BorderLayout.CENTER);
    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); right.setOpaque(false); right.add(truth); right.add(clear);
    top.add(right, BorderLayout.EAST);
    body.add(top, BorderLayout.NORTH);
    JScrollPane sp = Theme.scroll(table); sp.setPreferredSize(new Dimension(560, 320));
    body.add(sp, BorderLayout.CENTER);
    render(); live(false);
  }

  private boolean wet(Vessel v) { return v.v() > 1e-6; }

  @Override void live(boolean tick) {
    Vessel v = b(); if (v == null || !Sim.has("events")) { status.setText("Select a vessel."); return; }
    Lab lab = app.session.lab; int slot = lab.b.indexOf(v);
    if (v.id != watching) { watching = v.id; events.clear(); next = -1; }
    double[] o = Sim.op("events", null, new Object[0], next < 0 ? 1e18 : next, slot);
    if (next < 0) { next = (long) o[0]; render(); }   /* start from now */
    else {
      int n = (int) o[1]; boolean dry = !wet(v), added = false;
      for (int i = 0; i < n; i++) {
        int k = 2 + 6 * i, kind = (int) o[k + 4]; double E = o[k + 5];
        if (kind != 0 && kind != 3) continue;                                  /* β and EC leave no signal here */
        double eff = kind == 0 ? (dry ? .45 : 1) : (dry ? .9 : 1);
        if (rng.nextDouble() >= eff) continue;
        double meas = kind == 0 ? E + rng.nextGaussian() * (dry ? .025 : .12) : 150 + rng.nextGaussian() * 25;
        events.add(new Ev(o[k], (int) o[k + 2], (int) o[k + 3], kind, meas, E)); added = true;
      }
      next = (long) o[0];
      if (added) render();
    }
    status.setText("<html>Watching " + v.id + " · " + (wet(v) ? "liquid scintillation of the whole solution (α σ 0.12 MeV)" : "silicon detector over the dry deposit (45 % of α, σ 25 keV)")
      + " · " + events.size() + " events</html>");
  }

  /** Nuclides whose α line lies within 2σ of the measured energy, nearest first (at most three). At
   *  scintillator resolution several lines overlap; a silicon detector usually leaves one. */
  private static String likely(double e, double sigma) {
    List<double[]> hits = new ArrayList<>(); List<String> ids = new ArrayList<>();
    for (Catalog.Nuclide n : Sim.cat.nuclides.values()) for (String[] m : n.modes()) {
      if (!m[0].equals("α") || m.length < 5) continue;
      double q = Double.parseDouble(m[4]), d = Math.abs(q * (n.a() - 4) / n.a() - e);
      if (d <= 2 * sigma) { hits.add(new double[]{d, ids.size()}); ids.add(n.id()); }
    }
    if (hits.isEmpty()) return "—";
    hits.sort(Comparator.comparingDouble(x -> x[0]));
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < Math.min(3, hits.size()); i++) b.append(i == 0 ? "" : " / ").append(ids.get((int) hits.get(i)[1]));
    if (hits.size() > 3) b.append(" …");
    return hits.size() == 1 ? b.toString() : "<font color='#c9d4df'>" + b + "</font>";
  }

  private void render() {
    StringBuilder h = new StringBuilder("<html><body style='font-family:sans-serif'>");
    if (events.isEmpty()) h.append("<p><font color='#9daebf'>No events yet. Put atoms in the vessel (an accelerator run or online beam from the periodic table) and let the clock run.</font></p>");
    else {
      Vessel v = b(); double sigma = v != null && !wet(v) ? .025 : .12, t0 = events.get(0).t();
      h.append("<table cellpadding='2'><tr><th align='left'>Time (s)</th><th align='left'>Δt</th><th align='left'>Signal</th><th align='left'>α lines within 2σ</th>")
       .append(truth.isSelected() ? "<th align='left'>True source</th>" : "").append("</tr>");
      List<Ev> sorted = new ArrayList<>(events); sorted.sort(Comparator.comparingDouble(Ev::t));
      double prev = Double.NaN; int start = Math.max(0, sorted.size() - 400);
      for (int i = start; i < sorted.size(); i++) { Ev e = sorted.get(i);
        String dt = Double.isNaN(prev) ? "" : fmtT(e.t() - prev); prev = e.t();
        String sig = e.kind() == 0 ? "α " + Fmt.num(e.e(), 4) + " MeV" : "<font color='#ffb38a'>fission (" + Math.round(e.e()) + " MeV pulse)</font>";
        h.append("<tr><td>").append(String.format(Locale.ROOT, "%.2f", e.t() - t0)).append("</td><td>").append(dt).append("</td><td>").append(sig).append("</td><td>")
         .append(e.kind() == 0 ? likely(e.e(), sigma) : "—").append("</td>");
        if (truth.isSelected()) h.append("<td><font color='#9daebf'>").append(RadiationCounter.nuclideName(e.z(), e.a())).append("</font></td>");
        h.append("</tr>");
      }
      h.append("</table>");
    }
    h.append("<p><font color='#9daebf'>Superheavy atoms are identified by correlated chains: an α of characteristic energy followed within a few half-lives by its daughter's α, ending in fission. "
      + "Detector model: liquid scintillation for solutions (all α and fission, α σ 0.12 MeV); silicon detector for dry deposits (45 % of α, σ 25 keV; 90 % of fissions). β and EC decays are not recorded. α energies are from Q values, ±0.2 MeV.</font></p>");
    table.setText(h.append("</body></html>").toString()); table.setCaretPosition(table.getDocument().getLength());
  }
  private static String fmtT(double s) { return s < 1 ? Fmt.num(s * 1e3, 3) + " ms" : s < 120 ? Fmt.num(s, 3) + " s" : Fmt.num(s / 60, 3) + " min"; }
}
