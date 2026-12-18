import vitra.core.*;
import java.nio.file.*;
/* Behaviour checks for the elements module: reactivity classes, aqueous chemistry, decay and limits. */
public class Elem {
  static int CAKE, GAS, EL;
  static double gas(Vessel b, String g) { return b.s[GAS + Sim.cat.gas(g)]; }
  static double cake(Vessel b, String phase) { int p = Sim.cat.phase(phase); return p < 0 ? Double.NaN : b.s[CAKE + p]; }
  static double metal(Vessel b, String id) { int i = -1; for (var m : Sim.cat.metals) if (m.id().equals(id)) i = m.index(); return b.s[EL + i]; }
  static double tot(Vessel b, String comp) { return b.s[Sim.cat.V.get("n") + Sim.cat.component(comp)]; }
  static Lab lab() { Lab l = new Lab(); l.b.clear(); return l; }
  static Vessel beaker(Lab l) { return l.add("beaker", 250, "test"); }
  static void run(Lab l, double sec) { double step = .1; for (double t = 0; t < sec - 1e-9; t += step) { if (t > 20) step = 1; if (t > 300) step = 10; if (t > 3600) step = 60; Ops.timedRun(l, step, null, 1); } }
  static void runCoarse(Lab l, double sec, double step) { for (double t = 0; t < sec - 1e-9; t += step) Ops.timedRun(l, step, null, 1); }
  static double mmol(String sym, double mg) { return mg / Sim.cat.element(sym).mw(); }
  static void put(Lab l, Vessel b, String sym, int form, double mg) { Ops.element(l, b, Sim.cat.element(sym).z(), form, mmol(sym, mg)); }
  public static void main(String[] a) throws Exception {
    System.out.println("boot " + Sim.boot(Path.of(a[0]), false) + ", elements " + Sim.cat.elements.size());
    CAKE = Sim.cat.V.get("cake"); GAS = Sim.cat.V.get("gasOut"); EL = Sim.cat.V.get("el");
    for (String s : new String[]{"Li", "Na", "K", "Cs", "Ca", "Ba"}) { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 50, 0, 25);
      double mg = s.equals("Cs") ? 50 : 100; put(l, b, s, 0, mg); double n = mmol(s, mg);
      System.out.printf("%-2s %3.0f mg in 50 mL water: H2 (of %.2f)", s, mg, n / 2);
      for (double t : new double[]{2, 10, 60, 600}) { run(l, t); System.out.printf(" | +%.0fs %.3f mmol", t, gas(b, "H2")); }
      System.out.printf(" | pH %.2f  T %.1f °C%n", b.read().pH(), b.t()); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HNO3", 50, 6, 25); put(l, b, "Au", 0, 50); run(l, 600);
      Lab l2 = lab(); Vessel c = beaker(l2); Ops.dose(l2, c, "HCl", 30, 6, 25); Ops.dose(l2, c, "HNO3", 10, 6, 25); put(l2, c, "Au", 0, 50);
      System.out.printf("Au foil 50 mg: 4 M HNO3 10 min → metal %.4f mmol; aqua regia", metal(b, "Au"));
      for (double t : new double[]{60, 600, 3600}) { run(l2, t); System.out.printf(" +%.0fs %.4f", t, metal(c, "Au")); } System.out.println(" mmol"); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HCl", 50, 2, 25); put(l, b, "Hg", 0, 200); run(l, 600);
      Lab l2 = lab(); Vessel c = beaker(l2); Ops.dose(l2, c, "HNO3", 50, 6, 25); put(l2, c, "Hg", 0, 200); run(l2, 600);
      System.out.printf("Hg 200 mg: 2 M HCl 10 min %.3f mmol left; 6 M HNO3 10 min %.3f mmol left%n", metal(b, "Hg"), metal(c, "Hg")); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HCl", 50, 1, 25); put(l, b, "Ti", 0, 200); put(l, b, "Ta", 0, 200); run(l, 600);
      System.out.printf("Ti, Ta 200 mg in 1 M HCl 10 min: Ti %.3f Ta %.3f mmol (unchanged %.3f %.3f)%n", metal(b, "Ti"), metal(b, "Ta"), mmol("Ti", 200), mmol("Ta", 200)); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 50, 0, 25); put(l, b, "La", 1, 433); run(l, 60);
      System.out.printf("La(NO3)3 433 mg (3.1 mmol La, as the test computes it) in 50 mL: pH %.2f", b.read().pH()); Ops.dose(l, b, "NaOH", 20, .5, 25); run(l, 60);
      System.out.printf("; + 10 mmol NaOH → La(OH)3 %.3f mmol, pH %.2f%n", cake(b, "xLa"), b.read().pH()); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 50, 0, 25); put(l, b, "Ti", 1, 190); run(l, 60);
      System.out.printf("TiCl4 1 mmol into 50 mL water: pH %.2f, hydrous TiO2 %.3f mmol%n", b.read().pH(), cake(b, "xTi")); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 50, 0, 25); double T0 = b.t(); Ops.element(l, b, 9, 0, .5); run(l, 5);
      System.out.printf("F2 0.5 mmol into water: pH %.2f, O2 %.3f mmol, ΔT %.2f K%n", b.read().pH(), gas(b, "O2"), b.t() - T0); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "KI", 50, .1, 25); Ops.element(l, b, 17, 0, 1); run(l, 5);
      System.out.printf("Cl2 1 mmol into 5 mmol KI: I2 total %.3f mmol, Cl2 left %.2e%n", tot(b, "I2"), tot(b, "HOCl")); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "Na2SO4", 50, .01, 25); Ops.element(l, b, 88, 0, mmol("Ra", .007)); run(l, 600);
      System.out.printf("Ra 10 µg into 10 mM Na2SO4: RaSO4 solid %.2e of %.2e mmol%n", cake(b, "RaSO4"), mmol("Ra", .01)); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HNO3", 20, .1, 25); Ops.element(l, b, 84, 0, mmol("Po", 4e-5));
      double n0 = tot(b, "Po"), A0 = Ops.radiation(b)[0];
      System.out.printf("Po-210 100 ng: %.3g Bq, %.3g W", A0, Ops.radiation(b)[1]); runCoarse(l, 138.376 * 86400, 3600);
      System.out.printf("; after 138.4 d Po %.3f of start, Pb %.3g mmol, He %.3g mmol%n", tot(b, "Po") / n0, tot(b, "Pb"), gas(b, "He")); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 50, 0, 25); Ops.element(l, b, 86, 0, mmol("Rn", 1e-6));
      double n0 = tot(b, "Rn"); run(l, 3600); System.out.printf("Rn 1 ng dissolved in open beaker: after 1 h %.3f remains, %.3f escaped%n", tot(b, "Rn") / n0, gas(b, "Rn") / n0); }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "HCl", 10, .1, 25);
      double[] o = Ops.beam(l, b, 118, 2000);
      System.out.printf("Og, 2000 h of beam: %.0f made, %.0f transferred, %.0f Og left (the 0.7 ms atoms cannot survive a 2 s transfer)%n", o[1], o[2], o[3]);
      Lab l2 = lab(); Vessel c = beaker(l2); Ops.dose(l2, c, "HCl", 10, .1, 25); o = Ops.beam(l2, c, 104, 2.0 / 60);
      System.out.printf("Rf, 2 min collection: %.0f made, %.0f transferred, %.0f Rf atoms", o[1], o[2], o[3]); run(l2, 300);
      System.out.printf("; after 5 min Rf %.2g, No %.2g, Fm %.2g atoms%n", tot(c, "Rf") * 6.02214076e20, tot(c, "No") * 6.02214076e20, tot(c, "Fm") * 6.02214076e20);
      try { Lab l3 = lab(); Vessel d = beaker(l3); Ops.element(l3, d, 88, 0, 1e-6); System.out.println("Ra into empty beaker: accepted as dry crystals (0.2.0.0: salts may sit dry in glassware)"); } catch (VitraException e) { System.out.println("Ra into empty beaker rejected: " + e.getMessage()); } }
    { Lab l = lab(); Vessel b = beaker(l); Ops.dose(l, b, "water", 50, 0, 25); put(l, b, "K", 1 - 1, 0.001); double[] r = Ops.radiation(b);
      Lab l2 = lab(); Vessel c = beaker(l2); Ops.dose(l2, c, "KCl", 50, 1, 25); System.out.printf("Natural activity of 50 mmol KCl: %.1f Bq%n", Ops.radiation(c)[0]); }
    long t0 = System.nanoTime(); Lab l = Protocols.setup(1); for (int i = 0; i < 50; i++) Ops.timedRun(l, .1, null, 1);
    System.out.printf("idle tick %.3f ms%n", (System.nanoTime() - t0) / 50e6);
  }
}
