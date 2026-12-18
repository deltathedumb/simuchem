import vitra.core.*;
import java.nio.file.*;
/* Behaviour checks for time-dependent chemistry. */
public class Kin {
  static int CAKE, GAS;
  static double cake(Vessel b, String phase) { return b.s[CAKE + Sim.cat.phase(phase)]; }
  static double h2(Vessel b) { return b.s[GAS + Sim.cat.gas("H2")]; }
  static Lab lab() { Lab l = new Lab(); l.b.clear(); return l; }
  static Vessel beaker(Lab l) { return l.add("beaker", 250, "test"); }
  static void run(Lab l, double sec) { double step = .1; for (double t = 0; t < sec - 1e-9; t += step) { if (t > 20) step = 1; if (t > 300) step = 10; Ops.timedRun(l, step, null, 1); } }
  public static void main(String[] a) throws Exception {
    System.out.println("boot " + Sim.boot(Path.of(a[0]), false));
    CAKE = Sim.cat.V.get("cake"); GAS = Sim.cat.V.get("gasOut");
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "NaCl", 50, .01, 25); Ops.dose(l, b, "AgNO3", 50, .01, 25);
      System.out.printf("AgCl 0.005 M: t=0 %.4f", cake(b, "AgCl")); for (double t : new double[]{.1, .5, 2, 10}) { run(l, t); System.out.printf("  +%.1fs %.4f", t, cake(b, "AgCl")); }
      System.out.printf("  target %.4f%n", b.read().solid(Sim.cat.phase("AgCl"))); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 50, 0, 25); Ops.weigh(l, b, "NaCl", 5000);
      System.out.printf("NaCl 5 g in 50 mL: t0 solid %.1f mmol T %.2f", cake(b, "Halite"), b.t());
      for (double t : new double[]{5, 30, 120, 600}) { run(l, t); System.out.printf(" | +%.0fs %.1f mmol %.2f°C", t, cake(b, "Halite"), b.t()); } System.out.println(); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HCl", 50, 1, 25); Ops.weigh(l, b, "mMg", 40);
      System.out.print("Mg ribbon 40 mg, 1 M HCl, H2 mmol:"); for (double t : new double[]{10, 30, 60, 120}) { run(l, t); System.out.printf(" +%.0fs %.3f (%.1f°C)", t, h2(b), b.t()); } System.out.println(); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HCl", 50, 1, 25); Ops.weigh(l, b, "mZn", 400);
      System.out.print("Zn granules 400 mg, 1 M HCl, H2 mmol:"); for (double t : new double[]{60, 600, 3600}) { run(l, t); System.out.printf(" +%.0fs %.3f", t, h2(b)); } System.out.println(); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HCl", 50, 1, 25); Ops.weigh(l, b, "CaC", 500);
      Lab l2 = lab(); Vessel c = beaker(l2); Ops.dose(l2, c, "HCl", 50, 1, 25); Ops.weigh(l2, c, "Marble", 500);
      System.out.print("CaCO3 500 mg in 1 M HCl, solid left powder|chips:"); for (double t : new double[]{5, 30, 300}) { run(l, t); run(l2, t); System.out.printf(" +%.0fs %.2f|%.2f", t, cake(b, "CaC"), cake(c, "CaC")); } System.out.println(); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 100, 0, 60); Ops.weigh(l, b, "KNO3", 60000); run(l, 900);
      System.out.printf("KNO3 60 g / 100 mL at 60 °C: dissolved, solid %.1f mmol; ", cake(b, "Niter"));
      b.set("target", 10); run(l, 3600); System.out.printf("after 1 h in a 10 °C bath: %.1f °C, crystals %.1f mmol%n", b.t(), cake(b, "Niter")); }
    for (double T : new double[]{25, 60}) { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "H2SO4", 50, 1, T); Ops.weigh(l, b, "H2Ox", 126); run(l, 120); b.set("target", T);
      Ops.dose(l, b, "KMnO4", 1, .02, T); double c0 = b.read().c("MnO4");
      System.out.printf("MnO4- + oxalate at %.0f °C: [MnO4-] %.2e", T, c0); for (double t : new double[]{5, 30, 120}) { run(l, t); System.out.printf(" +%.0fs %.2e", t, b.read().c("MnO4")); } System.out.println(); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "H2SO4", 50, .05, 25); Ops.dose(l, b, "KI", 20, .5, 25); Ops.dose(l, b, "H2O2", 10, .3, 25);
      System.out.print("H2O2 + I- (acid), [I2]:"); for (double t : new double[]{10, 60, 300, 1200}) { run(l, t); System.out.printf(" +%.0fs %.2e", t, b.read().aqTotal(Sim.cat.component("I2")) / b.v()); } System.out.println(); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "BaCl2", 50, 2e-4, 25); Ops.dose(l, b, "Na2SO4", 50, 2e-4, 25);
      System.out.print("BaSO4 0.1 mM each: solid"); for (double t : new double[]{1, 60, 600, 3600}) { run(l, t); System.out.printf(" +%.0fs %.2e", t, cake(b, "Barite")); } System.out.println(); }
    long t0 = System.nanoTime(); Lab l = Protocols.setup(1); for (int i = 0; i < 50; i++) Ops.timedRun(l, .1, null, 1);
    System.out.printf("idle tick %.3f ms%n", (System.nanoTime() - t0) / 50e6);
  }
}
