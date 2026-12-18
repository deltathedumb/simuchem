package vitra.core;

/** JNI entry points into sim/core. Every call must be made from one thread at a time (see {@link Sim}). */
public final class Native {
  private Native() {}
  /** Loads every module in simDir. Returns null on success or a fatal message. */
  public static native String boot(String simDir, boolean safeMode);
  /** Tab-separated description of every table, layout, module and operation. */
  public static native String catalog();
  /** Runs operation op. Params start with one slot per array in vs. Arrays are updated only on success. */
  public static native double[] call(int op, double[][] vs, double[] params);
  /** Redox and other notes produced since the last call, as "slot\ttext" lines. */
  public static native String takeNotes();
}
