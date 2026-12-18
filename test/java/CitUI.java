import vitra.core.*;
import javax.swing.*;
/* Replays "50 mL water, 6 mL citric acid, 6 mL baking soda" through the stockroom panel on a fresh bench. */
public class CitUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    var f = vitra.ui.Workbench.class.getDeclaredField("stockroom"); f.setAccessible(true); var sp = (vitra.ui.StockroomPanel) f.get(w);
    var upd = vitra.ui.StockroomPanel.class.getDeclaredMethod("updateCard"); upd.setAccessible(true);
    for (Vessel v : w.session.lab.b) System.out.println("vessel " + v.id + " " + v.glass().name() + " " + v.cap() + " mL");
    String[][] steps = {{"water", "50"}, {"H3Cit", "6"}, {"NaHCO3", "6"}};
    SwingUtilities.invokeAndWait(() -> { var l = w.session.lab; l.b.clear(); l.jobs.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear(); l.add("beaker", 250, "A"); l.sel = 0; });
    for (String[] s : steps) {
      SwingUtilities.invokeAndWait(() -> {
        sp.choose(s[0]); var l = w.session.lab; l.amount = Double.parseDouble(s[1]); try { upd.invoke(sp); } catch (Exception e) { throw new RuntimeException(e); }
        System.out.println("choose " + s[0] + ": meter " + l.meter + " amount " + l.amount + " M " + l.M);
        w.session.lastError = null; sp.dispense();
        System.out.println("  -> error: " + w.session.lastError + " | log: " + (w.session.lab.log.isEmpty() ? "" : w.session.lab.log.get(w.session.lab.log.size() - 1).msg()));
      });
      Thread.sleep(400);
      SwingUtilities.invokeAndWait(() -> { var l = w.session.lab; System.out.println("  jobs now: " + l.jobs.size() + (l.jobs.isEmpty() ? "" : " · " + l.jobs.get(0).label() + " " + Math.round(100 * l.jobs.get(0).fraction()) + " %") + " · A " + Fmt.num(l.b.get(0).v()) + " mL"); });
    }
    ElemUI.shot(w, "cit-adding");
    for (int k = 0; k < 30; k++) { Thread.sleep(500); boolean[] idle = {false}; SwingUtilities.invokeAndWait(() -> idle[0] = w.session.lab.jobs.isEmpty()); if (idle[0]) break; }
    Thread.sleep(1000);
    Vessel A = w.session.lab.b.get(0); System.out.printf("A: v %.1f mL pH %.2f T %.2f%n", A.v(), A.read().pH(), A.t());
    ElemUI.shot(w, "cit-bench");
    System.exit(0);
  }
}
