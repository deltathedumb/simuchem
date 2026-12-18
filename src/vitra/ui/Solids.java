package vitra.ui;

import vitra.core.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/** 0.2.0.0: settled solids drawn by their physical form: a powder makes a small hill, pellets lie as
 *  rounded discs, crystals as facetted grains, metals as ribbon, foil, wire, turnings, shot or wool, and a
 *  fresh precipitate as an even layer. Drawn in VesselArt's design box (bottom of the glass at y = 230). */
final class Solids {
  private Solids() {}
  /** One heap: what it is, how much (mg), its colour, form code and piece size (cm, 0: unknown). */
  private record Pile(int key, double mg, Color color, int form, double size, boolean metal) {}

  static void paint(Graphics2D g, Vessel v, double bottomR, Color layerColor) {
    Result res; try { res = v.read(); } catch (RuntimeException e) { return; }
    double settled = v.v() > 0 ? 1 - v.susp() : 1;
    List<Pile> piles = new ArrayList<>();
    double layer = 0;
    for (var ph : Sim.cat.phases) {
      double n = res.solid(ph.index()); if (!(n > 0)) continue;
      int form = (int) optAt(v, "form", ph.index()); double size = optAt(v, "size", ph.index());
      if (form == 0 && ph.label().contains("liquid")) form = 17;
      if (form == 0) form = fromSize(size);
      /* only fine grains stay stirred up; pellets, lumps, crystals and dense liquid drops lie on the bottom */
      double mg = n * ph.mw() * (form <= 1 && !(size >= .02) ? settled : 1); if (mg < 1e-4) continue;
      if (form == 0) { layer += mg; continue; }   /* a precipitate settles as a layer */
      piles.add(new Pile(ph.index(), mg, Theme.hex(ph.color(), layerColor), form, size, false));
    }
    for (var m : Sim.cat.metals) {
      double n = v.el(m.index()); if (!(n > 0)) continue;
      double mg = n * m.mw(); if (mg < 1e-4) continue;
      int form = (int) optAt(v, "elForm", m.index()); if (form == 0) form = defaultMetalForm(m);
      double a = optAt(v, "elA", m.index());
      piles.add(new Pile(1000 + m.index(), mg, Theme.hex(m.color(), new Color(0x9aa3ad)), form, a, true));
    }
    if (layer > 0) {
      double bed = 230 - Math.max(2, Math.min(34, Math.cbrt(layer) * 1.0));
      g.setColor(layerColor);
      Path2D sd = new Path2D.Double(); sd.moveTo(0, 238); sd.lineTo(0, bed); sd.quadTo(44, bed - 4, 88, bed); sd.quadTo(158, bed + 4, 228, bed); sd.lineTo(228, 238); sd.closePath(); g.fill(sd);
    }
    if (piles.isEmpty()) return;
    piles.sort(Comparator.comparingDouble(Pile::mg).reversed());
    if (piles.size() > 5) piles = new ArrayList<>(piles.subList(0, 5));
    /* share the floor by the cube root of each pile's mass */
    double half = Math.max(14, bottomR * .9), total = 0; for (Pile p : piles) total += Math.cbrt(p.mg);
    double x = 110 - half, base = layer > 0 ? 230 - Math.max(2, Math.min(34, Math.cbrt(layer))) + 2 : 230;
    int i = 0;
    for (Pile p : piles) {
      double w = 2 * half * Math.cbrt(p.mg) / total, cx = x + w / 2; x += w;
      Random rnd = new Random(v.id * 7919L + p.key * 31L + p.form);
      double H = Math.max(2.5, Math.min(44, Math.cbrt(p.mg) * 1.35)), hw = Math.min(w / 2 * .96, Math.max(8, H * 2.3));
      draw(g, p, cx, base, hw, H, rnd);
      i++;
    }
  }
  private static double optAt(Vessel v, String k, int i) { Integer o = Sim.cat.V.get(k); return o == null ? 0 : v.s[o + i]; }
  /** Form from particle size when the vessel does not know it (precipitates and old saves). */
  private static int fromSize(double size) {
    if (!(size > 0) || size < .004) return 0; if (size < .015) return 1; if (size < .15) return 2; if (size < .4) return 3; return 6;
  }
  /** The usual form of a metal stock, read from its stock name. */
  private static int defaultMetalForm(Catalog.Metal m) {
    String n = "";
    for (var r : Sim.cat.reagents) if (r.metal() == m.index()) { n = r.name().toLowerCase(Locale.ROOT); break; }
    if (n.contains("liquid")) return 17;
    if (n.contains("ribbon") || n.contains("foil")) return 9; if (n.contains("wire")) return 10; if (n.contains("turning")) return 11;
    if (n.contains("shot")) return 12; if (n.contains("mossy")) return 13; if (n.contains("wool")) return 14; if (n.contains("sponge")) return 15;
    if (n.contains("powder") || n.contains("dust") || n.contains("flowers") || n.contains("amorphous")) return 1;
    if (n.contains("granule") || n.contains("filing")) return 3; if (n.contains("cube")) return 7; if (n.contains("flake")) return 5;
    if (n.contains("pellet")) return 4; if (n.contains("chip")) return 16;
    return 6;
  }
  private static Color shade(Color c, double f) {
    if (f >= 0) return new Color((int) (c.getRed() + (255 - c.getRed()) * f), (int) (c.getGreen() + (255 - c.getGreen()) * f), (int) (c.getBlue() + (255 - c.getBlue()) * f));
    f = -f; return new Color((int) (c.getRed() * (1 - f)), (int) (c.getGreen() * (1 - f)), (int) (c.getBlue() * (1 - f)));
  }
  /** Piece size on screen (design units) from the real size in cm. */
  private static double px(Pile p, double def) {
    double s = p.size;
    if (p.metal) return def;              /* metals store area per mmol, not size */
    return s > 0 ? Math.max(2.2, Math.min(13, s * 26)) : def;
  }
  private static void draw(Graphics2D g, Pile p, double cx, double base, double hw, double H, Random r) {
    Color c = p.color;
    switch (p.form) {
      case 1 -> hill(g, c, cx, base, hw, H, r);
      case 2 -> heap(g, p, cx, base, hw, H, r, px(p, 4), Solids::crystal);
      case 3 -> heap(g, p, cx, base, hw, H, r, px(p, 4.5), Solids::granule);
      case 4 -> heap(g, p, cx, base, hw, H, r, px(p, 7.5), Solids::pellet);
      case 5 -> heap(g, p, cx, base, hw, H, r, px(p, 5), Solids::flake);
      case 6, 16 -> heap(g, p, cx, base, hw, H, r, px(p, 9), Solids::lump);
      case 7 -> heap(g, p, cx, base, hw, H, r, px(p, 12), Solids::cube);
      case 8, 12 -> heap(g, p, cx, base, hw, H, r, px(p, 5), Solids::bead);
      case 9 -> sheet(g, c, cx, base, hw, H, r);
      case 10 -> wire(g, c, cx, base, hw, H, r);
      case 11 -> turnings(g, c, cx, base, hw, H, r);
      case 13 -> mossy(g, c, cx, base, hw, H, r);
      case 14 -> wool(g, c, cx, base, hw, H, r);
      case 15 -> sponge(g, c, cx, base, hw, H, r);
      case 17 -> pool(g, c, cx, base, hw, H);
      default -> hill(g, c, cx, base, hw, H, r);
    }
  }
  /* ---- powder: a small conical hill with a speckled surface ---- */
  private static void hill(Graphics2D g, Color c, double cx, double base, double hw, double H, Random r) {
    Path2D h = new Path2D.Double();
    h.moveTo(cx - hw, base + 1);
    h.curveTo(cx - hw * .55, base - H * .12, cx - hw * .28, base - H, cx, base - H);
    h.curveTo(cx + hw * .28, base - H, cx + hw * .55, base - H * .12, cx + hw, base + 1);
    h.closePath();
    g.setPaint(new GradientPaint((float) (cx - hw * .4), (float) (base - H), shade(c, .25), (float) (cx + hw * .5), (float) base, shade(c, -.25)));
    g.fill(h);
    Shape clip = g.getClip(); g.clip(h);
    for (int i = 0; i < 40; i++) { double x = cx + (r.nextDouble() * 2 - 1) * hw, y = base - r.nextDouble() * H;
      g.setColor(shade(c, r.nextBoolean() ? .4 : -.3)); g.fill(new Ellipse2D.Double(x, y, .9, .9)); }
    g.setClip(clip);
  }
  interface Piece { void draw(Graphics2D g, Color c, double x, double y, double s, Random r); }
  /* ---- discrete pieces stacked into a heap whose outline follows a mound ---- */
  private static void heap(Graphics2D g, Pile p, double cx, double base, double hw, double H, Random r, double s, Piece piece) {
    double vol = p.mg / 1000 / 2.2, each = Math.pow(Math.max(p.size, .02), 3);   /* cm³ of solid and of one piece */
    int n = (int) Math.max(1, Math.min(90, Math.round(p.size > 0 && !p.metal ? vol / each : p.mg / 60)));
    double hh = Math.max(s * .8, Math.min(H, s * Math.sqrt(n) * .9)), ww = Math.max(s, Math.min(hw, s * Math.sqrt(n) * 1.3));
    record P(double x, double y) {}
    List<P> pts = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      double u = r.nextDouble() * 2 - 1, env = hh * Math.max(0, 1 - u * u);
      pts.add(new P(cx + u * ww, base - s * .45 - r.nextDouble() * Math.max(0, env - s * .4)));
    }
    pts.sort(Comparator.comparingDouble(P::y));   /* back to front: pieces higher in the heap first */
    for (P q : pts) piece.draw(g, p.color, q.x, q.y, s * (.8 + .4 * r.nextDouble()), r);
  }
  private static void crystal(Graphics2D g, Color c, double x, double y, double s, Random r) {
    AffineTransform k = g.getTransform(); g.translate(x, y); g.rotate(r.nextDouble() * Math.PI);
    Path2D d = new Path2D.Double(); d.moveTo(-s * .5, 0); d.lineTo(-s * .2, -s * .5); d.lineTo(s * .5, -s * .35); d.lineTo(s * .45, s * .3); d.lineTo(-s * .15, s * .45); d.closePath();
    g.setColor(shade(c, -.12)); g.fill(d);
    Path2D f = new Path2D.Double(); f.moveTo(-s * .2, -s * .5); f.lineTo(s * .5, -s * .35); f.lineTo(s * .05, 0); f.closePath();
    g.setColor(shade(c, .45)); g.fill(f);
    g.setColor(shade(c, -.4)); g.setStroke(new BasicStroke(.5f)); g.draw(d);
    g.setTransform(k);
  }
  private static void granule(Graphics2D g, Color c, double x, double y, double s, Random r) {
    Path2D d = new Path2D.Double(); int k = 7;
    for (int i = 0; i <= k; i++) { double a = i * 2 * Math.PI / k, rr = s * .5 * (.75 + .3 * r.nextDouble()); double px = x + Math.cos(a) * rr, py = y + Math.sin(a) * rr * .8; if (i == 0) d.moveTo(px, py); else d.lineTo(px, py); }
    d.closePath(); g.setColor(shade(c, -.1)); g.fill(d);
    g.setColor(shade(c, .35)); g.fill(new Ellipse2D.Double(x - s * .25, y - s * .3, s * .3, s * .2));
  }
  private static void pellet(Graphics2D g, Color c, double x, double y, double s, Random r) {
    Ellipse2D e = new Ellipse2D.Double(x - s * .7, y - s * .38, s * 1.4, s * .76);
    g.setPaint(new GradientPaint((float) x, (float) (y - s * .4), shade(c, .35), (float) x, (float) (y + s * .4), shade(c, -.25))); g.fill(e);
    g.setColor(shade(c, -.35)); g.setStroke(new BasicStroke(.6f)); g.draw(e);
    g.setColor(new Color(255, 255, 255, 120)); g.fill(new Ellipse2D.Double(x - s * .35, y - s * .3, s * .45, s * .14));
  }
  private static void flake(Graphics2D g, Color c, double x, double y, double s, Random r) {
    AffineTransform k = g.getTransform(); g.translate(x, y); g.rotate((r.nextDouble() - .5) * 1.4);
    g.setColor(shade(c, .1)); g.fill(new Ellipse2D.Double(-s * .8, -s * .16, s * 1.6, s * .32));
    g.setColor(shade(c, -.3)); g.setStroke(new BasicStroke(.5f)); g.draw(new Ellipse2D.Double(-s * .8, -s * .16, s * 1.6, s * .32));
    g.setTransform(k);
  }
  private static void lump(Graphics2D g, Color c, double x, double y, double s, Random r) {
    Path2D d = new Path2D.Double(); int k = 5 + r.nextInt(2); double rot = r.nextDouble() * 6;
    for (int i = 0; i <= k; i++) { double a = rot + i * 2 * Math.PI / k, rr = s * .5 * (.65 + .45 * r.nextDouble()); double px = x + Math.cos(a) * rr, py = y + Math.sin(a) * rr * .75; if (i == 0) d.moveTo(px, py); else d.lineTo(px, py); }
    d.closePath(); g.setPaint(new GradientPaint((float) (x - s / 2), (float) (y - s / 2), shade(c, .25), (float) (x + s / 2), (float) (y + s / 2), shade(c, -.3))); g.fill(d);
    g.setColor(shade(c, -.45)); g.setStroke(new BasicStroke(.6f)); g.draw(d);
  }
  private static void cube(Graphics2D g, Color c, double x, double y, double s, Random r) {
    double h = s * .5;
    g.setColor(shade(c, -.08)); g.fill(new Rectangle2D.Double(x - h, y - h * .6, s, s * .8));
    Path2D top = new Path2D.Double(); top.moveTo(x - h, y - h * .6); top.lineTo(x - h + s * .25, y - h * 1.1); top.lineTo(x + h + s * .25, y - h * 1.1); top.lineTo(x + h, y - h * .6); top.closePath();
    g.setColor(shade(c, .3)); g.fill(top);
    Path2D side = new Path2D.Double(); side.moveTo(x + h, y - h * .6); side.lineTo(x + h + s * .25, y - h * 1.1); side.lineTo(x + h + s * .25, y + h * .3); side.lineTo(x + h, y + h * .8 - h * .6 + h * .6); side.closePath();
    g.setColor(shade(c, -.3)); g.fill(side);
    g.setColor(shade(c, -.45)); g.setStroke(new BasicStroke(.5f)); g.draw(new Rectangle2D.Double(x - h, y - h * .6, s, s * .8));
  }
  private static void bead(Graphics2D g, Color c, double x, double y, double s, Random r) {
    double rr = s * .5;
    g.setPaint(new RadialGradientPaint(new Point2D.Double(x - rr * .3, y - rr * .35), (float) (rr * 1.3), new float[]{0, 1}, new Color[]{shade(c, .55), shade(c, -.35)}));
    g.fill(new Ellipse2D.Double(x - rr, y - rr, 2 * rr, 2 * rr));
  }
  /* ---- metal forms ---- */
  private static void metalStroke(Graphics2D g, Color c, Shape sh, float w) {
    g.setStroke(new BasicStroke(w + 1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.setColor(shade(c, -.45)); g.draw(sh);
    g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.setColor(shade(c, .15)); g.draw(sh);
    g.setStroke(new BasicStroke(Math.max(.4f, w * .3f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.setColor(new Color(255, 255, 255, 110)); g.draw(sh);
  }
  private static void sheet(Graphics2D g, Color c, double cx, double base, double hw, double H, Random r) {
    int n = (int) Math.max(1, Math.min(4, Math.round(H / 8)));
    for (int k = 0; k < n; k++) {   /* crumpled strips of ribbon or foil lying on the bottom */
      Path2D s = new Path2D.Double(); double y0 = base - 3 - k * 4, x0 = cx - hw * (.9 - .1 * k);
      s.moveTo(x0, y0);
      for (int i = 1; i <= 6; i++) s.lineTo(x0 + i * hw * 1.8 / 6, y0 - (i % 2 == 0 ? 0 : 2 + 3 * r.nextDouble()) + r.nextDouble() * 1.5);
      metalStroke(g, c, s, 2.4f);
    }
  }
  private static void wire(Graphics2D g, Color c, double cx, double base, double hw, double H, Random r) {
    Path2D s = new Path2D.Double(); double rr = Math.max(4, Math.min(H * .5, hw * .45)); int turns = (int) Math.max(2, Math.min(7, hw / 5));
    for (int i = 0; i <= turns * 24; i++) { double a = i * 2 * Math.PI / 24, x = cx - hw * .75 + i * hw * 1.5 / (turns * 24) + Math.cos(a) * rr * .35, y = base - rr - Math.sin(a) * rr * .9;
      if (i == 0) s.moveTo(x, y); else s.lineTo(x, y); }
    metalStroke(g, c, s, 1.6f);
  }
  private static void turnings(Graphics2D g, Color c, double cx, double base, double hw, double H, Random r) {
    int n = (int) Math.max(2, Math.min(14, H / 2));
    for (int i = 0; i < n; i++) { double rr = 2.5 + 3 * r.nextDouble(), x = cx + (r.nextDouble() * 2 - 1) * hw * .8, y = base - rr - r.nextDouble() * Math.max(0, H * .6 - rr);
      metalStroke(g, c, new Arc2D.Double(x - rr, y - rr, 2 * rr, 2 * rr, r.nextDouble() * 360, 220 + r.nextDouble() * 100, Arc2D.OPEN), 1.3f); }
  }
  private static void mossy(Graphics2D g, Color c, double cx, double base, double hw, double H, Random r) {
    int n = (int) Math.max(1, Math.min(6, H / 5));
    for (int k = 0; k < n; k++) { Path2D s = new Path2D.Double(); double x0 = cx + (r.nextDouble() * 2 - 1) * hw * .6, y0 = base - 4 - r.nextDouble() * H * .5, w = 6 + 6 * r.nextDouble();
      s.moveTo(x0 - w, y0); for (int i = 1; i <= 8; i++) s.lineTo(x0 - w + i * w / 4, y0 + (r.nextDouble() * 2 - 1) * 3.5);
      metalStroke(g, c, s, 2f); }
  }
  private static void wool(Graphics2D g, Color c, double cx, double base, double hw, double H, Random r) {
    double rh = Math.max(5, Math.min(H, hw * .7)), rw = Math.max(8, hw * .85);
    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 70)); g.fill(new Ellipse2D.Double(cx - rw, base - rh * 1.6, rw * 2, rh * 1.6));
    g.setStroke(new BasicStroke(.5f));
    for (int i = 0; i < 46; i++) { double a = r.nextDouble() * 6.28, b = r.nextDouble() * 6.28;
      g.setColor(shade(c, r.nextDouble() * .6 - .3));
      g.draw(new QuadCurve2D.Double(cx + Math.cos(a) * rw * .9, base - rh * .8 + Math.sin(a) * rh * .7, cx + (r.nextDouble() * 2 - 1) * rw, base - rh * .8 + (r.nextDouble() * 2 - 1) * rh, cx + Math.cos(b) * rw * .9, base - rh * .8 + Math.sin(b) * rh * .7)); }
  }
  /* ---- an immiscible liquid (bromine, mercury) lying in a pool on the bottom ---- */
  private static void pool(Graphics2D g, Color c, double cx, double base, double hw, double H) {
    double h = Math.max(4, Math.min(18, H * .6)), w = Math.max(hw, 16);
    Path2D d = new Path2D.Double(); d.moveTo(cx - w, base + 2); d.curveTo(cx - w * .95, base - h * 1.3, cx + w * .95, base - h * 1.3, cx + w, base + 2); d.closePath();
    g.setPaint(new GradientPaint((float) cx, (float) (base - h), shade(c, .05), (float) cx, (float) base, shade(c, -.6))); g.fill(d);
    g.setColor(shade(c, -.7)); g.setStroke(new BasicStroke(.8f)); g.draw(d);
    g.setColor(new Color(255, 255, 255, 90)); g.setStroke(new BasicStroke(1f)); g.draw(new Arc2D.Double(cx - w * .7, base - h * .8, w * 1.2, h * .9, 60, 60, Arc2D.OPEN));
  }
  private static void sponge(Graphics2D g, Color c, double cx, double base, double hw, double H, Random r) {
    lump(g, c, cx, base - H * .4, Math.max(8, Math.min(hw * 1.6, H * 1.4)), r);
    g.setColor(shade(c, -.5));
    for (int i = 0; i < 12; i++) g.fill(new Ellipse2D.Double(cx + (r.nextDouble() * 2 - 1) * hw * .5, base - H * .4 + (r.nextDouble() * 2 - 1) * H * .3, 1.4, 1.1));
  }
}
