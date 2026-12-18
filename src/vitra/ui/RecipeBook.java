package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.List;

/** 0.2.0.0: the recipe book. Type any substance; the book lists what the simulation knows by that name, plans
 *  preparations from the stockroom, tries each on a scratch bench, and can carry the best one out on the bench. */
final class RecipeBook {
  private RecipeBook() {}
  static void open(Workbench app) {
    JTextField q = Theme.hintField("Name or formula: barium sulfate, CuO, sodium acetate, hydrogen, copper…");
    DefaultListModel<Recipes.Target> found = new DefaultListModel<>();
    JList<Recipes.Target> list = new JList<>(found); list.setVisibleRowCount(9); list.setBackground(Theme.PANEL); list.setForeground(Theme.INK); list.setFont(Theme.UI);
    UnitField amount = new UnitField(Units.Q.MASS); amount.setBase(1000);
    JLabel amountLabel = Theme.label("Amount to make", Theme.SMALL, Theme.DIM);
    JButton plan = Theme.button("Plan", 1), make = Theme.button("Make it on the bench", 1);
    make.setEnabled(false);
    DefaultListModel<Recipes.Plan> routes = new DefaultListModel<>();
    JList<Recipes.Plan> routeList = new JList<>(routes); routeList.setVisibleRowCount(5); routeList.setBackground(Theme.PANEL); routeList.setForeground(Theme.INK); routeList.setFont(Theme.UI);
    routeList.setCellRenderer((l, p, i, sel, f) -> {
      JLabel lb = new JLabel("<html><b>" + p.route() + "</b> &nbsp;<font color='#8fa1b3'>" + (p.steps().isEmpty() ? "" : "yield " + Math.round(100 * Math.min(1, p.yield())) + " % · purity " + Math.round(100 * p.purity()) + " %") + "</font></html>");
      lb.setOpaque(true); lb.setBorder(Theme.pad(4, 6, 4, 6)); lb.setBackground(sel ? Theme.MINT_DARK : Theme.PANEL); lb.setForeground(sel ? Theme.MINT : Theme.INK); return lb; });
    JEditorPane detail = new JEditorPane("text/html", ""); detail.setEditable(false); detail.setBackground(Theme.PANEL);
    detail.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true); detail.setFont(Theme.UI); detail.setForeground(Theme.INK);
    JLabel status = Theme.label(" ", Theme.SMALL, Theme.DIM);

    Runnable refresh = () -> { found.clear(); for (var t : Recipes.search(q.getText())) found.addElement(t); if (!found.isEmpty()) list.setSelectedIndex(0);
      status.setText(q.getText().isBlank() ? " " : found.isEmpty() ? "The simulation knows nothing by that name. Try a formula (PbI2) or another name." : found.size() + " match" + (found.size() == 1 ? "" : "es")); };
    q.getDocument().addDocumentListener(new DocumentListener() { public void insertUpdate(DocumentEvent e) { refresh.run(); } public void removeUpdate(DocumentEvent e) { refresh.run(); } public void changedUpdate(DocumentEvent e) { refresh.run(); } });
    list.addListSelectionListener(e -> { var t = list.getSelectedValue(); if (t == null) return;
      boolean m = t.mass(); amount.setQuantity(m ? Units.Q.MASS : Units.Q.AMOUNT); amount.setBase(m ? 1000 : 10);
      amountLabel.setText(m ? "Amount to make" : "Amount to make (gas or dissolved species: amount of substance)"); });
    routeList.addListSelectionListener(e -> { var p = routeList.getSelectedValue(); make.setEnabled(p != null && !p.steps().isEmpty()); if (p != null) detail.setText(html(p)); detail.setCaretPosition(0); });
    plan.addActionListener(e -> {
      var t = list.getSelectedValue(); if (t == null) { status.setText("Choose what to make first."); return; }
      double a; try { a = amount.base(); } catch (NumberFormatException ex) { status.setText("Enter an amount."); return; }
      if (!(a > 0)) { status.setText("Enter an amount."); return; }
      plan.setEnabled(false); status.setText("Trying routes on a scratch bench…"); routes.clear(); detail.setText("");
      new SwingWorker<List<Recipes.Plan>, Void>() {
        protected List<Recipes.Plan> doInBackground() { return Recipes.plans(t, a); }
        protected void done() {
          plan.setEnabled(true);
          try { var ps = get(); for (var p : ps) routes.addElement(p); routeList.setSelectedIndex(0);
            status.setText(ps.size() + " route" + (ps.size() == 1 ? "" : "s") + " for " + t.name() + ", best first (each carried out by the simulation)"); }
          catch (Exception ex) { status.setText("Planning failed: " + ex.getMessage()); }
        }
      }.execute();
    });
    q.addActionListener(e -> plan.doClick());

