import vitra.core.*;
import java.util.*;
/* After enough time every vessel must reach the equilibrium the instant solver gives (target), unless a
   supersaturated solution is legitimately waiting to nucleate. */
public class Limit {
  public static void main(String[] a) throws Exception {
    Sim.boot(java.nio.file.Path.of(a[0]), false);
    int CAKE = Sim.cat.V.get("cake"), NUC = Sim.cat.V.get("nuc");
    String[] cat = {"CaCl2", "BaCl2", "AgNO3", "CuSO4", "ZnSO4", "MgCl2", "PbNit", "FeCl3", "AlCl3", "SrCl2", "NiSO4", "CoCl2", "MnSO4"};
    String[] an = {"NaOH", "Na2CO3", "NaCl", "Na2SO4", "KI", "NaF", "Na3P", "NaOx", "K2CrO4", "KBr", "NH3", "HCl"};
    Random r = new Random(7); int ok = 0, meta = 0, bad = 0, errors = 0; double worst = 0; String worstCase = "";
    for (int i = 0; i < 300; i++) {
      String c = cat[r.nextInt(cat.length)], x = an[r.nextInt(an.length)];
      double M1 = Math.pow(10, -3 + 2.5 * r.nextDouble()), M2 = Math.pow(10, -3 + 2.5 * r.nextDouble());
      Lab l = new Lab(); l.b.clear(); Vessel b = l.add("beaker", 250, "t");
      try {
        Ops.dose(l, b, c, 50, M1, 25); Ops.dose(l, b, x, 50, M2, 25); b.set("target", 25); b.set("rpm", 300);
        for (int k = 0; k < 40; k++) Ops.timedRun(l, 180, null, 1);
        double[] tgt = Sim.op("solids", null, new Object[]{b});
        Result now = b.read(); double dev = 0; boolean waiting = false;
        for (int j = 0; j + 5 < tgt.length; j += 6) { int m = (int) tgt[j]; double have = tgt[j + 1], want = tgt[j + 2];
          if (tgt[j + 5] == 3 && have == 0) { waiting = true; continue; }
          dev = Math.max(dev, Math.abs(want - have) / Math.max(1e-3, Math.max(want, have))); }
        if (dev < .02) { if (waiting) meta++; else ok++; } else { bad++; if (dev > worst) { worst = dev; worstCase = c + " " + M1 + " + " + x + " " + M2 + " " + Arrays.toString(tgt); } }
      } catch (VitraException e) { errors++; }
    }
    System.out.printf("reached equilibrium %d, metastable (waiting to nucleate) %d, not converged %d, errors %d%n", ok, meta, bad, errors);
    if (bad > 0) System.out.println("worst " + worst + " " + worstCase);
  }
}
