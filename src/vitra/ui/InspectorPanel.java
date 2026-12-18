package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.function.Supplier;
import java.util.List;
import java.util.function.Function;

/** Everything about the selected sample: meter readings, dissolved species, phases, redox couples and
 *  history. Components are built once; ticks only update values, so open dropdowns stay open. */
public final class InspectorPanel extends JPanel {
  private final Workbench app;
  private final JLabel title = Theme.label(" ", Theme.TITLE, Theme.INK), sub = Theme.label(" ", Theme.SMALL, Theme.DIM);
  private final Meter meter = new Meter();
  private final JLabel[] values = new JLabel[8];
  private static final String[] NAMES = {"Volume", "Temperature", "Conductivity", "Ionic strength", "Solids", "Suspended", "Osmolarity"};
  /* Attachments, each with its own Remove button (rebuilt only when the set changes). */
  private final JPanel equipment = new JPanel(); private String equipSig = null;
  /* What is still changing with time: solids and slow reactions. */
  private final JLabel progress = new JLabel();
  private final JPanel notes = new JPanel();
  private final Table species = new Table(new String[]{"Species", "Concentration", "Amount · mmol", "Activity", "z"});
  private final JComboBox<String> unit = new JComboBox<>(new String[]{"mM", "M", "µM"});
  private final Table phases = new Table(new String[]{"Phase", "Mass", "Amount", "log Q/K"});
  private final Table redox = new Table(new String[]{"Half-reaction", "E° · V", "E now · V"});
  private final Chart trend = new Chart(null);
  private final JComboBox<String> trendChannel = new JComboBox<>(new String[]{"pH", "Temperature · °C", "Volume · mL", "Solids · mg", "Conductivity · mS/cm", "Ionic strength · M", "Net CO₂ out · mmol"});
  private final JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
  private long lastTick;

