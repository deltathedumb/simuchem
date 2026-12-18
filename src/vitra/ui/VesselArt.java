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
    /* 0.2.0.0 */
    SHAPE.put("syringe", new double[][]{{0, 6}, {14, 6}, {18, 22}, {200, 22}});
    SHAPE.put("drechsel", new double[][]{{0, 48}, {5, 56}, {168, 56}, {182, 34}, {200, 34}});
    SHAPE.put("threeneck", SHAPE.get("round"));
    SHAPE.put("florence", new double[][]{{0, 46}, {5, 60}, {28, 74}, {58, 78}, {88, 71}, {116, 48}, {136, 24}, {212, 24}});
    SHAPE.put("crucible", new double[][]{{0, 34}, {4, 40}, {60, 58}, {92, 64}});
    SHAPE.put("crystal", new double[][]{{0, 92}, {4, 100}, {64, 100}});
    /* 0.2.0.0: other materials share the classic shapes */
    for (String t : new String[]{"beaker_pp", "beaker_ptfe", "beaker_quartz", "beaker_steel"}) SHAPE.put(t, SHAPE.get("beaker"));
    for (String t : new String[]{"crucible_pt", "crucible_ni", "crucible_al"}) SHAPE.put(t, SHAPE.get("crucible"));
    SHAPE.put("bottle", new double[][]{{0, 58}, {4, 68}, {122, 68}, {146, 34}, {168, 24}, {204, 24}});
    SHAPE.put("bottle_hdpe", new double[][]{{0, 62}, {6, 70}, {128, 70}, {150, 30}, {168, 26}, {200, 26}});
    SHAPE.put("boat", new double[][]{{0, 52}, {8, 78}, {26, 96}});
    SHAPE.put("watch", new double[][]{{0, 10}, {6, 56}, {14, 98}});
    SHAPE.put("petri", new double[][]{{0, 90}, {3, 94}, {22, 94}});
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

  /** Screen points of the mouth (top centre of the glass) and of the liquid surface, for a vessel drawn
   *  into box (x, y, w, h): {mouthX, mouthY, surfaceY}. Used to draw tubes between vessels. */
  public static double[] anchors(Vessel v, double x, double y, double w, double h) {
    Profile P = profile(v.glass().id());
    double s = Math.min(w / 220, h / 254), scale = Math.max(.68, Math.min(1.09, Math.pow(v.cap() / 250, .13)));
    double ox = x + (w - 220 * s) / 2, oy = y + (h - 254 * s);
    double topY = 230 - P.height, surf = 230 - P.level(Math.min(1, v.v() / v.cap()));
    return new double[]{ox + 110 * s, oy + (230 + (topY - 230) * scale) * s, oy + (230 + (surf - 230) * scale) * s};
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
    boolean base = Set.of("funnel", "cylinder", "cone", "tube", "round", "threeneck", "syringe").contains(type);
    if (type.equals("threeneck")) {   /* two side necks on the shoulder */
      for (int sgn : new int[]{-1, 1}) { Path2D nk = new Path2D.Double(); nk.moveTo(110 + sgn * 40, 112); nk.lineTo(110 + sgn * 70, 52); nk.lineTo(110 + sgn * 88, 60); nk.lineTo(110 + sgn * 60, 120); nk.closePath();
        g.setColor(new Color(170, 203, 223, 50)); g.fill(nk); g.setColor(new Color(0xbfd7de)); g.setStroke(new BasicStroke(1.4f)); g.draw(nk); }
    }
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
      /* Bubbles follow the gas actually leaving the liquid (mL/s); boiling gives big rolling steam bubbles. */
      double flux = v.bubble() + (v.fizz() > 0 ? .3 : 0);
      boolean boiling = v.steam() > 20 && v.t() > 99;
      int nb = flux <= 1e-3 ? 0 : (int) Math.min(46, 6 + 9 * Math.log10(1 + flux * 20));
      if (nb > 0) {
        g.setStroke(new BasicStroke(1));
        for (int i = 0; i < nb; i++) {
          double speed = boiling ? 1.4 : .5 + .25 * Math.log10(1 + flux), t = (phase * speed + i * .6180339) % 1, by = 224 - t * Math.max(4, hl - 2);
          double bx = 110 + width * .82 * Math.sin(17.3 * i) + Math.sin(phase * 3 + i) * 2, r = boiling ? 2 + (i % 4) * 1.6 * (.4 + t) : 1 + i % 3 * (.5 + t * .6);
          g.setColor(new Color(40, 70, 95, 90)); g.draw(new Ellipse2D.Double(bx - r - .6, by - r - .6, 2 * r + 1.2, 2 * r + 1.2));   /* rim, visible on milky liquids */
          g.setColor(new Color(255, 255, 255, boiling ? 150 : 175)); g.draw(new Ellipse2D.Double(bx - r, by - r, 2 * r, 2 * r));
          if (r > 2.5) { g.setColor(new Color(255, 255, 255, 60)); g.fill(new Ellipse2D.Double(bx - r * .4, by - r * .6, r * .5, r * .5)); }
        }
        if (flux > 4 || boiling) {   /* froth on the surface */
          int k = (int) Math.min(30, 8 + flux); g.setColor(new Color(245, 250, 255, boiling ? 110 : 150));
          for (int i = 0; i < k; i++) { double fx = 110 - width * .9 + (i + .5) / k * width * 1.8, fr = 2.2 + 1.8 * Math.abs(Math.sin(i * 7.1 + phase * 4));
            g.fill(new Ellipse2D.Double(fx - fr, top - depth * .4 - fr, 2 * fr, 2 * fr)); }
        }
      }
    }
    Solids.paint(g, v, P.r(4), new Color((int) sh[4], (int) sh[5], (int) sh[6]));
    if (v.rpm() > 0) {
      double a = phase * 18; g.setColor(Color.WHITE);
      AffineTransform keep = g.getTransform(); g.translate(110, 222); g.scale(Math.cos(a), 1);
      g.fill(new RoundRectangle2D.Double(-22, -4.5, 44, 9, 8, 8)); g.setTransform(keep);
    }
    g.setPaint(new LinearGradientPaint(0, 0, 220, 0, new float[]{0, .01f, .04f, .06f, .12f, .16f, .18f, .35f, .62f, .79f, .88f, .92f, .96f, .98f, 1},
        new Color[]{wa(.7), wa(.18), wa(.36), wa(.04), wa(.12), wa(.32), wa(.09), wa(.02), wa(.01), wa(.08), wa(.21), wa(.06), wa(.35), wa(.1), wa(.6)}));
    g.fill(outline);
    /* 0.2.0.0: the vessel's material: opaque walls hide the contents, plastics frost them */
    Catalog.Material mat = Sim.cat.material(type);
    Color wall = mat == null ? new Color(0xbcd5e4) : Theme.hex(mat.color(), new Color(0xbcd5e4));
    if (mat != null && mat.opaque()) {
      g.setPaint(new LinearGradientPaint(0, 0, 220, 0, new float[]{0, .18f, .45f, .8f, 1}, new Color[]{tone(wall, -.35), tone(wall, .25), tone(wall, .05), tone(wall, -.15), tone(wall, -.45)}));
      g.fill(outline);
      double lvl = P.level(Math.min(1, v.v() / v.cap()));   /* a fill line on the inside of the rim when liquid reaches the top */
      if (v.v() > 0 && lvl > P.height * .8) { g.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 200)); g.fill(new Ellipse2D.Double(110 - P.r(lvl), 230 - lvl - 3, 2 * P.r(lvl), 6)); }
    } else if (mat != null && mat.name().contains("poly")) {
      g.setColor(new Color(wall.getRed(), wall.getGreen(), wall.getBlue(), 95)); g.fill(outline);
    }
    g.setClip(oldClip);
    g.setColor(mat != null && mat.opaque() ? tone(wall, -.3) : wall); g.setStroke(new BasicStroke(1.8f)); g.draw(outline);
    if (ticks) {
      int div = switch (type) { case "cylinder" -> 50; case "volumetric" -> 1; case "flask", "sidearm", "cone", "tube" -> 5; case "beaker", "beaker_pp", "beaker_quartz" -> 10; default -> 0; };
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
    if (type.equals("syringe")) {   /* plunger: pushed out by the gas collected */
      double gas = 0; try { double[] hd = Ops.head(v); gas = hd[1]; } catch (RuntimeException ignored) {}
      double f = Math.max(0, Math.min(1, gas / v.cap())), py = 214 - f * 180;
      g.setColor(new Color(225, 235, 242, 120)); g.fill(new Rectangle2D.Double(110 - 21, py, 42, 214 - py));
      g.setColor(new Color(0x9aa9b8)); g.fill(new Rectangle2D.Double(110 - 20, py - 4, 40, 6)); g.fill(new Rectangle2D.Double(110 - 3, py - 60, 6, 58)); g.fill(new Rectangle2D.Double(110 - 16, py - 64, 32, 5));
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12)); g.setColor(new Color(0xd6e3eb)); g.drawString(Fmt.num(gas, 3) + " mL", 140, (float) Math.max(30, py));
    }
    if (type.equals("drechsel")) {   /* bottle head with the inlet tube reaching the bottom */
      g.setColor(new Color(220, 240, 250, 200)); g.setStroke(new BasicStroke(4)); g.draw(new Line2D.Double(100, topY - 16, 100, 218));
      g.setColor(new Color(0x9aa9b8)); g.fill(new RoundRectangle2D.Double(110 - rw - 6, topY - 18, 2 * rw + 12, 16, 6, 6));
    }
    closure(g, v, topY, rw);
    effects(g, v, topY, rw, phase);
    if (type.equals("funnel")) {
      g.setColor(new Color(0x87e5de)); g.setStroke(new BasicStroke(6)); g.draw(new Line2D.Double(85, 206, 135, 206));
      g.setColor(new Color(0x92a3b7)); g.setStroke(new BasicStroke(7)); Path2D st = new Path2D.Double(); st.moveTo(20, 220); st.lineTo(20, 90); st.lineTo(52, 90); g.draw(st); g.draw(new Line2D.Double(14, 220, 69, 220));
    }
    g.dispose();
  }
  private static Color tone(Color c, double f) {
    if (f >= 0) return new Color((int) (c.getRed() + (255 - c.getRed()) * f), (int) (c.getGreen() + (255 - c.getGreen()) * f), (int) (c.getBlue() + (255 - c.getBlue()) * f));
    return new Color((int) (c.getRed() * (1 + f)), (int) (c.getGreen() * (1 + f)), (int) (c.getBlue() * (1 + f)));
  }
  /** Cork, stopper, septum or cap in the mouth; a delivery tube when gas is piped away. */
  private static void closure(Graphics2D g, Vessel v, double topY, double rw) {
    int c = v.closure(); if (c == 0) return;
    double w = Math.max(10, rw + 3);
    if (c == 1) {   /* watch glass resting on the rim */
      g.setColor(new Color(220, 240, 250, 90)); g.fill(new Arc2D.Double(110 - w * 1.25, topY - 9, w * 2.5, 14, 0, 180, Arc2D.CHORD));
      g.setColor(new Color(0xd6e3eb)); g.setStroke(new BasicStroke(1.6f)); g.draw(new Arc2D.Double(110 - w * 1.25, topY - 9, w * 2.5, 14, 0, 180, Arc2D.OPEN)); return;
    }
    Color body = switch (c) { case 2 -> new Color(0xc89b6a); case 3 -> new Color(0x4b5563); case 4 -> new Color(200, 230, 245, 170); case 5 -> new Color(0xc0392b); default -> new Color(0x2f6fd0); };
    Path2D plug = new Path2D.Double();
    if (c == 6) { plug.append(new RoundRectangle2D.Double(110 - w - 3, topY - 16, 2 * w + 6, 18, 5, 5), false); }
    else { plug.moveTo(110 - w * .86, topY + 9); plug.lineTo(110 + w * .86, topY + 9); plug.lineTo(110 + w * 1.08, topY - 13); plug.lineTo(110 - w * 1.08, topY - 13); plug.closePath(); }
    g.setColor(body); g.fill(plug);
    if (c == 2) { g.setColor(new Color(0x9c7446)); for (int i = 0; i < 9; i++) g.fill(new Ellipse2D.Double(110 - w * .8 + (i * 37 % 17) / 17.0 * w * 1.6, topY - 10 + (i * 13 % 7) * 2.6, 2, 2)); }
    if (c == 4) { g.setColor(new Color(200, 230, 245, 200)); g.fill(new Ellipse2D.Double(110 - 9, topY - 24, 18, 13)); }
    g.setColor(new Color(0, 0, 0, 90)); g.setStroke(new BasicStroke(1)); g.draw(plug);
    if (v.get("vent") > 0) {   /* delivery tube: up through the stopper, then off to the side */
      Path2D t = new Path2D.Double(); t.moveTo(110, topY + 6); t.lineTo(110, topY - 30);
      g.setColor(new Color(220, 240, 250, 200)); g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(t);
      g.setColor(new Color(150, 180, 200)); g.setStroke(new BasicStroke(1)); g.draw(t);
    }
  }
  /** Steam, coloured fumes and smoke above the mouth, from the rates the simulation reports. */
  private static void effects(Graphics2D g, Vessel v, double topY, double rw, double phase) {
    if (v.closure() >= 2) return;   /* nothing escapes a sealed vessel */
    record Plume(Color c, double amount) {}
    java.util.List<Plume> plumes = new ArrayList<>();
    if (v.steam() > 1.5 && v.t() > 45) plumes.add(new Plume(new Color(240, 245, 250), Math.min(1, Math.log10(v.steam()) / 2.2)));
    for (var gas : Sim.cat.gases) {
      double f = v.fume(gas.index()); if (!(f > 0)) continue;
      Color c = switch (gas.id()) { case "Cl2" -> new Color(196, 232, 92); case "Br2" -> new Color(178, 72, 34); case "NO2" -> new Color(160, 86, 34);
        case "I2" -> new Color(150, 70, 190); case "HCl" -> new Color(236, 240, 244); default -> null; };
      if (c == null) continue;
      double amt = Math.min(1, Math.log10(1 + f * 2e4) / 3);   /* mmol/s → how dense it looks */
      if (amt > .05) plumes.add(new Plume(c, amt));
    }
    if (v.smoke() > 1e-4) plumes.add(new Plume(new Color(250, 250, 250), Math.min(1, Math.log10(1 + v.smoke() * 1e3) / 2)));
    for (Plume pl : plumes) {
      int n = (int) (6 + 14 * pl.amount());
      for (int i = 0; i < n; i++) {
        double t = (phase * .35 + i * .37) % 1, rise = t * 70, drift = Math.sin(phase * 1.3 + i * 2.1) * (6 + 14 * t);
        double r = 6 + 16 * t, a = pl.amount() * (1 - t) * (1 - t) * 120;
        g.setColor(new Color(pl.c().getRed(), pl.c().getGreen(), pl.c().getBlue(), (int) Math.max(0, Math.min(255, a))));
        g.fill(new Ellipse2D.Double(110 + drift + Math.sin(i * 3.7) * rw * .4 - r, topY - 6 - rise - r, 2 * r, 2 * r));
      }
    }
  }
  private static Color wa(double a) { return new Color(225, 247, 255, (int) (a * 255)); }
  private static AffineTransform scaleAbout(double cx, double cy, double sx, double sy) {
    AffineTransform t = new AffineTransform(); t.translate(cx, cy); t.scale(sx, sy); t.translate(-cx, -cy); return t;
  }
}
