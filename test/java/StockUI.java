import vitra.core.*;
import javax.swing.*;
import java.lang.reflect.*;
/* 0.2.0.0: stockroom shelves, a neat liquid (bromine) by volume, a gas cylinder, fast weighed solids. */
public class StockUI {
  static Object field(Object o, String n) throws Exception { Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  static Object call(Object o, String n, Class<?>[] t, Object... a) throws Exception { Method m = o.getClass().getDeclaredMethod(n, t); m.setAccessible(true); return m.invoke(o, a); }
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--include", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    Object sp = field(w, "stockroom");
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab; l.b.clear(); l.jobs.clear(); l.feeds.clear();
      Vessel v = l.add("beaker", 250, "A"); Ops.dose(l, v, "water", 100, 0, 25); l.sel = 0; w.session.playing = true; });
    SwingUtilities.invokeAndWait(() -> { try { call(sp, "choose", new Class<?>[]{String.class}, "el:Br"); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(500); ElemUI.shot(w, "stock-bromine");
    Lab l = w.session.lab;
    System.out.println("bromine meter " + l.meter + " bottle " + l.bottle + " amount " + l.amount);
    SwingUtilities.invokeAndWait(() -> { try { call(sp, "dispense", new Class<?>[]{}); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(4000);
    int ph = -1; for (var p : Sim.cat.phases) if (p.id().equals("xBr")) ph = p.index();
    System.out.printf("after 1 mL bromine: Br2 liquid %.3f mmol, total log: %s%n", l.b.get(0).cake(ph), l.log.isEmpty() ? "" : l.log.get(l.log.size() - 1));
    Catalog.Cylinder c = Sim.cat.cylinders.get(0);
    SwingUtilities.invokeAndWait(() -> { try { call(sp, "chooseCylinder", new Class<?>[]{Catalog.Cylinder.class}, c); call(sp, "dispense", new Class<?>[]{}); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(500); ElemUI.shot(w, "stock-cylinder");
    System.out.println("feeds " + l.feeds.size() + (l.feeds.isEmpty() ? "" : " " + l.feeds.get(0).gas + " " + l.feeds.get(0).mlPerMin));
    SwingUtilities.invokeAndWait(() -> { try { call(sp, "choose", new Class<?>[]{String.class}, "NaOH"); } catch (Exception e) { throw new RuntimeException(e); } });
    Thread.sleep(400); ElemUI.shot(w, "stock-naoh");
    System.out.println("last error: " + w.session.lastError);
    System.exit(0);
  }
}
