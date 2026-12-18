import vitra.core.*;
import java.nio.file.*;
import java.util.*;
/* Decay chains: ingrowth of daughters, secular equilibrium, transport of nuclides between vessels. */
public class Chain {
  static String act(Vessel b) {
    double[] r = Ops.radiation(b); StringBuilder s = new StringBuilder(String.format("total %.3g Bq:", r[0]));
    List<double[]> l = new ArrayList<>(); for (int i = 0; i < (int) r[2]; i++) l.add(new double[]{r[3 + 4 * i], r[4 + 4 * i], r[5 + 4 * i]});
    l.sort((x, y) -> Double.compare(y[2], x[2]));
    for (var x : l.subList(0, Math.min(9, l.size()))) s.append(String.format(" %s-%d %.3g", Sim.cat.element((int) x[0]).sym(), (int) x[1], x[2]));
    return s.toString();
  }
  static void run(Lab l, double sec, double step) { for (double t = 0; t < sec - 1e-9; t += step) Ops.timedRun(l, step, null, 1); }
  public static void main(String[] a) throws Exception {
    Sim.boot(Path.of(a[0]), false);
    System.out.println("nuclide tags " + Sim.cat.tags.size() + " in " + Sim.cat.tagGroups.size() + " groups");
    { Lab l = new Lab(); l.b.clear(); Vessel b = l.add("beaker", 250, "t"); Ops.dose(l, b, "HCl", 50, .1, 25);
      Ops.element(l, b, 88, 0, .007 / 226); System.out.println("Ra-226 10 µg, t=0:   " + act(b));
      run(l, 3600, 60); System.out.println("  +1 h:   " + act(b));
      run(l, 7 * 86400, 3600); System.out.println("  +7 d:   " + act(b));
      run(l, 30 * 86400, 3600); System.out.println("  +37 d:  " + act(b)); }
    { Lab l = new Lab(); l.b.clear(); Vessel b = l.add("beaker", 250, "t"); Ops.dose(l, b, "water", 50, 0, 25);
      Ops.element(l, b, 92, 0, 10.0 / 502.13 * 1000 / 1000 * 1); System.out.println("uranyl nitrate 10 mg, t=0: " + act(b));
      run(l, 30 * 86400, 3600 * 6); System.out.println("  +30 d:  " + act(b));
      run(l, 150 * 86400, 3600 * 6); System.out.println("  +180 d: " + act(b)); }
    { Lab l = new Lab(); l.b.clear(); Vessel b = l.add("beaker", 250, "t"); Ops.dose(l, b, "HCl", 40, .1, 25);
      Ops.element(l, b, 89, 0, 6e-7 / 227); run(l, 60 * 86400, 3600 * 3);
      System.out.println("Ac-227 1 µg after 60 d: " + act(b));
      Vessel c = l.add("beaker", 250, "u"); System.out.printf("  (open beaker, 60 d: %.1f of 40 mL left after evaporation)%n", b.v()); Ops.transfer(l, b, c, b.v() / 2, 0, 0);
      System.out.println("  half poured into B:   " + act(c));
      System.out.println("  left in A:            " + act(b)); }
    { Lab l = new Lab(); l.b.clear(); Vessel b = l.add("beaker", 250, "t"); Ops.dose(l, b, "HCl", 10, .1, 25);
      double[] o = Ops.beam(l, b, 113, 1000);
      System.out.printf("Nh route (243Am + 48Ca → 288Mc → 284Nh), 1000 h: %.0f made, %.0f transferred%n", o[1], o[2]);
      System.out.println("  end of run: " + act(b)); run(l, 6 * 3600, 60); System.out.println("  +6 h:       " + act(b)); }
  }
}
