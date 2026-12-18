import vitra.core.*;
import javax.swing.*;
/* 0.2.0.0: bubbling, boiling, stoppers and delivery tubes on the bench. */
public class GasUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab;
      l.b.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear();
      Vessel A = l.add("beaker", 250, "A"), B = l.add("flask", 250, "B"), C = l.add("beaker", 250, "C"), D = l.add("beaker", 250, "D"), E = l.add("tube", 50, "E");
      Ops.dose(l, A, "water", 100, 0, 25); Ops.weigh(l, A, "H3Cit", 10000); Ops.weigh(l, A, "NaHCO3", 13120);
      Ops.dose(l, B, "HCl", 60, 2, 25); Ops.dose(l, C, "water", 120, 0, 25); Ops.weigh(l, C, "CaHyd", 400);
      Ops.connect(l, B, C, true); Ops.weigh(l, B, "Marble", 4000);
      Ops.dose(l, D, "water", 120, 0, 90); D.set("heater", 500);
      Ops.dose(l, E, "NaOH", 30, 1, 25); l.feeds.add(new Lab.GasFeed(E.id, "CO2", 40, true));
      l.sel = 0;
    });
    for (int i = 0; i < 20; i++) { SwingUtilities.invokeAndWait(() -> Ops.timedRun(w.session.lab, 1, null, 1)); Thread.sleep(60); }
    Thread.sleep(1200);
    ElemUI.shot(w, "gas-bench");
    for (Vessel v : w.session.lab.b) System.out.printf("%s T %.1f bubble %.3g steam %.3g closure %d P %.2f%n", v.id, v.t(), v.bubble(), v.steam(), v.closure(), v.pHead());
    System.out.println("last error: " + w.session.lastError);
    System.exit(0);
  }
}
