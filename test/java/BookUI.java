import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;
/* 0.2.0.0: the recipe book plans lead(II) iodide and makes it on the bench. */
public class BookUI {
  static <T extends Component> List<T> all(Container c, Class<T> k) { List<T> o = new ArrayList<>(); for (Component x : c instanceof JMenu jm ? jm.getMenuComponents() : c.getComponents()) { if (k.isInstance(x)) o.add(k.cast(x)); if (x instanceof Container cc) o.addAll(all(cc, k)); } return o; }
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--include", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab; l.b.clear(); l.jobs.clear(); l.feeds.clear(); l.lines.clear(); });
    SwingUtilities.invokeLater(() -> { for (var m : all(w.getJMenuBar(), JMenuItem.class)) if (m.getText().startsWith("Recipe book")) m.doClick(); });
    Thread.sleep(1500);
    JDialog d = null; for (Window x : Window.getWindows()) if (x instanceof JDialog jd && jd.isVisible() && jd.getTitle().equals("Recipe book")) d = jd;
    JDialog D = d;
    SwingUtilities.invokeAndWait(() -> { all(D, JTextField.class).get(0).setText(a.length > 1 ? a[1] : "lead iodide"); });
    Thread.sleep(500);
    SwingUtilities.invokeAndWait(() -> { for (var b : all(D, JButton.class)) if (b.getText().equals("Plan")) b.doClick(); });
    for (int i = 0; i < 120; i++) { Thread.sleep(500); boolean[] done = {false}; SwingUtilities.invokeAndWait(() -> { for (var b : all(D, JButton.class)) if (b.getText().equals("Plan") && b.isEnabled()) done[0] = true; }); if (done[0]) break; }
    Thread.sleep(500);
    ElemUI.shot(D, "book-plan");
    SwingUtilities.invokeAndWait(() -> { for (var b : all(D, JButton.class)) if (b.getText().startsWith("Make")) b.doClick(); });
    Thread.sleep(500);
    SwingUtilities.invokeAndWait(() -> w.session.playing = true);
    SwingUtilities.invokeAndWait(() -> w.session.speed = 60);
    for (int i = 0; i < 90 && !w.session.lab.jobs.isEmpty(); i++) Thread.sleep(1000);
    Thread.sleep(800);
    ElemUI.shot(w, "book-made");
    for (Vessel v : w.session.lab.b) System.out.printf("%s %s v=%.2f solids=%.1f mg jobs=%d%n", v.id, v.name, v.v(), v.totalMass(), w.session.lab.jobs.size());
    System.out.println("last error: " + w.session.lastError);
    System.exit(0);
  }
}
