package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.function.Predicate;

/** Two-column labeled form with typed accessors. Numbers are validated with user-facing messages. */
public final class Form extends JPanel {
  private final Map<String, JComponent> fields = new LinkedHashMap<>();
  private final Map<String, String> labels = new HashMap<>();
  private final Map<String, List<String>> keys = new HashMap<>();
  private int row, col; private final int cols;
  public Form(int cols) { super(new GridBagLayout()); this.cols = cols; setOpaque(false); }
  public Form() { this(2); }
  private void place(String id, String label, JComponent c, boolean wide) {
    JPanel cell = new JPanel(new BorderLayout(0, 4)); cell.setOpaque(false);
    JLabel l = Theme.label(label, Theme.SMALL, Theme.DIM); cell.add(l, BorderLayout.NORTH); cell.add(c, BorderLayout.CENTER);
    if (wide && col > 0) { row++; col = 0; }
    GridBagConstraints g = new GridBagConstraints(); g.gridx = col; g.gridy = row; g.gridwidth = wide ? cols : 1; g.weightx = 1;
    g.fill = GridBagConstraints.HORIZONTAL; g.insets = new Insets(0, col > 0 ? 10 : 0, 10, 0); g.anchor = GridBagConstraints.NORTHWEST;
    add(cell, g);
    if (wide || ++col >= cols) { col = 0; row++; }
    fields.put(id, c); labels.put(id, label);
  }
  public JTextField num(String id, String label, double value) {
    JTextField f = new JTextField(Fmt.num(value, 6), 8); f.setFont(Theme.MONO.deriveFont(13f)); place(id, label, f, false); return f;
  }
  /** 0.2.0.0: a number with its own unit picker; value and qty(id) are in the quantity's base unit. */
  public UnitField qty(String id, String label, Units.Q q, double base) {
    UnitField f = new UnitField(q); f.setBase(base); place(id, label, f, false); return f;
  }
  public double qty(String id) {
    if (!(fields.get(id) instanceof UnitField f)) return num(id);
    try { double v = f.base(); if (Double.isFinite(v)) return v; } catch (NumberFormatException ignored) {}
    throw new VitraException("Enter a number for " + labels.get(id) + ".");
  }
  public JTextField text(String id, String label, String value, boolean wide) { JTextField f = new JTextField(value, 14); place(id, label, f, wide); return f; }
  /** pairs: id, label, id, label… */
  public JComboBox<String> choice(String id, String label, String value, boolean wide, String... pairs) {
    List<String> k = new ArrayList<>(); JComboBox<String> c = new JComboBox<>();
    for (int i = 0; i < pairs.length; i += 2) { k.add(pairs[i]); c.addItem(pairs[i + 1]); }
    keys.put(id, k); if (k.contains(value)) c.setSelectedIndex(k.indexOf(value));
    place(id, label, c, wide); return c;
  }
  public JComboBox<String> choice(String id, String label, String value, boolean wide, List<String[]> pairs) {
    String[] flat = new String[pairs.size() * 2];
    for (int i = 0; i < pairs.size(); i++) { flat[i * 2] = pairs.get(i)[0]; flat[i * 2 + 1] = pairs.get(i)[1]; }
    return choice(id, label, value, wide, flat);
  }
  /** Vessel selector listing the lab's vessels, optionally excluding one and filtered. */
  public JComboBox<String> vessel(String id, String label, Lab lab, Character exclude, Predicate<Vessel> filter, boolean wide) {
    List<String[]> p = new ArrayList<>();
    for (Vessel v : lab.b) if ((exclude == null || v.id != exclude) && (filter == null || filter.test(v)))
      p.add(new String[]{String.valueOf(v.id), v.label() + " · " + Fmt.num(v.space()) + " mL free"});
    return choice(id, label, p.isEmpty() ? "" : p.get(0)[0], wide, p);
  }
  public JCheckBox check(String id, String label, boolean value) { JCheckBox c = new JCheckBox(label, value); c.setOpaque(false); place(id, "", c, false); return c; }
  public void note(String text) {
    JLabel l = new JLabel("<html><div style='width:420px'>" + text + "</div></html>"); l.setForeground(Theme.DIM); l.setFont(Theme.SMALL);
    if (col > 0) { row++; col = 0; }
    GridBagConstraints g = new GridBagConstraints(); g.gridx = 0; g.gridy = row++; g.gridwidth = cols; g.fill = GridBagConstraints.HORIZONTAL; g.insets = new Insets(0, 0, 10, 0);
    add(l, g);
  }
  public double num(String id) {
    JComponent c = fields.get(id);
    String t = c instanceof JTextField f ? f.getText().trim() : "";
    try { double v = Double.parseDouble(t.replace(',', '.')); if (Double.isFinite(v)) return v; } catch (NumberFormatException ignored) {}
    throw new VitraException("Enter a number for " + labels.get(id) + ".");
  }
  public String key(String id) {
    JComboBox<?> c = (JComboBox<?>) fields.get(id); int i = c.getSelectedIndex();
    if (i < 0) throw new VitraException("Choose " + labels.get(id).toLowerCase(Locale.ROOT) + ".");
    return keys.get(id).get(i);
  }
  public Vessel vessel(String id, Lab lab) {
    String k = key(id); Vessel v = k.isEmpty() ? null : lab.vessel(k.charAt(0));
    if (v == null) throw new VitraException("Add an eligible vessel to the bench first.");
    return v;
  }
  public boolean checked(String id) { return ((JCheckBox) fields.get(id)).isSelected(); }
  public String text(String id) { return ((JTextField) fields.get(id)).getText(); }
  public JComponent field(String id) { return fields.get(id); }
  public void set(String id, double v) { ((JTextField) fields.get(id)).setText(Fmt.num(v, 6)); }
}
