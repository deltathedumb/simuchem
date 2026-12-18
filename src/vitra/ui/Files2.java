package vitra.ui;

import javax.swing.*;
import java.awt.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Native-style save and open dialogs that remember the last folder. */
public final class Files2 {
  private Files2() {}
  private static Path lastDir = Path.of(System.getProperty("user.home"));
  public static Path chooseSave(Component parent, String suggested) {
    FileDialog d = new FileDialog(frame(parent), "Save", FileDialog.SAVE);
    d.setDirectory(lastDir.toString()); d.setFile(suggested); d.setVisible(true);
    if (d.getFile() == null) return null;
    lastDir = Path.of(d.getDirectory()); return lastDir.resolve(d.getFile());
  }
  public static Path chooseOpen(Component parent, String pattern) {
    FileDialog d = new FileDialog(frame(parent), "Open", FileDialog.LOAD);
    d.setDirectory(lastDir.toString()); d.setFile(pattern); d.setVisible(true);
    if (d.getFile() == null) return null;
    lastDir = Path.of(d.getDirectory()); return lastDir.resolve(d.getFile());
  }
  public static void saveText(Component parent, String suggested, String text) {
    Path p = chooseSave(parent, suggested);
    if (p == null) return;
    try { Files.writeString(p, text, StandardCharsets.UTF_8); }
    catch (Exception e) { JOptionPane.showMessageDialog(parent, "Could not save the file: " + e.getMessage(), "Simuchem", JOptionPane.ERROR_MESSAGE); }
  }
  private static Frame frame(Component c) {
    Window w = c == null ? null : SwingUtilities.getWindowAncestor(c);
    while (w != null && !(w instanceof Frame)) w = w.getOwner();
    return (Frame) w;
  }
}
