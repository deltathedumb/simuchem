package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/** The stockroom's periodic table: every element in the form a laboratory really holds it, its data
 *  with sources, and a dispenser that respects how much of it can actually be had. */
final class PeriodicTable extends Instruments.Window {
  static final double NA = 6.02214076e23;
  private Catalog.Element sel;
  private final Grid grid = new Grid();
  private final JEditorPane details = new JEditorPane("text/html", "");
  private final JComboBox<String> form = new JComboBox<>(), iso = new JComboBox<>();
  private final JTextField amount = new JTextField("100", 8);
  private final JComboBox<String> unit = new JComboBox<>(new String[]{"g", "mg", "µg", "ng", "atoms"});
  private final JLabel limit = Theme.label(" ", Theme.SMALL, Theme.DIM), result = Theme.label(" ", Theme.SMALL, Theme.DIM);
  private final JButton go = Theme.button("Dispense", 1);
  private final JLabel heading = Theme.label("Take from the stockroom", Theme.UI_BOLD, Theme.INK);
  private final JTextField search = Theme.hintField("Symbol or name");

  PeriodicTable(Workbench app) {
    super(app, "elements");
    details.setEditable(false); details.setOpaque(false); details.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
    details.setFont(Theme.SMALL); details.setForeground(Theme.INK);
    for (JComponent c : new JComponent[]{amount}) c.setFont(Theme.MONO.deriveFont(13f));
    go.addActionListener(e -> dispense()); amount.addActionListener(e -> dispense());
    amount.getDocument().addDocumentListener(new DocumentListener() {
      public void insertUpdate(DocumentEvent e) { hint(); } public void removeUpdate(DocumentEvent e) { hint(); } public void changedUpdate(DocumentEvent e) {} });
    unit.addActionListener(e -> hint()); form.addActionListener(e -> hint());
    search.getDocument().addDocumentListener(new DocumentListener() {
      public void insertUpdate(DocumentEvent e) { find(); } public void removeUpdate(DocumentEvent e) { find(); } public void changedUpdate(DocumentEvent e) {} });
    select(Sim.cat.element("Na"));
  }

  @Override void rebuild() {
    body.removeAll();
    JPanel top = new JPanel(new BorderLayout(10, 6)); top.setOpaque(false);
    JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); legend.setOpaque(false);
    for (String c : new String[]{"Alkali metal", "Alkaline earth metal", "Transition metal", "Post-transition metal", "Metalloid", "Nonmetal", "Halogen", "Noble gas", "Lanthanide", "Actinide", "Superheavy (transactinide)"}) {
      JLabel l = Theme.label("● " + c.replace(" (transactinide)", ""), Theme.SMALL.deriveFont(11f), Theme.DIM); l.setForeground(color(c).brighter()); legend.add(l);
    }
    JLabel rad = Theme.label("<html><font color='#ffd586'>☢</font> radioactive &nbsp; ┆ atoms only</html>", Theme.SMALL.deriveFont(11f), Theme.DIM); legend.add(rad);
    top.add(legend, BorderLayout.CENTER);
    search.setColumns(12); top.add(search, BorderLayout.EAST);
    JPanel north = new JPanel(new BorderLayout(0, 8)); north.setOpaque(false); north.add(top, BorderLayout.NORTH); north.add(grid, BorderLayout.CENTER);
    body.add(north, BorderLayout.NORTH);

