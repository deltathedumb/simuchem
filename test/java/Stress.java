import vitra.core.*;
import java.util.*;
/* Random bench sessions: every failure message from a normal-looking action is counted. */
public class Stress {
  public static void main(String[] a) throws Exception {
    Sim.boot(java.nio.file.Path.of(a[0]), false);
    String[] liq = {"HCl", "NaOH", "CuSO4", "Na2CO3", "CaCl2", "AgNO3", "NaCl", "BaCl2", "Na2SO4", "H2O2", "KI", "KMnO4", "H2SO4", "FeSO4", "NH3", "HAc", "ZnSO4", "MgCl2"};
    String[] pow = {"mZn", "mMg", "mFe", "mCu", "Marble", "CaC", "NaCl", "KNO3", "CuSO4", "H2Ox", "mMnO2", "Suc", "NaBz"};
    Map<String, Integer> fails = new TreeMap<>(); Random r = new Random(Integer.parseInt(a[1])); int actions = 0;
    for (int run = 0; run < 40; run++) {
      Lab l = Protocols.setup(r.nextInt(Protocols.ALL.size()));
      for (int s = 0; s < 40; s++) {
        Vessel v = l.b.get(r.nextInt(l.b.size())); int op = r.nextInt(10); actions++;
        try {
          switch (op) {
            case 0 -> Ops.dose(l, v, liq[r.nextInt(liq.length)], 1 + r.nextInt(20), Math.pow(10, -2 + 2 * r.nextDouble()), 25);
            case 1 -> Ops.weigh(l, v, pow[r.nextInt(pow.length)], 10 + r.nextInt(800));
            case 2 -> { Vessel d = l.b.get(r.nextInt(l.b.size())); if (d != v && v.v() > 1) Ops.transfer(l, v, d, Math.min(v.v(), 1 + r.nextInt(20)), r.nextInt(3), .9); }
            case 3 -> v.set("target", r.nextBoolean() ? 15 + r.nextInt(70) : Double.NaN);
            case 4 -> v.set("air", r.nextBoolean() ? 1 : 0);
            case 5 -> v.set("rpm", r.nextBoolean() ? 600 : 0);
            case 8 -> { var e = Sim.cat.elements.get(r.nextInt(Sim.cat.elements.size()));
              if (Sim.cat.production.containsKey(e.z())) {   /* superheavy: a short collection, or an online beam */
                if (r.nextBoolean()) Ops.beam(l, v, e.z(), Math.pow(10, -2 + 2 * r.nextDouble()));
                else if (v.v() > 0 && l.beam(v.id) == null) l.beams.add(new Lab.Beam(v.id, e.z(), 30 + r.nextInt(600)));
              } else Ops.element(l, v, e.z(), r.nextInt(2), e.availMmol() * Math.min(1, Math.pow(10, -3 * r.nextDouble()) * (e.atomScale() ? 1 : .02 / Math.max(.02, e.availMmol() * e.mw() / 1000)))); }
            default -> Ops.timedRun(l, r.nextBoolean() ? .1 * (1 + r.nextInt(10)) : 60 * (1 + r.nextInt(20)), v, 1);
          }
        } catch (VitraException e) {
          String m = e.getMessage(); if (m.startsWith("Insufficient capacity") || m.contains("must be between") || m.contains("Add solvent") || m.contains("solvent in the vessel") || m.contains("needs water") || m.contains("different destination")) continue;
          fails.merge(m.length() > 70 ? m.substring(0, 70) : m, 1, Integer::sum);
          if (System.getenv("STRESS_DEBUG") != null) { System.out.println("FAIL op " + op + " vessel " + v.id + " v=" + v.v() + " T=" + v.t() + ": " + m);
            var c = Sim.cat; StringBuilder sb = new StringBuilder(); for (var k : c.components) { double n = v.n(k.index()); if (n > 0) sb.append(k.id()).append('=').append(String.format("%.3g ", n)); }
            for (var mm : c.metals) { double e2 = v.el(mm.index()); if (e2 > 0) sb.append("m:").append(mm.id()).append('=').append(String.format("%.3g ", e2)); }
            System.out.println("   " + sb); try { java.nio.file.Files.writeString(java.nio.file.Path.of("/tmp/fail.json"), l.toJson()); } catch (Exception x) {} }
        }
      }
    }
    System.out.println(actions + " actions; unexpected failures: " + fails);
  }
}
