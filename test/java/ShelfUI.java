import vitra.core.*;
import javax.swing.*;
/* 0.2.0.0: the stockroom shelf (bottles) for a few stocks. */
public class ShelfUI {
  public static void main(String[] a) throws Exception {
    vitra.App.main(new String[]{"--sim", a[0]});
    Thread.sleep(2500);
    vitra.ui.Workbench w = ElemUI.find(vitra.ui.Workbench.class);
    var f = vitra.ui.Workbench.class.getDeclaredField("stockroom"); f.setAccessible(true); var sp = (vitra.ui.StockroomPanel) f.get(w);
    for (String id : new String[]{"NaOH", "H2SO4", "CuSO4", "NaHCO3"}) {
      SwingUtilities.invokeAndWait(() -> sp.choose(id)); Thread.sleep(400);
      var r = Sim.cat.reagentOf(id); System.out.println(id + ": " + Sim.cat.bottles(r).stream().map(b -> b.kind() + ":" + b.label()).toList());
      ElemUI.shot(w, "shelf-" + id);
    }
    // weigh KOH pellets and CuSO4·5H2O; dilute conc H2SO4
    SwingUtilities.invokeAndWait(() -> { Lab l = w.session.lab; l.b.clear(); l.jobs.clear(); l.lines.clear(); l.feeds.clear(); l.beams.clear();
      Vessel A = l.add("beaker", 250, "A"), B = l.add("beaker", 250, "B"); Ops.dose(l, A, "water", 100, 0, 25); Ops.dose(l, B, "water", 100, 0, 25);
      var cu = Sim.cat.bottles(Sim.cat.reagentOf("CuSO4")).get(0); System.out.println("CuSO4 bottle " + cu.label() + " mg/mmol " + cu.mw(Sim.cat.reagentOf("CuSO4")));
      Ops.weigh(l, A, "CuSO4", 2497, cu.waters(), cu.assay());
      Ops.dose(l, B, "H2SO4", 5, 18.0, 25, -80);
      System.out.printf("A: CuSO4 %.3f mmol, v %.3f mL | B after 5 mL conc H2SO4: T %.1f °C pH %.2f%n", A.n("Cu"), A.v(), B.t(), B.read().pH()); });
    System.exit(0);
  }
}
