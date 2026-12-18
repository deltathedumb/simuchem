package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/** Reagent library grouped by shelf, with search, favorites and a dispensing card for the chosen stock. */
public final class StockroomPanel extends JPanel {
  private final Workbench app;
  private final JTextField search = Theme.hintField("Search name or formula");
  private final JTree tree = new JTree();
  private final JCheckBox favOnly = new JCheckBox("Favorites");
  final Set<String> favorites = new LinkedHashSet<>();
  private final JPanel card = new JPanel(new BorderLayout(0, 8));
  private final JLabel name = Theme.label(" ", Theme.TITLE, Theme.INK), formula = Theme.label(" ", Theme.MONO, Theme.DIM), facts = Theme.label(" ", Theme.SMALL, Theme.DIM);
  private final JComboBox<String> device = new JComboBox<>(), bottle = new JComboBox<>();
  private final JLabel bottleInfo = Theme.label(" ", Theme.SMALL, Theme.DIM);
  private List<Catalog.Bottle> shelf = new ArrayList<>();
  private final List<String> deviceIds = new ArrayList<>();
  private final UnitField amount = new UnitField(Units.Q.VOLUME), conc = new UnitField(Units.Q.CONC), temp = new UnitField(Units.Q.TEMP);
  private final JLabel amountLabel = Theme.label("Volume · mL", Theme.SMALL, Theme.DIM), concLabel = Theme.label("Stock concentration", Theme.SMALL, Theme.DIM), hint = Theme.label(" ", Theme.SMALL, Theme.DIM);
  private final JButton add = Theme.button("Add", 1), star = Theme.button("☆", 2), details = Theme.button("Details", 2);
  private boolean loading;

  public StockroomPanel(Workbench app) {
    super(new BorderLayout(0, 10)); this.app = app;
    setBorder(Theme.pad(12, 12, 12, 12)); setBackground(Theme.PANEL);
    JPanel head = new JPanel(new BorderLayout(0, 8)); head.setOpaque(false);
    JPanel title = new JPanel(new BorderLayout()); title.setOpaque(false);
    title.add(Theme.label("Stockroom", Theme.TITLE, Theme.INK), BorderLayout.WEST);
    JButton table = Theme.button("Periodic table", 2); table.setToolTipText("Every element, in the form a laboratory holds it (Ctrl+Shift+E)");
    table.addActionListener(e -> { Catalog.Element el = elementOf(app.session.lab.stock); if (app.session.lab.selected() == null) app.toast("Add glassware first.", true); else Instruments.open(app, "elements", el); });
    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); right.setOpaque(false);
    JButton gas = Theme.button("Gas cylinders", 2); gas.setToolTipText("Connect a gas cylinder to the selected vessel");
    gas.addActionListener(e -> { Vessel v = app.session.lab.selected(); if (v == null) { app.toast("Add glassware first.", true); return; }
      JPopupMenu m = new JPopupMenu(); for (Component c : app.gasMenu(v).getMenuComponents()) if (c instanceof JMenu jm && jm.getText().equals("Gas cylinder")) for (Component it : jm.getMenuComponents()) m.add(it);
      m.show(gas, 0, gas.getHeight()); });
    right.add(Theme.label(Sim.cat.reagents.size() + " stocks", Theme.MONO.deriveFont(11f), Theme.DIM)); right.add(gas); right.add(table);
    title.add(right, BorderLayout.EAST);
    search.setToolTipText("Search name or formula (Ctrl+F)");
    search.getDocument().addDocumentListener(new DocumentListener() {
      public void insertUpdate(DocumentEvent e) { rebuild(); } public void removeUpdate(DocumentEvent e) { rebuild(); } public void changedUpdate(DocumentEvent e) { rebuild(); } });
    favOnly.setOpaque(false); favOnly.setForeground(Theme.DIM); favOnly.setFont(Theme.SMALL); favOnly.addActionListener(e -> rebuild());
    JPanel s = new JPanel(new BorderLayout(6, 0)); s.setOpaque(false); s.add(search, BorderLayout.CENTER); s.add(favOnly, BorderLayout.EAST);
    head.add(title, BorderLayout.NORTH); head.add(s, BorderLayout.SOUTH);
    add(head, BorderLayout.NORTH);

