import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
public class CounterUI {
  static void shot(Window w, String name) throws Exception {
    SwingUtilities.invokeAndWait(() -> { BufferedImage img = new BufferedImage(w.getWidth(), w.getHeight(), BufferedImage.TYPE_INT_RGB);
      Graphics2D g = img.createGraphics(); w.paint(g); g.dispose();
      try { javax.imageio.ImageIO.write(img, "png", new File("test/shots/" + name + ".png")); } catch (Exception e) { throw new RuntimeException(e); } });
  }
  public static void main(String[] a) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { System.out.println("UNCAUGHT " + e); e.printStackTrace(System.out); });
    vitra.App.main(new String[]{"--sim", a[0]}); Thread.sleep(2500);
    vitra.ui.Workbench w = null; for (Window x : Window.getWindows()) if (x instanceof vitra.ui.Workbench wb) w = wb;
    final vitra.ui.Workbench W = w;
    SwingUtilities.invokeAndWait(() -> W.startProtocol(1)); Thread.sleep(400);
    SwingUtilities.invokeAndWait(() -> { Lab l = W.session.lab; Vessel v = l.b.get(0);
      Ops.dose(l, v, "water", 50, 0, 25); Ops.element(l, v, 92, 0, 10.0 / 502.13 * 1000);   /* 10 g uranyl nitrate */
      for (int i = 0; i < 120; i++) Ops.timedRun(l, 86400, null, 1); });
    SwingUtilities.invokeAndWait(() -> W.openInstrument("counter")); Thread.sleep(800);
    JDialog d = null; for (Window x : Window.getWindows()) if (x instanceof JDialog dd && dd.isVisible() && "Radiation counter".equals(dd.getTitle())) d = dd;
    System.out.println("counter window " + (d != null));
    var m = Class.forName("vitra.ui.RadiationCounter").getDeclaredMethod("doCount"); m.setAccessible(true);
    final JDialog D = d;
    SwingUtilities.invokeAndWait(() -> { try { m.invoke(D); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(500); shot(d, "counter-gm");
    var f = Class.forName("vitra.ui.RadiationCounter").getDeclaredField("detector"); f.setAccessible(true);
    SwingUtilities.invokeAndWait(() -> { try { ((JComboBox<?>) f.get(D)).setSelectedIndex(1); m.invoke(D); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(500); shot(d, "counter-lsc");
    System.exit(0);
  }
}
