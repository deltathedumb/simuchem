package vitra.ui;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** Dark laboratory theme: palette, fonts and the few custom-painted controls used throughout. */
public final class Theme {
  private Theme() {}
  public static final Color BG = new Color(0x10151b), PANEL = new Color(0x171d25), RAISED = new Color(0x1e2630), FIELD = new Color(0x121820),
      LINE = new Color(0x2b333e), LINE_HI = new Color(0x3c4856), INK = new Color(0xecf3fa), DIM = new Color(0x9daebf), FAINT = new Color(0x6f8091),
      MINT = new Color(0x75e9ca), MINT_DARK = new Color(0x1c3735), BLUE = new Color(0x85bffe), WARN = new Color(0xffc37e), DANGER = new Color(0xff968e),
      BENCH_TOP = new Color(0x253241), BENCH_EDGE = new Color(0x526373);
  public static Font UI, UI_BOLD, SMALL, MONO, MONO_BIG, TITLE;

  public static void install() {
    String family = pick("Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "DejaVu Sans", Font.SANS_SERIF);
    String mono = pick("Cascadia Mono", "Consolas", "JetBrains Mono", "Menlo", "DejaVu Sans Mono", Font.MONOSPACED);
    UI = new Font(family, Font.PLAIN, 13); UI_BOLD = UI.deriveFont(Font.BOLD); SMALL = UI.deriveFont(11.5f);
    MONO = new Font(mono, Font.PLAIN, 12); MONO_BIG = new Font(mono, Font.BOLD, 30); TITLE = new Font(family, Font.BOLD, 16);
    /* A flat dark Metal theme instead of Ocean: Ocean paints buttons, combo arrows and scroll bars with
       light gradients that ignore the colours below (white buttons in dialogs). */
    MetalLookAndFeel.setCurrentTheme(new DefaultMetalTheme() {
      @Override public String getName() { return "Simuchem dark"; }
      @Override protected javax.swing.plaf.ColorUIResource getPrimary1() { return new ColorUIResource(LINE_HI); }
      @Override protected javax.swing.plaf.ColorUIResource getPrimary2() { return new ColorUIResource(MINT_DARK); }
      @Override protected javax.swing.plaf.ColorUIResource getPrimary3() { return new ColorUIResource(MINT_DARK); }
      @Override protected javax.swing.plaf.ColorUIResource getSecondary1() { return new ColorUIResource(LINE); }
      @Override protected javax.swing.plaf.ColorUIResource getSecondary2() { return new ColorUIResource(LINE_HI); }
      @Override protected javax.swing.plaf.ColorUIResource getSecondary3() { return new ColorUIResource(RAISED); }
      @Override protected javax.swing.plaf.ColorUIResource getBlack() { return new ColorUIResource(INK); }
      @Override protected javax.swing.plaf.ColorUIResource getWhite() { return new ColorUIResource(RAISED); }
      @Override public javax.swing.plaf.ColorUIResource getControlTextColor() { return new ColorUIResource(INK); }
      @Override public javax.swing.plaf.ColorUIResource getSystemTextColor() { return new ColorUIResource(INK); }
      @Override public javax.swing.plaf.ColorUIResource getUserTextColor() { return new ColorUIResource(INK); }
      @Override public javax.swing.plaf.ColorUIResource getInactiveControlTextColor() { return new ColorUIResource(FAINT); }
      @Override public javax.swing.plaf.ColorUIResource getMenuForeground() { return new ColorUIResource(INK); }
      @Override public javax.swing.plaf.ColorUIResource getWindowBackground() { return new ColorUIResource(PANEL); }
    });
    try { UIManager.setLookAndFeel(new MetalLookAndFeel()); } catch (Exception ignored) {}
    UIManager.put("ButtonUI", DarkButtonUI.class.getName());
    Object[][] keys = {
      {"Panel.background", PANEL}, {"Label.foreground", INK}, {"Label.background", PANEL},
      {"Button.background", RAISED}, {"Button.foreground", INK}, {"Button.select", LINE_HI}, {"Button.focus", MINT},
      {"ToggleButton.background", RAISED}, {"ToggleButton.foreground", INK}, {"ToggleButton.select", MINT_DARK},
      {"TextField.background", FIELD}, {"TextField.foreground", INK}, {"TextField.caretForeground", MINT}, {"TextField.selectionBackground", MINT_DARK},
      {"TextField.selectionForeground", INK}, {"TextField.inactiveBackground", PANEL}, {"TextField.inactiveForeground", FAINT},
      {"FormattedTextField.background", FIELD}, {"FormattedTextField.foreground", INK}, {"FormattedTextField.caretForeground", MINT},
      {"TextArea.background", FIELD}, {"TextArea.foreground", INK}, {"TextArea.caretForeground", MINT}, {"TextArea.selectionBackground", MINT_DARK},
      {"ComboBox.background", FIELD}, {"ComboBox.foreground", INK}, {"ComboBox.selectionBackground", MINT_DARK}, {"ComboBox.selectionForeground", INK},
      {"ComboBox.buttonBackground", RAISED}, {"ComboBox.buttonDarkShadow", LINE}, {"ComboBox.buttonHighlight", RAISED}, {"ComboBox.buttonShadow", LINE},
      {"ComboBox.disabledBackground", PANEL}, {"ComboBox.disabledForeground", FAINT},
      {"List.background", FIELD}, {"List.foreground", INK}, {"List.selectionBackground", MINT_DARK}, {"List.selectionForeground", INK},
      {"Table.background", PANEL}, {"Table.foreground", INK}, {"Table.selectionBackground", MINT_DARK}, {"Table.selectionForeground", MINT},
      {"Table.gridColor", LINE}, {"Table.focusCellHighlightBorder", BorderFactory.createEmptyBorder()},
      {"TableHeader.background", RAISED}, {"TableHeader.foreground", DIM}, {"TableHeader.cellBorder", BorderFactory.createMatteBorder(0, 0, 1, 0, LINE)},
      {"Tree.background", PANEL}, {"Tree.foreground", INK}, {"Tree.textForeground", INK}, {"Tree.textBackground", PANEL},
      {"Tree.selectionBackground", MINT_DARK}, {"Tree.selectionForeground", MINT}, {"Tree.selectionBorderColor", MINT_DARK}, {"Tree.hash", LINE},
      {"ScrollPane.background", PANEL}, {"Viewport.background", PANEL}, {"ScrollBar.background", PANEL}, {"ScrollBar.thumb", LINE_HI},
      {"ScrollBar.thumbShadow", LINE_HI}, {"ScrollBar.thumbHighlight", LINE_HI}, {"ScrollBar.thumbDarkShadow", LINE_HI}, {"ScrollBar.track", PANEL},
      {"ScrollBar.trackHighlight", PANEL}, {"ScrollBar.width", 10},
      {"TabbedPane.background", PANEL}, {"TabbedPane.foreground", DIM}, {"TabbedPane.selected", RAISED}, {"TabbedPane.contentAreaColor", PANEL},
      {"TabbedPane.light", LINE}, {"TabbedPane.highlight", LINE}, {"TabbedPane.shadow", LINE}, {"TabbedPane.darkShadow", LINE}, {"TabbedPane.focus", PANEL},
      {"TabbedPane.selectHighlight", LINE}, {"TabbedPane.borderHightlightColor", LINE}, {"TabbedPane.tabAreaBackground", PANEL}, {"TabbedPane.unselectedBackground", PANEL},
      {"TabbedPane.contentBorderInsets", new Insets(1, 0, 0, 0)}, {"TabbedPane.tabInsets", new Insets(6, 12, 6, 12)},
      {"MenuBar.background", BG}, {"MenuBar.foreground", INK}, {"MenuBar.border", BorderFactory.createMatteBorder(0, 0, 1, 0, LINE)},
      {"Menu.background", BG}, {"Menu.foreground", INK}, {"Menu.selectionBackground", MINT_DARK}, {"Menu.selectionForeground", INK},
      {"MenuItem.background", RAISED}, {"MenuItem.foreground", INK}, {"MenuItem.selectionBackground", MINT_DARK}, {"MenuItem.selectionForeground", INK},
      {"MenuItem.acceleratorForeground", FAINT}, {"MenuItem.acceleratorSelectionForeground", DIM},
      {"CheckBoxMenuItem.background", RAISED}, {"CheckBoxMenuItem.foreground", INK}, {"CheckBoxMenuItem.selectionBackground", MINT_DARK},
      {"RadioButtonMenuItem.background", RAISED}, {"RadioButtonMenuItem.foreground", INK}, {"RadioButtonMenuItem.selectionBackground", MINT_DARK},
      {"PopupMenu.background", RAISED}, {"PopupMenu.border", BorderFactory.createLineBorder(LINE_HI)}, {"Separator.foreground", LINE}, {"Separator.background", RAISED},
      {"SplitPane.background", BG}, {"SplitPane.dividerSize", 5}, {"SplitPaneDivider.draggingColor", LINE_HI}, {"SplitPane.border", BorderFactory.createEmptyBorder()},
      {"ToolTip.background", RAISED}, {"ToolTip.foreground", INK}, {"ToolTip.border", BorderFactory.createLineBorder(LINE_HI)},
      {"OptionPane.background", PANEL}, {"OptionPane.messageForeground", INK}, {"CheckBox.background", PANEL}, {"CheckBox.foreground", INK},
      {"RadioButton.background", PANEL}, {"RadioButton.foreground", INK}, {"Spinner.background", FIELD}, {"Spinner.foreground", INK},
      {"Slider.background", PANEL}, {"Slider.foreground", MINT}, {"Slider.focus", PANEL}, {"ProgressBar.foreground", MINT}, {"ProgressBar.background", FIELD},
      {"TitledBorder.titleColor", DIM}, {"control", PANEL}, {"controlText", INK}, {"text", INK}, {"textText", INK}, {"window", PANEL}};
    for (Object[] k : keys) UIManager.put(k[0], k[1] instanceof Color c ? new ColorUIResource(c) : k[1]);
    for (String k : new String[]{"Label", "Button", "ToggleButton", "TextField", "FormattedTextField", "ComboBox", "List", "Table", "Tree", "TabbedPane",
        "Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem", "MenuBar", "ToolTip", "CheckBox", "RadioButton", "Spinner", "OptionPane"})
      UIManager.put(k + ".font", UI);
    UIManager.put("TableHeader.font", SMALL); UIManager.put("TextArea.font", UI);
    UIManager.put("TextField.border", fieldBorder()); UIManager.put("FormattedTextField.border", fieldBorder());
    UIManager.put("ComboBox.border", BorderFactory.createLineBorder(LINE_HI));
    UIManager.put("Button.border", BorderFactory.createEmptyBorder(6, 12, 6, 12));
    UIManager.put("Button.gradient", null); UIManager.put("MenuBar.gradient", null); UIManager.put("CheckBox.gradient", null); UIManager.put("Slider.gradient", null); UIManager.put("ToggleButton.gradient", null); UIManager.put("ScrollBar.gradient", null);
    ToolTipManager.sharedInstance().setInitialDelay(450);
  }
  private static String pick(String... names) {
    var avail = java.util.Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
    for (String n : names) if (avail.contains(n)) return n;
    return names[names.length - 1];
  }
  public static Border fieldBorder() { return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE_HI), BorderFactory.createEmptyBorder(4, 7, 4, 7)); }
  public static Border pad(int t, int l, int b, int r) { return BorderFactory.createEmptyBorder(t, l, b, r); }

  /** Flat rounded button. kind: 0 normal, 1 primary (mint), 2 quiet (no background). */
  public static JButton button(String text, int kind) {
    JButton b = new JButton(text);
    b.setUI(new BasicButtonUI() {
      @Override public void paint(Graphics g0, JComponent c) {
        Graphics2D g = (Graphics2D) g0.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        ButtonModel m = ((AbstractButton) c).getModel();
        Color fill = kind == 1 ? (m.isPressed() ? new Color(0x3a9d85) : m.isRollover() ? new Color(0x5cc7ab) : new Color(0x4db69b)) : kind == 2 ? (m.isRollover() ? RAISED : null) : (m.isRollover() ? new Color(0x2c3845) : RAISED);
        if (!c.isEnabled()) fill = kind == 2 ? null : PANEL;
        var r = new RoundRectangle2D.Double(0.5, 0.5, c.getWidth() - 1, c.getHeight() - 1, 8, 8);
        if (fill != null) { g.setColor(fill); g.fill(r); }
        if (kind == 0) { g.setColor(c.isEnabled() ? LINE_HI : LINE); g.draw(r); }
        if (c.hasFocus() && kind != 2) { g.setColor(MINT); g.draw(new RoundRectangle2D.Double(1.5, 1.5, c.getWidth() - 3, c.getHeight() - 3, 7, 7)); }
        g.dispose();
        super.paint(g0, c);
      }
    });
    b.setOpaque(false); b.setContentAreaFilled(false); b.setRolloverEnabled(true); b.setFocusPainted(false);
    b.setForeground(kind == 1 ? new Color(0x06201b) : kind == 2 ? DIM : INK);
    b.setFont(kind == 1 ? UI_BOLD : UI);
    b.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
    b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    return b;
  }
  /** Plain buttons the app does not style itself (dialog OK/Cancel and the like): dark, like button(text, 0). */
  public static class DarkButtonUI extends BasicButtonUI {
    public static javax.swing.plaf.ComponentUI createUI(JComponent c) { return new DarkButtonUI(); }
    @Override public void installDefaults(AbstractButton b) {
      super.installDefaults(b); b.setOpaque(false); b.setContentAreaFilled(false); b.setRolloverEnabled(true); b.setFocusPainted(false);
      if (b.getForeground() == null || b.getForeground() instanceof javax.swing.plaf.UIResource) b.setForeground(INK);
      b.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
    }
    @Override public void paint(Graphics g0, JComponent c) {
      Graphics2D g = (Graphics2D) g0.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      ButtonModel m = ((AbstractButton) c).getModel(); boolean def = c instanceof JButton jb && jb.isDefaultButton();
      Color fill = !c.isEnabled() ? PANEL : m.isPressed() ? LINE : m.isRollover() ? new Color(0x2c3845) : def ? MINT_DARK : RAISED;
      var r = new RoundRectangle2D.Double(0.5, 0.5, c.getWidth() - 1, c.getHeight() - 1, 8, 8);
      g.setColor(fill); g.fill(r); g.setColor(def ? new Color(0x2f6b5e) : c.isEnabled() ? LINE_HI : LINE); g.draw(r);
      if (c.hasFocus()) { g.setColor(MINT); g.draw(new RoundRectangle2D.Double(1.5, 1.5, c.getWidth() - 3, c.getHeight() - 3, 7, 7)); }
      g.dispose(); super.paint(g0, c);
    }
  }
  public static JLabel label(String text, Font f, Color c) { JLabel l = new JLabel(text); l.setFont(f); l.setForeground(c); return l; }
  public static JLabel eyebrow(String text) { JLabel l = label(text.toUpperCase(), SMALL.deriveFont(Font.BOLD, 10.5f), DIM); return l; }
  public static JScrollPane scroll(Component c) {
    JScrollPane s = new JScrollPane(c); s.setBorder(BorderFactory.createEmptyBorder()); s.getViewport().setBackground(PANEL);
    s.getVerticalScrollBar().setUnitIncrement(16); return s;
  }
  public static Color hex(String h, Color def) {
    if (h == null || h.length() != 7) return def;
    try { return new Color(Integer.parseInt(h.substring(1), 16)); } catch (NumberFormatException e) { return def; }
  }
  public static Color group(String g) {
    return switch (g) { case "Salts" -> new Color(0x64d6b8); case "Acids" -> new Color(0xff998f); case "Bases" -> new Color(0xb29aff);
      case "Organics" -> new Color(0xffce7a); case "Metals" -> new Color(0xb9c4cf); case "Redox" -> new Color(0xd58bf0); default -> new Color(0xb0c5d7); };
  }
  public static void antialias(Graphics2D g) {
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
  }
  /** Font with fallback for symbols that text fonts often lack. */
  public static Font symbols(float size) { return new Font(Font.DIALOG, Font.PLAIN, Math.round(size)); }
  /** Panel that follows the width of the scroll pane it sits in, so content wraps instead of scrolling sideways. */
  public static JPanel tracking(LayoutManager l) {
    class Track extends JPanel implements Scrollable {
      Track() { super(l); setOpaque(false); }
      public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
      public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
      public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 120; }
      public boolean getScrollableTracksViewportWidth() { return true; }
      public boolean getScrollableTracksViewportHeight() { return false; }
    }
    return new Track();
  }
  /** Text field that shows a placeholder while empty. */
  public static JTextField hintField(String hint) {
    return new JTextField() {
      @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (getText().isEmpty()) { Graphics2D g2 = (Graphics2D) g.create(); antialias(g2); g2.setColor(FAINT); g2.setFont(getFont());
          Insets i = getInsets(); g2.drawString(hint, i.left, i.top + g2.getFontMetrics().getAscent() + 1); g2.dispose(); }
      }
    };
  }
  /** Dark divider for split panes. */
  public static void divider(JSplitPane s) {
    if (s.getUI() instanceof javax.swing.plaf.basic.BasicSplitPaneUI ui) { var d = ui.getDivider(); d.setBorder(BorderFactory.createEmptyBorder()); d.setBackground(LINE); }
    s.setContinuousLayout(true);
  }
  /** Card container with a 1px border. */
  public static JPanel card(LayoutManager l) {
    JPanel p = new JPanel(l) {
      @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create(); antialias(g);
        g.setColor(getBackground()); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        g.setColor(LINE); g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12); g.dispose();
      }
    };
    p.setOpaque(false); p.setBackground(RAISED); p.setBorder(pad(10, 12, 10, 12)); return p;
  }
}
