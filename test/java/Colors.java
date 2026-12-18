import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
/* Puts coloured element solutions on the bench and captures it. */
public class Colors {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]}); Thread.sleep(2500);
    vitra.ui.Workbench w = null; for (Window x : Window.getWindows()) if (x instanceof vitra.ui.Workbench wb) w = wb;
    final vitra.ui.Workbench W = w;
    SwingUtilities.invokeAndWait(() -> W.startProtocol(1)); Thread.sleep(500);
    Object[][] set = {{60, 1, 2.0}, {59, 1, 2.0}, {68, 1, 2.0}, {77, 1, 0.05}, {79, 1, 0.2}, {92, 0, 1.0}, {35, 0, 0.3}, {46, 1, 0.2}};
    SwingUtilities.invokeAndWait(() -> {
      Lab l = W.session.lab;
      for (Object[] s : set) {
        Vessel v = l.add("beaker", 100, "x"); Ops.dose(l, v, "HCl", 50, .1, 25);
        Ops.element(l, v, (Integer) s[0], (Integer) s[1], (Double) s[2]);
      }
      W.repaint();
    });
    Thread.sleep(1500);
    SwingUtilities.invokeAndWait(() -> {
      BufferedImage img = new BufferedImage(W.getWidth(), W.getHeight(), BufferedImage.TYPE_INT_RGB);
      Graphics2D g = img.createGraphics(); W.paint(g); g.dispose();
      try { javax.imageio.ImageIO.write(img, "png", new File("test/shots/colors.png")); } catch (Exception e) { throw new RuntimeException(e); } });
    System.exit(0);
  }
}
