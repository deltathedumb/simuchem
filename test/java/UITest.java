import vitra.core.*;
import vitra.ui.InspectorPanel;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
public class UITest {
  static void Dialogs_sources(vitra.ui.Workbench w) {
    new Thread(() -> { try { Thread.sleep(900); for (Window x : Window.getWindows()) if (x instanceof JDialog j && x.isVisible() && "Data sources".equals(j.getTitle())) { shot(j, "07-sources"); SwingUtilities.invokeLater(j::dispose); } } catch (Exception e) { e.printStackTrace(); } }).start();
    try { var m = Class.forName("vitra.ui.Dialogs").getDeclaredMethod("sources", vitra.ui.Workbench.class); m.setAccessible(true); m.invoke(null, w); } catch (Exception e) { e.printStackTrace(); }
  }
  static void shot(Window w, String name) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      BufferedImage img = new BufferedImage(w.getWidth(), w.getHeight(), BufferedImage.TYPE_INT_RGB);
      Graphics2D g = img.createGraphics(); w.paint(g); g.dispose();
      try { javax.imageio.ImageIO.write(img, "png", new File("test/shots/" + name + ".png")); } catch (Exception e) { throw new RuntimeException(e); }
    });
  }
  static <T> T find(Class<T> c) { for (Window w : Window.getWindows()) if (c.isInstance(w) && w.isVisible()) return c.cast(w); return null; }
  public static void main(String[] a) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { System.out.println("UNCAUGHT " + e); e.printStackTrace(System.out); });
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = find(vitra.ui.Workbench.class);
    System.out.println("window: " + (w != null) + " " + (w == null ? "" : w.getTitle()));
    SwingUtilities.invokeAndWait(() -> w.startProtocol(0));
    Thread.sleep(800); shot(w, "01-open-bench");
    SwingUtilities.invokeAndWait(() -> { var l = w.session.lab; w.session.select(l.b.get(0)); l.stock = "NaOH"; l.meter = "dispenser"; l.amount = 20; l.M = .1; });
    Thread.sleep(300);
    var sr = w.getClass().getDeclaredField("stockroom"); sr.setAccessible(true);
    var stock = (vitra.ui.StockroomPanel) sr.get(w);
    SwingUtilities.invokeAndWait(() -> stock.dispenseInto('A'));
    Thread.sleep(800); shot(w, "02-after-naoh");
    System.out.println("log: " + w.session.lab.log.get(w.session.lab.log.size() - 1).msg());
    String[] ids = {"transfer","pipette","weigh","flask","titrate","manual","cal","rig","filter","spin","stir","bath","lamp","distill","air","cake","extract","time","analysis","optics","probe","conduct","cell","polar","lc","cup","rx","graph","solvent"};
    for (String id : ids) {
      SwingUtilities.invokeAndWait(() -> w.openInstrument(id));
      Thread.sleep(250);
      JDialog d = null; for (Window x : Window.getWindows()) if (x instanceof JDialog j && x.isVisible() && j.getOwner() == w) d = j;
      if (d == null) { System.out.println("no window for " + id); continue; }
      shot(d, "i-" + id);
      final JDialog dd = d; SwingUtilities.invokeAndWait(dd::dispose);
    }
    /* Reopen after closing with the window's close button (regression: it used to stay hidden). */
    for (int round = 0; round < 2; round++) {
      SwingUtilities.invokeAndWait(() -> w.openInstrument("bath")); Thread.sleep(300);
      JDialog bd = null; for (Window x : Window.getWindows()) if (x instanceof JDialog j && x.isVisible() && j.getOwner() == w) bd = j;
      System.out.println("bath window round " + round + ": " + (bd != null ? "visible" : "MISSING"));
      if (bd != null) { final JDialog fd = bd; SwingUtilities.invokeAndWait(() -> fd.dispatchEvent(new java.awt.event.WindowEvent(fd, java.awt.event.WindowEvent.WINDOW_CLOSING))); Thread.sleep(200); }
    }
    /* Attach a bath and stirrer, then remove them from the inspector. */
    SwingUtilities.invokeAndWait(() -> w.startProtocol(0));
    SwingUtilities.invokeAndWait(() -> { Vessel v = w.session.lab.b.get(0); w.session.apply(() -> { v.set("target", 50); v.set("rpm", 400); return "attached"; }); });
    Thread.sleep(600); shot(w, "05-equipment");
    SwingUtilities.invokeAndWait(() -> InspectorPanel.removeAll(w, w.session.lab.b.get(0)));
    Thread.sleep(400);
    System.out.println("after remove: target " + w.session.lab.b.get(0).target() + " rpm " + w.session.lab.b.get(0).rpm());
    /* A precipitation in progress. */
    SwingUtilities.invokeAndWait(() -> { var l = w.session.lab; Vessel v = l.b.get(0);
      w.session.apply(() -> { Ops.dose(l, v, "water", 50, 0, 25); Ops.dose(l, v, "BaCl2", 25, .01, 25); Ops.dose(l, v, "Na2SO4", 25, .01, 25); Ops.weigh(l, v, "Marble", 2000); Ops.dose(l, v, "HCl", 20, 2, 25); return "mixed"; }); });
    Thread.sleep(1500); shot(w, "06-in-progress");
    SwingUtilities.invokeAndWait(() -> Dialogs_sources(w));
    SwingUtilities.invokeAndWait(() -> w.startProtocol(Protocols.index("Zinc meets acid")));
    SwingUtilities.invokeAndWait(() -> { w.session.lab.amount = 400; stock.dispenseInto('A'); });
    Thread.sleep(1500); shot(w, "03-zinc");
    SwingUtilities.invokeAndWait(() -> w.startProtocol(Protocols.index("Iodometric titration")));
    Thread.sleep(600); shot(w, "04-iodine");
    System.out.println("done");
    System.exit(0);
  }
}
