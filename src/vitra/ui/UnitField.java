package vitra.ui;

import vitra.core.*;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.2.0.0: a number field with its own unit picker. The value is kept in the quantity's base unit
 * (mg, mL, M, °C ...); switching the unit converts what is shown, so 1500 mg becomes 1.5 g. The unit
 * chosen is remembered for the next field of the same quantity.
 */
final class UnitField extends JPanel {
  final JTextField text = new JTextField(6);
  final JComboBox<String> unit = new JComboBox<>();
  private Units.Q q; private boolean quiet; private final List<Runnable> onChange = new ArrayList<>();

  UnitField(Units.Q q) {
    super(new BorderLayout(4, 0)); setOpaque(false);
    text.setFont(Theme.MONO.deriveFont(13f)); unit.setFont(Theme.SMALL);
    add(text, BorderLayout.CENTER); add(unit, BorderLayout.EAST);
    setQuantity(q);
    unit.addActionListener(e -> {
      if (quiet) return;
      String old = (String) unit.getClientProperty("was"), now = (String) unit.getSelectedItem();
      if (old != null && now != null && !old.equals(now)) {
        try { double base = this.q.unit(old).to(parse()); quiet = true; text.setText(Fmt.num(this.q.unit(now).from(base), 6)); quiet = false; }
        catch (NumberFormatException ignored) {}
        Units.setEntered(this.q, now);
      }
      unit.putClientProperty("was", now); fire();
    });
    text.getDocument().addDocumentListener(new DocumentListener() {
      public void insertUpdate(DocumentEvent e) { if (!quiet) fire(); } public void removeUpdate(DocumentEvent e) { if (!quiet) fire(); } public void changedUpdate(DocumentEvent e) {} });
  }
  /** Changes the quantity (a stock switching from the balance to a pipette goes from mass to volume). */
  void setQuantity(Units.Q nq) {
    if (nq == q) return;
    q = nq; quiet = true; unit.removeAllItems();
    for (Units.U u : q.units) unit.addItem(u.sym());
    unit.setSelectedItem(Units.entered(q)); unit.putClientProperty("was", Units.entered(q)); quiet = false;
  }
  Units.Q quantity() { return q; }
  private double parse() { return Double.parseDouble(text.getText().trim().replace(",", "")); }
  /** The value in base units; NumberFormatException when the field does not hold a number. */
  double base() { return q.unit((String) unit.getSelectedItem()).to(parse()); }
  void setBase(double base) { quiet = true; text.setText(Double.isNaN(base) ? "" : Fmt.num(q.unit((String) unit.getSelectedItem()).from(base), 6)); quiet = false; }
  void onChange(Runnable r) { onChange.add(r); }
  private void fire() { for (Runnable r : onChange) r.run(); }
  @Override public void setEnabled(boolean e) { super.setEnabled(e); text.setEnabled(e); unit.setEnabled(e); }
  void setText(String s) { quiet = true; text.setText(s); quiet = false; }
}
