import vitra.core.*;
import javax.swing.*;
/* Replays "uranium trioxide, then water, then uranium dioxide" through the stockroom panel on the live clock. */
public class UoxUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    var f = vitra.ui.Workbench.class.getDeclaredField("stockroom"); f.setAccessible(true); var sp = (vitra.ui.StockroomPanel) f.get(w);
    var upd = vitra.ui.StockroomPanel.class.getDeclaredMethod("updateCard"); upd.setAccessible(true);
    double mg = a.length > 1 ? Double.parseDouble(a[1]) : 100;
    String[][] steps = {{"cpd:UO3", String.valueOf(mg)}, {"water", "50"}, {"cpd:UO2s", String.valueOf(mg)}};
    SwingUtilities.invokeAndWait(() -> { var l = w.session.lab; l.b.clear(); l.jobs.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear(); l.add("beaker", 250, "A"); l.sel = 0; });
    for (String[] s : steps) {
      SwingUtilities.invokeAndWait(() -> {
        sp.choose(s[0]); var l = w.session.lab; l.amount = Double.parseDouble(s[1]); try { upd.invoke(sp); } catch (Exception e) { throw new RuntimeException(e); }
        w.session.lastError = null; sp.dispense();
        System.out.println("dispense " + s[0] + " " + s[1] + " (meter " + l.meter + ") -> error: " + w.session.lastError);
      });
      for (int k = 0; k < 60; k++) { Thread.sleep(500); boolean[] idle = {false}; String[] err = {null};
        SwingUtilities.invokeAndWait(() -> { idle[0] = w.session.lab.jobs.isEmpty(); err[0] = w.session.lastError; });
        if (err[0] != null) { System.out.println("  error while running: " + err[0]); break; }
        if (idle[0]) break; }
    }
    Thread.sleep(3000);
    Vessel A = w.session.lab.b.get(0); System.out.printf("A: v %.1f mL pH %.2f T %.2f · last error %s%n", A.v(), A.read().pH(), A.t(), w.session.lastError);
    ElemUI.shot(w, "uox-bench");
    System.exit(0);
  }
}
