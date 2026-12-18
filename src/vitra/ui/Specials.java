package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/** Instruments with their own layout: analysis, reaction explorer, manual burette, calibration bench,
 *  pump manifold, liquid extraction, chromatography, calorimeter, toluene data and the data logger. */
final class Specials {
  private Specials() {}
  private static JPanel row(Component... c) { JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); p.setOpaque(false); for (Component x : c) p.add(x); return p; }
  private static JLabel text(String html, int width) { JLabel l = new JLabel("<html><div style='width:" + width + "px'>" + html + "</div></html>"); l.setForeground(Theme.DIM); return l; }
  private static String fn(Object x) { return x instanceof Double d ? (Double.isNaN(d) ? "—" : Fmt.num(d, 6)) : String.valueOf(x); }
  private static JScrollPane sized(Component c, int w, int h) { JScrollPane s = Theme.scroll(c); s.setPreferredSize(new Dimension(w, h)); return s; }

  /* ---------- full analysis ---------- */
  static Instruments.Window analysis(Workbench app) {
    return new Instruments.Window(app, "analysis") {
      final JLabel summary = new JLabel();
      final InspectorPanel.Table comps = new InspectorPanel.Table(new String[]{"Component", "Total · mmol", "Dissolved", "In solids"});
      final InspectorPanel.Table phases = new InspectorPanel.Table(new String[]{"Candidate solid", "log K", "log Q/K", "Mass · mg"});
      final InspectorPanel.Table spec = new InspectorPanel.Table(new String[]{"Species", "M", "mmol", "Activity", "z"});
      @Override void rebuild() {
        body.removeAll(); summary.setForeground(Theme.INK);
        JTabbedPane t = new JTabbedPane();
        t.addTab("Summary", sized(summary, 640, 300)); t.addTab("Components", sized(comps, 640, 300));
        t.addTab("Phases", sized(phases, 640, 300)); t.addTab("Species", sized(spec, 640, 300));
        body.add(t, BorderLayout.CENTER);
        JButton csv = Theme.button("Export speciation CSV", 0); csv.addActionListener(e -> app.exportSpeciation());
        body.add(row(csv), BorderLayout.SOUTH);
        live(false);
      }
      @Override void live(boolean tick) {
        Vessel b = b(); if (b == null) return; Result r = b.read();
        Result ideal; try { ideal = b.v() > 0 ? Sim.solve(b, true) : r; } catch (RuntimeException e) { ideal = r; }
        summary.setText("<html><table cellpadding='4' style='font-size:12pt'>"
            + tr("Activity pH", Fmt.fixed(r.pH(), 5)) + tr("Ideal pH (γ = 1)", Fmt.fixed(ideal.pH(), 5)) + tr("Neutral pH", Fmt.fixed(r.pk() / 2, 4))
            + tr("Osmolarity", Fmt.num(r.osm() * 1000) + " mOsm/L") + tr("Charge residual", String.format("%.2e M", r.charge())) + tr("Balance residual", String.format("%.2e M", r.residual()))
            + tr("Solver iterations", Fmt.num(r.iterations())) + tr("Davies γ (|z| = 1)", b.v() > 0 ? Fmt.num(Math.pow(10, r.logGamma()), 5) : "—")
            + "</table><p style='color:#9daebf;width:520px'>Saturation index is log₁₀(Q/K): zero means saturation, negative means more can dissolve. pH is −log₁₀ a(H⁺) with Davies activity coefficients.</p></html>");
        List<Object[]> c = new ArrayList<>();
        for (var k : Sim.cat.components) { double n = b.n(k.index()); if (n > 0) { double aq = r.aqTotal(k.index()); c.add(new Object[]{k.label(), n, aq, Math.max(0, n - aq)}); } }
        comps.setRows(c, Specials::fn);
        List<Object[]> p = new ArrayList<>();
        for (var m : Sim.cat.phases) { double si = r.si(m.index()); if (!Double.isNaN(si)) p.add(new Object[]{m.label(), r.ksp(m.index()), si, r.solid(m.index()) * m.mw()}); }
        p.sort((x, y) -> Double.compare((double) y[2], (double) x[2])); phases.setRows(p, Specials::fn);
        List<Object[]> s = new ArrayList<>();
        for (var x : Sim.cat.species) { double cc = r.c(x.index()); if (!Double.isNaN(cc)) s.add(new Object[]{x.label(), cc, cc * b.v(), r.a(x.index()), x.z()}); }
        s.sort((x, y) -> Double.compare((double) y[1], (double) x[1])); spec.setRows(s, Specials::fn);
      }
      private String tr(String a, String b) { return "<tr><td style='color:#9daebf'>" + a + "</td><td style='font-family:monospace'>" + b + "</td></tr>"; }
    };
  }

  /* ---------- reaction explorer ---------- */
  static String formula(Catalog.Term[] nu, String id, String label, boolean solid, double oh) {
    Catalog c = Sim.cat; int H = c.component("H"); double h = 0; for (var t : nu) if (t.k() == H) h = t.v();
    double hydro = oh != 0 || id.endsWith("Hyd") ? Math.abs(h) : id.equals("OH") ? 1 : h < 0 ? -h : 0;
    switch (id) { case "CO2", "HB" -> hydro = -1; case "AgO", "CaOx" -> hydro = 1; case "Gypsum" -> hydro = 2; case "Struvite" -> hydro = 6; default -> {} }
    List<String> plus = new ArrayList<>(), minus = new ArrayList<>();
    java.util.function.BiConsumer<Double, String> add = (n, l) -> { if (n != 0) (n < 0 ? minus : plus).add((Math.abs(n) == 1 ? "" : Fmt.num(Math.abs(n)) + " ") + l); };
    for (var t : nu) add.accept(t.v(), c.components.get(t.k()).label());
    add.accept(hydro, "H₂O");
    minus.add(0, label + (solid ? " (s)" : " (aq)"));
    return solid ? String.join(" + ", minus) + " ⇌ " + String.join(" + ", plus) : String.join(" + ", plus) + " ⇌ " + String.join(" + ", minus);
  }
  static Instruments.Window reactions(Workbench app) {
    return new Instruments.Window(app, "rx") {
      final InspectorPanel.Table eq = new InspectorPanel.Table(new String[]{"Equilibrium", "log₁₀ K", "Population or SI"});
      final InspectorPanel.Table red = new InspectorPanel.Table(new String[]{"Half-reaction", "E° · V", "E now · V"});
      @Override void rebuild() {
        body.removeAll();
        eq.getColumnModel().getColumn(0).setPreferredWidth(420); red.getColumnModel().getColumn(0).setPreferredWidth(420);
        body.add(text("Mass-action equations for the components present, written from the free-ion basis; solids use the dissolution direction. These are equilibria, not reaction steps. Redox couples react whenever the higher-potential oxidant meets a lower-potential reductant, subject to kinetic gates.", 620), BorderLayout.NORTH);
        JTabbedPane t = new JTabbedPane(); t.addTab("Equilibria", sized(eq, 720, 360)); t.addTab("Redox couples", sized(red, 720, 360));
        body.add(t, BorderLayout.CENTER); live(false);
      }
      @Override void live(boolean tick) {
        if (tick) return;
        Vessel b = b(); if (b == null) return; Result r = b.read(); Catalog c = Sim.cat;
        List<Object[]> rows = new ArrayList<>();
        Set<String> basis = new HashSet<>(); for (var k : c.components) basis.add(k.id());
        double vh = 1000 / (8.314462618 * Math.log(10)) * (1 / 298.15 - 1 / (273.15 + b.t()));
        for (var s : c.species) { if (basis.contains(s.id()) || Double.isNaN(r.c(s.index()))) continue;
          double K = s.id().equals("OH") ? -r.pk() : s.logK() + s.dh() * vh;
          rows.add(new Object[]{formula(s.nu(), s.id(), s.label(), false, 0), Fmt.fixed(K, 4), Fmt.num(r.c(s.index()) * 1000, 5) + " mM"}); }
        for (var m : c.phases) { double si = r.si(m.index()); if (Double.isNaN(si)) continue;
          double K = r.ksp(m.index()) + m.oh() * r.pk();
          rows.add(new Object[]{formula(m.nu(), m.id(), m.label(), true, m.oh()), Fmt.fixed(K, 4), r.solid(m.index()) > 0 ? Fmt.num(r.solid(m.index()) * m.mw()) + " mg" : "SI " + Fmt.num(si)}); }
        eq.setRows(rows, String::valueOf);
        List<Object[]> rr = new ArrayList<>(); double[] pots = b.v() > 0 ? Ops.couples(b) : new double[0];
        for (var cp : c.couples) {
          boolean present = false;
          for (var t : cp.ox()) if (t.k() < 1000 && t.k() != c.component("H") && b.n(t.k()) > 0 || t.k() >= 1000 && t.k() < 2000 && b.el(t.k() - 1000) > 0) present = true;
          for (var t : cp.red()) if (t.k() >= 1000 && t.k() < 2000 && b.el(t.k() - 1000) > 0) present = true;
          if (present) rr.add(new Object[]{c.halfReaction(cp), Fmt.fixed(cp.E(), 3), cp.index() < pots.length ? Fmt.fixed(pots[cp.index()], 3) : "—"});
        }
        red.setRows(rr, String::valueOf);
      }
    };
  }

  /* ---------- data logger ---------- */
  static Instruments.Window logger(Workbench app) {
    return new Instruments.Window(app, "graph") {
      Chart latest, history; JComboBox<String> ch = new JComboBox<>(new String[]{"pH", "Temperature · °C", "Volume · mL", "Solids · mg", "Conductivity · mS/cm", "Ionic strength · M", "Net CO₂ out · mmol"});
      @Override void rebuild() {
        body.removeAll(); JTabbedPane t = new JTabbedPane();
        latest = new Chart(lab().scan); history = new Chart(null);
        JPanel h = new JPanel(new BorderLayout(0, 6)); h.setOpaque(false); h.add(ch, BorderLayout.NORTH); h.add(history); ch.addActionListener(e -> live(false));
        t.addTab("Latest instrument trace", latest); t.addTab("History of selected sample", h);
        t.setPreferredSize(new Dimension(720, 380)); body.add(t); live(false);
      }
      @Override void live(boolean tick) {
        if (tick) return;
        latest.setScan(lab().scan);
        Vessel v = b(); if (v == null) return;
        Scan s = new Scan(v.label(), "Action number", "One reading per completed action.").axis("y", (String) ch.getSelectedItem());
        int i = 0, k = ch.getSelectedIndex() + 1; for (var e : lab().log) { for (double[] r : e.values()) if ((char) r[0] == v.id) s.add(i, "y", r[k]); i++; }
        history.setScan(s);
      }
    };
  }

  /* ---------- manual burette ---------- */
  static Instruments.Window burette(Workbench app) {
    return new Instruments.Window(app, "manual") {
      final Stand stand = new Stand(); final JLabel readings = new JLabel();
      Form f; javax.swing.Timer hold; String holdBefore; double stroke; long last; Chart chart;
      Lab.Burette u() { if (lab().burette == null) lab().burette = new Lab.Burette(); return lab().burette; }
      @Override void rebuild() {
        body.removeAll();
        f = new Form();
        f.vessel("feed", "Feed vessel", lab(), b().id, v -> v.v() > 0, false); f.num("draw", "Draw · mL", Math.max(0, 50 - u().tube.v()));
        f.choice("shot", "Single delivery", "0.05", false, "0.01", "0.01 mL", "0.02", "0.02 mL", "0.05", "0.05 mL", "0.1", "0.10 mL", "0.5", "0.50 mL", "1", "1.00 mL", "5", "5.00 mL", "10", "10.00 mL");
        f.num("rate", "Full flow · mL/s", 1.5);
        JSlider valve = new JSlider(1, 100, 65); valve.setOpaque(false);
        JButton fill = Theme.button("Fill from feed", 0), drain = Theme.button("Drain into feed", 0), once = Theme.button("Deliver once", 1), flow = Theme.button("Hold to flow", 0),
            zero = Theme.button("Reset counter", 2), plot = Theme.button("Plot titration", 2);
        fill.addActionListener(e -> act(() -> { Lab l = lab(); Vessel src = f.vessel("feed", l); if (src == b()) throw new VitraException("Use a separate feed vessel.");
          double v = f.num("draw"); if (!(v > 0 && v <= src.v() + 1e-9)) throw new VitraException("Draw must be between 0 and " + Fmt.num(src.v()) + " mL.");
          if (u().tube.v() + v > u().tube.cap() + 1e-9) throw new VitraException("The burette holds " + Fmt.num(u().tube.cap() - u().tube.v()) + " mL more.");
          char sid = src.id;   /* poured in through a small funnel, ~4 mL/s */
          l.jobs.add(new Instruments.Sliced(sid, "Filling burette from " + sid, v / 4, .25, (lab, dt, t0) -> { Vessel a = lab.vessel(sid); if (lab.burette == null || a == null) return;
            double part = Math.min(Math.min(4 * dt, v - 4 * t0), a.v()); if (part > 1e-9) Ops.transfer(lab, a, lab.burette.tube, part, Ops.CLEAR, 1); }, null));
          return "Filling burette from " + src.id + " · " + Fmt.num(v) + " mL (" + Fmt.num(v / 4, 2) + " s)"; }));
        drain.addActionListener(e -> act(() -> { Lab l = lab(); Vessel dst = f.vessel("feed", l); if (dst == b()) throw new VitraException("Choose a separate recovery vessel.");
          double all = u().tube.v() + u().tip.v(); if (!(all > 0)) throw new VitraException("The burette is empty.");
          char did = dst.id;   /* stopcock fully open, ~0.8 mL/s */
          l.jobs.add(new Instruments.Sliced(did, "Draining burette into " + did, all / .8, .25, (lab, dt, t0) -> { Vessel d = lab.vessel(did); if (lab.burette == null || d == null) return;
            double part = .8 * dt; Vessel tb = lab.burette.tube, tp = lab.burette.tip;
            double x = Math.min(part, tb.v()); if (x > 1e-9) Ops.transfer(lab, tb, d, x, Ops.MIX, 1); part -= x;
            if (part > 0 && tp.v() > 1e-9) Ops.transfer(lab, tp, d, Math.min(part, tp.v()), Ops.MIX, 1); }, null));
          return "Draining burette into " + dst.id + " · " + Fmt.num(all) + " mL (" + Fmt.num(all / .8, 2) + " s)"; }));
        once.addActionListener(e -> act(() -> "Burette → " + b().id + " · " + Fmt.num(deliver(Double.parseDouble(f.key("shot"))), 5) + " mL"));
        zero.addActionListener(e -> act(() -> { u().receiver = b().id; u().delivered = 0; u().history.clear(); u().history.add(Ops.samplePoint(b(), 0, 1)); return "Zeroed delivered volume for " + b().id; }));
        plot.addActionListener(e -> { Scan s = new Scan("Manual titration · " + u().receiver, "Total delivered · mL", "Measured sample after each delivery.").sampleAxes("p");
          for (double[] p : u().history) { Map<String, Double> q = new LinkedHashMap<>(); for (int i = 0; i < 12; i++) q.put(Scan.SAMPLE_KEYS[i], p[i]); s.points.add(q); }
          lab().scan = s; if (chart == null) { chart = new Chart(s); body.add(chart, BorderLayout.SOUTH); } else chart.setScan(s); pack(); });
        flow.addMouseListener(new MouseAdapter() {
          @Override public void mousePressed(MouseEvent e) { startHold(f, valve.getValue()); }
          @Override public void mouseReleased(MouseEvent e) { finish(); } });
        JPanel controls = new JPanel(new BorderLayout(0, 10)); controls.setOpaque(false);
        controls.add(readings, BorderLayout.NORTH); readings.setForeground(Theme.INK); readings.setFont(Theme.MONO);
        JPanel mid = new JPanel(new BorderLayout(0, 8)); mid.setOpaque(false); mid.add(f, BorderLayout.NORTH);
        JPanel vp = new JPanel(new BorderLayout()); vp.setOpaque(false); vp.add(Theme.label("Valve opening", Theme.SMALL, Theme.DIM), BorderLayout.NORTH); vp.add(valve); mid.add(vp, BorderLayout.CENTER);
        JPanel btn = new JPanel(new GridLayout(0, 2, 6, 6)); btn.setOpaque(false); for (JButton x : new JButton[]{fill, drain, once, flow, zero, plot}) btn.add(x);
        mid.add(btn, BorderLayout.SOUTH); controls.add(mid, BorderLayout.CENTER);
        controls.add(text("The first 0.20 mL fills the empty tip. Change the receiver by selecting another vessel on the bench. The scale reads downward; read the bottom of the meniscus.", 330), BorderLayout.SOUTH);
        stand.setPreferredSize(new Dimension(300, 470));
        body.add(stand, BorderLayout.WEST); body.add(controls, BorderLayout.CENTER);
        live(false);
      }
      double deliver(double v) {
        Lab.Burette u = u(); Vessel b = b();
        if (u.history.isEmpty() || u.receiver == null || u.receiver != b.id) { u.history.clear(); u.history.add(Ops.samplePoint(b, 0, 1)); u.receiver = b.id; u.delivered = 0; }
        double net = Ops.openValve(lab(), u, b, v); u.delivered += net;
        if (net > 0) u.history.add(Ops.samplePoint(b, u.delivered, 1));
        if (u.history.size() > 800) { List<double[]> keep = new ArrayList<>(); for (int i = 0; i < u.history.size(); i += 2) keep.add(u.history.get(i)); u.history.clear(); u.history.addAll(keep); }
        return net;
      }
      void act(java.util.function.Supplier<String> s) { app.session.apply(s); }
      void startHold(Form f, int valvePct) {
        if (hold != null) return;
        double rate; try { rate = f.num("rate") * valvePct / 100; if (!(rate > 0 && rate <= 10)) throw new VitraException("Full flow must be between 0.001 and 10 mL/s."); }
        catch (VitraException e) { app.toast(e.getMessage(), true); return; }
        holdBefore = lab().toJson(); stroke = 0; last = System.nanoTime(); Workbench.modal++;
        hold = new javax.swing.Timer(65, e -> {
          long now = System.nanoTime(); double dt = Math.min(.25, (now - last) / 1e9); last = now;
          try { double v = Math.min(rate * dt, Math.min(u().tube.v(), b().space() + .2 - u().tip.v()));
            if (v < 1e-6) { finish(); return; } stroke += deliver(v); stand.repaint(); live(false); if (u().tube.v() < 1e-6) finish(); }
          catch (VitraException ex) { String keep = holdBefore; stopTimer(); app.session.rollback(keep); app.toast(ex.getMessage(), true); }
        });
        hold.start(); stand.repaint();
      }
      void stopTimer() { if (hold != null) { hold.stop(); hold = null; Workbench.modal--; } }
      void finish() { if (hold == null) return; stopTimer(); app.session.commit(holdBefore, "Continuous delivery " + Fmt.num(stroke, 4) + " mL → " + b().id); stand.repaint(); }
      @Override void live(boolean tick) {
        Lab.Burette u = u(); Vessel b = b(); if (b == null) return;
        readings.setText("<html>Scale&nbsp;&nbsp;<b>" + Fmt.fixed(50 - u.tube.v(), 3) + " mL</b><br>Delivered to " + b.id + "&nbsp;&nbsp;" + Fmt.fixed(u.receiver != null && u.receiver == b.id ? u.delivered : 0, 3)
            + " mL<br>Sample&nbsp;&nbsp;" + Fmt.num(b.v(), 4) + " mL · pH " + Fmt.fixed(b.read().pH(), 3) + "</html>");
        stand.repaint();
      }
      @Override public void dispose() { finish(); super.dispose(); }
      final class Stand extends JComponent {
        @Override protected void paintComponent(Graphics g0) {
          Graphics2D g = (Graphics2D) g0.create(); Theme.antialias(g); Lab.Burette u = u(); Vessel b = b(); if (b == null) return;
          g.setPaint(new RadialGradientPaint(getWidth() / 2f, getHeight() / 2f, getHeight() * .7f, new float[]{0, 1}, new Color[]{new Color(0x273c50), new Color(0x101720)}));
          g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
          double s = Math.min(getWidth() / 300.0, getHeight() / 465.0); g.scale(s, s);
          double reading = 50 - u.tube.v(), y = 38 + reading * 5.7;
          g.setColor(new Color(0x8e9eae)); g.fill(new RoundRectangle2D.Double(22, 19, 10, 417, 4, 4)); g.setStroke(new BasicStroke(7)); g.setColor(new Color(0x768da4));
          g.draw(new Line2D.Double(21, 81, 109, 81)); g.draw(new Line2D.Double(21, 279, 109, 279)); g.setColor(new Color(0x576679)); g.fill(new RoundRectangle2D.Double(9, 434, 181, 12, 4, 4));
          Path2D tube = new Path2D.Double(); tube.moveTo(79, 17); tube.lineTo(109, 17); tube.lineTo(109, 328); tube.lineTo(98, 343); tube.lineTo(98, 372); tube.lineTo(90, 372); tube.lineTo(90, 343); tube.lineTo(79, 328); tube.closePath();
          g.setColor(new Color(172, 209, 235, 32)); g.fill(tube);
          if (u.tube.v() > 0) { Color c = VesselArt.liquid(u.tube); g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 210));
            Path2D liq = new Path2D.Double(); liq.moveTo(81, y - 4); liq.quadTo(94, y + 4, 107, y - 4); liq.lineTo(107, 327); liq.lineTo(96, 341); liq.lineTo(92, 341); liq.lineTo(81, 327); liq.closePath(); g.fill(liq); }
          double tipH = 28 * u.tip.v() / .2; g.setColor(VesselArt.liquid(u.tip)); g.fill(new Rectangle2D.Double(92, 371 - tipH, 4, tipH));
          g.setColor(new Color(0xc4deea)); g.setStroke(new BasicStroke(2)); g.draw(tube);
          g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11)); g.setStroke(new BasicStroke(1));
          for (int j = 0; j <= 50; j++) { double yy = 38 + 5.7 * j; g.setColor(new Color(0xe3edf5)); g.draw(new Line2D.Double(108, yy, 108 - (j % 5 == 0 ? 15 : 6), yy));
            if (j % 5 == 0) { g.setColor(new Color(0xb8cce2)); g.drawString(String.valueOf(j), 115, (float) yy + 4); } }
          g.setColor(Theme.MINT); g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{4, 3}, 0)); g.draw(new Line2D.Double(108, y, 156, 165));
          g.setColor(new Color(0x14212b)); g.fill(new RoundRectangle2D.Double(156, 64, 130, 206, 9, 9)); g.setColor(new Color(0x445c70)); g.setStroke(new BasicStroke(1)); g.draw(new RoundRectangle2D.Double(156, 64, 130, 206, 9, 9));
          g.setColor(new Color(0x9cb9cc)); g.drawString("MENISCUS", 192, 52);
          if (u.tube.v() > 0) { Color c = VesselArt.liquid(u.tube); g.setColor(c); Path2D m = new Path2D.Double(); m.moveTo(171, 151); m.quadTo(197, 179, 224, 151); m.lineTo(224, 258); m.lineTo(171, 258); m.closePath(); g.fill(m); }
          int zero = (int) Math.floor(reading * 10);
          for (int j = 0; j < 11; j++) { int v = zero + j - 5; if (v < 0 || v > 500) continue; double Y = 165 + (v / 10.0 - reading) * 149; if (Y < 70 || Y > 265) continue;
            g.setColor(Color.WHITE); g.draw(new Line2D.Double(225, Y, 225 - (v % 5 == 0 ? 22 : 11), Y)); g.setColor(new Color(0xe5effb)); g.drawString(Fmt.fixed(v / 10.0, 1), 232, (float) Y + 4); }
          g.setColor(new Color(0x7dfbd2)); g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{3, 3}, 0)); g.draw(new Line2D.Double(160, 165, 281, 165));
          g.setColor(new Color(0xc7d5dd)); g.fill(new RoundRectangle2D.Double(72, 339, 45, 14, 3, 3));
          AffineTransform k = g.getTransform(); g.rotate(hold != null ? Math.PI / 2 : 0, 94, 346); g.setColor(new Color(0x5ccdbb)); g.fill(new RoundRectangle2D.Double(66, 343, 56, 6, 3, 3)); g.setTransform(k);
          g.setColor(new Color(179, 226, 239, 24)); g.fill(new Rectangle2D.Double(55, 384, 80, 46)); g.setColor(new Color(0xbccfde)); g.setStroke(new BasicStroke(2));
          Path2D cup = new Path2D.Double(); cup.moveTo(55, 384); cup.lineTo(55, 430); cup.lineTo(135, 430); cup.lineTo(135, 384); g.draw(cup);
          double fh = 42 * b.v() / b.cap(); Color sc = VesselArt.liquid(b); g.setColor(new Color(sc.getRed(), sc.getGreen(), sc.getBlue(), 200)); g.fill(new Rectangle2D.Double(57, 429 - fh, 76, fh));
          g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12)); g.setColor(new Color(0x89ebcd)); g.drawString(hold != null ? "FLOWING" : "CLOSED", 170, 355);
          g.setColor(new Color(0xb7cde0)); g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12)); g.drawString("Tip " + Fmt.fixed(u.tip.v(), 2) + " mL", 170, 382); g.drawString("Vessel " + b.id, 170, 410);
          g.dispose();
        }
      }
    };
  }

  /* ---------- calibration bench ---------- */
  static Instruments.Window calibration(Workbench app) {
    return new Instruments.Window(app, "cal") {
      final InspectorPanel.Table data = new InspectorPanel.Table(new String[]{"Trial", "Apparent mass · mg", "Volume · mL", "Deviation · µL"});
      final JLabel stats = new JLabel(" "), state = new JLabel(); Form f; Map<String, Object> latest;
      @Override void rebuild() {
        body.removeAll(); var st = lab().metrology;
        f = new Form();
        List<String[]> dev = new ArrayList<>(); for (var m : Sim.cat.meters) dev.add(new String[]{m.id(), m.name()});
        f.choice("dev", "Instrument", "bulb", false, dev); f.num("vol", "Nominal volume · mL", 10); f.num("reps", "Replicates", 10); f.num("t", "Water · °C", 20);
        f.choice("res", "Balance readability", "0.1", false, "0.001", "1 µg", "0.01", "0.01 mg", "0.1", "0.1 mg", "1", "1 mg", "10", "10 mg");
        JButton toggle = Theme.button("", 0), run = Theme.button("Run weighings", 1), store = Theme.button("Store correction and enable", 0), clear = Theme.button("Remove correction", 2), csv = Theme.button("Export calibrations CSV", 2);
        Runnable label = () -> { toggle.setText(st.active ? "Use nominal volumes" : "Enable measurement errors");
          state.setText("<html>Delivery errors · <b style='color:#75e9ca'>" + (st.active ? "Enabled" : "Off") + "</b> · " + st.corrections.size() + " stored corrections</html>"); state.setForeground(Theme.INK); };
        label.run();
        toggle.addActionListener(e -> { app.session.apply(() -> { lab().metrology.active = !lab().metrology.active; return "Volume errors " + (lab().metrology.active ? "enabled" : "disabled"); }); label.run(); });
        run.addActionListener(e -> app.session.apply(() -> {
          String m = f.key("dev"); double v = f.num("vol"), t = f.num("t"), res = Double.parseDouble(f.key("res")); int n = (int) f.num("reps");
          if (n != f.num("reps")) throw new VitraException("Replicates must be an integer.");
          double[] o = Ops.replicate(lab(), m, v, t, n, res);
          Map<String, Object> r = new LinkedHashMap<>(); r.put("m", m); r.put("v", v); r.put("t", t); r.put("readability", res); r.put("count", (double) n);
          r.put("mean", o[1]); r.put("bias", o[2]); r.put("sd", o[3]); r.put("u", o[4]); r.put("density", o[5]); r.put("factor", o[6]);
          List<Object> d = new ArrayList<>(); for (int i = 0; i < n; i++) d.add(Map.of("mg", o[8 + i * 2], "vol", o[9 + i * 2])); r.put("data", d);
          lab().metrology.results.add(0, r); while (lab().metrology.results.size() > 8) lab().metrology.results.remove(8);
          latest = r; return null; }));
        store.addActionListener(e -> { if (latest == null) return; app.session.apply(() -> { String key = Ops.machineKey((String) latest.get("m"), (double) latest.get("v"));
          lab().metrology.corrections.put(key, (double) latest.get("bias")); lab().metrology.active = true; return "Applied " + Fmt.fixed(-(double) latest.get("bias") * 1000, 3) + " µL correction to " + key; }); label.run(); });
        clear.addActionListener(e -> { if (latest == null) return; app.session.apply(() -> { String key = Ops.machineKey((String) latest.get("m"), (double) latest.get("v"));
          lab().metrology.corrections.remove(key); return "Cleared correction " + key; }); label.run(); });
        csv.addActionListener(e -> { StringBuilder b = new StringBuilder("\uFEFF\"Device\",\"Nominal mL\",\"Temperature C\",\"Trial\",\"mg\",\"mL\",\"Bias mL\",\"SD mL\"\r\n");
          for (var r : lab().metrology.results) { int i = 1; for (Object d : (List<?>) r.get("data")) { var q = Json.obj(d); b.append(r.get("m")).append(',').append(r.get("v")).append(',').append(r.get("t")).append(',').append(i++)
            .append(',').append(q.get("mg")).append(',').append(q.get("vol")).append(',').append(r.get("bias")).append(',').append(r.get("sd")).append("\r\n"); } }
          Files2.saveText(this, "Simuchem-calibrations.csv", b.toString()); });
        JPanel top = new JPanel(new BorderLayout(0, 10)); top.setOpaque(false);
        top.add(text("Simulated water deliveries estimate bias, repeatability and uncertainty for one device at one nominal volume. Water density and air buoyancy (1.2 kg/m³ air, 8 g/mL weights) convert mass to volume. Errors apply to dispensing and pipettes, not the hand burette, scans, balance doses or fill-to-mark.", 600), BorderLayout.NORTH);
        JPanel mid = new JPanel(new BorderLayout(0, 8)); mid.setOpaque(false); mid.add(row(state, toggle), BorderLayout.NORTH); mid.add(f); mid.add(row(run, store, clear, csv), BorderLayout.SOUTH);
        top.add(mid); body.add(top, BorderLayout.NORTH);
        JPanel res = new JPanel(new BorderLayout(0, 6)); res.setOpaque(false); stats.setForeground(Theme.INK); stats.setFont(Theme.MONO); res.add(stats, BorderLayout.NORTH); res.add(sized(data, 600, 220));
        body.add(res, BorderLayout.CENTER);
        if (latest == null && !st.results.isEmpty()) latest = st.results.get(0);
        live(false);
      }
      @Override void live(boolean tick) {
        if (tick || latest == null) return;
        var o = latest; double v = (double) o.get("v");
        String key = Ops.machineKey((String) o.get("m"), v);
        stats.setText("<html>" + Sim.cat.meters.get(Sim.cat.meter((String) o.get("m"))).name() + " · " + Fmt.num(v) + " mL<br>Mean " + Fmt.fixed((double) o.get("mean"), 6) + " mL · bias " + Fmt.fixed((double) o.get("bias") * 1000, 3)
            + " µL · SD " + Fmt.fixed((double) o.get("sd") * 1000, 3) + " µL · U(k=2) " + Fmt.fixed((double) o.get("u") * 2000, 3) + " µL · density " + Fmt.fixed((double) o.get("density"), 6)
            + " g/mL · stored offset " + Fmt.fixed(1000 * lab().metrology.corrections.getOrDefault(key, 0.0), 3) + " µL</html>");
        List<Object[]> rows = new ArrayList<>(); int i = 1;
        for (Object d : (List<?>) o.get("data")) { var q = Json.obj(d); double vol = Json.num(q.get("vol")); rows.add(new Object[]{i++, Json.num(q.get("mg")), vol, (vol - v) * 1000}); }
        data.setRows(rows, Specials::fn);
      }
    };
  }

  /* ---------- pump manifold ---------- */
  static Instruments.Window pumps(Workbench app) {
    return new Instruments.Window(app, "rig") {
      final JPanel list = new JPanel(); Chart chart; Form run;
      final String[] STOP = {"", "Off", "Feed empty", "Dose reached", "Level reached", "No pH reading", "Setpoint"};
      @Override void rebuild() {
        body.removeAll(); list.setOpaque(false); list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        body.add(text("Feed lines run on the bench clock. Inlets draw clear liquid; tubing keeps its contents while paused and must fill before liquid reaches the receiver. Threshold control is sampled, so a fast pump can overshoot.", 620), BorderLayout.NORTH);
        body.add(sized(list, 700, 330), BorderLayout.CENTER);
        JButton add = Theme.button("Add pump", 0); add.addActionListener(e -> configure(-1));
        run = new Form(); run.vessel("watch", "Monitor", lab(), null, null, false);
        JButton liveBtn = Theme.button("Run the bench clock", 0);
        liveBtn.addActionListener(e -> { app.session.playing = true; app.refresh(false); });
        JPanel south = new JPanel(new BorderLayout(0, 8)); south.setOpaque(false); south.add(row(add, Theme.label(lab().pumps.size() + " / 4 channels", Theme.SMALL, Theme.DIM)), BorderLayout.NORTH);
        south.add(row(liveBtn), BorderLayout.SOUTH); body.add(south, BorderLayout.SOUTH);
        live(false);
      }
      @Override String structureKey() { return super.structureKey() + lab().pumps.size(); }
      @Override void live(boolean tick) {
        list.removeAll();
        Color[] colors = {new Color(0x77e6ca), new Color(0x95bfff), new Color(0xf2c077), new Color(0xd9a7fe)};
        for (int i = 0; i < lab().pumps.size(); i++) {
          Pump p = lab().pumps.get(i); int idx = i; double[] info = Ops.lineInfo(lab(), p);
          JPanel card = Theme.card(new BorderLayout(10, 6)); card.setAlignmentX(0);
          Color c = colors[i % 4];
          JLabel head = new JLabel("<html><b style='color:#" + Integer.toHexString(c.getRGB()).substring(2) + "'>P0" + (i + 1) + "</b>&nbsp;&nbsp;" + lab().vessel(p.from).label() + " → " + lab().vessel(p.to).label()
              + "&nbsp;&nbsp;<span style='color:#9daebf'>" + (info[4] != 0 ? STOP[(int) info[4]] : "Armed · " + Fmt.num(info[0], 2) + " mL/min") + "</span></html>");
          head.setForeground(Theme.INK);
          double fill = info[7] > 0 ? info[6] / info[7] : 0;
          JComponent line = new JComponent() { @Override protected void paintComponent(Graphics g0) { Graphics2D g = (Graphics2D) g0; Theme.antialias(g);
            int w = getWidth(); g.setColor(new Color(0x445468)); g.setStroke(new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.drawLine(10, 14, w - 10, 14);
            g.setColor(c); g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.drawLine(10, 14, (int) (10 + (w - 20) * fill), 14);
            g.setColor(new Color(0x243341)); g.fillOval(w / 2 - 14, 0, 28, 28); g.setColor(c); g.drawOval(w / 2 - 14, 0, 28, 28);
            double a = p.get("total") * .6; for (int k = 0; k < 3; k++) { double ang = a + k * 2.094; g.fillOval((int) (w / 2 + 8 * Math.cos(ang)) - 3, (int) (14 + 8 * Math.sin(ang)) - 3, 6, 6); } } };
          line.setPreferredSize(new Dimension(600, 30));
          JLabel facts = Theme.label(Fmt.num(info[6]) + " / " + Fmt.num(info[7]) + " mL in line · " + Fmt.num(p.get("total")) + " mL drawn · ΔP " + Fmt.num(info[1], 2) + " kPa · Re " + Fmt.num(info[2], 0)
              + " · " + Fmt.num(p.get("d")) + " mm × " + Fmt.num(p.get("length")) + " mm" + (info[2] > 2200 ? " · outside laminar range" : "") + (info[1] > p.get("press") ? " · pressure limited" : ""), Theme.SMALL, Theme.DIM);
          JButton on = Theme.button(p.on() ? "Disable" : "Enable", 0), cfg = Theme.button("Configure", 2), dr = Theme.button("Drain / remove", 2);
          on.addActionListener(e -> app.session.apply(() -> { Pump q = lab().pumps.get(idx); q.set("on", q.on() ? 0 : 1); return "Pump " + (idx + 1) + (q.on() ? " armed" : " off"); }));
          cfg.addActionListener(e -> configure(idx)); dr.addActionListener(e -> drain(idx));
          card.add(head, BorderLayout.NORTH); card.add(line, BorderLayout.CENTER);
          JPanel bottom = new JPanel(new BorderLayout()); bottom.setOpaque(false); bottom.add(facts, BorderLayout.CENTER); bottom.add(row(on, cfg, dr), BorderLayout.EAST);
          card.add(bottom, BorderLayout.SOUTH); list.add(card); list.add(Box.createVerticalStrut(8));
        }
        if (lab().pumps.isEmpty()) list.add(text("No lines attached. Add a pump, choose its feed and receiver, then run the clock.", 500));
        list.revalidate(); list.repaint();
      }
      void configure(int i) {
        if (i < 0 && lab().pumps.size() >= 4) { app.toast("All four channels are in use.", true); return; }
        if (lab().b.size() < 2) { app.toast("Add a second vessel first.", true); return; }
        Pump p = i >= 0 ? lab().pumps.get(i) : null;
        Form f = new Form();
        List<String[]> vs = new ArrayList<>(); for (Vessel v : lab().b) vs.add(new String[]{String.valueOf(v.id), v.label() + " · " + Fmt.num(v.v(), 2) + " mL"});
        f.choice("from", "Feed", p != null ? String.valueOf(p.from) : String.valueOf(b().id), false, vs);
        f.choice("to", "Receiver", p != null ? String.valueOf(p.to) : String.valueOf(lab().b.stream().filter(v -> v != b()).findFirst().get().id), false, vs);
        f.num("rate", "Flow · mL/min", p != null ? p.get("rate") : 5); f.num("press", "Pressure limit · kPa", p != null ? p.get("press") : 100);
        f.num("d", "Internal diameter · mm", p != null ? p.get("d") : 1.6); f.num("length", "Tube length · mm", p != null ? p.get("length") : 400);
        f.choice("mode", "Condition", p != null ? Pump.MODES[(int) p.get("mode")] : "free", false, "free", "Continuous", "below", "Run below target pH", "above", "Run above target pH", "level", "Fill to target mL");
        f.num("target", "Receiver target", p != null ? p.get("target") : 7); f.num("limit", "Dose limit · mL (0 = none)", p != null ? p.get("limit") : 0);
        f.choice("reset", "Volume counter", "0", false, "0", "Keep " + Fmt.num(p != null ? p.get("total") : 0) + " mL", "1", "Reset to zero");
        f.note("A peristaltic pump with an inlet frit. The dose limit counts volume drawn, including priming.");
        app.askApply(i < 0 ? "Add pump" : "Channel " + (i + 1), f, "Connect and enable", () -> {
          Lab l = lab(); char from = f.key("from").charAt(0), to = f.key("to").charAt(0);
          if (from == to) throw new VitraException("Choose different feed and receiver vessels.");
          Pump q = i >= 0 ? l.pumps.get(i) : new Pump(from, to);
          double d = f.num("d"), len = f.num("length");
          if (q.held() > 1e-10 && (q.get("d") != d || q.get("length") != len)) throw new VitraException("Drain the tubing before changing its dimensions.");
          check(d, .2, 8, "Tube ID"); check(len, 20, 10000, "Tube length"); check(f.num("rate"), .01, 500, "Flow"); check(f.num("press"), 1, 500, "Maximum pressure");
          check(f.num("limit"), 0, 10000, "Dose limit"); String mode = f.key("mode");
          check(f.num("target"), 0, mode.equals("level") ? 1000 : 14, mode.equals("level") ? "Cutoff" : "pH setpoint");
          q.from = from; q.to = to; q.set("d", d); q.set("length", len); q.set("rate", f.num("rate")); q.set("press", f.num("press"));
          q.set("mode", Arrays.asList(Pump.MODES).indexOf(mode)); q.set("target", f.num("target")); q.set("limit", f.num("limit")); q.set("on", 1);
          if (f.key("reset").equals("1")) q.set("total", 0);
          if (i < 0) l.pumps.add(q);
          return "Pump connected " + from + " → " + to + " · " + Fmt.num(f.num("rate")) + " mL/min";
        });
      }
      void check(double v, double lo, double hi, String tag) { if (!(v >= lo && v <= hi)) throw new VitraException(tag + " must be between " + Fmt.num(lo, 5) + " and " + Fmt.num(hi, 5) + "."); }
      void drain(int i) {
        Pump p = lab().pumps.get(i); Form f = new Form();
        f.vessel("to", "Collection vessel", lab(), null, null, false); ((JComboBox<?>) f.field("to")).setSelectedIndex(Math.max(0, lab().b.indexOf(lab().vessel(p.to))));
        f.choice("rm", "After draining", "0", false, "0", "Keep connection", "1", "Remove connection");
        f.note("Recover the " + Fmt.num(p.held()) + " mL in the tubing. The pump switches off.");
        app.askApply("Drain channel " + (i + 1), f, "Drain tubing", () -> {
          Lab l = lab(); Pump q = l.pumps.get(i); Vessel d = f.vessel("to", l); double v = q.held();
          if (v > 0) Ops.drain(l, q, d, v); q.set("on", 0); if (f.key("rm").equals("1")) l.pumps.remove(i);
          return "Drained " + Fmt.num(v) + " mL into " + d.id;
        });
      }
    };
  }

  /* ---------- liquid extraction ---------- */
  static Instruments.Window extraction(Workbench app) {
    return new Instruments.Window(app, "extract") {
      final InspectorPanel.Table table = new InspectorPanel.Table(new String[]{"Marker", "log P / model", "Water · mmol", "Upper · mmol", "In upper layer"});
      Form contact, sep; JComponent art;
      @Override String structureKey() { Vessel v = b(); return super.structureKey() + (v == null ? "" : v.id + "" + v.orgKind() + v.type()); }
      @Override void rebuild() {
        body.removeAll(); Vessel b = b();
        if (!b.toluene() && !b.glass().id().equals("funnel") && !b.glass().id().equals("vial")) {
          JButton add = Theme.button("Add a separatory funnel", 1); add.addActionListener(e -> app.newVesselDialog());
          body.add(text("Select a separatory funnel on the bench, or add one and pour a sample into it. A sample vial can store an upper layer.", 520), BorderLayout.NORTH);
          body.add(row(add), BorderLayout.CENTER); return;
        }
        boolean tol = b.toluene() || b.n("Tol") > 0 || (!b.hasOrg() && lab().stock.equals("Tol"));
        art = new JComponent() { @Override protected void paintComponent(Graphics g) { VesselArt.paint((Graphics2D) g, b(), 0, 0, getWidth(), getHeight(), false, 0, true); } };
        art.setPreferredSize(new Dimension(160, 190));
        contact = new Form(1);
        if (!b.hasOrg() && b.n("Tol") == 0) contact.choice("solvent", "Solvent", tol ? "Tol" : "Oct", false, "Oct", "Octanol", "Tol", "Toluene");
        contact.num("ml", "Fresh solvent · mL", b.hasOrg() ? 0 : Math.min(10, b.space())); contact.num("sec", "Contact · s", 60); contact.num("rate", "Exchange rate · s⁻¹", .1);
        JButton mixB = Theme.button("Mix and settle", 1); mixB.setEnabled(b.glass().id().equals("funnel"));
        mixB.addActionListener(e -> app.session.apply(() -> { Lab l = lab(); Vessel v = b(); double ml = contact.num("ml");
          if (ml < 0 || ml > v.space() + 1e-9) throw new VitraException("Fresh solvent must be between 0 and " + Fmt.num(v.space(), 5) + ".");
          if (ml > 0) { boolean useTol = contact.field("solvent") != null ? contact.key("solvent").equals("Tol") : v.toluene() || v.n("Tol") > 0;
            if (useTol) Ops.addTol(l, v, ml, 25); else Ops.addSolvent(l, v, ml); }
          double sec = contact.num("sec"), rate = contact.num("rate"); char vid = v.id;
          if (!(sec >= .01 && sec <= 3600)) throw new VitraException("Contact time must be between 0.01 and 3600 s.");
          Ops.extract(Lab.fromJson(l.toJson()), Lab.fromJson(l.toJson()).vessel(vid), Math.min(sec, 1), rate);   /* inputs checked now */
          l.jobs.add(new Instruments.Sliced(vid, "Shaking " + vid, sec, Math.min(1, sec), (lab, dt, t0) -> Ops.extract(lab, lab.vessel(vid), dt, rate), null));
          return "Shaking " + v.id + " for " + Fmt.num(sec) + " s on the bench clock"; }));
        sep = new Form(1); sep.vessel("to", "Receiver", lab(), b.id, null, false);
        sep.choice("layer", "Layer", b.v() > 0 ? "bottom" : "top", false, "bottom", "Aqueous (lower)", "top", (tol ? "Toluene" : "Octanol") + " (upper)");
        sep.num("amt", "Draw · mL", b.v() > 0 ? b.v() : b.orgV());
        ((JComboBox<?>) sep.field("layer")).addActionListener(e -> sep.set("amt", sep.key("layer").equals("top") ? b().orgV() : b().v()));
        JButton move = Theme.button("Transfer layer", 1);
        move.addActionListener(e -> app.session.apply(() -> { Lab l = lab(); Vessel v = b(), d = sep.vessel("to", l); double amt = sep.num("amt");
          boolean top = sep.key("layer").equals("top"); double have = top ? v.orgV() : v.v();
          if (!(amt > 0 && amt <= have + 1e-9)) throw new VitraException("Draw must be between 0 and " + Fmt.num(have) + " mL.");
          if (v == d) throw new VitraException("Choose a separate receiver.");
          { Lab t = Lab.fromJson(l.toJson()); if (top) Ops.moveOrganic(t, t.vessel(v.id), t.vessel(d.id), amt); else Ops.transfer(t, t.vessel(v.id), t.vessel(d.id), amt, Ops.CLEAR, 1); }   /* checked now */
          char vid = v.id, did = d.id; double rate = top ? 3 : 1.5;   /* lower layer through the stopcock; upper poured from the neck */
          l.jobs.add(new Instruments.Sliced(did, (top ? "Pouring upper" : "Running off lower") + " layer " + vid + " → " + did, amt / rate, .25, (lab, dt, t0) -> {
            Vessel a = lab.vessel(vid), r = lab.vessel(did); if (a == null || r == null) return;
            double part = Math.min(rate * dt, amt - rate * t0);
            if (top) { part = Math.min(part, a.orgV()); if (part > 1e-9) Ops.moveOrganic(lab, a, r, part); }
            else { part = Math.min(part, a.v()); if (part > 1e-9) Ops.transfer(lab, a, r, part, Ops.CLEAR, 1); } }, null));
          return "Separating " + Fmt.num(amt) + " mL " + sep.key("layer") + " layer " + v.id + " → " + d.id + " (" + Fmt.num(amt / rate, 2) + " s)"; }));
        JPanel cards = new JPanel(new GridLayout(1, 2, 12, 0)); cards.setOpaque(false);
        JPanel c1 = Theme.card(new BorderLayout(0, 8)); c1.add(Theme.label("Contact", Theme.UI_BOLD, Theme.INK), BorderLayout.NORTH); c1.add(contact); c1.add(row(mixB), BorderLayout.SOUTH);
        JPanel c2 = Theme.card(new BorderLayout(0, 8)); c2.add(Theme.label("Separate", Theme.UI_BOLD, Theme.INK), BorderLayout.NORTH); c2.add(sep); c2.add(row(move), BorderLayout.SOUTH);
        cards.add(c1); cards.add(c2);
        JPanel top = new JPanel(new BorderLayout(12, 0)); top.setOpaque(false); top.add(art, BorderLayout.WEST);
        top.add(text("Only neutral forms enter the organic layer. Each contact redistributes the markers while solving acid–base equilibrium, then settles. "
            + (tol ? "Toluene model: benzoic acid only, with monomer and dimer populations." : "Octanol: " + String.join(", ", Sim.cat.markers.stream().map(Catalog.Marker::name).toList()) + ".")
            + " Emulsions, ion pairs and the temperature dependence of log P are omitted.", 440), BorderLayout.CENTER);
        JPanel center = new JPanel(new BorderLayout(0, 10)); center.setOpaque(false); center.add(sized(table, 640, 130), BorderLayout.NORTH); center.add(cards);
        body.add(top, BorderLayout.NORTH); body.add(center, BorderLayout.CENTER);
        live(false);
      }
      @Override void live(boolean tick) {
        Vessel b = b(); if (b == null || art == null) return; boolean tol = b.toluene() || b.n("Tol") > 0;
        List<Object[]> rows = new ArrayList<>();
        for (var m : Sim.cat.markers) { double aq = b.n(m.basis()), org = b.orgN(m.index()); if (aq == 0 && org == 0) continue;
          rows.add(new Object[]{m.name(), tol ? (m.key().equals("Bz") ? "Monomer + dimer" : "Unmodeled") : Fmt.num(m.logP()), Fmt.num(aq, 6), Fmt.num(org, 6), Fmt.fixed(org / (org + aq) * 100, 2) + "%"}); }
        table.setRows(rows, String::valueOf); art.repaint();
      }
    };
  }

  /* ---------- liquid chromatography ---------- */
  static Instruments.Window chromatography(Workbench app) {
    return new Instruments.Window(app, "lc") {
      Form method; double[] cfg; double[] last; Chart chart; final InspectorPanel.Table peaks = new InspectorPanel.Table(new String[]{"Marker", "tR · min", "σ · min", "Area · mAU·min", "Rs vs prior"});
      Form collect; final JLabel info = Theme.label(" ", Theme.MONO, Theme.MINT);
      final String[] LABELS = {"Length · mm", "Bore · mm", "Packing · µm", "Flow · mL/min", "Initial organic · %", "Final organic · %", "Ramp · min", "Eluent pH", "Duration · min", "Injection · µL", "Wavelength · nm", "Efficiency factor", "Bonded phase"};
      @Override void rebuild() {
        body.removeAll();
        double[] c = Ops.LC_DEFAULTS.clone();
        if (lab().lc != null) for (int i = 0; i < c.length; i++) c[i] = Json.num(lab().lc.get(Ops.LC_KEYS[i]), c[i]);
        method = new Form(4);
        for (int i = 0; i < 12; i++) method.num(Ops.LC_KEYS[i], LABELS[i], c[i]);
        method.choice("stationary", "Bonded phase", Fmt.num(c[12]), false, "1", "C18", "0.8", "C8", "0.62", "C4");
        JButton preview = Theme.button("Preview chromatogram", 1);
        preview.addActionListener(e -> { try {
            cfg = new double[13]; for (int i = 0; i < 12; i++) cfg[i] = method.num(Ops.LC_KEYS[i]); cfg[12] = Double.parseDouble(method.key("stationary"));
            last = Ops.lcRun(b(), cfg); Map<String, Object> m = new LinkedHashMap<>(); for (int i = 0; i < 13; i++) m.put(Ops.LC_KEYS[i], cfg[i]); lab().lc = m;
            showRun(); } catch (VitraException ex) { app.toast(ex.getMessage(), true); } });
        body.add(text("Supported markers: " + String.join(", ", Sim.cat.markers.stream().map(Catalog.Marker::name).toList()) + ". Gradient retention and UV response use illustrative coefficients. Preview a virtual injection, then collect a timed window.", 640), BorderLayout.NORTH);
        JPanel mid = new JPanel(new BorderLayout(0, 8)); mid.setOpaque(false); mid.add(method, BorderLayout.NORTH); mid.add(row(preview, info), BorderLayout.CENTER);
        body.add(mid, BorderLayout.CENTER);
        if (last != null) showRun();
      }
      void showRun() {
        int npk = (int) last[3], P = 5; String msg = "t₀ " + Fmt.num(last[0]) + " min · " + Math.round(last[1]) + " plates · ΔP ≈ " + Fmt.fixed(last[2], 1) + " bar"; info.setText(msg);
        int base = 4 + P * 7, n = (int) last[base];
        Scan s = new Scan("LC–UV · " + b().id, "Time · min", msg).axis("mAU", "Detector · mAU").axis("organic", "Organic · %");
        for (int i = 0; i < n; i++) { int k = base + 1 + i * 3; s.add(last[k], "mAU", last[k + 1], "organic", last[k + 2]); }
        lab().scan = s;
        List<Object[]> rows = new ArrayList<>(); double firstTr = 0, firstSd = 0;
        for (int i = 0; i < npk; i++) { int k = 4 + i * 7; double tr = last[k + 1];
          if (tr > 0 && firstTr == 0) { firstTr = tr; firstSd = last[k + 2]; }
          rows.add(new Object[]{Sim.cat.markers.get((int) last[k]).name(), tr > 0 ? Fmt.num(tr) : "Not eluted", tr > 0 ? Fmt.num(last[k + 2], 5) : "—", tr > 0 ? Fmt.num(1000 * last[k + 4], 4) : "—", Fmt.num(last[k + 6])}); }
        peaks.setRows(rows, String::valueOf);
        if (body.getComponentCount() > 2) body.remove(2);
        JPanel res = new JPanel(new BorderLayout(0, 8)); res.setOpaque(false);
        if (chart == null) chart = new Chart(s); else chart.setScan(s);
        res.add(chart, BorderLayout.NORTH); res.add(sized(peaks, 640, 120), BorderLayout.CENTER);
        collect = new Form(3); double run = cfg[8];
        collect.num("start", "Start · min", firstTr > 0 ? Math.max(0, firstTr - firstSd * 2) : 0); collect.num("end", "End · min", firstTr > 0 ? Math.min(run, firstTr + firstSd * 2) : run);
        collect.vessel("to", "Fraction receiver", lab(), b().id, null, false);
        JButton go = Theme.button("Inject and collect fraction", 1);
        go.addActionListener(e -> app.session.apply(() -> { Lab l = lab(); Vessel d = collect.vessel("to", l);
          double[] o = Ops.collectLC(l, b(), d, cfg, collect.num("start"), collect.num("end"));
          List<String> p = new ArrayList<>(); for (var m : Sim.cat.markers) if (o[m.index()] > 0) p.add(m.name() + " " + Fmt.num(o[m.index()] * 1e6) + " nmol");
          return "LC " + b().id + " → " + d.id + " · " + (p.isEmpty() ? "nothing collected" : String.join(" · ", p)); }));
        JPanel col = new JPanel(new BorderLayout(0, 6)); col.setOpaque(false); col.add(collect); col.add(row(go), BorderLayout.SOUTH);
        col.add(text("Collection uses one real injection. The window is reconstituted in the same volume of water; matrix and other effluent go to waste.", 620), BorderLayout.NORTH);
        res.add(col, BorderLayout.SOUTH); body.add(res, BorderLayout.SOUTH); pack();
      }
    };
  }

  /* ---------- calorimeter ---------- */
  static Instruments.Window calorimeter(Workbench app) {
    return new Instruments.Window(app, "cup") {
      final JTabbedPane modes = new JTabbedPane(); Form common; Form[] extra = new Form[3]; Chart chart; final JLabel result = Theme.label(" ", Theme.MONO, Theme.MINT);
      final JLabel cupInfo = new JLabel();
      @Override void rebuild() {
        body.removeAll(); modes.removeAll();
        extra[0] = new Form(); extra[0].vessel("src", "Aliquot source", lab(), b().id, v -> v.v() > 0 && !v.hasOrg(), false); extra[0].num("ml", "Volume · mL", Math.min(50, b().space()));
        List<String[]> salts = new ArrayList<>(); for (var r : Sim.cat.reagents) if (r.powder() && r.metal() < 0) salts.add(new String[]{r.id(), r.name()});
        extra[1] = new Form(); extra[1].choice("salt", "Solid", "KCl", false, salts); extra[1].num("mg", "Powder · mg", 500);
        extra[2] = new Form(); extra[2].num("W", "Reference heater · W", 3);
        modes.addTab("Mix solutions", extra[0]); modes.addTab("Dissolve salt", extra[1]); modes.addTab("Electrical calibration", extra[2]);
        common = new Form(3);
        common.num("cup", "Cup heat capacity · J/K", 20); common.num("loss", "Heat leak · W/K", .4); common.num("amb", "Room · °C", 25);
        common.num("lag", "Probe lag · s", 2); common.num("delay", "Baseline · s", 10); common.num("sec", "Total duration · s", 120);
        JButton go = Theme.button("Record thermogram", 1);
        go.addActionListener(e -> app.session.apply(() -> {
          Lab l = lab(); Vessel a = b(); int mode = modes.getSelectedIndex();
          Vessel src = mode == 0 ? extra[0].vessel("src", l) : null;
          double[] o = Ops.calorimetry(l, a, src, mode, mode == 1 ? extra[1].key("salt") : null, mode == 1 ? extra[1].num("mg") : 0, mode == 0 ? extra[0].num("ml") : 0,
              common.num("cup"), common.num("loss"), common.num("amb"), common.num("lag"), common.num("delay"), common.num("sec"), mode == 2 ? extra[2].num("W") : 0);
          String msg = "Q " + Fmt.num(o[0]) + " J · ΔT adiabatic " + Fmt.num(o[2], 4) + " K · heat to room " + Fmt.num(o[3]) + " J · total C " + Fmt.num(o[1]) + " J/K";
          if (mode == 1) { var r = Sim.cat.reagentOf(extra[1].key("salt")); msg += " · apparent ΔH " + Fmt.num(-o[0] * r.mw() / extra[1].num("mg")) + " kJ/mol"; }
          Scan s = new Scan("Thermogram · " + a.id, "Time · s", msg).axis("probe", "Probe reading · °C").axis("t", "Cup temperature · °C").axis("loss", "Net heat to room · J");
          int n = (int) o[7]; for (int i = 0; i < n; i++) { int k = 8 + i * 4; s.add(o[k], "probe", o[k + 1], "t", o[k + 2], "loss", o[k + 3]); }
          l.scan = s; result.setText("<html><div style='width:600px'>" + msg + "</div></html>");
          if (chart == null) { chart = new Chart(s); body.add(chart, BorderLayout.SOUTH); } else chart.setScan(s);
          return msg; }));
        cupInfo.setForeground(Theme.DIM);
        JPanel top = new JPanel(new BorderLayout(0, 8)); top.setOpaque(false);
        top.add(text("Isobaric cup with a heat leak to the room and a first-order temperature probe. Positive Q warms the cup. Liquid heat capacity is 4.18 J per mL per kelvin; known equilibrium enthalpies are included and unknown ones omitted. Runs are independent of the bench clock.", 620), BorderLayout.NORTH);
        top.add(modes, BorderLayout.CENTER);
        JPanel mid = new JPanel(new BorderLayout(0, 8)); mid.setOpaque(false); mid.add(cupInfo, BorderLayout.NORTH); mid.add(common); mid.add(row(go, result), BorderLayout.SOUTH);
        body.add(top, BorderLayout.NORTH); body.add(mid, BorderLayout.CENTER);
        live(false);
      }
      @Override void live(boolean tick) { Vessel a = b(); if (a == null) return; cupInfo.setText("Charge " + Fmt.num(a.v()) + " mL · liquid heat capacity " + Fmt.num(a.v() * 4.18 + a.orgV() * 1.48) + " J/K · start " + Fmt.fixed(a.t(), 3) + " °C"); }
    };
  }

  /* ---------- toluene ---------- */
  static Instruments.Window toluene(Workbench app) {
    return new Instruments.Window(app, "solvent") {
      final JLabel facts = new JLabel(); Chart curves;
      @Override void rebuild() {
        body.removeAll(); facts.setForeground(Theme.INK);
        double[] c = Ops.tolCurves();
        Scan s = new Scan("Toluene · saturation", "Temperature · °C", "").axis("ps", "Vapor pressure · kPa").axis("aq", "Toluene in water · mg/kg").axis("org", "Water in toluene · mg/kg");
        for (int i = 0; i < c.length / 4; i++) s.add(c[i * 4], "ps", c[i * 4 + 1], "aq", c[i * 4 + 2], "org", c[i * 4 + 3]);
        curves = new Chart(s);
        body.add(facts, BorderLayout.NORTH); body.add(curves, BorderLayout.CENTER);
        body.add(text("The pale upper layer is liquid toluene; aqueous readings exclude it. Mutual solubilities interpolate IUPAC–NIST data (held at the last point above 55 °C in water and 80 °C in toluene); vapor pressure follows an Antoine fit, scaled below saturation with no vapor depletion. Mixed organic solvents, toluene reactivity and its distillation are outside the model.", 620), BorderLayout.SOUTH);
        live(false);
      }
      @Override void live(boolean tick) {
        Vessel b = b(); if (b == null) return; double[] o = Ops.tolInfo(b);
        facts.setText("<html><table cellpadding='3'><tr><td style='color:#9daebf'>Molar mass</td><td>92.1384 g/mol</td><td style='color:#9daebf'>&nbsp;&nbsp;Density 25 °C</td><td>0.8623 g/mL</td></tr>"
            + "<tr><td style='color:#9daebf'>In water at " + Fmt.fixed(b.t(), 1) + " °C</td><td>" + Fmt.num(o[6] * 1e6, 1) + " mg/kg</td><td style='color:#9daebf'>&nbsp;&nbsp;Neat stock</td><td>" + Fmt.num(o[8], 4) + " mol/L</td></tr>"
            + "<tr><td style='color:#9daebf'>" + b.id + " · total toluene</td><td>" + Fmt.num(o[2]) + " mg</td><td style='color:#9daebf'>&nbsp;&nbsp;Dissolved</td><td>" + Fmt.num(o[5], 5) + " mg</td></tr>"
            + "<tr><td style='color:#9daebf'>Upper layer</td><td>" + Fmt.num(o[4], 5) + " mL</td><td style='color:#9daebf'>&nbsp;&nbsp;Vapor partial pressure</td><td>" + Fmt.num(o[3]) + " kPa</td></tr></table></html>");
      }
    };
  }
}
