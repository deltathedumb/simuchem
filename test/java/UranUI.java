import vitra.core.*;
import javax.swing.*;
/* 0.2.0.0: uranium on the bench (uranyl, U(IV), diuranates, studtite, carbonate) and in the periodic table. */
public class UranUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab;
      l.b.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear();
      Vessel A = l.add("beaker", 100, "uranyl"), B = l.add("beaker", 100, "U(IV)"), C = l.add("beaker", 100, "+NaOH"), D = l.add("beaker", 100, "+NH3"),
        E = l.add("beaker", 100, "+H2O2"), F = l.add("beaker", 100, "+Na2CO3");
      for (Vessel v : new Vessel[]{A, C, D, E, F}) { Ops.dose(l, v, "water", 50, 0, 25); Ops.element(l, v, 92, 1, 1.5); }
      Ops.dose(l, B, "HCl", 50, 1, 25); Ops.element(l, B, 92, 1, 1.5); Ops.weigh(l, B, "mZn", 3000);
      Ops.dose(l, C, "NaOH", 10, 1, 25); Ops.dose(l, D, "NH3", 10, 2, 25); Ops.dose(l, E, "H2O2", 2, 3, 25); Ops.dose(l, F, "Na2CO3", 15, 1, 25);
      for (int i = 0; i < 360; i++) Ops.timedRun(l, 10, null, 1);
      l.sel = 1;
    });
    Thread.sleep(1500);
    ElemUI.shot(w, "uranium-bench");
    SwingUtilities.invokeAndWait(() -> w.openInstrument("elements")); Thread.sleep(800);
    JDialog pt = ElemUI.dialog("Periodic table");
    var sel = Class.forName("vitra.ui.PeriodicTable").getDeclaredMethod("select", Catalog.Element.class); sel.setAccessible(true);
    SwingUtilities.invokeAndWait(() -> { try { sel.invoke(pt, Sim.cat.element("U")); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(600); ElemUI.shot(pt, "uranium-table");
    for (Vessel v : w.session.lab.b) System.out.printf("%s pH %.2f%n", v.name, v.read().pH());
    System.out.println("last error: " + w.session.lastError);
    System.exit(0);
  }
}
