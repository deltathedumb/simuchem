import vitra.core.*;
import javax.swing.*;
import java.awt.*;
/* 0.1.4.0: superheavy delivery in the periodic table (collection and online beam) and the decay-event detector. */
public class SuperUI {
  public static void main(String[] a) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { System.out.println("UNCAUGHT " + e); e.printStackTrace(System.out); });
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> w.startProtocol(0));
    Thread.sleep(600);
    SwingUtilities.invokeAndWait(() -> w.openInstrument("elements"));
    Thread.sleep(800);
    JDialog pt = ElemUI.dialog("Periodic table");
    var cls = Class.forName("vitra.ui.PeriodicTable");
    var sel = cls.getDeclaredMethod("select", Catalog.Element.class); sel.setAccessible(true);
    var disp = cls.getDeclaredMethod("dispense"); disp.setAccessible(true);
    var formF = cls.getDeclaredField("form"); formF.setAccessible(true); var amtF = cls.getDeclaredField("amount"); amtF.setAccessible(true);
    var limF = cls.getDeclaredField("limit"); limF.setAccessible(true); var resF = cls.getDeclaredField("result"); resF.setAccessible(true);
    for (String s : new String[]{"Og", "Sg"}) { SwingUtilities.invokeAndWait(() -> { try { sel.invoke(pt, Sim.cat.element(s)); } catch (Exception e) { throw new RuntimeException(e); } });
      Thread.sleep(300); ElemUI.shot(pt, "s1-" + s); System.out.println(s + " planner: " + ((JLabel) limF.get(pt)).getText().replaceAll("<[^>]+>", "")); }
    SwingUtilities.invokeAndWait(() -> { try { sel.invoke(pt, Sim.cat.element("Rf")); ((JComboBox<?>) formF.get(pt)).setSelectedIndex(1); ((JTextField) amtF.get(pt)).setText("0.5"); disp.invoke(pt); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(300); System.out.println("Rf online: " + ((JLabel) resF.get(pt)).getText().replaceAll("<[^>]+>", "") + " · beams " + w.session.lab.beams.size());
    ElemUI.shot(pt, "s2-rf-online");
    SwingUtilities.invokeAndWait(() -> w.openInstrument("events"));
    Thread.sleep(500);
    for (int i = 0; i < 600; i++) { SwingUtilities.invokeAndWait(() -> { Ops.timedRun(w.session.lab, 1, null, 1); }); if (i % 20 == 0) Thread.sleep(60); }
    Thread.sleep(800);
    JDialog ev = ElemUI.dialog("Decay-event detector"); System.out.println("event window: " + (ev != null));
    if (ev != null) ElemUI.shot(ev, "s3-events");
    ElemUI.shot(w, "s4-bench");
    System.out.println("last error: " + w.session.lastError);
    System.exit(0);
  }
}
