package vitra.ui;

import vitra.core.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.*;

/** Draws glassware with its contents. Profiles are [height from bottom, inside radius] in a 220 × 254
 *  design box; liquid levels come from integrating the profile, so graduations are true volumes. */
public final class VesselArt {
  private VesselArt() {}
  private static final Map<String, double[][]> SHAPE = new HashMap<>();
  static {
    SHAPE.put("funnel", new double[][]{{0, 5}, {33, 5}, {44, 15}, {126, 70}, {144, 76}, {162, 71}, {181, 56}, {200, 20}, {220, 20}});
    SHAPE.put("beaker", new double[][]{{0, 63}, {3, 73}, {10, 78}, {168, 78}});
    SHAPE.put("flask", new double[][]{{0, 69}, {4, 84}, {10, 89}, {18, 88}, {133, 28}, {212, 28}});
    SHAPE.put("sidearm", SHAPE.get("flask"));
    SHAPE.put("tube", new double[][]{{0, 1}, {4, 13}, {12, 21}, {22, 24}, {213, 24}});
    SHAPE.put("cylinder", new double[][]{{0, 24}, {4, 29}, {210, 29}});
    SHAPE.put("volumetric", new double[][]{{0, 37}, {5, 48}, {15, 56}, {35, 63}, {55, 60}, {75, 51}, {101, 23}, {113, 14}, {218, 14}});
    SHAPE.put("vial", new double[][]{{0, 32}, {4, 38}, {108, 38}, {119, 27}, {144, 27}});
    SHAPE.put("dish", new double[][]{{0, 60}, {7, 74}, {21, 85}, {58, 99}});
    SHAPE.put("cone", new double[][]{{0, 4}, {59, 32}, {205, 32}});
    SHAPE.put("cell", new double[][]{{0, 25}, {154, 25}});
    SHAPE.put("round", new double[][]{{0, 4}, {4, 24}, {15, 46}, {34, 63}, {58, 73}, {75, 75}, {94, 72}, {115, 63}, {135, 46}, {149, 23}, {215, 23}});
  }
  private record Profile(double[][] pts, double height, double[] map, int calibrated) {
    double r(double h) {
      for (int i = 1; i < pts.length; i++) if (h <= pts[i][0]) return pts[i - 1][1] + (pts[i][1] - pts[i - 1][1]) * (h - pts[i - 1][0]) / (pts[i][0] - pts[i - 1][0]);
      return pts[pts.length - 1][1];
    }
    double level(double f) {
      double amount = map[map.length - 1] * f;
      for (int i = 0; i < map.length; i++) if (map[i] >= amount) return i == 0 ? 0 : i - 1 + (amount - map[i - 1]) / (map[i] - map[i - 1]);
      return calibrated;
    }
  }
  private static final Map<String, Profile> PROFILES = new HashMap<>();
  private static Profile profile(String type) {
    return PROFILES.computeIfAbsent(type, t -> {
      double[][] pts = SHAPE.getOrDefault(t, SHAPE.get("beaker"));
      double height = pts[pts.length - 1][0];
      int cal = t.equals("volumetric") ? 172 : (int) Math.floor(height * .91);
      double[] map = new double[cal + 1];
      Profile tmp = new Profile(pts, height, map, cal);
      for (int i = 1; i <= cal; i++) { double r = tmp.r(i - .5); map[i] = map[i - 1] + r * r; }
      return tmp;
    });
  }

  /** Color of the contents: cached per composition, because it needs a spectrum. */
  private static final Map<Vessel, Object[]> SHADE = new WeakHashMap<>();
  public static double[] shade(Vessel v) {
    Object[] c = SHADE.get(v);
    if (c != null && Arrays.equals((double[]) c[0], v.s)) return (double[]) c[1];
    double[] s;
    try { s = Ops.shade(v); } catch (RuntimeException e) { s = new double[]{172, 219, 251, .22, 233, 240, 252}; }
    SHADE.put(v, new Object[]{v.s.clone(), s}); return s;
  }
  public static Color liquid(Vessel v) { double[] s = shade(v); return new Color((int) s[0], (int) s[1], (int) s[2]); }

