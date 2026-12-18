package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/** Bottom dock: activity log, a table of every sample, the notebook and the active experiment. */
public final class DockPanel extends JTabbedPane {
  private final Workbench app;
  private final InspectorPanel.Table activity = new InspectorPanel.Table(new String[]{"Time", "Vessel", "Action"});
  private final InspectorPanel.Table samples = new InspectorPanel.Table(new String[]{"Sample", "Volume · mL", "pH", "°C", "Solids · mg", "mS/cm", "Equipment"});
  private final JTextArea notebook = new JTextArea();
  private final JLabel expTitle = Theme.label(" ", Theme.TITLE, Theme.INK), expDomain = Theme.label(" ", Theme.SMALL, Theme.MINT), expGoal = new JLabel(), expMethod = new JLabel();
  private final JLabel expStatus = Theme.label(" ", Theme.UI_BOLD, Theme.DIM);
  private boolean loadingNote; private long lastTick; private int lastLog = -1;

  public DockPanel(Workbench app) {
    this.app = app; setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE));
    activity.getColumnModel().getColumn(0).setPreferredWidth(70); activity.getColumnModel().getColumn(1).setPreferredWidth(50);
    activity.getColumnModel().getColumn(2).setPreferredWidth(800);
    ((javax.swing.table.DefaultTableCellRenderer) activity.getColumnModel().getColumn(2).getCellRenderer()).setHorizontalAlignment(SwingConstants.LEFT);
    addTab("Activity", Theme.scroll(activity));
    samples.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) {
      int r = samples.rowAtPoint(e.getPoint()); if (r >= 0 && r < app.session.lab.b.size()) app.session.select(app.session.lab.b.get(r));
      if (e.getClickCount() == 2) app.openInstrument("analysis"); } });
    addTab("Samples", Theme.scroll(samples));
    notebook.setLineWrap(true); notebook.setWrapStyleWord(true); notebook.setBorder(Theme.pad(10, 12, 10, 12));
    notebook.getDocument().addDocumentListener(new DocumentListener() {
      public void insertUpdate(DocumentEvent e) { note(); } public void removeUpdate(DocumentEvent e) { note(); } public void changedUpdate(DocumentEvent e) {} });
    JPanel nb = new JPanel(new BorderLayout()); nb.setOpaque(false);
    JPanel nbBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4)); nbBar.setOpaque(false);
    nbBar.add(Theme.label("Hypothesis, observations and sources of error. Saved with the session.", Theme.SMALL, Theme.DIM));
    JButton exp = Theme.button("Export notebook CSV", 2); exp.addActionListener(e -> app.exportNotebook()); nbBar.add(exp);
    nb.add(nbBar, BorderLayout.NORTH); nb.add(Theme.scroll(notebook), BorderLayout.CENTER);
    addTab("Notebook", nb);
    JPanel ex = new JPanel(new BorderLayout(14, 0)); ex.setOpaque(false); ex.setBorder(Theme.pad(12, 14, 12, 14));
    JPanel txt = new JPanel(); txt.setOpaque(false); txt.setLayout(new BoxLayout(txt, BoxLayout.Y_AXIS));
    for (JComponent c : new JComponent[]{expDomain, expTitle, expGoal, expMethod, expStatus}) { c.setAlignmentX(0); txt.add(c); txt.add(Box.createVerticalStrut(4)); }
    expGoal.setForeground(Theme.INK); expMethod.setForeground(Theme.DIM); expMethod.setFont(Theme.SMALL);
    JPanel btn = new JPanel(new GridLayout(0, 1, 0, 6)); btn.setOpaque(false);
    JButton restart = Theme.button("Restart experiment", 0), choose = Theme.button("All experiments…", 0), free = Theme.button("Free play", 2);
    restart.addActionListener(e -> app.startProtocol(app.session.lab.protocol));
    choose.addActionListener(e -> app.experimentsDialog());
    free.addActionListener(e -> app.session.apply(() -> { app.session.lab.protocol = 1; return "Free play · Kept all samples"; }));
    btn.add(restart); btn.add(choose); btn.add(free);
    JPanel btnWrap = new JPanel(new BorderLayout()); btnWrap.setOpaque(false); btnWrap.add(btn, BorderLayout.NORTH);
    ex.add(Theme.scroll(txt), BorderLayout.CENTER); ex.add(btnWrap, BorderLayout.EAST);
    addTab("Experiment", ex);
  }
  private void note() { if (!loadingNote) app.session.lab.note = notebook.getText(); }
  public void refresh(boolean tick) {
    long now = System.currentTimeMillis(); if (tick && now - lastTick < 500) return; lastTick = now;
    Lab lab = app.session.lab;
    if (!tick || lab.log.size() != lastLog) {
      lastLog = lab.log.size();
      List<Object[]> rows = new ArrayList<>();
      for (int i = lab.log.size() - 1; i >= 0; i--) { var e = lab.log.get(i); rows.add(new Object[]{Fmt.time(e.time()), String.valueOf(e.who()), e.msg()}); }
      activity.setRows(rows, String::valueOf);
    }
    List<Object[]> s = new ArrayList<>();
    for (Vessel v : lab.b) {
      Result r; try { r = v.read(); } catch (RuntimeException e) { continue; }
      List<String> eq = new ArrayList<>(); if (v.rpm() > 0) eq.add("Stir"); if (!Double.isNaN(v.target())) eq.add("Bath"); if (v.air()) eq.add("Air");
      for (Pump p : lab.pumps) if (p.on() && (p.from == v.id || p.to == v.id)) { eq.add("Pump"); break; }
      s.add(new Object[]{v.label(), v.v() + v.orgV(), v.v() > 0 ? r.pH() : Double.NaN, v.t(), v.totalMass(), v.v() > 0 ? r.ec() : Double.NaN, String.join(" / ", eq)});
    }
    samples.setRows(s, x -> x instanceof Double d ? (Double.isNaN(d) ? "—" : Fmt.fixed(d, 3)) : String.valueOf(x));
    int sel = lab.sel; if (sel < samples.getRowCount()) samples.setRowSelectionInterval(sel, sel);
    if (!tick) {
      if (!notebook.getText().equals(lab.note)) { loadingNote = true; notebook.setText(lab.note); loadingNote = false; }
      var p = Protocols.ALL.get(Math.max(0, Math.min(lab.protocol, Protocols.ALL.size() - 1)));
      expDomain.setText(p.domain().toUpperCase()); expTitle.setText(p.title());
      expGoal.setText("<html><div style='width:560px'><b>Goal.</b> " + p.objective() + "</div></html>");
      expMethod.setText("<html><div style='width:560px'>" + p.method() + "</div></html>");
    }
    var p = Protocols.ALL.get(Math.max(0, Math.min(lab.protocol, Protocols.ALL.size() - 1)));
    boolean met = Protocols.met(lab);
    expStatus.setText(p.check() == null ? "Sandbox · no goal" : met ? "✓ Target reached" : "In progress");
    expStatus.setForeground(met ? Theme.MINT : Theme.DIM);
  }
}
