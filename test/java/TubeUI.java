import vitra.core.*;
import javax.swing.*;
import java.awt.*;
/* 0.2.0.0: withdrawing bubbler tubes and gas inlets from the receiving vessel; removing starter beakers. */
public class TubeUI {
  static vitra.ui.Workbench W;
  static JMenuItem findItem(MenuElement m, String prefix) {
    for (MenuElement e : m.getSubElements()) { if (e instanceof JMenuItem it && !(e instanceof JMenu) && it.getText().startsWith(prefix)) return it; JMenuItem r = findItem(e, prefix); if (r != null) return r; }
    return null;
  }
  static void click(char vessel, String prefix) throws Exception {
    SwingUtilities.invokeAndWait(() -> { try {
      var mm = vitra.ui.Workbench.class.getDeclaredMethod("vesselMenu", Vessel.class); mm.setAccessible(true);
      JPopupMenu m = (JPopupMenu) mm.invoke(W, W.session.lab.vessel(vessel));
      JMenuItem it = findItem(m, prefix); System.out.println("  [" + vessel + "] " + prefix + " -> " + (it == null ? "NOT FOUND" : "clicked"));
      if (it != null) it.doClick(0);
    } catch (Exception e) { throw new RuntimeException(e); } });
  }
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]}); Thread.sleep(2500);
    W = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> W.startProtocol(0)); Thread.sleep(400);
    SwingUtilities.invokeAndWait(() -> { Lab l = W.session.lab;
      Vessel B = l.vessel('B'), C = l.vessel('C'); Ops.connect(l, B, C, true); l.feeds.add(new Lab.GasFeed('A', "CO2", 50, true)); });
    System.out.println("start: lines " + W.session.lab.lines + " feed into liquid " + W.session.lab.feed('A').intoLiquid);
    click('C', "Withdraw the bubbler tube from B"); System.out.println("  lines " + W.session.lab.lines);
    click('C', "Dip the tube from B"); System.out.println("  lines " + W.session.lab.lines);
    click('C', "Pull out the tube from B"); System.out.println("  lines " + W.session.lab.lines);
    click('A', "Withdraw the gas inlet"); System.out.println("  feed into liquid " + W.session.lab.feed('A').intoLiquid);
    click('A', "Close the valve"); System.out.println("  feeds " + W.session.lab.feeds.size());
    SwingUtilities.invokeAndWait(() -> W.session.select(W.session.lab.vessel('A')));
    new Thread(() -> { try { Thread.sleep(700); SwingUtilities.invokeAndWait(() -> { for (Window x : Window.getWindows()) if (x.isVisible() && x instanceof JDialog d)
      for (JButton b : BathClicks.all(d.getContentPane(), JButton.class)) if (b.getText().startsWith("Discard")) { System.out.println("  confirm dialog: " + d.getTitle()); b.doClick(); } }); } catch (Exception e) {} }).start();
    click('A', "Remove from bench");
    Thread.sleep(1200);
    StringBuilder ids = new StringBuilder(); for (Vessel v : W.session.lab.b) ids.append(v.id);
    System.out.println("bench now: " + ids + " · last error " + W.session.lastError);
    System.exit(0);
  }
}
