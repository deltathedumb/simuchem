import vitra.core.*;
import javax.swing.*;
import java.awt.*;
/* 0.2.0.0: units, solid methods, recovery buttons. */
public class RecUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]}); Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    var f = vitra.ui.Workbench.class.getDeclaredField("stockroom"); f.setAccessible(true); var sp = (vitra.ui.StockroomPanel) f.get(w);
    var upd = vitra.ui.StockroomPanel.class.getDeclaredMethod("updateCard"); upd.setAccessible(true);
    SwingUtilities.invokeAndWait(() -> { var l = w.session.lab; l.b.clear(); l.jobs.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear(); l.add("beaker", 250, "A"); l.add("beaker", 100, "dry"); l.sel = 0; });
    /* 1. water 500 mL into a 250 mL beaker: recovery buttons */
    SwingUtilities.invokeAndWait(() -> { sp.choose("water"); var l = w.session.lab; l.meter = "dispenser"; l.amount = 500; try { upd.invoke(sp); } catch (Exception e) { throw new RuntimeException(e); } sp.dispense(); });
    Thread.sleep(700); ElemUI.shot(w, "rec-toast");
    JButton use = null; for (Component c : allButtons(w.getLayeredPane())) if (c instanceof JButton b && b.isShowing() && b.getText().startsWith("Use a new")) use = b;
    System.out.println("recovery button: " + (use == null ? "none" : use.getText()));
    if (use != null) { JButton u = use; SwingUtilities.invokeAndWait(u::doClick); }
    for (int i = 0; i < 40; i++) { Thread.sleep(500); boolean[] idle = {false}; SwingUtilities.invokeAndWait(() -> idle[0] = w.session.lab.jobs.isEmpty()); if (idle[0]) break; }
    SwingUtilities.invokeAndWait(() -> { for (Vessel v : w.session.lab.b) System.out.printf("  %c %s %.0f mL: %.1f mL%n", v.id, v.glass().id(), v.cap(), v.v()); });
    /* 2. salt by spatula into the dry beaker, units in g and K */
    SwingUtilities.invokeAndWait(() -> { var l = w.session.lab; l.sel = 1; sp.choose("NaCl"); l.meter = "spatula"; l.amount = 500; try { upd.invoke(sp); } catch (Exception e) { throw new RuntimeException(e); } sp.dispense(); });
    for (int i = 0; i < 20; i++) { Thread.sleep(400); boolean[] idle = {false}; SwingUtilities.invokeAndWait(() -> idle[0] = w.session.lab.jobs.isEmpty()); if (idle[0]) break; }
    SwingUtilities.invokeAndWait(() -> { Units.setShown(Units.Q.MASS, "g"); Units.setShown(Units.Q.TEMP, "K"); try { upd.invoke(sp); } catch (Exception e) { throw new RuntimeException(e); } w.session.fire(false); });
    Thread.sleep(800); ElemUI.shot(w, "rec-units");
    SwingUtilities.invokeAndWait(() -> { Vessel d = w.session.lab.b.get(1); System.out.printf("dry beaker: v %.2f mL, solids %.1f mg, T %.2f; last error %s%n", d.v(), d.totalMass(), d.t(), w.session.lastError); });
    new Thread(() -> { try { SwingUtilities.invokeAndWait(() -> { try { var m = vitra.ui.Workbench.class.getDeclaredMethod("unitsDialog"); m.setAccessible(true); m.invoke(w); } catch (Exception e) {} }); } catch (Exception e) {} }).start();
    Thread.sleep(1200); JDialog d = ElemUI.dialog("Units"); if (d != null) ElemUI.shot(d, "rec-unitsdialog");
    SwingUtilities.invokeAndWait(() -> { Units.reset(); });
    System.exit(0);
  }
  static java.util.List<Component> allButtons(Container c) { java.util.List<Component> o = new java.util.ArrayList<>(); for (Component x : c.getComponents()) { o.add(x); if (x instanceof Container cc) o.addAll(allButtons(cc)); } return o; }
}
