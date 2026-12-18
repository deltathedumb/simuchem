import vitra.core.*;
import java.nio.file.*;
public class Smoke {
  public static void main(String[] a) throws Exception {
    String err = Sim.boot(Path.of(a[0]), false);
    System.out.println("boot: " + (err == null ? "ok" : err) + " · " + Sim.cat.reagents.size() + " reagents, " + Sim.cat.species.size() + " species, " + Sim.cat.ops.size() + " ops");
    for (var m : Sim.cat.modules) System.out.println("  " + m.kind() + " " + m.name() + " " + m.status());
    int ok = 0;
    for (int i = 0; i < Protocols.ALL.size(); i++) {
      Lab l = Protocols.setup(i);
      String js = l.toJson(); Lab back = Lab.fromJson(js);
      if (!back.toJson().equals(js)) System.out.println("roundtrip differs " + i);
      ok++;
    }
    System.out.println("setups ok: " + ok);
    Lab l = Protocols.setup(Protocols.index("Zinc meets acid"));
    Ops.weigh(l, l.b.get(0), "mZn", 400);
    System.out.println("zinc rx: " + l.b.get(0).rx + " goal " + Protocols.met(l) + " T=" + l.b.get(0).t());
    try { Ops.dose(l, l.b.get(0), "HCl", 5000, 1, 25); } catch (VitraException e) { System.out.println("rejected: " + e.getMessage()); }
    long t0 = System.nanoTime(); for (int i = 0; i < 50; i++) Ops.timedRun(l, .1, null, 1);
    System.out.println("tick ms: " + (System.nanoTime() - t0) / 50e6);
  }
}
