package vitra.core;

import java.util.ArrayList;
import java.util.List;

/** A rejected operation. The message is written for the user; recoveries are the ways out offered with it. */
public class VitraException extends RuntimeException {
  /** A way out of a failure: shown as a button next to the message. */
  public record Recovery(String label, Runnable action) {}
  public final List<Recovery> recoveries = new ArrayList<>();
  public VitraException(String message) { super(message); }
  public VitraException with(String label, Runnable action) { recoveries.add(new Recovery(label, action)); return this; }
  /** Failures of the numerics rather than of the chemistry: worth retrying in smaller steps. */
  public static boolean numerical(String m) {
    return m != null && (m.contains("converge") || m.contains("phase constraints") || m.contains("Material balance") || m.contains("numerical")
        || m.contains("singular") || m.contains("Thermal result"));
  }
}
