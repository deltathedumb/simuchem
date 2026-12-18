import vitra.core.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
/* 0.2.0.0: vessels in other materials. */
public class VesUI {
  public static void main(String[] a) throws Exception {
    Sim.boot(Path.of(a[0]), false);
    Lab l = new Lab();
    String[][] t = {{"beaker_pp", "250"}, {"beaker_ptfe", "100"}, {"beaker_quartz", "100"}, {"beaker_steel", "500"}, {"bottle", "500"}, {"bottle_hdpe", "500"},
      {"crucible", "25"}, {"crucible_pt", "20"}, {"crucible_ni", "30"}, {"crucible_al", "25"}, {"boat", "5"}, {"watch", "10"}, {"petri", "60"}, {"beaker", "250"}};
    for (String[] x : t) { Vessel v = l.add(x[0], Double.parseDouble(x[1]), x[0]); double cap = v.cap();
      if (x[0].startsWith("crucible") || x[0].equals("boat") || x[0].equals("watch")) Ops.weigh(l, v, "CuSO4", 800, 5, 1, .1, 2); else { Ops.dose(l, v, "water", cap * .5, 0, 25); Ops.dose(l, v, "CuSO4", cap * .1, 1, 25); } }
    int cols = 7, W = 170, H = 220;
    BufferedImage img = new BufferedImage(cols * W, 2 * (H + 20), BufferedImage.TYPE_INT_RGB);
    Graphics2D g = img.createGraphics(); g.setColor(new Color(0x10171e)); g.fillRect(0, 0, img.getWidth(), img.getHeight());
    for (int i = 0; i < l.b.size(); i++) { Vessel v = l.b.get(i); int x = (i % cols) * W, y = (i / cols) * (H + 20);
      vitra.ui.VesselArt.paint(g, v, x + 5, y + 5, W - 10, H - 10, false, 0, true);
      g.setColor(Color.WHITE); g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11)); g.drawString(v.glass().name(), x + 6, y + H + 12); }
    javax.imageio.ImageIO.write(img, "png", Path.of("test/shots/vessels.png").toFile());
    System.exit(0);
  }
}
