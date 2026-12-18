package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;

/** Owns the current lab, undo and redo, the live bench clock and autosave. Every change made by the
 *  interface goes through {@link #apply}, which snapshots the lab, runs the action and rolls back on error. */
public final class Session {
  public interface Listener { void changed(boolean tickOnly); }
  public Lab lab;
  private final Deque<String> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
  private final List<Listener> listeners = new ArrayList<>();
  public boolean playing = true;
  public double speed = 1;
  private long lastTick = System.nanoTime(), lastSave; private double owed;
  private final Path saveFile;
  public java.util.function.Consumer<String> errorSink = m -> {};
  /** 0.2.0.0: failures with their recovery actions (the window shows them as buttons). */
  public java.util.function.Consumer<VitraException> failure = e -> errorSink.accept(e.getMessage());
  public java.util.function.IntSupplier modalOpen = () -> 0;

  public Session(Lab lab, Path saveFile) {
    this.lab = lab; this.saveFile = saveFile;
    new javax.swing.Timer(100, e -> tick()).start();
  }
  public void listen(Listener l) { listeners.add(l); }
  public void unlisten(Listener l) { listeners.remove(l); }
  public void fire(boolean tickOnly) { for (Listener l : List.copyOf(listeners)) l.changed(tickOnly); }

  /** Runs action; its message goes to the activity log. Rejected actions restore the lab exactly. */
  /** Message of the last rejected action, for windows that show it next to their button. */
  public String lastError;
  public VitraException lastFailure;
  public boolean apply(Supplier<String> action) {
    String before = lab.toJson(); lastError = null; lastFailure = null;
    try {
      String msg = action.get();
      if (msg != null) lab.log(msg);
    } catch (VitraException e) {
      lastError = e.getMessage(); restore(before);
      if (VitraException.numerical(e.getMessage()) && e.recoveries.isEmpty())
        e.with("Retry", () -> apply(action)).with("Undo the previous step, then retry", () -> { if (undo()) apply(action); });
      lastFailure = e; failure.accept(e); fire(false); return false;
    } catch (RuntimeException e) {
      lastError = "Unexpected error: " + e; restore(before);
      failure.accept(new VitraException("Something went wrong inside the simulator (" + e.getClass().getSimpleName() + "). The bench was left as it was before.")
        .with("Retry", () -> apply(action)).with("Copy details", () -> copy(e)));
      fire(false); return false;
    }
    undo.push(before); while (undo.size() > 60) undo.removeLast(); redo.clear();
    fire(false); save(true); return true;
  }
  private static void copy(Throwable e) {
    java.io.StringWriter w = new java.io.StringWriter(); e.printStackTrace(new java.io.PrintWriter(w));
    try { java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(w.toString()), null); } catch (Exception ignored) {}
  }
  private void restore(String json) {
    try { lab = Lab.fromJson(json); } catch (RuntimeException e) { errorSink.accept("Could not restore the previous state: " + e.getMessage()); }
  }
  /** Records a change made outside apply (a held burette valve): before is the snapshot taken at its start. */
  public void commit(String before, String msg) {
    if (msg != null) lab.log(msg);
    undo.push(before); while (undo.size() > 60) undo.removeLast(); redo.clear(); fire(false); save(true);
  }
  public void rollback(String before) { restore(before); fire(false); }
  public boolean canUndo() { return !undo.isEmpty(); }
  public boolean canRedo() { return !redo.isEmpty(); }
  public boolean undo() { if (undo.isEmpty()) return false; redo.push(lab.toJson()); restore(undo.pop()); fire(false); return true; }
  public void redo() { if (redo.isEmpty()) return; undo.push(lab.toJson()); restore(redo.pop()); fire(false); }
  public void replace(Lab next, boolean keepUndo) {
    if (keepUndo) { undo.push(lab.toJson()); redo.clear(); } else { undo.clear(); redo.clear(); }
    lab = next; fire(false); save(true);
  }
  public void select(Vessel v) { int i = lab.b.indexOf(v); if (i >= 0 && i != lab.sel) { lab.sel = i; fire(false); } }

  /** Live clock: the bench advances in real time (times speed) while no modal dialog is open. */
  private void tick() {
    long now = System.nanoTime(); double real = Math.min(.5, (now - lastTick) / 1e9); lastTick = now;
    if (!playing || lab == null || modalOpen.getAsInt() > 0) { owed = 0; return; }
    owed += real * speed;                 /* slow motion: small steps accumulate instead of being dropped */
    if (owed < .01) return;
    double dt = owed; owed = 0;
    List<double[]> backup = new ArrayList<>();
    for (Vessel v : lab.b) backup.add(v.s.clone());
    for (Pump p : lab.pumps) backup.add(p.s.clone());
    try { Ops.timedRun(lab, dt, null, 1); lab.seconds += dt; }
    catch (VitraException e) {
      int i = 0; for (Vessel v : lab.b) v.s = backup.get(i++); for (Pump p : lab.pumps) p.s = backup.get(i++);
      playing = false;
      VitraException p = new VitraException("Live clock paused. " + e.getMessage());
      p.with("Resume", () -> { playing = true; fire(false); });
      if (!undo.isEmpty()) p.with("Undo the last action and resume", () -> { if (undo()) { playing = true; fire(false); } });
      failure.accept(p); fire(false); return;
    }
    fire(true);
    if (now - lastSave > 5e9) save(false);
  }
  public void save(boolean force) {
    long now = System.nanoTime(); if (!force && now - lastSave < 5e9) return; lastSave = now;
    try { Files.createDirectories(saveFile.getParent()); Path tmp = saveFile.resolveSibling("session.tmp");
      Files.writeString(tmp, lab.toJson()); Files.move(tmp, saveFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
    catch (Exception ignored) {}
  }
}
