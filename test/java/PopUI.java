import vitra.core.*;
import javax.swing.*;
import java.awt.*;
/* Popup windows and dialogs, for checking their look. */
public class PopUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]}); Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> w.startProtocol(0)); Thread.sleep(500);
    SwingUtilities.invokeAndWait(() -> w.openInstrument("bath")); Thread.sleep(600);
    for (Window x : Window.getWindows()) if (x.isVisible() && x != w && x instanceof JDialog d) { ElemUI.shot(d, "pop-" + d.getTitle().replaceAll("[^A-Za-z]", "")); d.dispose(); }
    new Thread(() -> JOptionPane.showConfirmDialog(w, "Example question?", "Confirm", JOptionPane.OK_CANCEL_OPTION)).start(); Thread.sleep(900);
    for (Window x : Window.getWindows()) if (x.isVisible() && x != w && x instanceof JDialog d) ElemUI.shot(d, "pop-optionpane");
    System.exit(0);
  }
}