    JPanel lower = new JPanel(new BorderLayout(12, 0)); lower.setOpaque(false);
    JScrollPane ds = Theme.scroll(details); ds.setPreferredSize(new Dimension(560, 250));
    lower.add(ds, BorderLayout.CENTER);
    JPanel card = Theme.card(new BorderLayout(0, 8)); card.setPreferredSize(new Dimension(300, 250));
    JPanel f = new JPanel(new GridLayout(0, 1, 0, 4)); f.setOpaque(false);
    f.add(heading);
    f.add(form);
    f.add(iso);
    JPanel amt = new JPanel(new BorderLayout(6, 0)); amt.setOpaque(false); amt.add(amount, BorderLayout.CENTER); amt.add(unit, BorderLayout.EAST); f.add(amt);
    f.add(limit);
    card.add(f, BorderLayout.NORTH);
    result.setVerticalAlignment(SwingConstants.TOP);
    card.add(result, BorderLayout.CENTER);
    card.add(go, BorderLayout.SOUTH);
    lower.add(card, BorderLayout.EAST);
    body.add(lower, BorderLayout.CENTER);
    live(false);
  }
  @Override void live(boolean tick) { Vessel v = b(); go.setText(v == null ? "Dispense" : "Dispense into " + v.id); go.setEnabled(v != null); }

  /* ---------- selection and details ---------- */
  private void find() {
    String q = search.getText().trim(); if (q.isEmpty()) return;
    for (var e : Sim.cat.elements) if (e.sym().equalsIgnoreCase(q)) { select(e); return; }
    String ql = q.toLowerCase(Locale.ROOT);
    for (var e : Sim.cat.elements) if (e.name().toLowerCase(Locale.ROOT).startsWith(ql)) { select(e); return; }
    try { int z = Integer.parseInt(q); if (Sim.cat.element(z) != null) select(Sim.cat.element(z)); } catch (NumberFormatException ignored) {}
  }
  void select(Catalog.Element e) {
    if (e == null) return;
    sel = e; grid.repaint();
    form.removeAllItems();
    Catalog.Production pr = Sim.cat.production.get(e.z());
    heading.setText(pr != null ? "Order from the accelerator" : "Take from the stockroom");
    if (pr != null) {
      iso.removeAllItems(); iso.addItem("Isotopes: as made in the target"); iso.setEnabled(false);
      form.addItem("Collect, then deliver: " + pr.reaction());
      form.addItem("Online beam: atoms flow in as the clock runs");
      unit.setModel(new DefaultComboBoxModel<>(new String[]{"h of beam"}));
      double perH = pr.madePerHour() * pr.efficiency(), h = Math.min(pr.maxHours(), Math.max(.05, 5 / Math.max(1e-9, perH)));
      amount.setText(Fmt.num(h < 1 ? Math.round(h * 20) / 20.0 : h < 20 ? Math.round(h) : Math.round(h / 10) * 10.0, 3));
      details.setText(html(e)); details.setCaretPosition(0); result.setText(" "); hint(); return;
    }
    iso.removeAllItems(); List<String> isos = Sim.cat.isotopes.get(e.z());
    if (isos != null) { for (String s : isos) iso.addItem("Isotopes: " + s); iso.setEnabled(isos.size() > 1); }
    else { iso.addItem(e.radioactive() ? "Isotope: " + e.sym() + "-" + e.isotope() : "Isotopes: natural abundance"); iso.setEnabled(false); }
    if (unit.getItemCount() != 5) unit.setModel(new DefaultComboBoxModel<>(new String[]{"g", "mg", "µg", "ng", "atoms"}));
    form.addItem("As stocked: " + e.form());
    if (!e.compound().isEmpty() && !e.compound().equals(e.reagent())) form.addItem("Compound: " + e.cpdName() + " · " + e.cpdFormula());
    if (e.atomScale()) { unit.setSelectedItem("atoms"); amount.setText(Fmt.num(Math.max(1, Math.round(e.availMmol() * NA / 1000)))); }
    else { double mg = e.availMmol() * gramsPerMmol();
      if (mg >= 100) { unit.setSelectedItem("mg"); amount.setText("100"); }
      else if (mg >= .1) { unit.setSelectedItem("mg"); amount.setText(Fmt.num(mg, 3)); }
      else if (mg >= 1e-4) { unit.setSelectedItem("µg"); amount.setText(Fmt.num(mg * 1e3, 3)); }
      else { unit.setSelectedItem("ng"); amount.setText(Fmt.num(mg * 1e6, 3)); } }
    details.setText(html(e)); details.setCaretPosition(0);
    result.setText(" ");
    hint();
  }
  /** True when the selected stock is weighed as a compound (a salt or solution), not as the element. */
  private boolean asCompound() {
    if (sel == null || !(sel.cpdMw() > 0) || !(sel.cpdPer() > 0)) return false;
    return form.getSelectedIndex() == 1 || sel.reagent().equals(sel.compound());
  }
  /** Grams per mmol of the element in what is weighed. */
  private double gramsPerMmol() { return asCompound() ? sel.cpdMw() / sel.cpdPer() : sel.mw(); }
  private double mmol() {
    double x = Double.parseDouble(amount.getText().trim().replace(",", "")), m = gramsPerMmol();
    return switch ((String) unit.getSelectedItem()) {
      case "g" -> x * 1e3 / m; case "mg" -> x / m; case "µg" -> x * 1e-3 / m; case "ng" -> x * 1e-6 / m;
      default -> x / NA * 1e3; };
  }
  private void hint() {
    if (sel == null) return;
    Catalog.Production pr = Sim.cat.production.get(sel.z());
    if (pr != null) {
      try {
        double h = Double.parseDouble(amount.getText().trim().replace(",", ""));
        double made = pr.madePerHour() * h, moved = made * pr.efficiency(), left = pr.expectedPresent(h, Sim.cat.nuclides), ss = pr.steadyState(Sim.cat.nuclides);
        String steady = ss < 1e-30 ? "no " + sel.sym() + " atom survives the " + Fmt.num(pr.transferS(), 2) + " s transfer; only its daughters arrive"
          : "at most ≈ " + sci(ss) + " " + sel.sym() + " atoms present at any moment";
        if (form.getSelectedIndex() == 1)
          limit.setText("<html>≈ " + Fmt.num(pr.madePerHour() * pr.efficiency(), 3) + " atoms/h delivered for " + Fmt.num(h, 3) + " h; " + steady + ". 0 h stops the beam.</html>");
        else limit.setText("<html>Expect ≈ " + Fmt.num(made, 3) + " atoms made, " + Fmt.num(moved, 3) + " delivered, "
          + (left >= .1 ? Fmt.num(left, 2) : "&lt; 0.1") + " still " + sel.sym() + " at the end (" + steady + ") · limit " + Fmt.num(pr.maxHours()) + " h</html>");
        limit.setForeground(h > pr.maxHours() || !(h > 0) ? Theme.WARN : Theme.DIM);
      } catch (NumberFormatException ex) { limit.setText("Enter the beam time in hours"); limit.setForeground(Theme.WARN); }
      return;
    }
    String max = sel.atomScale() ? atoms(sel.availMmol() * NA / 1000) : sel.availText().replace("ug", "µg");
    try {
      double n = mmol(); double atoms = n * NA / 1000;
      String amt = atoms < 1e7 ? atoms(atoms) : (asCompound() ? "of " + (sel.cpdFormula().isEmpty() ? sel.cpdName() : sel.cpdFormula()) + ": " : "") + Fmt.num(n, 4) + " mmol of " + sel.sym();
      limit.setText("<html>" + amt + " · limit " + max + " per dispense</html>");
      limit.setForeground(n > sel.availMmol() * (1 + 1e-9) ? Theme.WARN : Theme.DIM);
    } catch (NumberFormatException ex) { limit.setText("Enter an amount · limit " + max); limit.setForeground(Theme.WARN); }
  }
  private void dispense() {
    Vessel v = b(); if (v == null || sel == null) return;
    if (Sim.cat.production.containsKey(sel.z())) {
      double h; try { h = Double.parseDouble(amount.getText().trim().replace(",", "")); } catch (NumberFormatException ex) { result.setText("Enter the beam time."); result.setForeground(Theme.WARN); return; }
      Catalog.Element e = sel; char vid = v.id; double[][] got = new double[1][];
      if (form.getSelectedIndex() == 1) {   /* online beam */
        boolean ok = app.session.apply(() -> {
          Lab l = app.session.lab; Vessel b = l.vessel(vid); Lab.Beam old = l.beam(vid);
          if (h <= 0) { if (old == null) throw new VitraException("No beam is running into " + vid + "."); l.beams.remove(old); return "Beam into " + vid + " stopped"; }
          if (h > Sim.cat.production.get(e.z()).maxHours()) throw new VitraException("A beam allocation is at most " + Fmt.num(Sim.cat.production.get(e.z()).maxHours()) + " hours.");
          if (b.v() <= 0) throw new VitraException("The gas jet delivers the atoms into a solution: put solvent in the vessel first.");
          if (old != null) l.beams.remove(old);
          l.beams.add(new Lab.Beam(vid, e.z(), h * 3600));
          return "Online beam for " + e.name() + " into " + vid + " (" + Fmt.num(h, 3) + " h)";
        });
        result.setText("<html>" + (ok ? (h <= 0 ? "Beam stopped." : "Beam on: " + e.sym() + " atoms arrive in " + vid + " as the clock runs (" + Fmt.num(h, 3) + " h).") : app.session.lastError) + "</html>");
        result.setForeground(ok ? Theme.MINT : Theme.WARN); return;
      }
      boolean ok = app.session.apply(() -> {
        Lab l = app.session.lab; Vessel b = l.vessel(vid);
        got[0] = Ops.beam(l, b, e.z(), h);
        return Fmt.num(h, 3) + " h accelerator run for " + e.name() + " → " + b.id;
      });
      if (ok) { double[] o = got[0];
        result.setText("<html>Run done: " + Fmt.num(o[1], 4) + " atoms made, " + Fmt.num(o[2], 4) + " reached " + vid + "; "
          + atoms(o[3]) + " of " + e.sym() + " left. Daughters are listed in the vessel log.</html>"); result.setForeground(Theme.MINT); }
      else { result.setText("<html>" + app.session.lastError + "</html>"); result.setForeground(Theme.WARN); }
      return;
    }
    double n; try { n = mmol(); } catch (NumberFormatException ex) { result.setText("Enter an amount."); result.setForeground(Theme.WARN); return; }
    Catalog.Element e = sel; int f = form.getSelectedIndex() == 1 ? 1 : 0; char vid = v.id; int isoIdx = Sim.cat.isotopes.containsKey(e.z()) ? Math.max(0, iso.getSelectedIndex()) : 0;
    String what = f == 1 ? e.cpdName() : e.form();
    String amt = amount.getText().trim() + " " + unit.getSelectedItem();
    double gpmNow = gramsPerMmol() / 1000;
    boolean ok = app.session.apply(() -> {
      Lab l = app.session.lab;
      Lab check = Lab.fromJson(l.toJson()); Ops.element(check, check.vessel(vid), e.z(), f, n, isoIdx);   /* limits and chemistry, checked once on a copy */
      double gpm = gpmNow;   /* mg per mmol → g per mmol */
      l.jobs.add(new Ops.ElementAddition(vid, e.z(), f, n, gpm, amt + " " + e.name(), isoIdx));
      return amt + " " + e.name() + " (" + what + ") → " + vid + (app.session.playing ? "" : " · starts when the clock runs");
    });
    result.setText("<html>" + (ok ? "Adding " + amt + " to " + vid + "." : app.session.lastError) + "</html>");
    result.setForeground(ok ? Theme.MINT : Theme.WARN);
  }

  /** 0.0042 → "4.2×10⁻³"; ordinary numbers as usual. */
  static String sci(double x) {
    if (x == 0 || x >= .01) return Fmt.num(x, 2);
    int ex = (int) Math.floor(Math.log10(x)); double m = x / Math.pow(10, ex);
    String sup = String.valueOf(ex).replace("-", "⁻").chars().mapToObj(c -> c == '⁻' ? "⁻" : String.valueOf("⁰¹²³⁴⁵⁶⁷⁸⁹".charAt(c - '0'))).reduce("", String::concat);
    return Fmt.num(m, 2) + "×10" + sup;
  }
  static String rate(double perHour) {
    if (perHour >= 1) return Fmt.num(perHour, 3) + " atoms/h";
    if (perHour * 24 >= 1) return Fmt.num(perHour * 24, 3) + " atoms/day";
    return "one atom every " + Fmt.num(1 / (perHour * 24), 2) + " days";
  }
  static String half(double s) {
    if (s < 1e-3) return Fmt.num(s * 1e6, 3) + " µs"; if (s < 1) return Fmt.num(s * 1e3, 3) + " ms"; if (s < 120) return Fmt.num(s, 3) + " s";
    if (s < 7200) return Fmt.num(s / 60, 3) + " min"; if (s < 172800) return Fmt.num(s / 3600, 3) + " h"; return Fmt.num(s / 86400, 3) + " d";
  }
  static String atoms(double n) { long k = Math.round(n); return Fmt.num(k) + (k == 1 ? " atom" : " atoms"); }
  static String halfLife(double s) {
    if (s <= 0) return "stable";
    double y = s / 3.15576e7;
    if (y >= 1e4) return Fmt.num(y, 3).replace("E", "×10^") + " years";
    if (y >= 1) return Fmt.num(y, 4) + " years";
    if (s >= 86400) return Fmt.num(s / 86400, 4) + " days";
    if (s >= 3600) return Fmt.num(s / 3600, 3) + " hours";
    if (s >= 60) return Fmt.num(s / 60, 3) + " minutes";
    if (s >= 1) return Fmt.num(s, 3) + " s";
    if (s >= 1e-3) return Fmt.num(s * 1e3, 3) + " ms";
    return Fmt.num(s * 1e6, 3) + " µs";
  }
  static String bq(double a) {
    String[] u = {"Bq", "kBq", "MBq", "GBq", "TBq", "PBq"}; int i = 0; while (a >= 1000 && i < u.length - 1) { a /= 1000; i++; }
    return Fmt.num(a, 3) + " " + u[i];
  }
  private static String row(String k, String v) { return v == null || v.isEmpty() || v.equals("-") ? "" : "<tr><td style='color:#9daebf;padding-right:10px'>" + k + "</td><td>" + v + "</td></tr>"; }
  private static String srcName(String code) {
    return switch (code) { case "W" -> "Wikipedia data page"; case "S" -> "CRC appendix"; case "BM" -> "Baes & Mesmer"; case "BE" -> "Brown & Ekberg";
      case "R" -> "literature, recalled"; case "A" -> "estimate by analogy"; case "NBS" -> "NBS tables"; case "nagame2002" -> "Nagame et al. 2002 (J. Nucl. Radiochem. Sci.)"; case "wiki-isotopes" -> "Wikipedia isotope tables (NUBASE2020, fusion cross sections)"; default -> code; };
  }
  static String html(Catalog.Element e) {
    StringBuilder s = new StringBuilder("<html><body style='font-family:sans-serif;font-size:11pt;color:#ecf3fa'>");
    s.append("<p style='font-size:15pt'><b>").append(e.name()).append("</b> &nbsp;<font color='#9daebf'>").append(e.sym()).append(" · Z = ").append(e.z())
     .append(" · ").append(e.category()).append("</font></p>");
    s.append("<table cellpadding='1'>");
    s.append(row("Atomic weight", e.mwText() + (e.mwText().startsWith("[") ? " (mass number of the longest-lived isotope)" : "")));
    s.append(row("Group · period · block", e.group() + " · " + e.period() + " · " + e.block()));
    s.append(row("Density", e.density().equals("-") ? "" : e.density() + " g/cm³" + (e.density().startsWith("(") ? " (predicted)" : "")));
    s.append(row("Melting · boiling", (e.mp().equals("-") ? "—" : e.mp() + " K") + " · " + (e.bp().equals("-") ? "—" : e.bp() + " K")));
    s.append(row("Electronegativity", e.en()));
    s.append(row("Occurrence", e.origin()));
    s.append("</table>");
    Catalog.Production pr = Sim.cat.production.get(e.z());
    if (pr != null) {
      s.append("<p><b>How it is made</b></p><table cellpadding='1'>");
      s.append(row("Reaction", pr.reaction()));
      for (Catalog.Channel c : pr.channels()) { var n = Sim.cat.nuclides.get(c.nuclide());
        s.append(row(c.nuclide(), (c.pb() >= 1000 ? Fmt.num(c.pb() / 1000, 3) + " nb" : Fmt.num(c.pb(), 3) + " pb") + " · " + rate(c.perHour())
          + (n != null ? " · t½ " + half(n.half()) : ""))); }
      s.append(row("Facility (model)", "1 pµA beam on " + Fmt.num(pr.targetMg(), 2) + " mg/cm² target; " + Math.round(pr.efficiency() * 100) + " % reach the chemistry after a "
        + Fmt.num(pr.transferS(), 2) + " s gas-jet transfer"));
      s.append(row("Source", srcName(pr.src())));
      s.append("</table><p><font color='#9fb3c8'>There is no stock: atoms are made one at a time and must be used at once. Order beam time below; atoms arrive throughout the run and decay on the way.</font></p>");
    }
    if (pr == null) {
      s.append("<p><b>In the stockroom</b></p><table cellpadding='1'>");
      s.append(row("Form", e.form()));
      s.append(row("Largest dispense", e.atomScale() ? atoms(e.availMmol() * NA / 1000) : e.availText().replace("ug", "µg")));
      if (!e.cpdName().isEmpty() && !e.compound().equals(e.reagent())) s.append(row("Compound", e.cpdName() + " (" + e.cpdFormula() + ")"));
      s.append("</table>");
    }
    if (!e.hazard().isEmpty()) s.append("<p><font color='#ffc37e'>⚠ ").append(e.hazard()).append("</font></p>");
    if (!e.cpdHazard().isEmpty()) s.append("<p><font color='#ffc37e'>⚠ ").append(e.cpdName()).append(": ").append(e.cpdHazard()).append("</font></p>");
    if (!e.ion().isEmpty() || !Double.isNaN(e.e0())) {
      s.append("<p><b>Aqueous chemistry</b></p><table cellpadding='1'>");
      s.append(row("Main aqueous form", e.ion()));
      if (!Double.isNaN(e.e0())) s.append(row("E°", (e.e0() >= 0 ? "+" : "") + Fmt.num(e.e0(), 4) + " V vs SHE (" + srcName(e.e0Src()) + ")"));
      if (!Double.isNaN(e.hyd())) s.append(row("Hydrolysis", "log *K₁ = " + Fmt.num(e.hyd(), 3)));
      if (!e.solid().isEmpty()) s.append(row("Precipitates as", e.solid() + " (log *Ks " + Fmt.num(e.ks(), 3) + ", " + srcName(e.solidSrc()) + ")"));
      s.append("</table>");
    }
    if (e.radioactive()) {
      double lam = Math.log(2) / e.half(), sa = lam * NA / e.isotope();
      s.append("<p><b>Radioactivity</b></p><table cellpadding='1'>");
      s.append(row("Isotope held", e.sym() + "-" + e.isotope()));
      s.append(row("Half-life", halfLife(e.half())));
      String d = e.mode() + " → " + e.daughter().replace("+", " + ");
      if (!e.mode2().isEmpty()) d += " (" + Fmt.num(100 * e.branch(), 3) + " %); " + e.mode2() + " → " + e.daughter2().replace("+", " + ");
      s.append(row("Decay", d + (e.mode().contains("α") || e.mode2().contains("α") ? ", releasing ⁴He" : "")));
      s.append(row("Specific activity", bq(sa) + "/g · " + Fmt.num(sa * e.q() * 1.602176634e-13, 3) + " W/g"));
      s.append("</table>");
    }
    if (e.radioactive()) {   /* the main decay path the simulator follows, with half-lives */
      Catalog.Nuclide u = Sim.cat.nuclides.get(e.sym() + "-" + e.isotope());
      if (u != null) {
        StringBuilder ch = new StringBuilder(); int steps = 0;
        while (u != null && steps++ < 14) {
          ch.append(steps > 1 ? " → " : "").append(u.id()).append(" <font color='#9daebf'>(").append(halfLife(u.half())).append(")</font>");
          if (u.modes().isEmpty()) break;
          String[] m = u.modes().get(0); for (String[] x : u.modes()) if (Double.parseDouble(x[1]) > Double.parseDouble(m[1])) m = x;
          Catalog.Nuclide next = m[2].isEmpty() ? null : Sim.cat.nuclides.get(m[2]);
          if (next == null) {
            if (m[0].equals("SF")) ch.append(" → fission products");
            else { var d = Sim.cat.element(Integer.parseInt(m[3])); if (d != null) ch.append(" → ").append(d.sym()).append(d.radioactive() ? "" : " (stable)"); }
            break;
          }
          u = next;
        }
        s.append("<p><b>Decay chain followed</b><br>").append(ch).append("</p>");
      }
    }
    List<String> iso = new ArrayList<>();
    for (var n : Sim.cat.nuclides.values()) if (n.z() == e.z() && !n.ref()) iso.add(n.id() + " (" + halfLife(n.half()) + ")");
    if (!iso.isEmpty()) s.append("<p><font color='#9daebf'>Other isotopes that decay chains produce here: ").append(String.join(", ", iso)).append("</font></p>");
    if (!e.radioactive() && !e.natural().isEmpty()) s.append("<p><font color='#9daebf'>Natural radioactivity: ").append(e.natural()).append("</font></p>");
    if (!e.note().isEmpty()) s.append("<p>").append(e.note()).append("</p>");
    List<Catalog.Cite> cites = Sim.cat.cites("element:" + e.sym());
    if (!cites.isEmpty()) {
      s.append("<p><b>Sources</b></p>");
      for (var c : cites) { if (c.note().isEmpty()) continue; Catalog.Source src = Sim.cat.sources.get(c.source());
        s.append("<p style='margin:1px 0'>• ").append(c.note()).append(" <font color='#9daebf'>— ").append(src == null ? c.source() : Dialogs.shortTitle(src.title())).append("</font></p>"); }
    }
    return s.append("</body></html>").toString();
  }

  /* ---------- the table ---------- */
  static Color color(String cat) {
    return switch (cat) {
      case "Alkali metal" -> new Color(0x8a4a3a); case "Alkaline earth metal" -> new Color(0x8a6a35); case "Transition metal" -> new Color(0x3b5876);
      case "Post-transition metal" -> new Color(0x3f6a64); case "Metalloid" -> new Color(0x5a6a3a); case "Nonmetal" -> new Color(0x2f6a46);
      case "Halogen" -> new Color(0x6a5a2a); case "Noble gas" -> new Color(0x5a3f74); case "Lanthanide" -> new Color(0x6a3f5a);
      case "Actinide" -> new Color(0x74404a); default -> new Color(0x4a4f58); };
  }
  /** Column and row (0-based) in the 18-column layout; the f-block goes in rows 8 and 9. */
  static int[] place(Catalog.Element e) {
    int z = e.z(), p = Integer.parseInt(e.period());
    if (z >= 57 && z <= 71) return new int[]{z - 57 + 2, 7};
    if (z >= 89 && z <= 103) return new int[]{z - 89 + 2, 8};
    int g = Integer.parseInt(e.group().replaceAll("[^0-9]", "").isEmpty() ? "3" : e.group().replaceAll("[^0-9]", ""));
    return new int[]{g - 1, p - 1};
  }
  private final class Grid extends JComponent {
    static final int W = 44, H = 48, GAP = 3;
    Catalog.Element hover;
    Grid() {
      setPreferredSize(new Dimension(18 * (W + GAP), 9 * (H + GAP) + 14));
      ToolTipManager.sharedInstance().registerComponent(this);
      addMouseListener(new MouseAdapter() { @Override public void mousePressed(MouseEvent ev) { Catalog.Element e = at(ev.getPoint()); if (e != null) select(e); } });
      addMouseMotionListener(new MouseMotionAdapter() { @Override public void mouseMoved(MouseEvent ev) { Catalog.Element e = at(ev.getPoint()); if (e != hover) { hover = e; repaint(); } } });
    }
    Rectangle cell(Catalog.Element e) { int[] c = place(e); int y = c[1] * (H + GAP) + (c[1] >= 7 ? 14 : 0); return new Rectangle(c[0] * (W + GAP), y, W, H); }
    Catalog.Element at(Point p) { for (var e : Sim.cat.elements) if (cell(e).contains(p)) return e; return null; }
    @Override public String getToolTipText(MouseEvent ev) {
      Catalog.Element e = at(ev.getPoint()); if (e == null) return null;
      return "<html><b>" + e.name() + "</b> (" + e.sym() + ", " + e.z() + ")<br>" + e.category() + " · " + e.mwText() + " g/mol"
          + (e.radioactive() ? "<br>☢ " + e.sym() + "-" + e.isotope() + ", half-life " + halfLife(e.half()) : "") + "<br>" + e.form() + "</html>";
    }
    @Override protected void paintComponent(Graphics g0) {
      Graphics2D g = (Graphics2D) g0; Theme.antialias(g);
      for (var e : Sim.cat.elements) {
        Rectangle r = cell(e); Color c = color(e.category());
        if (e == hover) c = c.brighter();
        RoundRectangle2D rr = new RoundRectangle2D.Double(r.x, r.y, r.width, r.height, 7, 7);
        g.setColor(c); g.fill(rr);
        if (e.atomScale()) { g.setColor(new Color(255, 255, 255, 90)); g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{3, 3}, 0)); g.draw(rr); }
        if (e == sel) { g.setColor(Theme.MINT); g.setStroke(new BasicStroke(2.2f)); g.draw(rr); }
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, 170)); g.setFont(Theme.SMALL.deriveFont(9.5f)); g.drawString(String.valueOf(e.z()), r.x + 4, r.y + 12);
        if (e.radioactive()) { g.setColor(new Color(0xffd586)); Font f0 = g.getFont(); g.setFont(Theme.symbols(11)); g.drawString("☢", r.x + r.width - 14, r.y + 13); g.setFont(f0); }
        g.setColor(Theme.INK); g.setFont(Theme.UI_BOLD.deriveFont(16f));
        FontMetrics fm = g.getFontMetrics(); g.drawString(e.sym(), r.x + (r.width - fm.stringWidth(e.sym())) / 2, r.y + 32);
        g.setFont(Theme.SMALL.deriveFont(8.5f)); fm = g.getFontMetrics();
        String m = e.mwText().length() > 7 ? e.mwText().substring(0, 7) : e.mwText();
        g.setColor(new Color(255, 255, 255, 150)); g.drawString(m, r.x + (r.width - fm.stringWidth(m)) / 2, r.y + 44);
      }
      /* markers for where the f-block belongs */
      g.setColor(Theme.FAINT); g.setFont(Theme.SMALL.deriveFont(10f));
      g.drawString("57–71", 2 * (W + GAP) + 6, 5 * (H + GAP) + 30); g.drawString("89–103", 2 * (W + GAP) + 4, 6 * (H + GAP) + 30);
    }
  }
}