  public InspectorPanel(Workbench app) {
    super(new BorderLayout(0, 10)); this.app = app; setBackground(Theme.PANEL); setBorder(Theme.pad(14, 14, 10, 14));
    JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
    JPanel names = new JPanel(new GridLayout(0, 1)); names.setOpaque(false); names.add(title); names.add(sub);
    JButton more = Theme.button("Actions", 2); more.setToolTipText("Actions for this sample");
    more.addActionListener(e -> { Vessel v = app.session.lab.selected(); if (v != null) app.vesselMenu(v).show(more, 0, more.getHeight()); });
    head.add(names, BorderLayout.CENTER); head.add(more, BorderLayout.EAST);
    add(head, BorderLayout.NORTH);

    JPanel over = new JPanel(); over.setOpaque(false); over.setLayout(new BoxLayout(over, BoxLayout.Y_AXIS));
    meter.setAlignmentX(0); over.add(meter); over.add(Box.createVerticalStrut(10));
    JPanel grid = new JPanel(new GridLayout(0, 2, 10, 8)); grid.setOpaque(false); grid.setAlignmentX(0);
    for (int i = 0; i < NAMES.length; i++) {
      JPanel c = new JPanel(new BorderLayout(0, 2)); c.setOpaque(false);
      c.add(Theme.label(NAMES[i], Theme.SMALL, Theme.DIM), BorderLayout.NORTH);
      values[i] = Theme.label("—", Theme.MONO.deriveFont(14f), Theme.INK); c.add(values[i], BorderLayout.CENTER); grid.add(c);
    }
    over.add(grid); over.add(Box.createVerticalStrut(12));
    JLabel eh = Theme.eyebrow("Equipment"); eh.setAlignmentX(0); over.add(eh); over.add(Box.createVerticalStrut(4));
    equipment.setOpaque(false); equipment.setLayout(new BoxLayout(equipment, BoxLayout.Y_AXIS)); equipment.setAlignmentX(0); over.add(equipment);
    over.add(Box.createVerticalStrut(12));
    JLabel ph = Theme.eyebrow("In progress"); ph.setAlignmentX(0); over.add(ph); over.add(Box.createVerticalStrut(4));
    progress.setAlignmentX(0); progress.setFont(Theme.SMALL); progress.setForeground(Theme.INK); over.add(progress);
    radio.setAlignmentX(0); radio.setFont(Theme.SMALL); radio.setForeground(Theme.WARN); over.add(radio);
    gasInfo.setAlignmentX(0); gasInfo.setFont(Theme.SMALL); gasInfo.setForeground(Theme.INK); over.add(gasInfo);
    over.add(Box.createVerticalStrut(10));
    notes.setOpaque(false); notes.setLayout(new BoxLayout(notes, BoxLayout.Y_AXIS)); notes.setAlignmentX(0); over.add(notes);
    over.add(Box.createVerticalStrut(10));
    JPanel quick = new JPanel(new GridLayout(0, 2, 6, 6)); quick.setOpaque(false); quick.setAlignmentX(0);
    for (String[] q : new String[][]{{"analysis", "Full analysis"}, {"optics", "Spectrum"}, {"stir", "Stirrer"}, {"bath", "Bath"}, {"titrate", "Titrate"}, {"transfer", "Transfer"}}) {
      JButton b = Theme.button(q[1], 0); b.addActionListener(e -> app.openInstrument(q[0])); quick.add(b);
    }
    over.add(quick);
    JPanel overWrap = Theme.tracking(new BorderLayout()); overWrap.add(over, BorderLayout.NORTH);
    tabs.addTab("Overview", Theme.scroll(overWrap));
    JPanel sp = new JPanel(new BorderLayout(0, 6)); sp.setOpaque(false);
    JPanel su = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0)); su.setOpaque(false); su.add(unit); unit.addActionListener(e -> refresh(false));
    sp.add(su, BorderLayout.NORTH); sp.add(Theme.scroll(species), BorderLayout.CENTER);
    tabs.addTab("Species", sp);
    tabs.addTab("Phases", Theme.scroll(phases));
    tabs.addTab("Redox", Theme.scroll(redox));
    JPanel tp = new JPanel(new BorderLayout(0, 6)); tp.setOpaque(false);
    tp.add(trendChannel, BorderLayout.NORTH); tp.add(trend, BorderLayout.CENTER); trendChannel.addActionListener(e -> refresh(false));
    tabs.addTab("History", tp);
    tabs.addChangeListener(e -> refresh(false));
    add(tabs, BorderLayout.CENTER);
    redox.setToolTipText("The higher-potential oxidant reacts with the lower-potential reductant until the potentials meet.");
  }

  public void refresh(boolean tick) {
    long now = System.currentTimeMillis();
    if (tick && now - lastTick < 250) return;
    lastTick = now;
    Lab lab = app.session.lab; Vessel v = lab.selected();
    if (v == null) { title.setText("No sample"); sub.setText("Add glassware from the Bench menu"); return; }
    Result r; try { r = v.read(); } catch (RuntimeException e) { sub.setText(e.getMessage()); return; }
    title.setText(v.label()); sub.setText(v.glass().name() + " · " + Units.fmt(v.cap(), Units.Q.VOLUME) + " · " + Units.fmt(v.space(), Units.Q.VOLUME) + " free");
    Catalog.Material mat = Sim.cat.material(v.glass().id());
    sub.setToolTipText(mat == null ? null : "<html><b>" + mat.name() + "</b><br>Service limit " + Units.fmt(mat.maxT(), Units.Q.TEMP) + " · thermal shock ΔT ≈ " + Fmt.num(mat.shock()) + " K"
      + "<br>Volume tolerance ±" + Fmt.num(mat.tolerance()) + " % (±" + Units.fmt(v.cap() * mat.tolerance() / 100, Units.Q.VOLUME, 2) + ")"
      + (mat.attackedBy().isEmpty() ? "" : "<br>Attacked by: " + String.join(", ", mat.attackedBy()).replace("hf", "HF").replace("-", " ")) + (mat.note().isEmpty() ? "" : "<br>" + mat.note()) + "</html>");
    if (mat != null) sub.setText(sub.getText() + " · " + mat.name() + " ±" + Fmt.num(mat.tolerance()) + " %");
    meter.set(v.v() > 0 ? r.pH() : Double.NaN);
    double ice = v.get("ice");
    values[0].setText((v.hasOrg() ? Units.fmt(v.v(), Units.Q.VOLUME) + " + " + Units.fmt(v.orgV(), Units.Q.VOLUME) : Units.fmt(v.v(), Units.Q.VOLUME)) + (ice > 1e-3 ? " + " + Units.fmt(ice * 1000, Units.Q.MASS, 3) + " ice" : ""));
    values[1].setText(Units.fmt(v.t(), Units.Q.TEMP, 2));
    values[2].setText(v.v() > 0 ? Units.fmt(r.ec(), Units.Q.CONDUCTIVITY) : "—");
    values[3].setText(v.v() > 0 ? Units.fmt(r.ionic(), Units.Q.CONC, 4) : "—");
    values[4].setText(Units.fmt(v.totalMass(), Units.Q.MASS));
    values[5].setText(r.mass() > 0 ? Fmt.fixed(100 * v.susp(), 1) + " %" : "—");
    values[6].setText(v.v() > 0 ? Fmt.num(r.osm() * 1000) + " mOsm/L" : "—");
    refreshEquipment(lab, v);
    progress.setText(progressText(v));
    radio.setText(radioText(v, lab.beam(v.id))); radio.setVisible(!radio.getText().isEmpty());
    gasInfo.setText(gasText(v, lab)); gasInfo.setVisible(!gasInfo.getText().isEmpty());
    int sig = notesSignature(v, r);
    if (sig != notesSig) { notesSig = sig; rebuildNotes(v, r); }
    if (tick && tabs.getSelectedIndex() == 0) return;
    switch (tabs.getSelectedIndex()) {
      case 1 -> {
        String u = (String) unit.getSelectedItem(); double f = "M".equals(u) ? 1 : "µM".equals(u) ? 1e6 : 1000;
        List<Object[]> rows = new ArrayList<>();
        for (var s : Sim.cat.species) { double c = r.c(s.index()); if (Double.isNaN(c) || c < 1e-12) continue;
          rows.add(new Object[]{s.label(), c * f, c * v.v(), r.a(s.index()), s.z()}); }
        rows.sort((a, b) -> Double.compare((double) b[1], (double) a[1]));
        species.setRows(rows, x -> x instanceof Double d ? Fmt.num(d, 5) : String.valueOf(x));
        species.setHeader(1, "Concentration · " + u);
      }
      case 2 -> {
        List<Object[]> rows = new ArrayList<>();
        for (var p : Sim.cat.phases) { double s = r.solid(p.index()); if (s > 0) rows.add(new Object[]{p.label() + " (s)", s * p.mw(), s, r.si(p.index())}); }
        for (var m : Sim.cat.metals) { double e = v.el(m.index()); if (e > 0) rows.add(new Object[]{m.label() + (m.particulate() ? " (s)" : " metal"), e * m.mw(), e, Double.NaN}); }
        if (v.hasOrg()) rows.add(new Object[]{(v.toluene() ? "Toluene" : "Octanol") + " layer · mL", v.orgV(), Double.NaN, Double.NaN});
        List<Object[]> cand = new ArrayList<>();
        for (var p : Sim.cat.phases) { double si = r.si(p.index()); if (!Double.isNaN(si) && r.solid(p.index()) == 0 && si > -3) cand.add(new Object[]{p.label() + " · candidate", 0.0, 0.0, si}); }
        cand.sort((a, b) -> Double.compare((double) b[3], (double) a[3]));
        rows.addAll(cand.subList(0, Math.min(6, cand.size())));
        for (Object[] row : rows) { if (row[1] instanceof Double d && !String.valueOf(row[0]).contains("layer")) row[1] = d > 0 ? Units.fmt(d, Units.Q.MASS) : "—";
          if (row[2] instanceof Double d && !Double.isNaN(d)) row[2] = d > 0 ? Units.fmt(d, Units.Q.AMOUNT) : "—"; }
        phases.setRows(rows, x -> x instanceof Double d ? (Double.isNaN(d) ? "—" : Fmt.num(d, 4)) : String.valueOf(x));
      }
      case 3 -> {
        List<Object[]> rows = new ArrayList<>();
        double[] pots = v.v() > 0 && Sim.has("couples") ? Ops.couples(v) : new double[0];
        for (var c : Sim.cat.couples) {
          boolean present = false;
          for (var t : c.ox()) if (t.k() < 1000 && !Sim.cat.components.get(t.k()).id().equals("H") && v.n(t.k()) > 0 || t.k() >= 1000 && t.k() < 2000 && v.el(t.k() - 1000) > 0) present = true;
          for (var t : c.red()) if (t.k() >= 1000 && t.k() < 2000 && v.el(t.k() - 1000) > 0) present = true;
          if (present) rows.add(new Object[]{Sim.cat.halfReaction(c), c.E(), c.index() < pots.length ? pots[c.index()] : Double.NaN});
        }
        redox.setRows(rows, x -> x instanceof Double d ? Fmt.fixed(d, 3) : String.valueOf(x));
      }
      case 4 -> {
        int ch = trendChannel.getSelectedIndex() + 1;
        Scan s = new Scan(v.label() + " · History", "Action", ""); s.axis("y", (String) trendChannel.getSelectedItem());
        int i = 0; for (var e : lab.log) { for (double[] row : e.values()) if ((char) row[0] == v.id) s.add(i, "y", row[ch]); i++; }
        trend.setScan(s);
      }
      default -> {}
    }
  }
  /* ---------- equipment ---------- */
  private record Attachment(String label, String detail, Supplier<String> remove) {}
  private List<Attachment> attachments(Lab lab, Vessel v) {
    List<Attachment> a = new ArrayList<>(); char id = v.id;
    if (!Double.isNaN(v.target())) a.add(new Attachment(app.session.lab.furnace.contains(v.id) ? "Muffle furnace" : "Circulating bath", Units.fmt(v.target(), Units.Q.TEMP),
        () -> { lab.vessel(id).set("target", Double.NaN); boolean f = lab.furnace.remove(id); return "Took " + lab.vessel(id).label() + " out of the " + (f ? "furnace" : "bath") + ". It drifts back to room temperature."; }));
    if (v.rpm() > 0) a.add(new Attachment("Magnetic stirrer", Fmt.num(v.rpm()) + " rpm",
        () -> { lab.vessel(id).set("rpm", 0); return "Stopped stirring " + lab.vessel(id).label() + ". Solids settle; dissolving and mixing slow down."; }));
    if (v.air()) a.add(new Attachment("Open to air", "CO₂ exchange",
        () -> { lab.vessel(id).set("air", 0); return "Covered " + lab.vessel(id).label() + "."; }));
    for (Pump p : lab.pumps) if (p.from == id || p.to == id) {
      Pump q = p; Vessel other = lab.vessel(p.from == id ? p.to : p.from);
      a.add(new Attachment("Pump line", (p.from == id ? "to " : "from ") + (other == null ? "?" : other.label()) + (p.on() ? " · running" : ""),
          () -> { double held = q.held(); lab.pumps.remove(q);
            return "Disconnected the pump line" + (held > 1e-6 ? "; " + Fmt.num(held, 3) + " mL left in the tubing was discarded." : "."); }));
    }
    return a;
  }
  /** Removes every attachment of v; used by the vessel menu. */
  public static void removeAll(Workbench app, Vessel v) {
    List<Attachment> a = app.inspector.attachments(app.session.lab, v);
    if (a.isEmpty()) return;
    app.session.apply(() -> { for (Attachment x : app.inspector.attachments(app.session.lab, app.session.lab.vessel(v.id))) x.remove().get(); return "Removed all equipment from " + v.label() + "."; });
  }
  JMenu removeMenu(Vessel v) {
    JMenu m = new JMenu("Remove equipment");
    List<Attachment> a = attachments(app.session.lab, v);
    for (Attachment x : a) { JMenuItem i = new JMenuItem(x.label() + " · " + x.detail()); i.addActionListener(e -> app.session.apply(x.remove())); m.add(i); }
    if (a.size() > 1) { m.addSeparator(); JMenuItem all = new JMenuItem("All of it"); all.addActionListener(e -> removeAll(app, v)); m.add(all); }
    m.setEnabled(!a.isEmpty());
    return m;
  }
  private void refreshEquipment(Lab lab, Vessel v) {
    List<Attachment> a = attachments(lab, v);
    StringBuilder sig = new StringBuilder(String.valueOf(v.id));
    for (Attachment x : a) sig.append('|').append(x.label()).append(x.detail());
    if (sig.toString().equals(equipSig)) return;
    equipSig = sig.toString(); equipment.removeAll();
    if (a.isEmpty()) { JLabel n = Theme.label("None attached.", Theme.SMALL, Theme.DIM); n.setAlignmentX(0); equipment.add(n); }
    for (Attachment x : a) {
      JPanel row = new JPanel(new BorderLayout(8, 0)); row.setOpaque(false); row.setAlignmentX(0); row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
      row.add(Theme.label("<html><b>" + x.label() + "</b> <font color='#9daebf'>" + x.detail() + "</font></html>", Theme.SMALL, Theme.INK), BorderLayout.CENTER);
      JButton rm = Theme.button("Remove", 2); rm.setToolTipText("Detach " + x.label().toLowerCase() + " from this vessel");
      rm.addActionListener(e -> app.session.apply(x.remove()));
      row.add(rm, BorderLayout.EAST); equipment.add(row); equipment.add(Box.createVerticalStrut(3));
    }
    equipment.revalidate(); equipment.repaint();
  }

  /* ---------- reactions in progress ---------- */
  private static String term(Catalog.Term t) {
    int k = t.k();
    if (k >= 2000) return Sim.cat.gases.get(k - 2000).label() + "↑";
    if (k >= 1000) return Sim.cat.metals.get(k - 1000).label();
    return Sim.cat.components.get(k).label();
  }
  private static String side(Catalog.Term[] a, Catalog.Term[] b) {
    List<String> s = new ArrayList<>();
    for (Catalog.Term[] x : new Catalog.Term[][]{a, b}) for (Catalog.Term t : x) if (t.k() >= 1000 || !Sim.cat.components.get(t.k()).id().equals("H")) s.add(term(t));
    return String.join(" + ", s);
  }
  private static String about(double s) {
    if (!(s > 0) || Double.isInfinite(s)) return "";
    if (s < 1) return "under a second";
    return "about " + Fmt.time(s);
  }
  private String progressText(Vessel v) {
    List<String> lines = new ArrayList<>();
    for (Lab.Job j : app.session.lab.jobs) if (j.vessel() == v.id)   /* clock-driven processes: additions, pours, spins… */
      lines.add("<b>" + j.label() + "</b> · " + Math.round(100 * j.fraction()) + " %" + (app.session.playing ? "" : " · waiting for the clock"));
    if (v.v() <= 0) { if (lines.isEmpty()) return "<html><font color='#9daebf'>Nothing in solution.</font></html>"; return "<html>" + String.join("<br>", lines) + "</html>"; }
    try {
      double[] s = Ops.solids(v);
      for (int i = 0; i + 5 < s.length; i += 6) {
        Catalog.Phase p = Sim.cat.phases.get((int) s[i]); double have = s[i + 1], want = s[i + 2], tau = s[i + 3]; int kind = (int) s[i + 5];
        String name = p.label();
        if (kind == 3) lines.add(tau < 1e7 ? "<b>" + name + "</b> supersaturated · first crystals in " + about(tau) : "<b>" + name + "</b> supersaturated · may stay in solution (no crystals form)");
        else if (kind == 1) lines.add("<b>" + name + "</b> " + (p.curve() ? "crystallizing" : "precipitating") + " · " + Math.round(100 * have / Math.max(want, 1e-12)) + "% · " + about(3 * tau));
        else lines.add("<b>" + name + "</b> dissolving · " + Units.fmt(have * p.mw(), Units.Q.MASS, 3) + " left · " + about(3 * tau));
      }
      double[] r = Ops.reactions(v);
      for (int i = 0; i + 4 < r.length; i += 5) {
        Catalog.Couple A = Sim.cat.couples.get((int) r[i]), B = Sim.cat.couples.get((int) r[i + 1]);
        double perEq = r[i + 2] / r[i + 3];
        lines.add("<b>" + side(A.ox(), B.red()) + " → " + side(A.red(), B.ox()) + "</b> · " + Units.fmt(perEq * 60, Units.Q.AMOUNT, 3) + "/min · " + about(r[i + 4]));
      }
    } catch (RuntimeException e) { return ""; }
    if (lines.isEmpty()) return "<html><font color='#9daebf'>Settled. Nothing is changing with time.</font></html>";
    if (lines.size() > 6) { int more = lines.size() - 6; lines = new ArrayList<>(lines.subList(0, 6)); lines.add("<font color='#9daebf'>and " + more + " more</font>"); }
    return "<html><div style='width:215px'>" + String.join("<br>", lines) + "</div></html>";
  }

  private int notesSig = -1;
  private final JLabel radio = new JLabel(), gasInfo = new JLabel();
  /** Closure, headspace pressure and composition, and what the eye would see (0.2.0.0). */
  private static String gasText(Vessel v, Lab lab) {
    if (!Sim.cat.V.containsKey("head")) return "";
    java.util.List<String> parts = new java.util.ArrayList<>();
    double[] h; try { h = Ops.head(v); } catch (RuntimeException e) { return ""; }
    if (v.glass().id().equals("syringe")) return "<html><div style='width:220px'>⛶ Gas syringe · " + Fmt.num(h[1], 4) + " mL of gas collected (at 25 °C, 1 atm)</div></html>";
    String c = Vessel.CLOSURES[Math.max(0, Math.min(6, v.closure()))];
    parts.add((v.sealed() ? c + " · " + Units.fmt(h[0], Units.Q.PRESSURE, 3) : c.equals("Open") ? "Open to the room" : c) + " · gas space " + Units.fmt(h[1], Units.Q.VOLUME, 3));
    java.util.List<String> gs = new java.util.ArrayList<>();
    for (var g : Sim.cat.gases) { double p = 2 + g.index() < h.length ? h[2 + g.index()] : 0;
      if (g.id().matches("N2|O2|Ar") ? v.sealed() && p > .01 : p > 1e-3) gs.add(g.label() + " " + (p >= .01 ? Fmt.fixed(p * 100 / Math.max(h[0], 1e-9), 1) + " %" : Fmt.num(p * 1e6, 2) + " ppm")); }
    if (!gs.isEmpty()) parts.add(String.join(", ", gs));
    java.util.List<String> seen = new java.util.ArrayList<>();
    if (v.steam() > 20 && v.t() > 99) seen.add("boiling"); else if (v.bubble() > 2) seen.add("fizzing hard"); else if (v.bubble() > .02) seen.add("bubbling");
    if (v.steam() > 1.5 && v.t() > 45 && !(v.steam() > 20 && v.t() > 99)) seen.add("steaming");
    for (var g : Sim.cat.gases) if (!g.id().matches("N2|O2|Ar") && v.fume(g.index()) > (g.id().equals("CO2") ? 1e-3 : 1e-5)) seen.add(g.label() + " escaping");
    if (v.smoke() > 1e-4) seen.add("white smoke");
    if (v.heater() > 0) seen.add("hot plate " + Math.round(v.heater()) + " W");
    Lab.GasLine ln = lab.lineFrom(v.id); if (ln != null) seen.add("tube to " + ln.to() + (ln.intoLiquid() ? " (bubbling)" : ""));
    Lab.GasFeed f = lab.feed(v.id); if (f != null) seen.add(f.gas + " cylinder " + Fmt.num(f.mlPerMin) + " mL/min");
    if (!seen.isEmpty()) parts.add(String.join(" · ", seen));
    return "<html><div style='width:220px'>⛶ " + String.join("<br>", parts) + "</div></html>";
  }
  /** Activity, decay heat and what is decaying, with atom counts where only atoms are present. */
  private static String radioText(Vessel v, Lab.Beam beam) {
    if (!Sim.has("radiation")) return "";
    String bl = "";
    if (beam != null) { var e = Sim.cat.element(beam.z);
      bl = "⚛ Beam line feeding " + (e == null ? "atoms" : e.name()) + ": " + Fmt.num(beam.delivered, 4) + " atoms delivered, " + PeriodicTable.half(beam.secondsLeft) + " of beam left<br>"; }
    double[] r = Ops.radiation(v); if (r.length < 3 || !(r[0] > 0)) return bl.isEmpty() ? "" : "<html><div style='width:220px'>" + bl + "</div></html>";
    StringBuilder s = new StringBuilder("<html><div style='width:220px'>" + bl + "☢ " + PeriodicTable.bq(r[0]) + " (" + Fmt.num(r[0] / 3.7e4, 3) + " µCi)");
    if (r[1] > 1e-9) s.append(" · decay heat ").append(r[1] >= 1e-3 ? Fmt.num(r[1] * 1e3, 3) + " mW" : Fmt.num(r[1] * 1e6, 3) + " µW");
    int n = (int) r[2]; List<String> parts = new ArrayList<>();
    Integer[] order = new Integer[n]; for (int i = 0; i < n; i++) order[i] = i;
    Arrays.sort(order, (x, y) -> Double.compare(r[5 + 4 * y], r[5 + 4 * x]));   /* most active first */
    for (int k = 0; k < n && parts.size() < 8; k++) {
      int i = order[k]; var e = Sim.cat.element((int) r[3 + 4 * i]); if (e == null) continue;
      int A = (int) r[4 + 4 * i]; double mmol = r[6 + 4 * i], atoms = mmol * PeriodicTable.NA / 1000, mass = mmol * A;
      String amt = atoms < 1e6 ? PeriodicTable.atoms(atoms) : mass >= 1e-3 ? Fmt.num(mass, 3) + " mg" : mass >= 1e-6 ? Fmt.num(mass * 1e3, 3) + " µg" : mass >= 1e-9 ? Fmt.num(mass * 1e6, 3) + " ng" : Fmt.num(mass * 1e9, 3) + " pg";
      parts.add(RadiationCounter.nuclideName(e.z(), A) + " " + amt + ", " + PeriodicTable.bq(r[5 + 4 * i]));
    }
    if (!parts.isEmpty()) s.append("<br><font color='#9daebf'>").append(String.join(" · ", parts)).append("</font>");
    return s.append("</div></html>").toString();
  }
  private int notesSignature(Vessel v, Result r) { return Objects.hash(v.id, v.rx, v.hasOrg(), r.ionic() > .5, v.n("I") > 0 && v.n("Cu") > 0, v.n("Et") > 0); }
  private void rebuildNotes(Vessel v, Result r) {
    notes.removeAll();
    List<String[]> w = new ArrayList<>();
    if (v.hasOrg()) w.add(new String[]{"warn", "Upper layer · " + Fmt.num(v.orgV()) + " mL " + (v.toluene() ? "toluene" : "octanol") + ". Meters read the aqueous phase."});
    if (r.ionic() > .5) w.add(new String[]{"warn", "High ionic strength. Activity correction capped at 0.5 M."});
    if (v.v() > 0 && v.n("Et") / v.v() > .25) w.add(new String[]{"warn", "Alcohol present. Aqueous readings are estimates."});
    if (v.n("I") > 0 && v.n("Cu") > 0) w.add(new String[]{"warn", "The copper(II)–iodide reaction (CuI + I₂) is omitted."});
    if (v.n("S") > 0 && (v.n("Fe3") > 0 || v.n("MnO4") > 0 || v.n("Cr6") > 0 || v.n("I2") > 0 || v.n("H2O2") > 0)) w.add(new String[]{"warn", "Sulfide oxidation is not modeled."});
    if (v.n("Cit") > 0 && (v.n("Cu") > 0 || v.n("Fe3") > 0 || v.n("Ca") > 0 || v.n("Mg") > 0)) w.add(new String[]{"warn", "Citrate–metal binding is omitted."});
    for (int i = 0; i < Math.min(3, v.rx.size()); i++) w.add(new String[]{"rx", "⇄ " + v.rx.get(i)});
    for (String[] x : w) {
      JLabel l = new JLabel("<html><div style='width:280px'>" + x[1] + "</div></html>");
      l.setFont(Theme.SMALL); l.setForeground(x[0].equals("rx") ? Theme.MINT : Theme.WARN); l.setBorder(Theme.pad(2, 0, 4, 0)); l.setAlignmentX(0); notes.add(l);
    }
    notes.revalidate(); notes.repaint();
  }

  /** pH meter display with a colored scale. */
  private static final class Meter extends JComponent {
    double p = Double.NaN;
    Meter() { setPreferredSize(new Dimension(280, 96)); setMaximumSize(new Dimension(Integer.MAX_VALUE, 96)); }
    void set(double v) { if (Double.compare(v, p) != 0) { p = v; repaint(); } }
    @Override protected void paintComponent(Graphics g0) {
      Graphics2D g = (Graphics2D) g0.create(); Theme.antialias(g);
      int w = getWidth(), h = getHeight();
      g.setColor(new Color(0x10171b)); g.fillRoundRect(0, 0, w - 1, h - 1, 14, 14);
      g.setColor(new Color(0x324149)); g.drawRoundRect(0, 0, w - 1, h - 1, 14, 14);
      g.setFont(Theme.SMALL); g.setColor(new Color(0xb6c9d0)); g.drawString("pH meter", 14, 24);
      g.setFont(Theme.MONO_BIG); g.setColor(Theme.MINT); String t = Double.isNaN(p) ? "—" : Fmt.fixed(p, 3);
      g.drawString(t, w - 14 - g.getFontMetrics().stringWidth(t), 38);
      Color[] c = {new Color(0xf76672), new Color(0xf7b55d), new Color(0xe3df7b), new Color(0x6bebae), new Color(0x3ad3dd), new Color(0x647fff), new Color(0xc885ff)};
      float[] f = new float[c.length]; for (int i = 0; i < c.length; i++) f[i] = i / (c.length - 1f);
      g.setPaint(new LinearGradientPaint(14, 0, w - 14, 0, f, c)); g.fill(new RoundRectangle2D.Double(14, 56, w - 28, 6, 6, 6));
      if (!Double.isNaN(p)) { double x = 14 + (w - 28) * Math.max(0, Math.min(1, p / 14));
        g.setColor(new Color(0x151b21)); g.fill(new RoundRectangle2D.Double(x - 4, 50, 8, 18, 4, 4)); g.setColor(Color.WHITE); g.fill(new RoundRectangle2D.Double(x - 2, 52, 4, 14, 3, 3)); }
      g.setFont(Theme.SMALL); g.setColor(Theme.DIM);
      if (!Double.isNaN(p) && (p < 0.5 || p > 13.5)) {   /* a glass electrode's acid and alkaline errors */
        g.setColor(Theme.WARN);
        g.drawString(p < 0.5 ? "Acid error: a glass electrode reads high here; value from H⁺ activity" : "Alkaline (Na⁺) error: a glass electrode reads low here", 14, 84);
      } else { g.drawString("0", 14, 84); g.drawString("7", w / 2 - 3, 84); g.drawString("14", w - 28, 84); }
      g.dispose();
    }
  }

  /** Read-only table with right-aligned numbers. */
  static final class Table extends JTable {
    private final DefaultTableModel model;
    Table(String[] cols) {
      super(new DefaultTableModel(cols, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } });
      model = (DefaultTableModel) getModel(); setRowHeight(24); setShowVerticalLines(false); setFillsViewportHeight(true);
      setAutoCreateRowSorter(false); getTableHeader().setReorderingAllowed(false); setIntercellSpacing(new Dimension(0, 1));
      DefaultTableCellRenderer num = new DefaultTableCellRenderer(); num.setHorizontalAlignment(SwingConstants.RIGHT); num.setFont(Theme.MONO);
      for (int i = 1; i < cols.length; i++) getColumnModel().getColumn(i).setCellRenderer(num);
      getColumnModel().getColumn(0).setPreferredWidth(170);
    }
    void setRows(List<Object[]> rows, Function<Object, String> fmt) {
      int sel = getSelectedRow();
      model.setRowCount(0);
      for (Object[] r : rows) { Object[] s = new Object[r.length]; s[0] = r[0]; for (int i = 1; i < r.length; i++) s[i] = fmt.apply(r[i]); model.addRow(s); }
      if (sel >= 0 && sel < getRowCount()) setRowSelectionInterval(sel, sel);
    }
    void setHeader(int col, String text) { getColumnModel().getColumn(col).setHeaderValue(text); getTableHeader().repaint(); }
  }
}
