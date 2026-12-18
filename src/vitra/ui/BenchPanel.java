package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.awt.geom.*;

/** The bench: glassware arranged freely on a lab table. Drag a vessel to move it, drop it on another
 *  vessel to pour, drop a reagent from the stockroom onto a vessel to dispense it. */
public final class BenchPanel extends JComponent {
  static final int CW = 176, CH = 286, ART_H = 196;
  private final Workbench app;
  private Vessel dragging, hoverTarget; private Point dragOffset, dragPos; private boolean moved;
  private double phase;

  public BenchPanel(Workbench app) {
    this.app = app; setOpaque(true); setFocusable(true);
    MouseAdapter m = new MouseAdapter() {
      @Override public void mousePressed(MouseEvent e) {
        requestFocusInWindow();
        Vessel v = at(e.getPoint());
        if (v != null) { app.session.select(v); if (SwingUtilities.isLeftMouseButton(e)) { dragging = v; Rectangle r = cell(v); dragOffset = new Point(e.getX() - r.x, e.getY() - r.y); dragPos = e.getPoint(); moved = false; } }
        if (e.isPopupTrigger()) popup(e, v);
      }
      @Override public void mouseReleased(MouseEvent e) {
        if (e.isPopupTrigger()) { popup(e, at(e.getPoint())); return; }
        if (dragging != null && moved) {
          Vessel target = hoverTarget; Vessel src = dragging; dragging = null; hoverTarget = null;
          if (target != null) { repaint(); app.pourDialog(src, target); }
          else { src.x = Math.max(8, Math.round((e.getX() - dragOffset.x) / 8.0) * 8); src.y = Math.max(8, Math.round((e.getY() - dragOffset.y) / 8.0) * 8); revalidate(); app.session.save(true); }
        }
        dragging = null; hoverTarget = null; repaint();
      }
      @Override public void mouseDragged(MouseEvent e) {
        if (dragging == null) return;
        if (!moved && e.getPoint().distance(dragPos) < 5) return;
        moved = true; dragPos = e.getPoint();
        Vessel t = at(e.getPoint()); hoverTarget = t == dragging ? null : t; repaint();
      }
      @Override public void mouseClicked(MouseEvent e) {
        if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) { Vessel v = at(e.getPoint()); if (v == null) app.newVesselDialog(); else app.openInstrument("analysis"); }
      }
      @Override public void mouseMoved(MouseEvent e) { Vessel v = at(e.getPoint()); setToolTipText(v == null ? "Double-click to add glassware" : tooltip(v)); }
    };
    addMouseListener(m); addMouseMotionListener(m);
    setTransferHandler(new TransferHandler() {
      @Override public boolean canImport(TransferSupport s) {
        if (!s.isDataFlavorSupported(DataFlavor.stringFlavor)) return false;
        Point p = s.getDropLocation().getDropPoint(); hoverTarget = at(p); repaint(); return hoverTarget != null;
      }
      @Override public boolean importData(TransferSupport s) {
        try {
          String data = (String) s.getTransferable().getTransferData(DataFlavor.stringFlavor);
          Vessel v = at(s.getDropLocation().getDropPoint()); hoverTarget = null; repaint();
          if (v == null || !data.startsWith("reagent:")) return false;
          app.session.select(v); SwingUtilities.invokeLater(() -> app.doseDialog(v, data.substring(8))); return true;
        } catch (Exception e) { return false; }
      }
    });
    ToolTipManager.sharedInstance().registerComponent(this);
    new Timer(66, e -> { phase += .066; if (animating()) repaint(); }).start();
    getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("LEFT"), "prev"); getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("RIGHT"), "next");
    getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("DELETE"), "empty"); getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("CONTEXT_MENU"), "menu");
    getActionMap().put("prev", act(() -> step(-1))); getActionMap().put("next", act(() -> step(1)));
    getActionMap().put("empty", act(app::emptyDialog));
    getActionMap().put("menu", act(() -> { Vessel v = app.session.lab.selected(); if (v != null) { Rectangle r = cell(v); app.vesselMenu(v).show(this, r.x + 40, r.y + 80); } }));
  }
  private static Action act(Runnable r) { return new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { r.run(); } }; }
  private void step(int d) { Lab l = app.session.lab; if (l.b.isEmpty()) return; app.session.select(l.b.get(Math.floorMod(l.sel + d, l.b.size()))); }
  private boolean animating() {
    for (Vessel v : app.session.lab.b) { if (v.fizz() > 0 || v.rpm() > 0 || v.bubble() > 1e-3 || v.steam() > 1.5 || v.smoke() > 0) return true;
      for (var gas : Sim.cat.gases) if (v.fume(gas.index()) > 1e-6) return true; }
    return dragging != null || !app.session.lab.feeds.isEmpty() || !app.session.lab.jobs.isEmpty();
  }
  private void popup(MouseEvent e, Vessel v) { if (v != null) app.vesselMenu(v).show(this, e.getX(), e.getY()); else app.benchMenu().show(this, e.getX(), e.getY()); }
  private String tooltip(Vessel v) {
    Result r = v.read();
    return "<html><b>" + v.label() + "</b><br>" + v.glass().name() + " · " + Units.fmt(v.cap(), Units.Q.VOLUME) + "<br>" + Units.fmt(v.v(), Units.Q.VOLUME) + " · pH " + Fmt.fixed(r.pH(), 2) + " · " + Units.fmt(v.t(), Units.Q.TEMP, 1)
        + (v.v() > 0 && v.get("kin") > 0 ? "<br><span style='color:#ffc37e'>● Still reacting: see In progress in the inspector</span>" : "")
        + "<br><span style='color:#9daebf'>Drag onto another vessel to pour · right-click for actions</span></html>";
  }

  /** Cell rectangle of a vessel, assigning a free grid slot the first time. */
  Rectangle cell(Vessel v) {
    if (Double.isNaN(v.x)) {
      int cols = Math.max(1, (Math.max(getVisibleRect().width, 600) - 16) / (CW + 12));
      for (int i = 0; ; i++) {
        double x = 16 + (i % cols) * (CW + 12), y = 16 + (i / cols) * (CH + 12);
        boolean free = true;
        for (Vessel o : app.session.lab.b) if (o != v && !Double.isNaN(o.x) && Math.abs(o.x - x) < CW * .6 && Math.abs(o.y - y) < CH * .6) { free = false; break; }
        if (free) { v.x = x; v.y = y; break; }
      }
    }
    return new Rectangle((int) v.x, (int) v.y, CW, CH);
  }
  private Vessel at(Point p) {
    var list = app.session.lab.b;
    for (int i = list.size() - 1; i >= 0; i--) { Vessel v = list.get(i); if (v != dragging && cell(v).contains(p)) return v; }
    if (dragging != null && cell(dragging).contains(p) && !moved) return dragging;
    return null;
  }
  @Override public Dimension getPreferredSize() {
    int w = 600, h = 400;
    for (Vessel v : app.session.lab.b) { Rectangle r = cell(v); w = Math.max(w, r.x + r.width + 24); h = Math.max(h, r.y + r.height + 24); }
    return new Dimension(w, h);
  }

  @Override protected void paintComponent(Graphics g0) {
    Graphics2D g = (Graphics2D) g0.create(); Theme.antialias(g);
    Rectangle clip = g.getClipBounds();
    g.setPaint(new GradientPaint(0, 0, new Color(0x16202b), 0, Math.max(getHeight(), 600), new Color(0x0f151c))); g.fill(clip);
    g.setColor(new Color(134, 153, 174, 26));
    for (int x = (clip.x / 24) * 24; x < clip.x + clip.width; x += 24) for (int y = (clip.y / 24) * 24; y < clip.y + clip.height; y += 24) g.fillRect(x, y, 2, 2);
    Lab lab = app.session.lab;
    if (lab.b.isEmpty()) { g.setColor(Theme.DIM); g.setFont(Theme.UI); g.drawString("The bench is empty. Double-click to add glassware.", 30, 40); }
    for (Vessel v : lab.b) if (v != dragging || !moved) paintVessel(g, v, cell(v), v == lab.selected(), v == hoverTarget);
    paintLines(g, lab);
    if (dragging != null && moved) {
      Rectangle r = new Rectangle(dragPos.x - dragOffset.x, dragPos.y - dragOffset.y, CW, CH);
      Composite c = g.getComposite(); g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, .8f));
      paintVessel(g, dragging, r, true, false); g.setComposite(c);
      if (hoverTarget != null) {
        Rectangle t = cell(hoverTarget);
        g.setColor(Theme.MINT); g.setFont(Theme.UI_BOLD);
        String s = "Pour " + dragging.id + " → " + hoverTarget.id; int w = g.getFontMetrics().stringWidth(s) + 20;
        g.setColor(new Color(0x143934)); g.fillRoundRect(t.x + (CW - w) / 2, t.y - 6, w, 24, 12, 12);
        g.setColor(Theme.MINT); g.drawString(s, t.x + (CW - w) / 2 + 10, t.y + 11);
      }
    }
    g.dispose();
  }
  /** Delivery tubes between vessels and cylinder lines, drawn as glass tubing over the bench. */
  private void paintLines(Graphics2D g, Lab lab) {
    Stroke glass = new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND), edge = new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    for (Lab.GasLine ln : lab.lines) {
      Vessel a = lab.vessel(ln.from()), b = lab.vessel(ln.to()); if (a == null || b == null || (moved && (a == dragging || b == dragging))) continue;
      Rectangle ra = cell(a), rb = cell(b);
      double[] pa = VesselArt.anchors(a, ra.x + 6, ra.y + 4, ra.width - 12, ART_H), pb = VesselArt.anchors(b, rb.x + 6, rb.y + 4, rb.width - 12, ART_H);
      double up = Math.min(pa[1], pb[1]) - 34, end = ln.intoLiquid() && b.v() > 0 ? Math.max(pb[2] + 14, pb[1] + 10) : pb[1] + 6;
      Path2D t = new Path2D.Double(); t.moveTo(pa[0], pa[1] - 14); t.lineTo(pa[0], up + 10); t.quadTo(pa[0], up, pa[0] + Math.signum(pb[0] - pa[0]) * 10, up);
      t.lineTo(pb[0] - Math.signum(pb[0] - pa[0]) * 10, up); t.quadTo(pb[0], up, pb[0], up + 10); t.lineTo(pb[0], end);
      g.setColor(new Color(214, 236, 248, 150)); g.setStroke(glass); g.draw(t);
      g.setColor(new Color(150, 186, 206)); g.setStroke(edge); g.draw(t);
      if (ln.intoLiquid() && b.v() > 0 && b.bubble() > 1e-3) {   /* bubbles leaving the tube tip */
        g.setColor(new Color(255, 255, 255, 190));
        for (int i = 0; i < 5; i++) { double tt = (phase * .9 + i * .2) % 1, y = end - tt * Math.max(6, end - pb[2]), r = 1.5 + i % 2; g.draw(new Ellipse2D.Double(pb[0] + Math.sin(i * 5 + phase * 4) * 3 - r, y - r, 2 * r, 2 * r)); }
      }
    }
    for (Lab.GasFeed f : lab.feeds) {
      Vessel b = lab.vessel(f.to); if (b == null || (moved && b == dragging)) continue;
      Rectangle rb = cell(b); double[] pb = VesselArt.anchors(b, rb.x + 6, rb.y + 4, rb.width - 12, ART_H);
      double end = f.intoLiquid && b.v() > 0 ? Math.max(pb[2] + 14, pb[1] + 10) : pb[1] + 6, sx = rb.x + rb.width - 10, sy = pb[1] - 30;
      Path2D t = new Path2D.Double(); t.moveTo(sx, sy); t.lineTo(pb[0] + 10, sy); t.quadTo(pb[0], sy, pb[0], sy + 10); t.lineTo(pb[0], end);
      g.setColor(new Color(60, 70, 80, 220)); g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(t);   /* rubber tubing from the regulator */
      g.setColor(new Color(214, 236, 248, 150)); g.setStroke(glass); g.draw(new Line2D.Double(pb[0], pb[1] - 4, pb[0], end));
      g.setFont(Theme.SMALL); g.setColor(Theme.MINT); g.drawString(f.gas + " " + Fmt.num(f.mlPerMin) + " mL/min", (float) (pb[0] + 8), (float) (sy - 6));
    }
  }
  private void paintVessel(Graphics2D g, Vessel v, Rectangle r, boolean selected, boolean target) {
    if (target) { g.setColor(new Color(117, 233, 202, 40)); g.fillRoundRect(r.x - 4, r.y - 4, r.width + 8, r.height + 8, 18, 18);
      g.setColor(Theme.MINT); g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{6, 5}, 0)); g.drawRoundRect(r.x - 4, r.y - 4, r.width + 8, r.height + 8, 18, 18); }
    VesselArt.paint(g, v, r.x + 6, r.y + 4, r.width - 12, ART_H, selected, phase, true);
    Lab.Job job = app.session.lab.job(v.id);
    if (job != null) {   /* a process running on the clock: label and progress bar over the vessel */
      int bw = r.width - 24, bx = r.x + 12, by = r.y + 8; double f = Math.max(0, Math.min(1, job.fraction()));
      g.setColor(new Color(12, 18, 24, 200)); g.fillRoundRect(bx, by, bw, 20, 8, 8);
      g.setColor(new Color(117, 233, 202, 90)); g.fillRoundRect(bx, by, (int) (bw * f), 20, 8, 8);
      g.setColor(Theme.INK); g.setFont(Theme.SMALL); g.drawString(ellipsize(g, job.label(), bw - 10), bx + 6, by + 14);
    }
    int py = r.y + ART_H + 10, ph = r.height - ART_H - 12;
    RoundRectangle2D plate = new RoundRectangle2D.Double(r.x + 4, py, r.width - 8, ph, 12, 12);
    g.setColor(selected ? new Color(0x143934) : new Color(24, 33, 43, 235)); g.fill(plate);
    g.setColor(selected ? new Color(0x62bda9) : Theme.LINE_HI); g.setStroke(new BasicStroke(1)); g.draw(plate);
    g.setFont(Theme.UI_BOLD);
    g.setColor(selected ? Theme.MINT : Theme.INK);
    String head = v.id + "  " + (v.name.isEmpty() ? v.glass().name() : v.name);
    g.drawString(ellipsize(g, head, r.width - 26), r.x + 14, py + 20);
    Result res; try { res = v.read(); } catch (RuntimeException e) { return; }
    g.setFont(Theme.MONO.deriveFont(11.5f)); g.setColor(Theme.DIM);
    Units.U vu = Units.pick(v.cap(), Units.Q.VOLUME);
    String vol = v.hasOrg() ? Units.fmt(v.v(), Units.Q.VOLUME, 2) + " + " + Units.fmt(v.orgV(), Units.Q.VOLUME, 2) : v.v() > 0 ? Fmt.num(vu.from(v.v()), 3) + " / " + Fmt.num(vu.from(v.cap())) + " " + vu.sym()
      : v.totalMass() > 0 ? Units.fmt(v.totalMass(), Units.Q.MASS, 3) + " solid" : v.get("ice") > 1e-3 ? Units.fmt(v.get("ice") * 1000, Units.Q.MASS, 3) + " ice" : "Empty";
    g.drawString(vol, r.x + 14, py + 38);
    if (v.v() > 0) {
      double p = res.pH(); Color pc = phColor(p);
      String pt = "pH " + Fmt.fixed(p, 2); int w = g.getFontMetrics().stringWidth(pt) + 12;
      g.setColor(new Color(pc.getRed(), pc.getGreen(), pc.getBlue(), 50)); g.fillRoundRect(r.x + 12, py + 46, w, 18, 9, 9);
      g.setColor(pc); g.drawString(pt, r.x + 18, py + 59);
      g.setColor(Theme.DIM); g.drawString(Units.fmt(v.t(), Units.Q.TEMP, 1), r.x + 20 + w, py + 59);
    }
    StringBuilder icons = new StringBuilder();
    if (v.rpm() > 0) icons.append("↻ ");
    if (!Double.isNaN(v.target())) icons.append("♨ ");
    if (v.air()) icons.append("≋ ");
    for (Pump pu : app.session.lab.pumps) if (pu.on() && (pu.from == v.id || pu.to == v.id)) { icons.append("⇄ "); break; }
    if (v.fizz() > 0) icons.append("◦ ");
    int right = r.x + r.width - 14;
    if (v.v() > 0 && v.get("kin") > 0) {   /* something is still changing with time: a pulsing dot in the title row */
      double pulse = .45 + .55 * (.5 + .5 * Math.sin(System.currentTimeMillis() / 260.0));
      g.setColor(new Color(Theme.WARN.getRed(), Theme.WARN.getGreen(), Theme.WARN.getBlue(), (int) (255 * pulse)));
      g.fillOval(right - 8, py + 12, 8, 8); right -= 16;
    }
    if (icons.length() > 0) { g.setColor(Theme.MINT); g.setFont(Theme.symbols(14)); g.drawString(icons.toString().trim(), right - g.getFontMetrics().stringWidth(icons.toString().trim()), py + 20); }
  }
  static Color phColor(double p) {
    if (Double.isNaN(p)) return Theme.DIM;
    Color[] c = {new Color(0xf76672), new Color(0xf7b55d), new Color(0xe3df7b), new Color(0x6bebae), new Color(0x3ad3dd), new Color(0x647fff), new Color(0xc885ff)};
    double f = Math.max(0, Math.min(1, p / 14)) * (c.length - 1); int i = (int) Math.min(c.length - 2, Math.floor(f)); double u = f - i;
    return new Color((int) (c[i].getRed() * (1 - u) + c[i + 1].getRed() * u), (int) (c[i].getGreen() * (1 - u) + c[i + 1].getGreen() * u), (int) (c[i].getBlue() * (1 - u) + c[i + 1].getBlue() * u));
  }
  static String ellipsize(Graphics2D g, String s, int w) {
    if (g.getFontMetrics().stringWidth(s) <= w) return s;
    while (s.length() > 1 && g.getFontMetrics().stringWidth(s + "…") > w) s = s.substring(0, s.length() - 1);
    return s + "…";
  }
}