  /** Paints vessel v into box (x, y, w, h). phase animates bubbles and the stir bar. */
  public static void paint(Graphics2D g0, Vessel v, double x, double y, double w, double h, boolean selected, double phase, boolean ticks) {
    Graphics2D g = (Graphics2D) g0.create(); Theme.antialias(g);
    String type = v.glass().id(); Profile P = profile(type);
    double s = Math.min(w / 220, h / 254);
    g.translate(x + (w - 220 * s) / 2, y + (h - 254 * s)); g.scale(s, s);
    double scale = Math.max(.68, Math.min(1.09, Math.pow(v.cap() / 250, .13)));
    double radius = 0; for (double[] p : P.pts) radius = Math.max(radius, p[1]);
    // shadow and selection
    g.setPaint(new RadialGradientPaint(new Point2D.Double(110, 232), 105, new Point2D.Double(110, 232), new float[]{0, 1}, new Color[]{new Color(0, 0, 0, 200), new Color(8, 13, 16, 0)},
        MultipleGradientPaint.CycleMethod.NO_CYCLE, MultipleGradientPaint.ColorSpaceType.SRGB, scaleAbout(110, 232, 1, 18 / 105.0)));
    g.fill(new Ellipse2D.Double(5, 214, 210, 36));
    if (selected) {
      g.setColor(new Color(107, 242, 193, 26)); g.fill(new Ellipse2D.Double(11, 216, 198, 30));
      g.setColor(new Color(100, 247, 209, 140)); g.setStroke(new BasicStroke(1.5f)); g.draw(new Ellipse2D.Double(11, 216, 198, 30));
    }
    g.translate(110, 230); g.scale(scale, scale); g.translate(-110, -230);
    boolean base = Set.of("funnel", "cylinder", "cone", "tube", "round").contains(type);
    if (base) {
      Path2D foot = new Path2D.Double(); foot.moveTo(57, 225); foot.lineTo(69, 216); foot.lineTo(151, 216); foot.lineTo(163, 225); foot.lineTo(163, 233); foot.lineTo(57, 233); foot.closePath();
      g.setColor(new Color(0x5c6e84)); g.fill(foot); g.setColor(new Color(0x97aabd)); g.setStroke(new BasicStroke(1)); g.draw(foot);
    }
    if (type.equals("sidearm")) {
      Path2D arm = new Path2D.Double(); arm.moveTo(138, 50); arm.lineTo(192, 28); arm.lineTo(196, 38); arm.lineTo(138, 60); arm.closePath();
      g.setColor(new Color(170, 203, 223, 68)); g.fill(arm); g.setColor(new Color(0xbfd7de)); g.draw(arm);
    }
    Path2D outline = new Path2D.Double();
    for (int i = P.pts.length - 1; i >= 0; i--) { double px = 110 - P.pts[i][1], py = 230 - P.pts[i][0]; if (i == P.pts.length - 1) outline.moveTo(px, py); else outline.lineTo(px, py); }
    for (double[] p : P.pts) outline.lineTo(110 + p[1], 230 - p[0]);
    outline.closePath();
    g.setColor(new Color(157, 190, 219, 12)); g.fill(outline);
    Shape oldClip = g.getClip(); g.clip(outline);
    double hl = P.level(v.v() / v.cap()), top = 230 - hl, width = P.r(hl);
    double[] sh = shade(v); Color col = new Color((int) sh[0], (int) sh[1], (int) sh[2]); float alpha = (float) sh[3];
    if (v.orgKind() != 0 && v.orgV() > 0) {
      double oil = P.level((v.v() + v.orgV()) / v.cap());
      g.setColor(v.toluene() ? new Color(206, 222, 239, 112) : new Color(255, 196, 104, 173)); g.fill(new Rectangle2D.Double(0, 230 - oil, 220, oil - hl));
      g.setColor(v.toluene() ? new Color(230, 241, 255, 204) : new Color(255, 226, 172, 204)); g.fill(new Ellipse2D.Double(110 - P.r(oil), 230 - oil - 5, 2 * P.r(oil), 10));
    }
    if (v.v() > 0) {
      g.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), (int) (alpha * 255))); g.fill(new Rectangle2D.Double(0, top, 220, 240));
      g.setPaint(new LinearGradientPaint(0, 0, 220, 0, new float[]{0, .12f, .4f, .64f, .91f, 1},
          new Color[]{new Color(6, 24, 52, 140), new Color(18, 38, 66, 20), new Color(225, 247, 255, 8), new Color(225, 247, 255, 23), new Color(4, 16, 44, 71), new Color(7, 22, 52, 150)}));
      g.fill(new Rectangle2D.Double(0, top, 220, 240));
      double depth = type.equals("cell") ? 2 : Math.max(2, width * .108);
      g.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), (int) (alpha * 255))); g.fill(new Ellipse2D.Double(110 - width, top - depth, 2 * width, 2 * depth));
      g.setColor(new Color(213, 250, 255, 196)); g.setStroke(new BasicStroke(1)); g.draw(new Ellipse2D.Double(110 - width, top - depth, 2 * width, 2 * depth));
      boolean bubbles = v.fizz() > 0 || v.t() > 75 || v.air() && v.read().c("CO2") > .0002;
      if (bubbles) {
        g.setColor(new Color(255, 255, 255, 170)); g.setStroke(new BasicStroke(1));
        for (int i = 0; i < 12; i++) {
          double t = (phase * .5 + i * .165) % 1, by = 222 - t * Math.min(75, hl);
          double bx = 110 + width * .76 * Math.sin(17 * i) + Math.sin(phase * 3 + i) * 2, r = 1 + i % 3;
          g.draw(new Ellipse2D.Double(bx - r, by - r, 2 * r, 2 * r));
        }
      }
    }
    double sediment = v.v() > 0 || v.read().mass() > 0 ? v.read().mass() * (1 - v.susp()) + v.elMass() : v.elMass();
    if (sediment > 1e-5) {
      double bed = 230 - Math.max(2, Math.min(40, Math.cbrt(sediment) * 1.15));
      g.setColor(new Color((int) sh[4], (int) sh[5], (int) sh[6]));
      Path2D sd = new Path2D.Double(); sd.moveTo(0, 238); sd.lineTo(0, bed); sd.quadTo(44, bed - 5, 88, bed); sd.quadTo(158, bed + 5, 228, bed); sd.lineTo(228, 238); sd.closePath(); g.fill(sd);
    }
    if (v.rpm() > 0) {
      double a = phase * 18; g.setColor(Color.WHITE);
      AffineTransform keep = g.getTransform(); g.translate(110, 222); g.scale(Math.cos(a), 1);
      g.fill(new RoundRectangle2D.Double(-22, -4.5, 44, 9, 8, 8)); g.setTransform(keep);
    }
    g.setPaint(new LinearGradientPaint(0, 0, 220, 0, new float[]{0, .01f, .04f, .06f, .12f, .16f, .18f, .35f, .62f, .79f, .88f, .92f, .96f, .98f, 1},
        new Color[]{wa(.7), wa(.18), wa(.36), wa(.04), wa(.12), wa(.32), wa(.09), wa(.02), wa(.01), wa(.08), wa(.21), wa(.06), wa(.35), wa(.1), wa(.6)}));
    g.fill(outline);
    g.setClip(oldClip);
    g.setColor(new Color(0xbcd5e4)); g.setStroke(new BasicStroke(1.8f)); g.draw(outline);
    if (ticks) {
      int div = switch (type) { case "cylinder" -> 50; case "volumetric" -> 1; case "flask", "sidearm", "cone", "tube" -> 5; case "beaker" -> 10; default -> 0; };
      g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
      for (int i = 1; i <= div; i++) {
        double f = (double) i / div, z = P.level(f), a = P.r(z), Y = 230 - z;
        boolean major = div == 1 || i % (div >= 50 ? 10 : div == 10 ? 2 : 1) == 0;
        double X = 110 + a * .74, L = major ? Math.min(21, a * .65) : a * .2;
        g.setColor(div == 1 ? new Color(0xff906a) : new Color(255, 255, 255, 224)); g.setStroke(new BasicStroke(major ? 1.4f : .8f));
        g.draw(new Line2D.Double(X, Y, X - (div == 1 ? a * 1.6 : L), Y));
        if (major && div != 1) { String t = Fmt.num(f * v.cap(), 2); g.drawString(t, (float) (X - L - 4 - g.getFontMetrics().stringWidth(t)), (float) (Y + 3)); }
      }
    }
    double topY = 230 - P.height, rw = P.r(P.height);
    g.setColor(new Color(40, 54, 71, 153)); g.fill(new Ellipse2D.Double(110 - rw - 3, topY - Math.max(3, rw * .105), 2 * rw + 6, 2 * Math.max(3, rw * .105)));
    g.setColor(new Color(0xd6e3eb)); g.setStroke(new BasicStroke(2.5f)); g.draw(new Ellipse2D.Double(110 - rw - 3, topY - Math.max(3, rw * .105), 2 * rw + 6, 2 * Math.max(3, rw * .105)));
    if (type.equals("vial")) { g.setColor(new Color(0xd2e4f1)); g.setStroke(new BasicStroke(2)); for (int yy : new int[]{92, 96, 100}) g.draw(new Line2D.Double(80, yy, 140, yy)); }
    if (type.equals("funnel")) {
      g.setColor(new Color(0x87e5de)); g.setStroke(new BasicStroke(6)); g.draw(new Line2D.Double(85, 206, 135, 206));
      g.setColor(new Color(0x92a3b7)); g.setStroke(new BasicStroke(7)); Path2D st = new Path2D.Double(); st.moveTo(20, 220); st.lineTo(20, 90); st.lineTo(52, 90); g.draw(st); g.draw(new Line2D.Double(14, 220, 69, 220));
    }
    g.dispose();
  }
  private static Color wa(double a) { return new Color(225, 247, 255, (int) (a * 255)); }
  private static AffineTransform scaleAbout(double cx, double cy, double sx, double sy) {
    AffineTransform t = new AffineTransform(); t.translate(cx, cy); t.scale(sx, sy); t.translate(-cx, -cy); return t;
  }
}
