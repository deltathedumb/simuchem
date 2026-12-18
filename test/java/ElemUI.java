import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
/* Opens the periodic table, picks elements, dispenses and captures screenshots. */
public class ElemUI {
  static void shot(Window w, String name) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      BufferedImage img = new BufferedImage(w.getWidth(), w.getHeight(), BufferedImage.TYPE_INT_RGB);
      Graphics2D g = img.createGraphics(); w.paint(g); g.dispose();
      try { javax.imageio.ImageIO.write(img, "png", new File("test/shots/" + name + ".png")); } catch (Exception e) { throw new RuntimeException(e); } });
  }
  static <T> T find(Class<T> c) { for (Window w : Window.getWindows()) if (c.isInstance(w) && w.isVisible()) return c.cast(w); return null; }
  static JDialog dialog(String title) { for (Window w : Window.getWindows()) if (w instanceof JDialog d && d.isVisible() && title.equals(d.getTitle())) return d; return null; }
  public static void main(String[] a) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { System.out.println("UNCAUGHT " + e); e.printStackTrace(System.out); });
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> w.startProtocol(0));
    Thread.sleep(600);
    SwingUtilities.invokeAndWait(() -> w.openInstrument("elements"));
    Thread.sleep(800);
    JDialog pt = dialog("Periodic table"); System.out.println("periodic table window: " + (pt != null) + (pt == null ? "" : " " + pt.getWidth() + "x" + pt.getHeight()));
    shot(pt, "e1-table-na");
    var sel = Class.forName("vitra.ui.PeriodicTable").getDeclaredMethod("select", Catalog.Element.class); sel.setAccessible(true);
    var disp = Class.forName("vitra.ui.PeriodicTable").getDeclaredMethod("dispense"); disp.setAccessible(true);
    for (String s : new String[]{"Ra", "Og", "U", "Au", "Na"}) { SwingUtilities.invokeAndWait(() -> { try { sel.invoke(pt, Sim.cat.element(s)); } catch (Exception e) { throw new RuntimeException(e); } }); Thread.sleep(300); shot(pt, "e2-" + s); }
    SwingUtilities.invokeAndWait(() -> { try { sel.invoke(pt, Sim.cat.element("Po")); disp.invoke(pt); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(1200); shot(pt, "e3-po-dispensed"); shot(w, "e4-bench-po");
    System.out.println("last error: " + w.session.lastError + " · rx " + w.session.lab.selected().rx);
    System.exit(0);
  }
}
