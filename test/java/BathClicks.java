import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
public class BathClicks {
  static vitra.ui.Workbench W;
  static JDialog bath() { for (Window x : Window.getWindows()) if (x instanceof JDialog j && x.isVisible() && j.getOwner() == W && j.getTitle().equals("Circulating bath")) return j; return null; }
  static <T extends Component> java.util.List<T> all(Container c, Class<T> k) { java.util.List<T> o = new ArrayList<>(); for (Component x : c.getComponents()) { if (k.isInstance(x)) o.add(k.cast(x)); if (x instanceof Container y) o.addAll(all(y, k)); } return o; }
  static void click(String text) throws Exception { SwingUtilities.invokeAndWait(() -> { JDialog d = bath(); if (d == null) { System.out.println("  no bath window"); return; }
    for (JButton b : all(d.getContentPane(), JButton.class)) if (b.getText().equals(text)) { b.doClick(); return; } System.out.println("  no button " + text); }); }
  static void fields(String target, String sec, int mode) throws Exception { SwingUtilities.invokeAndWait(() -> { JDialog d = bath(); var tf = all(d.getContentPane(), JTextField.class);
    var cb = all(d.getContentPane(), JComboBox.class); if (mode >= 0) cb.get(0).setSelectedIndex(mode); tf.get(0).setText(target); });
    double s = Double.parseDouble(sec); if (s > 0) SwingUtilities.invokeAndWait(() -> W.session.lab.jobs.clear()); }
  static void run(double s) throws Exception { SwingUtilities.invokeAndWait(() -> { for (int i = 0; i < s; i += 10) Ops.timedRun(W.session.lab, 10, null, 1); }); }
  static void report(String what) throws Exception { Thread.sleep(200); SwingUtilities.invokeAndWait(() -> { Vessel v = W.session.lab.selected(); JDialog d = bath();
    String res = d == null ? "(closed)" : all(d.getContentPane(), JLabel.class).stream().map(JLabel::getText).filter(t -> t != null && t.contains("Circulating bath ·")).findFirst().orElse("-").replaceAll("<[^>]+>", "");
    System.out.printf("%-38s target=%-5s T=%.2f clock=%s result=%s%n", what, v.target(), v.t(), Fmt.time(W.session.lab.seconds), res); }); }
  public static void main(String[] a) throws Exception {
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> { System.out.println("UNCAUGHT " + e); e.printStackTrace(System.out); });
    vitra.App.main(new String[]{"--sim", a[0]}); Thread.sleep(2500);
    for (Window x : Window.getWindows()) if (x instanceof vitra.ui.Workbench wb) W = wb;
    SwingUtilities.invokeAndWait(() -> W.startProtocol(0)); Thread.sleep(300);
    SwingUtilities.invokeAndWait(() -> W.openInstrument("bath")); Thread.sleep(300);
    fields("60", "0", -1); click("Apply"); report("1 set 60, 0 s");
    Thread.sleep(3000); report("  3 s of live clock");
    fields("60", "600", -1); click("Apply"); run(600); report("2 set 60, 600 s");
    fields("30", "600", -1); click("Apply"); run(600); report("3 set 30, 600 s");
    fields("30", "0", 1); click("Apply"); report("4 mode Remove from bath");
    fields("70", "600", 0); click("Apply"); run(600); report("5 mode Thermostatic 70, 600 s");
    SwingUtilities.invokeAndWait(() -> vitra.ui.InspectorPanel.removeAll(W, W.session.lab.selected())); report("6 inspector Remove");
    fields("80", "600", 0); click("Apply"); run(600); report("7 bath again 80, 600 s");
    SwingUtilities.invokeAndWait(() -> { JDialog d = bath(); d.dispatchEvent(new java.awt.event.WindowEvent(d, java.awt.event.WindowEvent.WINDOW_CLOSING)); }); Thread.sleep(300);
    SwingUtilities.invokeAndWait(() -> W.openInstrument("bath")); Thread.sleep(300);
    fields("40", "600", 0); click("Apply"); run(600); report("8 reopened, 40, 600 s");
    SwingUtilities.invokeAndWait(() -> W.session.undo()); report("9 undo");
    fields("45", "600", 0); click("Apply"); run(600); report("10 after undo, 45, 600 s");
    SwingUtilities.invokeAndWait(() -> { var l = W.session.lab; W.session.select(l.b.get(1)); }); Thread.sleep(400);
    fields("55", "600", 0); click("Apply"); run(600); report("11 other vessel B, 55");
    Thread.sleep(500); System.exit(0);
  }
}
