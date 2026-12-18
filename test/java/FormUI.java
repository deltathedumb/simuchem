import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
/* 0.2.0.0: solids drawn by form, metal forms reacting at different rates, the Solids/Liquids/Gases shelves. */
public class FormUI {
  static int F(String n) { return Catalog.form(n); }
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--include", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab;
      l.b.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear(); l.jobs.clear();
      String[][] spec = {{"NaCl", "1500", "0.003", "powder"}, {"NaOH", "2000", "0.6", "pellets"}, {"CuSO4", "3000", "0.6", "crystals"}, {"Suc", "8000", "1.2", "cubes"},
        {"mZn", "3000", "0.3", "granules"}, {"mMg", "300", "0.02", "sheet"}, {"mCu", "2000", "0.1", "wire"}, {"mFe", "800", "0.005", "wool"},
        {"mCu", "1500", "0.05", "turnings"}, {"mZn", "1500", "0.05", "mossy"}, {"KNO3", "2500", "0.2", "beads"}, {"Bz", "1500", "0.1", "flakes"}};
      for (String[] s : spec) { Vessel v = l.add("beaker", 100, s[0] + " " + s[3]);
        Ops.weigh(l, v, s[0], Double.parseDouble(s[1]), 0, 1, Double.parseDouble(s[2]), F(s[3])); }
      Vessel p = l.add("beaker", 100, "AgCl precipitate"); Ops.dose(l, p, "AgNO3", 40, .5, 25); Ops.dose(l, p, "NaCl", 40, .5, 25);
      Vessel br = l.add("beaker", 100, "Bromine"); Ops.dose(l, br, "water", 50, 0, 25); Ops.weigh(l, br, "el:Br", 3102.8);
    });
    Thread.sleep(800);
    /* render every vessel */
    var vs = w.session.lab.b; int cols = 7, W = 180, Hh = 230;
    BufferedImage img = new BufferedImage(cols * W, ((vs.size() + cols - 1) / cols) * (Hh + 20), BufferedImage.TYPE_INT_RGB);
    Graphics2D g = img.createGraphics(); g.setColor(new Color(0x10171e)); g.fillRect(0, 0, img.getWidth(), img.getHeight());
    for (int i = 0; i < vs.size(); i++) { Vessel v = vs.get(i); int x = (i % cols) * W, y = (i / cols) * (Hh + 20);
      vitra.ui.VesselArt.paint(g, v, x + 5, y + 5, W - 10, Hh - 10, false, 0, true);
      g.setColor(Color.WHITE); g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11)); g.drawString(v.name, x + 8, y + Hh + 12); }
    javax.imageio.ImageIO.write(img, "png", Path.of("test/shots/forms.png").toFile());
    /* rates: zinc dust vs granules in 1 M HCl, 2 min */
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab; l.b.clear(); l.jobs.clear();
      String[][] z = {{"0.0008", "powder"}, {"0.05", "mossy"}, {"0.3", "granules"}};
      for (String[] s : z) { Vessel v = l.add("beaker", 250, "Zn " + s[1]); Ops.dose(l, v, "HCl", 100, 1, 25); Ops.weigh(l, v, "mZn", 650, 0, 1, Double.parseDouble(s[0]), F(s[1])); }
      Vessel n1 = l.add("beaker", 250, "NaCl fine"), n2 = l.add("beaker", 250, "NaCl rock");
      Ops.dose(l, n1, "water", 100, 0, 25); Ops.dose(l, n2, "water", 100, 0, 25);
      Ops.weigh(l, n1, "NaCl", 5000, 0, 1, .003, F("powder")); Ops.weigh(l, n2, "NaCl", 5000, 0, 1, .5, F("lumps"));
      Ops.timedRun(l, 120, null, 1);
      int zn = -1; for (var m : Sim.cat.metals) if (m.id().equals("Zn")) zn = m.index();
      for (Vessel v : l.b) System.out.printf("%-12s Zn left %.3f mmol   solid mass %.1f mg%n", v.name, zn >= 0 ? v.el(zn) : 0, v.read().mass());
    });
    /* shelves */
    for (var r : Sim.cat.reagents) if (r.id().equals("el:Br") || r.id().equals("el:Hg") || r.id().equals("HCl") || r.id().equals("H2SO4") || r.id().equals("NaOH"))
      System.out.println(r.id() + " shelf " + Sim.cat.state(r) + " bottles " + Sim.cat.bottles(r).stream().map(b -> b.kind() + ":" + b.label()).toList());
    System.out.println("cylinders " + Sim.cat.cylinders.size() + "; last error: " + w.session.lastError);
    System.exit(0);
  }
}
