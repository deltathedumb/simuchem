import vitra.core.*;
import javax.swing.*;
/* 0.2.0.0: the new glassware on the bench. */
public class GlassUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab;
      l.b.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear();
      Vessel F = l.add("threeneck", 250, "A"), S = l.add("syringe", 100, "B"), D = l.add("drechsel", 250, "C"),
        R = l.add("florence", 250, "D"), K = l.add("crucible", 25, "E"), X = l.add("crystal", 250, "F");
      Ops.dose(l, F, "HCl", 80, 2, 25); Ops.close(l, F, 3, false); Ops.connect(l, F, D, true);
      Ops.dose(l, D, "water", 150, 0, 25); Ops.weigh(l, D, "CaHyd", 300); Ops.close(l, D, 3, false); Ops.connect(l, D, S, false);
      Ops.weigh(l, F, "Marble", 3000);
      Ops.dose(l, R, "CuSO4", 150, 0.5, 25); Ops.weigh(l, K, "NaCl", 2000); Ops.dose(l, X, "KNO3", 120, 1, 25);
      l.sel = 1;
    });
    for (int i = 0; i < 40; i++) { SwingUtilities.invokeAndWait(() -> Ops.timedRun(w.session.lab, 3, null, 1)); Thread.sleep(40); }
    Thread.sleep(1200);
    ElemUI.shot(w, "glass-bench");
    for (Vessel v : w.session.lab.b) System.out.printf("%s %s bubble %.3g P %.2f%n", v.id, v.glass().id(), v.bubble(), v.pHead());
    System.out.println("last error: " + w.session.lastError);
    System.exit(0);
  }
}
