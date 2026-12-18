import vitra.core.*;
import javax.swing.*;
import java.awt.*;
public class BathTest {
  public static void main(String[] a) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { System.out.println("UNCAUGHT " + e); e.printStackTrace(System.out); });
    vitra.App.main(new String[]{"--sim", a[0]}); Thread.sleep(2500);
    vitra.ui.Workbench w = null; for (Window x : Window.getWindows()) if (x instanceof vitra.ui.Workbench wb) w = wb;
    final vitra.ui.Workbench W = w;
    SwingUtilities.invokeAndWait(() -> W.startProtocol(0)); Thread.sleep(500);
    for (int round = 0; round < 3; round++) {
      SwingUtilities.invokeAndWait(() -> W.openInstrument("bath")); Thread.sleep(400);
      JDialog d = null; for (Window x : Window.getWindows()) if (x instanceof JDialog j && x.isVisible() && j.getOwner() == W) d = j;
      final JDialog D = d;
      final double target = 40 + 10 * round; final int R = round;
      long t0 = System.nanoTime();
      SwingUtilities.invokeAndWait(() -> {
        try {
          Class<?> fw = Class.forName("vitra.ui.Instruments$FormWindow");
          java.lang.reflect.Field ff = fw.getDeclaredField("form"); ff.setAccessible(true);
          Object form = ff.get(D);
          ((vitra.ui.Form) form).set("target", target);
          var ex = fw.getDeclaredMethod("execute"); ex.setAccessible(true); ex.invoke(D);
          java.lang.reflect.Field rf = fw.getDeclaredField("result"); rf.setAccessible(true);
          System.out.println("round " + R + " result: " + ((JLabel) rf.get(D)).getText().replaceAll("<[^>]+>", ""));
        } catch (Exception e) { e.printStackTrace(System.out); }
      });
      Vessel v = W.session.lab.selected();
      System.out.printf("  took %.2f s; target=%s T=%.2f; status=%s%n", (System.nanoTime() - t0) / 1e9, v.target(), v.t(), statusText(W));
      Thread.sleep(1500);
      System.out.printf("  after 1.5 s live: T=%.2f target=%s%n", v.t(), W.session.lab.selected().target());
      if (round == 1) SwingUtilities.invokeAndWait(() -> D.dispatchEvent(new java.awt.event.WindowEvent(D, java.awt.event.WindowEvent.WINDOW_CLOSING)));
    }
    System.exit(0);
  }
  static String statusText(vitra.ui.Workbench w) { return ""; }
  static void setField(Component c, String name, String val) {
    if (c instanceof JTextField f && name.equals(f.getName())) f.setText(val);
    if (c instanceof Container k) for (Component x : k.getComponents()) setField(x, name, val);
  }
}