    JPanel body = new JPanel(new BorderLayout(0, 10)); body.setOpaque(false);
    JPanel top = new JPanel(new BorderLayout(0, 6)); top.setOpaque(false);
    top.add(q, BorderLayout.NORTH);
    JScrollPane ls = Theme.scroll(list); ls.setPreferredSize(new Dimension(760, 170)); top.add(ls, BorderLayout.CENTER);
    JPanel amt = new JPanel(new BorderLayout(8, 0)); amt.setOpaque(false);
    JPanel al = new JPanel(new BorderLayout(0, 3)); al.setOpaque(false); al.add(amountLabel, BorderLayout.NORTH); al.add(amount, BorderLayout.CENTER);
    amt.add(al, BorderLayout.CENTER); JPanel pb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 14)); pb.setOpaque(false); pb.add(plan); amt.add(pb, BorderLayout.EAST);
    top.add(amt, BorderLayout.SOUTH);
    body.add(top, BorderLayout.NORTH);
    JPanel mid = new JPanel(new BorderLayout(0, 6)); mid.setOpaque(false);
    JScrollPane rs = Theme.scroll(routeList); rs.setPreferredSize(new Dimension(760, 120)); mid.add(rs, BorderLayout.NORTH);
    JScrollPane ds = Theme.scroll(detail); ds.setPreferredSize(new Dimension(760, 260)); mid.add(ds, BorderLayout.CENTER);
    body.add(mid, BorderLayout.CENTER);
    JPanel foot = new JPanel(new BorderLayout(8, 0)); foot.setOpaque(false); foot.add(status, BorderLayout.CENTER); foot.add(make, BorderLayout.EAST);
    body.add(foot, BorderLayout.SOUTH);
    JDialog d = Dialogs.window(app, "Recipe book", body);
    make.addActionListener(e -> { var p = routeList.getSelectedValue(); if (p == null || p.steps().isEmpty()) return; d.dispose(); start(app, p); });
    Dialogs.show(app, d);
  }
  private static String html(Recipes.Plan p) {
    StringBuilder s = new StringBuilder("<html><body style='font-family:sans-serif;color:#dbe6ef'>");
    s.append("<b style='color:#75e9ca'>").append(p.target().name()).append("</b> &nbsp;").append(p.target().formula()).append("<br>");
    if (!p.equation().isEmpty()) s.append("<span style='color:#8fa1b3;font-family:monospace'>").append(p.equation()).append("</span><br>");
    if (!p.steps().isEmpty()) s.append("Predicted: <b>").append(p.target().mass() ? Units.fmt(p.gotMg(), Units.Q.MASS, 3) : Units.fmt(p.gotMmol(), Units.Q.AMOUNT, 3))
      .append("</b> (").append(Math.round(100 * Math.min(1, p.yield()))).append(" % of what you asked for), ").append(Math.round(100 * p.purity())).append(" % pure<br>");
    s.append("<p style='color:#b9c7d3'>").append(p.note()).append("</p>");
    if (!p.steps().isEmpty()) { s.append("<ol>"); for (var st : p.steps()) s.append("<li>").append(st.text()).append("</li>"); s.append("</ol>"); }
    return s.append("</body></html>").toString();
  }
  /** Puts the vessels on the bench and runs the recipe on the clock. */
  static void start(Workbench app, Recipes.Plan p) {
    app.session.apply(() -> {
      Lab l = app.session.lab;
      String type = p.vesselType().isEmpty() ? "beaker" : p.vesselType();
      Vessel v = l.add(type, p.vessel(), p.target().name()), rec = l.add(type.equals("sidearm") ? "beaker" : "beaker", Math.max(100, p.vessel()), "Filtrate");
      l.sel = l.b.indexOf(v);
      l.jobs.add(new Recipes.Job(v.id, rec.id, p));
      return "Recipe book: making " + p.target().name() + " by " + p.route().toLowerCase(java.util.Locale.ROOT) + " in " + v.id + (app.session.playing ? "" : " · starts when the clock runs");
    });
  }
}