    tree.setRootVisible(false); tree.setShowsRootHandles(true); tree.setRowHeight(0); tree.setBackground(Theme.PANEL);
    tree.setCellRenderer(new Renderer()); tree.setDragEnabled(true); tree.setToggleClickCount(1);
    tree.setTransferHandler(new TransferHandler() {
      @Override public int getSourceActions(JComponent c) { return COPY; }
      @Override protected Transferable createTransferable(JComponent c) { Catalog.Reagent r = selectedReagent(); return r == null ? null : new StringSelection("reagent:" + r.id()); }
    });
    tree.addTreeSelectionListener(e -> { Catalog.Reagent r = selectedReagent(); if (r != null) choose(r.id()); });
    tree.addMouseListener(new MouseAdapter() {
      @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2 && selectedReagent() != null) dispense(); }
    });
    tree.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "dispense");
    tree.getActionMap().put("dispense", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { if (selectedReagent() != null) dispense(); } });
    add(Theme.scroll(tree), BorderLayout.CENTER);

    card.setOpaque(false);
    JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
    JPanel names = new JPanel(new GridLayout(0, 1, 0, 2)); names.setOpaque(false); names.add(name); names.add(formula); names.add(facts);
    JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0)); tools.setOpaque(false); tools.add(star); tools.add(details);
    top.add(names, BorderLayout.CENTER); top.add(tools, BorderLayout.EAST);
    star.setFont(Theme.symbols(16)); star.setToolTipText("Add to favorites"); star.addActionListener(e -> { String id = app.session.lab.stock; if (!favorites.remove(id)) favorites.add(id); app.savePrefs(); updateCard(); rebuild(); });
    details.addActionListener(e -> app.stockDetails(app.session.lab.stock));
    JPanel bot = new JPanel(new BorderLayout(0, 3)); bot.setOpaque(false);
    bot.add(labeled("Bottle", bottle), BorderLayout.NORTH); bot.add(bottleInfo, BorderLayout.SOUTH);
    bottle.addActionListener(e -> { if (!loading) bottleChanged(); });
    JPanel grid = new JPanel(new GridLayout(2, 2, 8, 6)); grid.setOpaque(false);
    grid.add(labeled("Delivery", device)); grid.add(labeled(amountLabel, amount)); grid.add(labeled(concLabel, conc)); grid.add(labeled("Temperature", temp));
    device.addActionListener(e -> { if (!loading) deviceChanged(); });
    for (UnitField f : new UnitField[]{amount, conc, temp}) { f.onChange(this::store); f.text.addActionListener(e -> dispense()); }
    add.addActionListener(e -> dispense());
    JPanel foot = new JPanel(new BorderLayout(8, 0)); foot.setOpaque(false); foot.add(hint, BorderLayout.CENTER); foot.add(add, BorderLayout.EAST);
    JPanel mid = new JPanel(new BorderLayout(0, 8)); mid.setOpaque(false); mid.add(bot, BorderLayout.NORTH); mid.add(grid, BorderLayout.CENTER);
    card.add(top, BorderLayout.NORTH); card.add(mid, BorderLayout.CENTER); card.add(foot, BorderLayout.SOUTH);
    JPanel cardWrap = Theme.card(new BorderLayout()); cardWrap.add(card); add(cardWrap, BorderLayout.SOUTH);
    rebuild(); updateCard();
  }
  private static JTextField field() { JTextField f = new JTextField(6); f.setFont(Theme.MONO.deriveFont(13f)); return f; }
  private static JPanel labeled(Object label, JComponent c) {
    JPanel p = new JPanel(new BorderLayout(0, 3)); p.setOpaque(false);
    p.add(label instanceof JLabel l ? l : Theme.label((String) label, Theme.SMALL, Theme.DIM), BorderLayout.NORTH); p.add(c, BorderLayout.CENTER); return p;
  }
  /** Element and compound stocks with no balance or dispenser form: handed out by the periodic table. */
  static boolean restricted(Catalog.Reagent r) { return (r.id().startsWith("el:") || r.id().startsWith("cpd:")) && !r.powder() && r.max() == 0; }
  static Catalog.Element elementOf(String reagentId) {
    for (var e : Sim.cat.elements) if (reagentId.equals(e.reagent()) || reagentId.equals(e.compound())) return e;
    return null;
  }
  public void focusSearch() { search.requestFocusInWindow(); search.selectAll(); }
  private Catalog.Reagent selectedReagent() {
    var path = tree.getSelectionPath(); if (path == null) return null;
    Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    return o instanceof Catalog.Reagent r ? r : null;
  }
  private static String norm(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("\\s", ""); }
  void rebuild() {
    String q = norm(search.getText());
    DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    Map<String, DefaultMutableTreeNode> groups = new LinkedHashMap<>();
    for (String g : Sim.cat.groups()) groups.put(g, new DefaultMutableTreeNode(g));
    int count = 0;
    for (Catalog.Reagent r : Sim.cat.reagents) {
      if (favOnly.isSelected() && !favorites.contains(r.id())) continue;
      if (!q.isEmpty() && !norm(r.name() + r.formula() + " " + r.id()).contains(q)) continue;
      if (restricted(r)) continue;   /* scarce or radioactive stocks come from the periodic table, with their limits */
      groups.get(r.group()).add(new DefaultMutableTreeNode(r)); count++;
    }
    for (var g : groups.values()) if (g.getChildCount() > 0) root.add(g);
    tree.setModel(new DefaultTreeModel(root));
    boolean expand = !q.isEmpty() || favOnly.isSelected() || count < 40;
    for (int i = 0; i < tree.getRowCount(); i++) if (expand || i == 0) tree.expandRow(i);
  }
  private final class Renderer extends DefaultTreeCellRenderer {
    Renderer() { setBackgroundNonSelectionColor(Theme.PANEL); setBackgroundSelectionColor(Theme.MINT_DARK); setBorderSelectionColor(Theme.MINT_DARK);
      setTextNonSelectionColor(Theme.INK); setTextSelectionColor(Theme.MINT); setLeafIcon(null); setOpenIcon(null); setClosedIcon(null); }
    @Override public Component getTreeCellRendererComponent(JTree t, Object value, boolean sel, boolean exp, boolean leaf, int row, boolean focus) {
      super.getTreeCellRendererComponent(t, value, sel, exp, leaf, row, focus);
      Object o = ((DefaultMutableTreeNode) value).getUserObject();
      if (o instanceof Catalog.Reagent r) {
        Color c = Theme.hex(r.hue(), Theme.group(r.group()));
        setIcon(new Icon() {
          public void paintIcon(Component cc, Graphics g, int x, int y) { Graphics2D g2 = (Graphics2D) g; Theme.antialias(g2); g2.setColor(c); g2.fillOval(x + 1, y + 4, 8, 8); }
          public int getIconWidth() { return 14; } public int getIconHeight() { return 16; } });
        String star = favorites.contains(r.id()) ? " ★" : "";
        setText("<html>" + r.name() + "<font color='#ffd586'>" + star + "</font>&nbsp;&nbsp;<font color='#8fa1b3' face='monospace'>" + r.formula() + "</font></html>");
        setBorder(Theme.pad(3, 0, 3, 0));
      } else { setIcon(null); setText("<html><b>" + o + "</b></html>"); setBorder(Theme.pad(6, 0, 3, 0)); }
      return this;
    }
  }

  /** Select a stock and choose sensible delivery defaults, as the web dock did. */
  public void choose(String id) {
    Lab l = app.session.lab; Catalog.Reagent a = Sim.cat.reagentOf(id); if (a == null) return;
    if (!id.equals(l.stock)) {
      l.stock = id; l.bottle = "";
      if (id.equals("Tol")) { l.M = 9.3584; l.amount = 10; l.meter = "dispenser"; }
      else if (a.dye() >= 0 || a.indicator()) { l.amount = .1; l.meter = "drop"; l.M = a.dye() >= 0 ? .001 : a.max(); }
      else if (a.max() == 0 && !id.equals("water")) { if (!Ops.isSolidMethod(l.meter)) l.meter = "balance"; l.amount = 100; }
      else {
        if (Ops.isSolidMethod(l.meter) || l.meter.equals("drop")) { l.meter = "dispenser"; l.amount = 10; }
        l.M = id.equals("water") ? 0 : Math.min(a.max(), l.M >= .002 && Math.abs(l.M - 9.3584) > 1e-3 ? l.M : .1);
      }
    }
    updateCard();
  }
  void updateCard() {
    Lab l = app.session.lab; Catalog.Reagent a = Sim.cat.reagentOf(l.stock); if (a == null) return;
    loading = true;
    name.setText(a.name()); formula.setText(a.formula() + "   ·   " + a.group());
    facts.setText(a.mw() > 0 ? Fmt.num(a.mw()) + " g/mol" + (a.max() > 0 && a.dye() < 0 ? " · stock up to " + Fmt.num(a.max()) + " M" : a.powder() ? " · solid" : "") : "Optical tracer");
    star.setText(favorites.contains(a.id()) ? "★" : "☆");
    shelf = Sim.cat.bottles(a);
    bottle.removeAllItems(); for (var bt : shelf) bottle.addItem(bottleName(bt));
    int bi = 0; for (int i = 0; i < shelf.size(); i++) if (shelf.get(i).label().equals(l.bottle)) bi = i;
    if (!shelf.isEmpty()) { bottle.setSelectedIndex(bi); l.bottle = shelf.get(bi).label(); }
    Catalog.Bottle bt = current();
    bottleInfo.setText(bt == null ? " " : "<html>" + bottleDetail(a, bt) + "</html>");
    device.removeAllItems(); deviceIds.clear();
    if (bt == null ? a.liquid() : !bt.solid()) for (var m : Sim.cat.meters) { deviceIds.add(m.id()); device.addItem(m.name()); }
    if (bt == null ? a.powder() : bt.solid()) for (var sm : Ops.SOLID_METHODS) { deviceIds.add(sm.id()); device.addItem(sm.name()); }
    if (!deviceIds.contains(l.meter)) { l.meter = deviceIds.isEmpty() ? "dispenser" : deviceIds.get(0); l.amount = Ops.isSolidMethod(l.meter) ? 100 : 10; }
    device.setSelectedIndex(Math.max(0, deviceIds.indexOf(l.meter)));
    boolean pow = Ops.isSolidMethod(l.meter);
    amountLabel.setText(pow ? (Ops.solidMethod(l.meter).weighed() ? "Mass" : "Mass (estimated)") : "Volume");
    amount.setQuantity(pow ? Units.Q.MASS : Units.Q.VOLUME); amount.setBase(l.amount);
    if (bt != null && !bt.solid() && !bt.custom() && bt.M() > 0) l.M = bt.M();
    boolean concFixed = pow || a.max() == 0 || a.dye() >= 0 || a.id().equals("Tol") || bt != null && !bt.custom();
    if (pow || a.max() == 0) conc.setText(""); else conc.setBase(a.id().equals("Tol") ? 9.3584 : l.M); conc.setEnabled(!concFixed);
    temp.setBase(l.temp); temp.setEnabled(!pow);
    Vessel v = l.selected();
    add.setText((pow ? "Weigh into " : "Add to ") + (v == null ? "—" : v.id)); add.setEnabled(v != null);
    loading = false; updateHint();
  }
  Catalog.Bottle current() { int i = bottle.getSelectedIndex(); return i >= 0 && i < shelf.size() ? shelf.get(i) : null; }
  private static String bottleName(Catalog.Bottle b) {
    return switch (b.kind()) { case "solid" -> "Solid · " + b.label(); case "conc" -> "Reagent · " + b.label(); case "prep" -> b.label(); default -> "Solution · " + b.label(); };
  }
  private static String bottleDetail(Catalog.Reagent a, Catalog.Bottle b) {
    List<String> p = new ArrayList<>();
    if (b.solid()) { p.add(Fmt.num(b.mw(a), 5) + " mg per mmol" + (b.waters() > 0 ? " (with " + Fmt.num(b.waters()) + " H₂O)" : b.assay() < 1 ? " (assay " + Fmt.num(b.assay() * 100) + " %)" : "")); }
    else if (b.kind().equals("conc")) p.add(Fmt.num(b.M(), 4) + " M · " + Fmt.num(b.pct()) + " % w/w · " + Fmt.num(b.density(), 3) + " g/mL");
    else if (b.custom()) p.add("Made up to order at any concentration (dissolves up to about " + Fmt.num(a.max()) + " M; beyond that the excess comes out as solid)");
    if (!b.look().isEmpty()) p.add(b.look());
    if (!b.hazard().isEmpty()) p.add("<font color='#ffb38a'>" + b.hazard() + "</font>");
    return String.join(" · ", p);
  }
  private void bottleChanged() {
    Lab l = app.session.lab; Catalog.Bottle b = current(); if (b == null) return;
    l.bottle = b.label();
    if (b.solid() && !Ops.isSolidMethod(l.meter)) { l.meter = "balance"; l.amount = 100; }
    if (!b.solid() && Ops.isSolidMethod(l.meter)) { l.meter = "dispenser"; l.amount = 10; }
    if (!b.solid() && !b.custom() && b.M() > 0) l.M = b.M();
    updateCard();
  }
  private void deviceChanged() {
    Lab l = app.session.lab; int i = device.getSelectedIndex(); if (i < 0) return;
    boolean wasSolid = Ops.isSolidMethod(l.meter); l.meter = deviceIds.get(i);
    if (Ops.isSolidMethod(l.meter)) { if (!wasSolid) l.amount = 100; }
    else { var m = Sim.cat.meters.get(Sim.cat.meter(l.meter));
      l.amount = m.fixed().length > 0 ? 10 : Math.max(m.lo(), Math.min(m.hi(), Math.round(l.amount / m.step()) * m.step())); }
    updateCard();
  }
  private void store() {
    if (loading) return;
    Lab l = app.session.lab;
    try { l.amount = amount.base(); } catch (NumberFormatException ignored) {}
    try { if (conc.isEnabled()) l.M = conc.base(); } catch (NumberFormatException ignored) {}
    try { l.temp = temp.base(); } catch (NumberFormatException ignored) {}
    updateHint();
  }
  private void updateHint() {
    Lab l = app.session.lab; Catalog.Reagent a = Sim.cat.reagentOf(l.stock); boolean pow = Ops.isSolidMethod(l.meter);
    try {
      Catalog.Bottle bt = current(); double mw = pow && bt != null ? bt.mw(a) : a.mw();
      double mmol = pow ? l.amount / mw : l.amount * (a.id().equals("Tol") ? 9.3584 : l.M);
      Ops.SolidMethod sm = Ops.solidMethod(l.meter);
      String tol = pow ? (sm.weighed() ? Units.fmt(sm.readabilityMg(), Units.Q.MASS) + " readability" : "±" + Fmt.num(sm.scatter() * 100) + " % (unweighed)")
                       : "± " + Units.fmt(Ops.delivered(l.meter, l.amount), Units.Q.VOLUME, 5);
      hint.setText((a.id().equals("water") ? "Solvent" : (pow && !sm.weighed() ? "≈ " : "") + Units.fmt(mmol, Units.Q.AMOUNT, 5)) + "  ·  " + tol + (!pow && l.metrology.active ? " · errors on" : ""));
      hint.setForeground(Theme.DIM);
    } catch (VitraException e) { hint.setText(e.getMessage()); hint.setForeground(Theme.WARN); }
  }
  private boolean overflowNext;
  /** Adds the current stock to the selected vessel. */
  public void dispense() { Vessel v = app.session.lab.selected(); if (v != null) dispenseInto(v.id); }
  public void dispenseInto(char vid) {
    Lab l0 = app.session.lab; String meter = l0.meter, stock = l0.stock; double amt = l0.amount, M = l0.M, t = l0.temp;
    app.session.apply(() -> {
      Lab l = app.session.lab; Vessel b = l.vessel(vid); Catalog.Reagent a = Sim.cat.reagentOf(stock);
      String msg; Ops.Addition job;
      Catalog.Bottle bt = current();
      String form = bt == null ? "" : " (" + bt.label().toLowerCase(Locale.ROOT) + ")";
      if (Ops.isSolidMethod(meter)) {
        if (!(amt > 0)) throw new VitraException("Enter a mass.");
        /* weighed (or scooped) and tipped in: the method sets the pace and how close the amount is */
        Ops.SolidMethod sm = Ops.solidMethod(meter); double real = Ops.solidDelivered(meter, amt);
        String shown = (sm.weighed() ? "" : "≈ ") + Units.fmt(sm.weighed() ? real : amt, Units.Q.MASS);
        job = new Ops.Addition(vid, stock, real, 0, 25, sm.mgPerSec(), true, shown + " " + a.name()).bottle(bt);
        msg = shown + " " + a.name() + form + " → " + b.id + " by " + sm.name().toLowerCase(Locale.ROOT).replace(" (unweighed)", "")
            + (bt != null && sm.weighed() ? " · " + Units.fmt(real / bt.mw(a), Units.Q.AMOUNT, 5) : "") + " · " + Fmt.num(real / sm.mgPerSec(), 2) + " s";
      } else {
        Ops.delivered(meter, amt);
        double v = Ops.metered(l, meter, amt, t), m = stock.equals("Tol") ? 9.3584 : M;
        if (!stock.equals("water") && !stock.equals("Tol") && a.max() > 0 && !(m > 0)) throw new VitraException("Enter the stock concentration.");
        double pending = 0; for (Lab.Job j : l.jobs) if (j instanceof Ops.Addition x && x.vessel() == vid && !x.powder()) pending += x.left();
        double free = Math.max(0, b.space() - pending);
        if (v > free + 1e-9 && !overflowNext) {
          double need = b.v() + pending + v; int size = 0;
          for (var g : Sim.cat.glass) if (g.id().equals("beaker")) for (double c : g.caps()) if (c >= need && (size == 0 || c < size)) size = (int) c;
          VitraException e = new VitraException("That will not fit: " + b.label() + " has " + Units.fmt(free, Units.Q.VOLUME, 4) + " free and you asked for " + Units.fmt(v, Units.Q.VOLUME, 4) + ".");
          if (free > 1e-6) e.with("Add only what fits (" + Units.fmt(free, Units.Q.VOLUME, 3) + ")", () -> { app.session.lab.amount = Math.floor(free * 1000) / 1000; updateCard(); dispenseInto(vid); });
          if (size > 0) { int sz = size; e.with("Use a new " + Units.fmt(sz, Units.Q.VOLUME) + " beaker", () -> {
            char[] nid = {0};
            app.session.apply(() -> { Vessel nb = app.session.lab.add("beaker", sz, ""); nid[0] = nb.id; app.session.lab.sel = app.session.lab.b.indexOf(nb); return "Added a " + sz + " mL beaker (" + nb.id + ")"; });
            if (nid[0] != 0) dispenseInto(nid[0]); }); }
          e.with("Pour it all and let it overflow", () -> { overflowNext = true; try { dispenseInto(vid); } finally { overflowNext = false; } });
          throw e;
        }
        double rate = Ops.deliveryRate(meter, v);
        job = new Ops.Addition(vid, stock, v, m, t, rate, false, Fmt.num(v, 6) + " mL " + (m > 0 && !stock.equals("water") ? Fmt.num(m, 6) + " M " : "") + a.name()).bottle(bt);
        if (overflowNext) job.overflowing();
        msg = (v == amt ? "" : Fmt.num(amt, 5) + " mL set · ") + Fmt.num(v, 6) + " mL " + (m > 0 && !stock.equals("water") ? Fmt.num(m, 6) + " M " : "") + a.name() + " → " + b.id
            + " · " + Fmt.num(v / rate, 2) + " s with the " + Sim.cat.meters.get(Math.max(0, Sim.cat.meter(meter))).name().toLowerCase();
      }
      l.jobs.add(job);
      if (!app.session.playing) msg += " · starts when the clock runs";
      return msg;
    });
  }
}
