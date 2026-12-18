package vitra.ui;

import vitra.core.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/** A trace viewer for a {@link Scan}: channel selector, crosshair readout and CSV/PNG export. */
public final class Chart extends JPanel {
  private Scan scan;
  private final JComboBox<String> channel = new JComboBox<>();
  private final JLabel readout = Theme.label(" ", Theme.MONO, Theme.MINT);
  private final Plot plot = new Plot();
  private String key;
  private boolean updating;

  public Chart(Scan scan) {
    super(new BorderLayout(0, 6)); setOpaque(false);
    JPanel top = new JPanel(new BorderLayout(8, 0)); top.setOpaque(false);
    channel.addActionListener(e -> { if (updating) return; int i = channel.getSelectedIndex(); if (scan() != null && i >= 0) { key = new ArrayList<>(scan().axes.keySet()).get(i); plot.repaint(); } });
    top.add(readout, BorderLayout.CENTER); top.add(channel, BorderLayout.EAST);
    JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); bottom.setOpaque(false);
    JButton csv = Theme.button("Export CSV", 2), png = Theme.button("Save image", 2);
    csv.addActionListener(e -> exportCsv()); png.addActionListener(e -> exportPng());
    bottom.add(csv); bottom.add(png);
    add(top, BorderLayout.NORTH); add(plot, BorderLayout.CENTER); add(bottom, BorderLayout.SOUTH);
    setScan(scan);
  }
  public Scan scan() { return scan; }
  public void setScan(Scan s) {
    scan = s; updating = true; channel.removeAllItems();
    if (s != null) { for (String l : s.axes.values()) channel.addItem(l); if (key == null || !s.axes.containsKey(key)) key = s.axes.isEmpty() ? null : s.axes.keySet().iterator().next(); channel.setSelectedIndex(new ArrayList<>(s.axes.keySet()).indexOf(key)); }
    updating = false; readout.setText(" "); plot.hover = -1; plot.repaint();
  }
  public void setChannel(String k) { if (scan != null && scan.axes.containsKey(k)) { key = k; updating = true; channel.setSelectedIndex(new ArrayList<>(scan.axes.keySet()).indexOf(k)); updating = false; plot.repaint(); } }

  private final class Plot extends JComponent {
    int hover = -1;
    Plot() {
      setPreferredSize(new Dimension(560, 250));
      MouseAdapter m = new MouseAdapter() {
        @Override public void mouseMoved(MouseEvent e) { hover = nearest(e.getX()); repaint(); }
        @Override public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
      };
      addMouseMotionListener(m); addMouseListener(m);
    }
    private double lo, hi, l, h; private int L = 64, R = 16, T = 12, B = 30;
    private List<Map<String, Double>> pts() {
      List<Map<String, Double>> out = new ArrayList<>();
      if (scan != null && key != null) for (var p : scan.points) { Double y = p.get(key); if (y != null && Double.isFinite(y) && Double.isFinite(p.getOrDefault("x", Double.NaN))) out.add(p); }
      return out;
    }
    private double X(double x) { return L + (getWidth() - L - R) * (x - l) / (h - l); }
    private double Y(double y) { return getHeight() - B - (getHeight() - T - B) * (y - lo) / (hi - lo); }
    private int nearest(int px) {
      var p = pts(); int best = -1; double bd = 1e9;
      for (int i = 0; i < p.size(); i++) { double d = Math.abs(X(p.get(i).get("x")) - px); if (d < bd) { bd = d; best = i; } }
      return best;
    }
    @Override protected void paintComponent(Graphics g0) {
      Graphics2D g = (Graphics2D) g0.create(); Theme.antialias(g);
      g.setColor(new Color(0x101821)); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
      g.setColor(Theme.LINE_HI); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
      var p = pts();
      if (p.isEmpty()) { g.setColor(Theme.DIM); g.setFont(Theme.UI); g.drawString("No data for this channel", 20, getHeight() / 2); g.dispose(); return; }
      l = Double.MAX_VALUE; h = -Double.MAX_VALUE; lo = Double.MAX_VALUE; hi = -Double.MAX_VALUE;
      for (var q : p) { l = Math.min(l, q.get("x")); h = Math.max(h, q.get("x")); lo = Math.min(lo, q.get(key)); hi = Math.max(hi, q.get(key)); }
      if (l == h) h = l + 1;
      double pad = (hi - lo) * .08; if (pad == 0) pad = .5; hi += pad; lo -= pad;
      g.setFont(Theme.MONO.deriveFont(10.5f));
      for (int j = 0; j <= 5; j++) {
        double yy = T + (getHeight() - T - B) * j / 5.0, xx = L + (getWidth() - L - R) * j / 5.0;
        g.setColor(Theme.LINE); g.draw(new Line2D.Double(L, yy, getWidth() - R, yy)); g.draw(new Line2D.Double(xx, T, xx, getHeight() - B));
        g.setColor(Theme.DIM);
        String yl = Fmt.num(hi - (hi - lo) * j / 5.0, 3); g.drawString(yl, L - 6 - g.getFontMetrics().stringWidth(yl), (float) yy + 4);
        String xl = Fmt.num(l + (h - l) * j / 5.0, 2); g.drawString(xl, (float) xx - g.getFontMetrics().stringWidth(xl) / 2f, getHeight() - 10);
      }
      Path2D line = new Path2D.Double(); boolean pen = false;
      for (var q : scan.points) {
        Double y = q.get(key), x = q.get("x");
        if (y == null || x == null || !Double.isFinite(y)) { pen = false; continue; }
        if (pen) line.lineTo(X(x), Y(y)); else { line.moveTo(X(x), Y(y)); pen = true; }
      }
      g.setColor(Theme.MINT); g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(line);
      if (p.size() < 60) for (var q : p) g.fill(new Ellipse2D.Double(X(q.get("x")) - 3, Y(q.get(key)) - 3, 6, 6));
      int hv = hover >= 0 && hover < p.size() ? hover : p.size() - 1;
      var q = p.get(hv); double hx = X(q.get("x")), hy = Y(q.get(key));
      g.setColor(new Color(0xa4b9d8)); g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{4, 4}, 0));
      g.draw(new Line2D.Double(hx, T, hx, getHeight() - B));
      g.setColor(Color.WHITE); g.fill(new Ellipse2D.Double(hx - 5, hy - 5, 10, 10));
      readout.setText(scan.x + " " + Fmt.num(q.get("x"), 4) + "   ·   " + scan.axes.get(key) + " = " + Fmt.num(q.get(key), 6));
      g.dispose();
    }
  }
  private void exportCsv() {
    if (scan == null) return;
    StringBuilder b = new StringBuilder("\uFEFF\"" + scan.x + "\"");
    for (String a : scan.axes.values()) b.append(",\"").append(a.replace("\"", "\"\"")).append('"');
    b.append("\r\n");
    for (var p : scan.points) { b.append(p.get("x")); for (String k : scan.axes.keySet()) { Double v = p.get(k); b.append(',').append(v == null || !Double.isFinite(v) ? "" : v); } b.append("\r\n"); }
    Files2.saveText(this, "Simuchem-trace.csv", b.toString());
  }
  private void exportPng() {
    BufferedImage img = new BufferedImage(Math.max(1, plot.getWidth()), Math.max(1, plot.getHeight()), BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics(); plot.paint(g); g.dispose();
    Path p = Files2.chooseSave(this, "Simuchem-trace.png");
    if (p != null) try { ImageIO.write(img, "png", p.toFile()); } catch (Exception e) { JOptionPane.showMessageDialog(this, "Could not save the image: " + e.getMessage()); }
  }
}
