package vitra.core;

/** A rejected operation. The message is written for the user. */
public class VitraException extends RuntimeException {
  public VitraException(String message) { super(message); }
}
