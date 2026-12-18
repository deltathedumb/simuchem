package vitra;

import vitra.core.*;
import vitra.ui.*;
import javax.swing.*;
import java.nio.file.*;
import java.util.Locale;

/** Entry point. Usage: vitra [--safe] [--sim DIR]
 *  --safe   skip every mod in sim/ (built-in modules still load)
 *  --sim    use another simulation folder (default: sim/ next to the program) */
public final class App {
  private App() {}
  public static void main(String[] args) {
    boolean safe = false; Path sim = null;
    for (int i = 0; i < args.length; i++) {
      if (args[i].equals("--safe")) safe = true;
      else if ((args[i].equals("--include") || args[i].equals("--sim")) && i + 1 < args.length) sim = Path.of(args[++i]);
    }
    if (sim == null && System.getProperty("vitra.sim") != null) sim = Path.of(System.getProperty("vitra.sim"));
    /* 0.2.0.0: include/base/ (built-in pack) and include/<addon>/; an older sim/ folder still works */
    if (sim == null) sim = Files.isDirectory(programDir().resolve("include")) || !Files.isDirectory(programDir().resolve("sim")) ? programDir().resolve("include") : programDir().resolve("sim");
    System.setProperty("awt.useSystemAAFontSettings", "lcd"); System.setProperty("swing.aatext", "true");
    final Path simDir = sim; final boolean safeMode = safe;
    SwingUtilities.invokeLater(() -> start(simDir, safeMode));
  }
  /** Folder of the executable (native image) or of the jar / class folder (JVM). */
  static Path programDir() {
    try {
      if (System.getProperty("org.graalvm.nativeimage.kind") != null || System.getProperty("org.graalvm.nativeimage.imagecode") != null) {
        var cmd = ProcessHandle.current().info().command();
        if (cmd.isPresent()) return Path.of(cmd.get()).toAbsolutePath().getParent();
      }
      Path p = Path.of(App.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
      return Files.isDirectory(p) ? p.getParent() : p.getParent();
    } catch (Exception e) { return Path.of("").toAbsolutePath(); }
  }
  static Path dataDir() {
    Path now = dataDir("Simuchem", "simuchem"), old = dataDir("Vitra", "vitra");
    /* 0.2.0.0: the program was renamed from Vitra; carry an existing bench and settings across once */
    try { if (!Files.exists(now) && Files.isDirectory(old)) { Files.createDirectories(now);
      try (var s = Files.list(old)) { for (Path f : (Iterable<Path>) s::iterator) if (Files.isRegularFile(f)) Files.copy(f, now.resolve(f.getFileName())); } } }
    catch (Exception ignored) {}
    return now;
  }
  private static Path dataDir(String name, String lower) {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT), home = System.getProperty("user.home");
    if (os.contains("win") && System.getenv("APPDATA") != null) return Path.of(System.getenv("APPDATA"), name);
    if (os.contains("mac")) return Path.of(home, "Library", "Application Support", name);
    String xdg = System.getenv("XDG_DATA_HOME");
    return xdg != null ? Path.of(xdg, lower) : Path.of(home, ".local", "share", lower);
  }
  private static void start(Path sim, boolean safe) {
    Theme.install();
    String err = Sim.boot(sim, safe);
    if (err != null) {
      JOptionPane.showMessageDialog(null, "<html><div style='width:420px'><b>Simuchem cannot start.</b><br><br>" + err + "</div></html>", "Simuchem", JOptionPane.ERROR_MESSAGE);
      System.exit(1);
    }
    for (var m : Sim.cat.modules) if (!m.builtin() && !m.loaded() && !m.status().startsWith("skipped") && !m.kind().equals("library"))
      System.err.println("Addon " + m.name() + (m.pack().isEmpty() ? "" : " (" + m.pack() + ")") + " was not loaded: " + m.status());
    Path data = dataDir(), saved = data.resolve("session.json");
    Lab lab = null; String restoreError = null;
    try { if (Files.exists(saved)) lab = Lab.fromJson(Files.readString(saved)); }
    catch (Exception e) { restoreError = "Could not restore the previous session (" + e.getMessage() + "). A new bench was started."; }
    if (lab == null) { lab = Protocols.setup(1); lab.log.clear(); lab.log("Free play · Choose a reagent, set an amount and add it to any vessel."); }
    Session session = new Session(lab, saved);
    Workbench w = new Workbench(session, data);
    w.setVisible(true);
    if (restoreError != null) w.toast(restoreError, true);
    long failed = Sim.cat.modules.stream().filter(m -> !m.builtin() && m.kind().equals("addon") && !m.loaded() && !m.status().startsWith("skipped")).count();
    if (failed > 0) w.toast(failed + " addon" + (failed > 1 ? "s" : "") + " could not be loaded. See Help › Modules.", true);
    else if (safe) w.toast("Safe mode: addons are disabled.", false);
  }
}
