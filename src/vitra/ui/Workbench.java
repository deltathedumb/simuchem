package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

/** Main window: stockroom on the left, the bench in the middle, the inspector on the right and the
 *  activity dock below. Every action is reachable from the menus and the command palette (Ctrl+K). */
public final class Workbench extends JFrame {
  public final Session session;
  final StockroomPanel stockroom; final BenchPanel bench; final InspectorPanel inspector; final DockPanel dock;
  private final JLabel goal = Theme.label(" ", Theme.UI, Theme.DIM), clockTime = Theme.label("00:00:00", Theme.MONO.deriveFont(15f), Theme.INK);
  private final JButton playBtn = Theme.button("❚❚", 0), undoBtn = Theme.button("Undo", 2), redoBtn = Theme.button("Redo", 2);
  private static final double[] SPEEDS = {.1, .25, .5, 1, 5, 30, 120};
  private final JComboBox<String> speed = new JComboBox<>(new String[]{"0.1×", "0.25×", "0.5×", "1×", "5×", "30×", "120×"});
  private final JLabel status = Theme.label(" ", Theme.SMALL, Theme.DIM);
  private final JLabel toast = new JLabel();
  private final JPanel toastBox = new JPanel(new BorderLayout(0, 8)), toastButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
  private javax.swing.Timer toastTimer;
  static int modal;
  private final Path prefsFile;
  final Map<String, JDialog> instruments = new HashMap<>();

  public Workbench(Session session, Path dataDir) {
    super("Simuchem " + Sim.cat.version);
    this.session = session; this.prefsFile = dataDir.resolve("prefs.json");
    session.errorSink = m -> toast(m, true); session.failure = this::failure; session.modalOpen = () -> modal;
    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
    addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) { quit(); } });
    getContentPane().setBackground(Theme.BG);
    stockroom = new StockroomPanel(this); bench = new BenchPanel(this); inspector = new InspectorPanel(this); dock = new DockPanel(this);
    loadPrefs();

    JPanel header = new JPanel(new BorderLayout(16, 0)); header.setBackground(new Color(0x141a21)); header.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE), Theme.pad(8, 16, 8, 12)));
    JLabel brand = new JLabel("<html><span style='font-size:15pt;font-weight:bold;color:#ecf3fa'>Simuchem</span>&nbsp;&nbsp;<span style='color:#8fa1b3;font-family:monospace'>" + Sim.cat.version + "</span></html>");
    brand.setIcon(new Icon() {   /* a conical flask with liquid and a rising bubble */
      public void paintIcon(Component c, Graphics g0, int x, int y) { Graphics2D g = (Graphics2D) g0; Theme.antialias(g);
        java.awt.geom.Path2D f = new java.awt.geom.Path2D.Double();
        f.moveTo(x + 11, y + 2); f.lineTo(x + 19, y + 2); f.lineTo(x + 19, y + 10); f.lineTo(x + 27, y + 25); f.quadTo(x + 28, y + 27, x + 26, y + 27);
        f.lineTo(x + 4, y + 27); f.quadTo(x + 2, y + 27, x + 3, y + 25); f.lineTo(x + 11, y + 10); f.closePath();
        java.awt.Shape old = g.getClip(); g.clip(f); g.setColor(new Color(0x70efcf)); g.fillRect(x, y + 17, 30, 12); g.setClip(old);
        g.setColor(new Color(0xdcecf5)); g.setStroke(new BasicStroke(1.8f)); g.draw(f); g.drawLine(x + 9, y + 2, x + 21, y + 2);
        g.setColor(new Color(0x77bcff)); g.fillOval(x + 13, y + 11, 4, 4); g.setColor(new Color(0xdcecf5)); g.drawOval(x + 16, y + 5, 3, 3); }
      public int getIconWidth() { return 30; } public int getIconHeight() { return 28; } });
    header.add(brand, BorderLayout.WEST);
    header.add(goal, BorderLayout.CENTER);
    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); right.setOpaque(false);
    undoBtn.setToolTipText("Undo (Ctrl+Z)"); redoBtn.setToolTipText("Redo (Ctrl+Y)");
    undoBtn.addActionListener(e -> session.undo()); redoBtn.addActionListener(e -> session.redo());
    JButton palette = Theme.button("Commands  Ctrl+K", 0); palette.setToolTipText("Command palette (Ctrl+K)"); palette.addActionListener(e -> commandPalette());
    JButton instr = Theme.button("Instruments", 1);
 instr.addActionListener(e -> instrumentMenu().show(instr, 0, instr.getHeight()));
    right.add(undoBtn); right.add(redoBtn); right.add(palette); right.add(instr);
    header.add(right, BorderLayout.EAST);

    JPanel clock = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); clock.setBackground(new Color(0x141a21));
    clock.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE));
    playBtn.setToolTipText("Run or pause the bench clock (F5)"); playBtn.addActionListener(e -> togglePlay());
    speed.setToolTipText("Clock rate: slow motion below 1×"); speed.setSelectedIndex(3); speed.addActionListener(e -> session.speed = SPEEDS[speed.getSelectedIndex()]);
    JButton adv = Theme.button("Advance…", 0); adv.addActionListener(e -> openInstrument("time"));
    clock.add(Theme.label("Bench clock", Theme.SMALL, Theme.DIM)); clock.add(clockTime); clock.add(playBtn); clock.add(speed); clock.add(adv);
    clock.add(Box.createHorizontalStrut(18));
    clock.add(Theme.label("Drag a reagent onto a vessel to dispense · drop one vessel on another to pour · right-click for actions", Theme.SMALL, Theme.FAINT));

    JScrollPane benchScroll = new JScrollPane(bench); benchScroll.setBorder(BorderFactory.createEmptyBorder());
    benchScroll.getVerticalScrollBar().setUnitIncrement(24); benchScroll.getHorizontalScrollBar().setUnitIncrement(24);
    JPanel center = new JPanel(new BorderLayout()); center.add(benchScroll, BorderLayout.CENTER); center.add(clock, BorderLayout.SOUTH);
    JSplitPane vert = new JSplitPane(JSplitPane.VERTICAL_SPLIT, center, dock); vert.setResizeWeight(.72); vert.setBorder(null); vert.setDividerLocation(560);
    stockroom.setPreferredSize(new Dimension(300, 400)); inspector.setPreferredSize(new Dimension(370, 400));
    JSplitPane left = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, stockroom, vert); left.setBorder(null); left.setResizeWeight(0);
    JSplitPane all = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, inspector); all.setBorder(null); all.setResizeWeight(1);
    Theme.divider(vert); Theme.divider(left); Theme.divider(all);
    JPanel statusBar = new JPanel(new BorderLayout()); statusBar.setBackground(Theme.BG); statusBar.setBorder(Theme.pad(4, 12, 4, 12));
    statusBar.add(status, BorderLayout.CENTER);
    long mods = Sim.cat.modules.stream().filter(m -> !m.builtin() && m.loaded()).count();
    JLabel modLabel = Theme.label(Sim.cat.modules.stream().filter(Catalog.Module::builtin).count() + " built-in modules" + (mods > 0 ? " · " + mods + " addon module" + (mods > 1 ? "s" : "") : "") + "   ", Theme.SMALL, Theme.FAINT);
    modLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); modLabel.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { modulesDialog(); } });
    statusBar.add(modLabel, BorderLayout.EAST);
    setLayout(new BorderLayout()); add(header, BorderLayout.NORTH); add(all, BorderLayout.CENTER); add(statusBar, BorderLayout.SOUTH);
    setJMenuBar(menus());

    toast.setOpaque(false); toast.setForeground(new Color(0xffd7cf)); toast.setFont(Theme.UI);
    toastButtons.setOpaque(false);
    toastBox.setOpaque(true); toastBox.setBackground(new Color(0x48302e)); toastBox.add(toast, BorderLayout.CENTER); toastBox.add(toastButtons, BorderLayout.SOUTH);
    toastBox.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xbc746c)), Theme.pad(10, 14, 10, 14))); toastBox.setVisible(false);
    getLayeredPane().add(toastBox, JLayeredPane.POPUP_LAYER);

    session.listen(tick -> { refresh(tick); var br = session.lab.broken; if (!br.isEmpty()) { toast(br.get(br.size() - 1) + ".", true); br.clear(); } });
    KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
      if (e.getID() != KeyEvent.KEY_PRESSED || !isActive()) return false;
      if (e.getKeyCode() == KeyEvent.VK_F5) { togglePlay(); return true; }
      return false;
    });
    setSize(1500, 940); setMinimumSize(new Dimension(1100, 700)); setLocationRelativeTo(null);
    refresh(false);
  }

  /* ---------- refresh ---------- */
  void refresh(boolean tick) {
    clockTime.setText(Fmt.time(session.lab.seconds));
    playBtn.setText(session.playing ? "Pause" : "Run");
    if (!tick) {
      bench.revalidate(); stockroom.updateCard();
      undoBtn.setEnabled(session.canUndo()); redoBtn.setEnabled(session.canRedo());
      var last = session.lab.log.isEmpty() ? null : session.lab.log.get(session.lab.log.size() - 1);
      status.setText(last == null ? "Ready" : "● " + last.msg()); status.setForeground(Theme.DIM);
    }
    var p = Protocols.ALL.get(Math.max(0, Math.min(session.lab.protocol, Protocols.ALL.size() - 1)));
    boolean met = Protocols.met(session.lab);
    goal.setText(p.check() == null ? "" : "<html>" + (met ? "<font color='#75e9ca'>✓ Target reached · </font>" : "") + "<b>" + p.title() + "</b> &nbsp; <font color='#9daebf'>" + p.objective() + "</font></html>");
    bench.repaint(); inspector.refresh(tick); dock.refresh(tick);
  }
  public void toast(String msg, boolean error) { show(msg, error, List.of()); }
  /** 0.2.0.0: a rejected action with its ways out as buttons; the message stays up until used or closed. */
  public void failure(VitraException e) { show(e.getMessage(), true, e.recoveries); }
  private void show(String msg, boolean error, List<VitraException.Recovery> ways) {
    toast.setText("<html><div style='width:440px'>" + msg + "</div></html>");
    toastBox.setBackground(error ? new Color(0x48302e) : new Color(0x18302f)); toast.setForeground(error ? new Color(0xffd7cf) : Theme.MINT);
    toastBox.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(error ? new Color(0xbc746c) : new Color(0x2f6b5e)), Theme.pad(10, 14, 10, 14)));
    toastButtons.removeAll();
    for (VitraException.Recovery r : ways) {
      JButton b = Theme.button(r.label(), 0); b.setFont(Theme.SMALL);
      b.addActionListener(ev -> { toastBox.setVisible(false); SwingUtilities.invokeLater(r.action()); });
      toastButtons.add(b);
    }
    if (!ways.isEmpty()) { JButton x = Theme.button("Dismiss", 2); x.setFont(Theme.SMALL); x.addActionListener(ev -> toastBox.setVisible(false)); toastButtons.add(x); }
    toastButtons.setVisible(!ways.isEmpty());
    Dimension d = toastBox.getPreferredSize();
    toastBox.setBounds((getLayeredPane().getWidth() - d.width) / 2, getLayeredPane().getHeight() - d.height - 60, d.width, d.height);
    toastBox.revalidate(); toastBox.setVisible(true);
    status.setText((error ? "⚠ " : "") + msg); status.setForeground(error ? Theme.DANGER : Theme.MINT);
    if (toastTimer != null) toastTimer.stop();
    toastTimer = new javax.swing.Timer(ways.isEmpty() ? 4500 : 20000, ev -> toastBox.setVisible(false)); toastTimer.setRepeats(false); toastTimer.start();
  }
  void togglePlay() { session.playing = !session.playing; refresh(false); }

  /* ---------- menus ---------- */
  private static JMenuItem item(String text, String key, Runnable r) {
    JMenuItem i = new JMenuItem(text); if (key != null) i.setAccelerator(KeyStroke.getKeyStroke(key)); i.addActionListener(e -> r.run()); return i;
  }
  private JMenuBar menus() {
    JMenuBar bar = new JMenuBar();
    JMenu file = new JMenu("File");
    file.add(item("New blank bench", "ctrl N", () -> startProtocol(1)));
    file.add(item("Starter solutions", null, () -> startProtocol(0)));
    file.addSeparator();
    file.add(item("Open session…", "ctrl O", this::openSession));
    file.add(item("Save session as…", "ctrl S", () -> Files2.saveText(this, "Simuchem-bench.json", session.lab.toJson())));
    file.addSeparator();
    file.add(item("Export notebook CSV…", null, this::exportNotebook));
    file.add(item("Export speciation CSV…", null, this::exportSpeciation));
    file.addSeparator();
    file.add(item("Exit", "ctrl Q", this::quit));
    JMenu edit = new JMenu("Edit");
    edit.add(item("Undo", "ctrl Z", session::undo)); edit.add(item("Redo", "ctrl Y", session::redo));
    edit.addSeparator();
    edit.add(item("Command palette…", "ctrl K", this::commandPalette));
    edit.add(item("Find reagent", "ctrl F", stockroom::focusSearch));
    edit.addSeparator();
    edit.add(item("Rename sample…", "F2", this::renameDialog));
    edit.add(item("Empty sample…", null, this::emptyDialog));
    edit.add(item("Remove vessel", null, this::removeVessel));
    JMenu view = new JMenu("View");
    view.add(item("Units…", "ctrl U", this::unitsDialog));
    JMenu benchM = new JMenu("Bench");
    benchM.add(item("Add glassware…", "ctrl shift N", this::newVesselDialog));
    benchM.add(item("Saved samples…", "ctrl L", () -> Dialogs.library(this)));
    benchM.add(item("Save selected sample…", null, () -> Dialogs.saveSample(this)));
    benchM.add(item("Split selected sample…", null, () -> Dialogs.split(this)));
    benchM.add(item("Compare samples…", null, () -> Dialogs.compare(this, null)));
    benchM.addSeparator();
    benchM.add(item("Run or pause clock", "F5", this::togglePlay));
    benchM.add(item("Advance time…", "ctrl T", () -> openInstrument("time")));
    benchM.add(item("Arrange glassware", null, () -> { for (Vessel v : session.lab.b) v.x = Double.NaN; bench.revalidate(); bench.repaint(); }));
    JMenu instr = new JMenu("Instruments");
    for (String[] g : Instruments.GROUPS) { if (g.length == 1) { instr.addSeparator(); JMenuItem h = new JMenuItem(g[0]); h.setEnabled(false); instr.add(h); continue; }
      instr.add(item(g[1], g.length > 2 ? g[2] : null, () -> openInstrument(g[0]))); }
    JMenu exp = new JMenu("Experiments");
    exp.add(item("Browse experiments…", "ctrl E", this::experimentsDialog));
    exp.add(item("Recipe book…", "ctrl R", () -> RecipeBook.open(this)));
    exp.addSeparator();
    String domain = null; JMenu sub = null;
    for (int i = 0; i < Protocols.ALL.size(); i++) {
      var p = Protocols.ALL.get(i); int idx = i;
      exp.add(item(p.title() + "  ·  " + p.domain(), null, () -> startProtocol(idx)));
    }
    JMenu help = new JMenu("Help");
    help.add(item("Lab manual", "F1", () -> Dialogs.manual(this)));
    help.add(item("Modules…", null, this::modulesDialog));
    help.add(item("Data sources…", null, () -> Dialogs.sources(this)));
    help.add(item("About Simuchem", null, () -> Dialogs.about(this)));
    bar.add(file); bar.add(edit); bar.add(view); bar.add(benchM); bar.add(instr); bar.add(exp); bar.add(help);
    return bar;
  }
  JPopupMenu instrumentMenu() {
    JPopupMenu m = new JPopupMenu();
    for (String[] g : Instruments.GROUPS) { if (g.length == 1) { m.addSeparator(); JMenuItem h = new JMenuItem(g[0]); h.setEnabled(false); m.add(h); continue; }
      m.add(item(g[1], null, () -> openInstrument(g[0]))); }
    return m;
  }
  JPopupMenu vesselMenu(Vessel v) {
    JPopupMenu m = new JPopupMenu(); char id = v.id;
    JMenuItem head = new JMenuItem(v.label()); head.setEnabled(false); m.add(head); m.addSeparator();
    m.add(item("Add " + Sim.cat.reagentOf(session.lab.stock).name() + " here", null, () -> stockroom.dispenseInto(id)));
    JMenu pour = new JMenu("Pour into");
    for (Vessel o : session.lab.b) if (o.id != id) pour.add(item(o.label(), null, () -> pourDialog(session.lab.vessel(id), session.lab.vessel(o.id))));
    pour.setEnabled(pour.getItemCount() > 0 && v.v() > 0); m.add(pour);
    JMenu tools = new JMenu("Instruments");
    for (String[] g : Instruments.GROUPS) if (g.length > 1 && !g[0].equals("glass")) tools.add(item(g[1], null, () -> openInstrument(g[0])));
    m.add(tools);
    m.add(gasMenu(v));
    m.add(inspector.removeMenu(v));
    m.addSeparator();
    m.add(item("Full analysis", null, () -> openInstrument("analysis")));
    m.add(item("Split…", null, () -> Dialogs.split(this)));
    m.add(item("Save to library…", null, () -> Dialogs.saveSample(this)));
    m.add(item("Compare with…", null, () -> Dialogs.compare(this, null)));
    m.addSeparator();
    m.add(item("Rename…", null, this::renameDialog));
    m.add(item("Empty…", null, this::emptyDialog));
    m.add(item("Remove from bench…", null, this::removeVessel));
    return m;
  }
  /** 0.2.0.0: closures, delivery tubes, gas cylinders and the hot plate. */
  JMenu gasMenu(Vessel v) {
    char id = v.id; Lab lab = session.lab; JMenu m = new JMenu("Stopper, tubing & gas");
    JMenu close = new JMenu("Closure");
    for (int i = 0; i < Vessel.CLOSURES.length; i++) { int c = i;
      JMenuItem it = item((v.closure() == c ? "● " : "") + Vessel.CLOSURES[c], null, () -> session.apply(() -> {
        Vessel b = session.lab.vessel(id); if (c < 2 && session.lab.lineFrom(id) != null) Ops.disconnect(session.lab, b);
        Ops.close(session.lab, b, c, session.lab.lineFrom(id) != null); return b.label() + ": " + Vessel.CLOSURES[c].toLowerCase(); }));
      close.add(it); }
    m.add(close);
    if (lab.lineFrom(id) == null) {
      JMenu tube = new JMenu("Delivery tube to");
      for (Vessel o : lab.b) if (o.id != id) {
        tube.add(item(o.label() + ": bubble into the liquid", null, () -> session.apply(() -> { Ops.connect(session.lab, session.lab.vessel(id), session.lab.vessel(o.id), true); return "Delivery tube " + id + " → " + o.id + " (into the liquid)"; })));
        tube.add(item(o.label() + ": into the gas space", null, () -> session.apply(() -> { Ops.connect(session.lab, session.lab.vessel(id), session.lab.vessel(o.id), false); return "Delivery tube " + id + " → " + o.id + " (gas space)"; })));
      }
      tube.setEnabled(tube.getItemCount() > 0); m.add(tube);
    } else {
      Lab.GasLine out = lab.lineFrom(id);
      m.add(item((out.intoLiquid() ? "Lift the tube out of " : "Dip the tube into ") + out.to() + "'s liquid", null, () -> session.apply(() -> retube(id, null))));
      m.add(item("Remove the delivery tube", null, () -> session.apply(() -> { Ops.disconnect(session.lab, session.lab.vessel(id)); return "Delivery tube removed from " + id; })));
    }
    for (Lab.GasLine in : lab.lines) if (in.to() == id) {   /* tubes from other vessels that end in this one */
      char src = in.from();
      m.add(item((in.intoLiquid() ? "Withdraw the bubbler tube from " + src + " (to the gas space)" : "Dip the tube from " + src + " into the liquid"), null, () -> session.apply(() -> retube(src, null))));
      m.add(item("Pull out the tube from " + src, null, () -> session.apply(() -> { Ops.disconnect(session.lab, session.lab.vessel(src)); return "Delivery tube " + src + " → " + id + " removed"; })));
    }
    Lab.GasFeed fd = lab.feed(id);
    if (fd != null) {
      m.add(item(fd.intoLiquid ? "Withdraw the gas inlet from the liquid" : "Dip the gas inlet into the liquid", null, () -> session.apply(() -> {
        Lab.GasFeed f = session.lab.feed(id); if (f == null) throw new VitraException("No gas line to " + id + ".");
        if (!f.intoLiquid && !(session.lab.vessel(id).v() > 0)) throw new VitraException(id + " holds no liquid to bubble through.");
        f.intoLiquid = !f.intoLiquid; return f.intoLiquid ? "Gas inlet dipped into " + id + "'s liquid" : "Gas inlet lifted out of " + id + "'s liquid (now fills the gas space)"; })));
      m.add(item("Close the valve and remove the cylinder line", null, () -> session.apply(() -> { session.lab.feeds.remove(session.lab.feed(id)); return "Gas off; line removed from " + id; })));
    }
    JMenu cyl = new JMenu("Gas cylinder");
    String[][] gases = {{"N2", "Nitrogen"}, {"O2", "Oxygen"}, {"CO2", "Carbon dioxide"}, {"H2", "Hydrogen"}, {"Ar", "Argon"}, {"He", "Helium"}, {"NH3", "Ammonia (anhydrous)"}, {"HCl", "Hydrogen chloride"}, {"Cl2", "Chlorine"}, {"H2S", "Hydrogen sulfide"}};
    for (String[] gs : gases) if (Sim.cat.gas(gs[0]) >= 0) cyl.add(item(gs[1], null, () -> gasFeedDialog(id, gs[0], gs[1])));
    if (lab.feed(id) != null) { cyl.addSeparator(); cyl.add(item("Close the cylinder valve", null, () -> session.apply(() -> { session.lab.feeds.remove(session.lab.feed(id)); return "Gas off to " + id; }))); }
    m.add(cyl);
    JMenu hp = new JMenu("Hot plate");
    for (int w : new int[]{0, 50, 100, 200, 300, 500, 800}) hp.add(item((Math.round(v.heater()) == w ? "● " : "") + (w == 0 ? "Off" : w + " W"), null, () -> session.apply(() -> {
      Vessel b = session.lab.vessel(id); if (w > 0 && !Double.isNaN(b.target())) b.set("target", Double.NaN); b.set("heater", w); b.set("kin", 1);
      return w == 0 ? "Hot plate off under " + id : "Hot plate " + w + " W under " + id; })));
    m.add(hp);
    return m;
  }
  /** Moves the end of a delivery tube between a receiver's liquid and its gas space. */
  private String retube(char from, Boolean into) {
    Lab l = session.lab; Lab.GasLine g = l.lineFrom(from); if (g == null) throw new VitraException(from + " has no delivery tube.");
    boolean now = into != null ? into : !g.intoLiquid();
    if (now && !(l.vessel(g.to()).v() > 0)) throw new VitraException(g.to() + " holds no liquid to bubble through.");
    l.lines.set(l.lines.indexOf(g), new Lab.GasLine(g.from(), g.to(), now));
    return now ? "Tube " + from + " → " + g.to() + " dipped into the liquid" : "Tube " + from + " → " + g.to() + " withdrawn into the gas space";
  }
  void gasFeedDialog(char id, String gas, String name) {
    JTextField flow = new JTextField("50", 6); JCheckBox into = new JCheckBox("Bubble through the liquid (else fill the gas space)", true);
    JPanel p = new JPanel(new GridLayout(0, 1, 4, 4)); p.add(new JLabel(name + " flow · mL/min (at 25 °C, 1 atm)")); p.add(flow); p.add(into);
    if (JOptionPane.showConfirmDialog(this, p, name + " cylinder → " + id, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
    session.apply(() -> {
      double f; try { f = Double.parseDouble(flow.getText().trim()); } catch (NumberFormatException e) { throw new VitraException("Enter a flow rate."); }
      if (!(f > 0 && f <= 2000)) throw new VitraException("Flow must be between 0 and 2000 mL/min.");
      Lab.GasFeed old = session.lab.feed(id); if (old != null) session.lab.feeds.remove(old);
      session.lab.feeds.add(new Lab.GasFeed(id, gas, f, into.isSelected() && session.lab.vessel(id).v() > 0));
      return name + " " + Fmt.num(f) + " mL/min → " + id + (into.isSelected() ? " (bubbling)" : "");
    });
  }
  JPopupMenu benchMenu() {
    JPopupMenu m = new JPopupMenu();
    m.add(item("Add glassware…", null, this::newVesselDialog));
    m.add(item("Saved samples…", null, () -> Dialogs.library(this)));
    m.add(item("Arrange glassware", null, () -> { for (Vessel v : session.lab.b) v.x = Double.NaN; bench.revalidate(); bench.repaint(); }));
    return m;
  }

  /* ---------- actions ---------- */
  public void openInstrument(String id) {
    if (session.lab.selected() == null && !id.equals("glass")) { toast("Add glassware first.", true); return; }
    Instruments.open(this, id);
  }
  public void startProtocol(int i) {
    Lab fresh = Protocols.setup(i); fresh.bank.addAll(session.lab.bank); fresh.metrology = session.lab.metrology;
    session.replace(fresh, true); bench.revalidate();
  }
  void openSession() {
    Path p = Files2.chooseOpen(this, "*.json"); if (p == null) return;
    try {
      String text = Files.readString(p, StandardCharsets.UTF_8);
      if (text.length() > 15_000_000) throw new VitraException("Maximum session size is 15 MB.");
      Lab l = Lab.fromJson(text); session.replace(l, true); l.log("Imported session " + p.getFileName()); refresh(false);
    } catch (Exception e) { toast("Cannot open this session. " + e.getMessage(), true); }
  }
  void exportNotebook() {
    StringBuilder b = new StringBuilder("\uFEFF\"Step\",\"Seconds\",\"Action\",\"Vessel\",\"mL\",\"pH\",\"C\",\"Solids mg\",\"EC mS/cm\",\"I mol/L\",\"CO2 out mmol\"\r\n");
    int i = 0;
    for (var e : session.lab.log) { for (double[] v : e.values()) { b.append(i).append(',').append(e.time()).append(",\"").append(e.msg().replace("\"", "\"\"")).append("\",").append((char) v[0]);
      for (int k = 1; k < 8; k++) b.append(',').append(Double.isNaN(v[k]) ? "" : v[k]); b.append("\r\n"); } i++; }
    Files2.saveText(this, "Simuchem-notebook.csv", b.toString());
  }
  void exportSpeciation() {
    Vessel v = session.lab.selected(); if (v == null || v.v() == 0) { toast("Select a liquid sample first.", true); return; }
    Result r = v.read(); StringBuilder b = new StringBuilder("\uFEFF\"Species\",\"M\",\"mmol\",\"Activity\",\"z\"\r\n");
    for (var s : Sim.cat.species) { double c = r.c(s.index()); if (!Double.isNaN(c)) b.append('"').append(s.label()).append("\",").append(c).append(',').append(c * v.v()).append(',').append(r.a(s.index())).append(',').append(s.z()).append("\r\n"); }
    Files2.saveText(this, "Simuchem-speciation.csv", b.toString());
  }
  void quit() { session.save(true); savePrefs(); dispose(); System.exit(0); }
  /** 0.2.0.0: how each quantity is shown (a fixed unit, or Auto to pick the magnitude). */
  void unitsDialog() {
    Form f = new Form(2);
    for (Units.Q q : Units.Q.values()) {
      List<String[]> opts = new ArrayList<>();
      if (q.ladder) { StringBuilder ex = new StringBuilder(); for (Units.U u : q.units) if (u.offset() == 0 && Math.abs(Math.log10(u.factor()) - Math.rint(Math.log10(u.factor()))) < 1e-9) ex.append(ex.length() > 0 ? ", " : "").append(u.sym());
        opts.add(new String[]{"auto", "Auto (" + ex + ")"}); }
      for (Units.U u : q.units) opts.add(new String[]{u.sym(), u.sym()});
      f.choice(q.name(), q.title, Units.shown(q), false, opts);
    }
    f.note("Auto picks the size of unit that keeps a number readable: 850 mg, 2.4 g, 12 kg. Entry fields have their own unit pickers next to them.");
    if (!ask("Units", f, "Apply")) return;
    for (Units.Q q : Units.Q.values()) Units.setShown(q, f.key(q.name()));
    savePrefs(); stockroom.updateCard(); refresh(false);
  }
  void savePrefs() {
    Map<String, Object> m = new LinkedHashMap<>(); m.put("favorites", new ArrayList<>(stockroom.favorites)); m.put("playing", session.playing); m.put("units", Units.save());
    try { Files.createDirectories(prefsFile.getParent()); Files.writeString(prefsFile, Json.write(m)); } catch (Exception ignored) {}
  }
  private void loadPrefs() {
    try { var m = Json.obj(Json.parse(Files.readString(prefsFile)));
      for (Object o : Json.arr(m.getOrDefault("favorites", List.of()))) stockroom.favorites.add(String.valueOf(o));
      session.playing = !Boolean.FALSE.equals(m.get("playing")); stockroom.rebuild();
      if (m.get("units") instanceof Map<?, ?> u) { @SuppressWarnings("unchecked") Map<String, Object> um = (Map<String, Object>) u; Units.load(um); stockroom.updateCard(); }
    } catch (Exception ignored) {}
  }

  /* ---------- dialogs ---------- */
  /** Shows a modal dialog; returns true when the primary button was used. The bench clock pauses meanwhile. */
  boolean ask(String title, JComponent body, String primary) {
    JDialog d = new JDialog(this, title, true); boolean[] ok = {false};
    JPanel root = new JPanel(new BorderLayout(0, 14)); root.setBorder(Theme.pad(18, 20, 16, 20)); root.setBackground(Theme.PANEL);
    root.add(Theme.label(title, Theme.TITLE, Theme.INK), BorderLayout.NORTH); root.add(body, BorderLayout.CENTER);
    JPanel btn = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btn.setOpaque(false);
    JButton cancel = Theme.button("Cancel", 2), go = Theme.button(primary, 1);
    cancel.addActionListener(e -> d.dispose()); go.addActionListener(e -> { ok[0] = true; d.dispose(); });
    btn.add(cancel); btn.add(go); root.add(btn, BorderLayout.SOUTH);
    d.setContentPane(root); d.getRootPane().setDefaultButton(go);
    d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    d.pack(); d.setMinimumSize(new Dimension(420, d.getHeight())); d.setLocationRelativeTo(this);
    modal++; try { d.setVisible(true); } finally { modal--; }
    return ok[0];
  }
  /** Repeats a form until the action succeeds or the user cancels, so mistakes can be corrected in place. */
  void askApply(String title, JComponent body, String primary, Supplier<String> action) {
    while (ask(title, body, primary)) {
      if (session.apply(action)) return;
      if (session.lastFailure != null && !session.lastFailure.recoveries.isEmpty()) return;   /* let the recovery buttons be used */
    }
  }
  public void newVesselDialog() {
    Form f = new Form();
    List<String[]> types = new ArrayList<>(); for (var g : Sim.cat.glass) types.add(new String[]{g.id(), g.name()});
    JComboBox<String> type = f.choice("type", "Glassware", "beaker", true, types);
    JComboBox<String> cap = new JComboBox<>(); List<Double> caps = new ArrayList<>();
    Runnable fill = () -> { cap.removeAllItems(); caps.clear(); var g = Sim.cat.glass.get(type.getSelectedIndex());
      for (double c : g.caps()) { caps.add(c); cap.addItem(Fmt.num(c) + " mL"); } int i = caps.indexOf(250.0); cap.setSelectedIndex(i >= 0 ? i : caps.size() - 1); };
    type.addActionListener(e -> fill.run()); fill.run();
    JPanel c = new JPanel(new BorderLayout(0, 4)); c.setOpaque(false); c.add(Theme.label("Capacity", Theme.SMALL, Theme.DIM), BorderLayout.NORTH); c.add(cap);
    JPanel body = new JPanel(new BorderLayout(0, 10)); body.setOpaque(false); body.add(f, BorderLayout.NORTH); body.add(c, BorderLayout.CENTER);
    Form n = new Form(1); n.text("name", "Label (optional)", "", true); body.add(n, BorderLayout.SOUTH);
    askApply("Add glassware", body, "Place on bench", () -> {
      var g = Sim.cat.glass.get(type.getSelectedIndex()); Vessel v = session.lab.add(g.id(), caps.get(cap.getSelectedIndex()), n.text("name").trim());
      session.lab.sel = session.lab.b.size() - 1; return "Added " + g.name() + " " + v.id;
    });
  }
  public void pourDialog(Vessel src, Vessel dst) {
    if (src.hasOrg()) { session.select(src); Instruments.open(this, "extract"); return; }
    Form f = new Form();
    f.qty("v", "Volume", Units.Q.VOLUME, Math.min(src.v(), dst.space()));
    f.choice("mode", "Solids", "mix", false, "mix", "Mix and pour", "decant", "Decant supernatant", "clear", "Clear liquid only");
    List<String[]> ms = new ArrayList<>(); for (Ops.PourMethod pm : Ops.POUR_METHODS) ms.add(new String[]{pm.id(), pm.name()});
    String def = Ops.intakeRate0(dst.glass().id()) < 5 ? "funnel" : "lip";
    f.choice("how", "Method", def, true, ms);
    StringBuilder rates = new StringBuilder();
    for (Ops.PourMethod pm : Ops.POUR_METHODS) rates.append(rates.length() > 0 ? " · " : "").append(pm.name().toLowerCase(Locale.ROOT)).append(" ").append(Fmt.num(Ops.pourRate(pm.id(), src.glass().id(), dst.glass().id(), Ops.MIX), 2)).append(" mL/s");
    f.note("Mixing resuspends and carries a proportional share of solids; decanting leaves the settled fraction behind and goes slower. " + dst.label() + " has " + Units.fmt(dst.space(), Units.Q.VOLUME) + " free. From this " + src.glass().name().toLowerCase(Locale.ROOT) + " into this " + dst.glass().name().toLowerCase(Locale.ROOT) + ": " + rates + ".");
    char a = src.id, b = dst.id;
    askApply("Pour " + src.id + " → " + dst.id, f, "Pour", () -> {
      Lab l = session.lab; String mode = f.key("mode"), how = f.key("how"); double v = f.qty("v");
      Vessel from = l.vessel(a), to = l.vessel(b);
      if (!(v > 0 && v <= from.v() + 1e-9)) throw new VitraException("Volume must be between 0 and " + Units.fmt(from.v(), Units.Q.VOLUME, 5) + ".");
      int m = mode.equals("mix") ? Ops.MIX : mode.equals("clear") ? Ops.CLEAR : Ops.DECANT;
      double rate = Ops.pourRate(how, from.glass().id(), to.glass().id(), m);
      if (v > to.space() + 1e-9) {
        double free = to.space(), need = to.v() + v; int size = 0;
        for (var g : Sim.cat.glass) if (g.id().equals("beaker")) for (double c : g.caps()) if (c >= need && (size == 0 || c < size)) size = (int) c;
        VitraException e = new VitraException("That will not fit: " + to.label() + " has " + Units.fmt(free, Units.Q.VOLUME, 4) + " free.");
        if (free > 1e-6) e.with("Pour only what fits (" + Units.fmt(free, Units.Q.VOLUME, 3) + ")", () -> session.apply(() -> {
          session.lab.jobs.add(new Ops.Pour(a, b, free, m, "Pouring " + Units.fmt(free, Units.Q.VOLUME, 4) + " " + a + " → " + b, rate)); return "Pouring what fits into " + b; }));
        if (size > 0) { int sz = size; e.with("Pour into a new " + Units.fmt(sz, Units.Q.VOLUME) + " beaker", () -> session.apply(() -> {
          Vessel nb = session.lab.add("beaker", sz, ""); session.lab.jobs.add(new Ops.Pour(a, nb.id, v, m, "Pouring " + Units.fmt(v, Units.Q.VOLUME, 4) + " " + a + " → " + nb.id, Ops.pourRate(how, session.lab.vessel(a).glass().id(), "beaker", m)));
          return "New " + sz + " mL beaker " + nb.id + "; pouring into it"; })); }
        throw e;
      }
      String verb = how.equals("pasteur") ? "Pipetting" : how.equals("syringe") ? "Syringing" : how.equals("cannula") ? "Siphoning" : mode.equals("mix") ? "Pouring" : mode.equals("clear") ? "Pouring clear liquid" : "Decanting";
      String what = verb + " " + Units.fmt(v, Units.Q.VOLUME, 5) + " " + a + " → " + b + (how.equals("funnel") ? " through a funnel" : how.equals("rod") ? " down a rod" : "");
      l.jobs.add(new Ops.Pour(a, b, v, m, what, rate));
      return what + " · " + Fmt.num(rate, 2) + " mL/s, about " + Fmt.num(Math.max(.5, v / rate), 2) + " s" + (session.playing ? "" : " · starts when the clock runs");
    });
  }
  public void doseDialog(Vessel v, String reagent) {
    stockroom.choose(reagent);
    Catalog.Reagent r = Sim.cat.reagentOf(reagent);
    Lab l = session.lab; boolean pow = Ops.isSolidMethod(l.meter);
    Form f = new Form();
    f.qty("amt", pow ? "Mass" : "Volume", pow ? Units.Q.MASS : Units.Q.VOLUME, l.amount);
    if (!pow && r.max() > 0 && r.dye() < 0 && !reagent.equals("Tol")) f.qty("M", "Stock concentration", Units.Q.CONC, l.M);
    f.note((pow ? "With the " + Ops.solidMethod(l.meter).name().toLowerCase(Locale.ROOT) : "Deliver with the " + Sim.cat.meters.get(Math.max(0, Sim.cat.meter(l.meter))).name().toLowerCase()) + ". Change the method in the stockroom card.");
    char id = v.id;
    while (ask("Add " + r.name() + " to " + v.id, f, pow ? "Weigh in" : "Add")) {
      try { l.amount = f.qty("amt"); if (f.field("M") != null) l.M = f.qty("M"); }
      catch (VitraException e) { toast(e.getMessage(), true); continue; }
      int before = session.lab.log.size(); stockroom.dispenseInto(id);
      if (session.lab.log.size() > before) return;
    }
  }
  public void emptyDialog() {
    Vessel v = session.lab.selected(); if (v == null) return; char id = v.id;
    JLabel l = new JLabel("<html><div style='width:360px'>Remove all material from " + v.label() + ". Undo restores the sample.</div></html>"); l.setForeground(Theme.DIM);
    if (ask("Empty " + v.id, l, "Empty vessel")) session.apply(() -> {
      Lab lab = session.lab; Vessel o = lab.vessel(id); Vessel n = new Vessel(id, o.type(), o.cap()); n.name = o.name; n.x = o.x; n.y = o.y;
      lab.b.set(lab.b.indexOf(o), n); return "Emptied vessel " + id;
    });
  }
  void renameDialog() {
    Vessel v = session.lab.selected(); if (v == null) return; char id = v.id;
    Form f = new Form(1); f.text("name", "Label", v.name, true);
    if (ask("Rename " + v.id, f, "Save")) { String n = f.text("name").trim(); session.apply(() -> { session.lab.vessel(id).name = n.length() > 28 ? n.substring(0, 28) : n; return null; }); }
  }
  void removeVessel() {
    Vessel v = session.lab.selected(); if (v == null) return; char id = v.id;
    if (!v.empty()) {
      JLabel l = new JLabel("<html><div style='width:360px'>" + v.label() + " still holds " + Fmt.num(v.v()) + " mL. Its contents are discarded with it; Undo brings it back.</div></html>"); l.setForeground(Theme.DIM);
      if (!ask("Remove " + id, l, "Discard and remove")) return;
    }
    session.apply(() -> {
      Lab l = session.lab; Vessel x = l.vessel(id); if (x == null) throw new VitraException("That vessel is gone.");
      for (Pump p : l.pumps) if (p.from == id || p.to == id) throw new VitraException("Disconnect this vessel from the pump manifold first.");
      l.b.remove(x);
      l.lines.removeIf(g -> g.from() == id || g.to() == id); l.feeds.removeIf(f -> f.to == id); l.beams.removeIf(bm -> bm.vessel == id);
      l.jobs.removeIf(j -> j.vessel() == id);
      l.sel = Math.max(0, Math.min(l.sel, l.b.size() - 1)); return "Removed " + id + (x.empty() ? "" : " and its contents");
    });
  }
  void stockDetails(String id) {
    if (id.equals("Tol")) { Instruments.open(this, "solvent"); return; }
    Catalog.Reagent a = Sim.cat.reagentOf(id);
    StringBuilder s = new StringBuilder("<html><div style='width:380px'><p><b>" + a.formula() + "</b> · " + a.group() + (a.mw() > 0 ? " · " + Fmt.num(a.mw()) + " g/mol" : "") + "</p><br>");
    s.append("<p>Stock: ").append(a.max() > 0 ? (a.dye() >= 0 ? "1 mM" : "up to " + Fmt.num(a.max()) + " M") : a.id().equals("water") ? "solvent" : "solid only").append(" · Weighable: ").append(a.powder() ? "yes" : "no").append("</p><br>");
    for (var t : a.n()) s.append("<p>").append(Sim.cat.components.get(t.k()).label()).append(": ").append(Fmt.num(t.v())).append(" per formula unit</p>");
    s.append(a.metal() >= 0 ? "<br><p>" + (Sim.cat.metals.get(a.metal()).particulate() ? "A fine powder that follows the slurry in transfers." : "Metal pieces stay in the vessel during liquid transfers.") + " Redox reactions with the solution run automatically.</p>"
        : "<br><p style='color:#9daebf'>Conserved components per formula unit. Charge balance sets protonation; dissolved species change when the stock enters a sample." + (a.powder() ? " Weighed powder lands as a solid and dissolves over time." : "") + "</p>");
    s.append(Dialogs.sourcesHtml(a));
    JLabel l = new JLabel(s + "</div></html>"); l.setForeground(Theme.INK);
    if (ask(a.name(), l, "Choose")) stockroom.choose(id);
  }
  void experimentsDialog() {
    JPanel list = new JPanel(new GridLayout(0, 3, 10, 10)); list.setOpaque(false);
    JDialog[] holder = new JDialog[1];
    for (int i = 0; i < Protocols.ALL.size(); i++) {
      var p = Protocols.ALL.get(i); int idx = i;
      JButton b = Theme.button("<html><div style='width:220px'><font color='#75e9ca' size='-1'>" + p.domain().toUpperCase() + "</font><br><b>" + p.title() + "</b><br><font color='#9daebf' size='-1'>" + p.objective() + "</font></div></html>", 0);
      b.setHorizontalAlignment(SwingConstants.LEFT); b.addActionListener(e -> { holder[0].dispose(); startProtocol(idx); });
      list.add(b);
    }
    JDialog d = new JDialog(this, "Experiments", true); holder[0] = d;
    JPanel root = new JPanel(new BorderLayout(0, 12)); root.setBackground(Theme.PANEL); root.setBorder(Theme.pad(18, 20, 18, 20));
    root.add(Theme.label("Choose an experiment. The current bench stays in Undo; saved samples and calibrations carry over.", Theme.UI, Theme.DIM), BorderLayout.NORTH);
    JScrollPane sc = Theme.scroll(list); sc.setPreferredSize(new Dimension(860, 560)); root.add(sc, BorderLayout.CENTER);
    d.setContentPane(root); d.pack(); d.setLocationRelativeTo(this);
    d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    modal++; try { d.setVisible(true); } finally { modal--; }
  }
  void modulesDialog() { Dialogs.modules(this); }

  /** Ctrl+K: type to find any action, reagent, vessel, instrument or experiment. */
  void commandPalette() {
    record Cmd(String label, String kind, Runnable run) {}
    List<Cmd> all = new ArrayList<>();
    for (String[] g : Instruments.GROUPS) if (g.length > 1) all.add(new Cmd(g[1], "Instrument", () -> openInstrument(g[0])));
    for (Vessel v : session.lab.b) { char id = v.id; all.add(new Cmd("Select " + v.label(), "Sample", () -> session.select(session.lab.vessel(id)))); }
    for (var r : Sim.cat.reagents) all.add(new Cmd(r.name() + "  " + r.formula(), "Reagent", () -> { Vessel v = session.lab.selected(); if (v != null) doseDialog(v, r.id()); }));
    for (int i = 0; i < Protocols.ALL.size(); i++) { int idx = i; all.add(new Cmd(Protocols.ALL.get(i).title(), "Experiment", () -> startProtocol(idx))); }
    String[][] actions = {{"Add glassware"}, {"Undo"}, {"Redo"}, {"Run or pause clock"}, {"Saved samples"}, {"Split sample"}, {"Compare samples"}, {"Empty sample"}, {"Rename sample"},
        {"Open session"}, {"Save session"}, {"Lab manual"}, {"Modules"}, {"Export notebook CSV"}};
    Runnable[] runs = {this::newVesselDialog, session::undo, session::redo, this::togglePlay, () -> Dialogs.library(this), () -> Dialogs.split(this), () -> Dialogs.compare(this, null),
        this::emptyDialog, this::renameDialog, this::openSession, () -> Files2.saveText(this, "Simuchem-bench.json", session.lab.toJson()), () -> Dialogs.manual(this), this::modulesDialog, this::exportNotebook};
    for (int i = 0; i < actions.length; i++) all.add(new Cmd(actions[i][0], "Action", runs[i]));
    JDialog d = new JDialog(this, "Commands", true); d.setUndecorated(true);
    JTextField q = new JTextField(); q.setFont(Theme.UI.deriveFont(16f)); q.setBorder(Theme.pad(12, 14, 12, 14));
    DefaultListModel<Cmd> model = new DefaultListModel<>(); JList<Cmd> list = new JList<>(model);
    list.setCellRenderer((l, c, i, sel, foc) -> { JLabel x = new JLabel("<html>" + c.label() + " &nbsp;<font color='#6f8091'>" + c.kind() + "</font></html>");
      x.setOpaque(true); x.setBackground(sel ? Theme.MINT_DARK : Theme.RAISED); x.setForeground(Theme.INK); x.setBorder(Theme.pad(6, 14, 6, 14)); return x; });
    Runnable filter = () -> { model.clear(); String s = q.getText().toLowerCase(Locale.ROOT).trim();
      all.stream().filter(c -> s.isEmpty() || Arrays.stream(s.split("\\s+")).allMatch(w -> (c.label() + " " + c.kind()).toLowerCase(Locale.ROOT).contains(w))).limit(60).forEach(model::addElement);
      if (!model.isEmpty()) list.setSelectedIndex(0); };
    q.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
      public void insertUpdate(javax.swing.event.DocumentEvent e) { filter.run(); } public void removeUpdate(javax.swing.event.DocumentEvent e) { filter.run(); } public void changedUpdate(javax.swing.event.DocumentEvent e) {} });
    Runnable go = () -> { Cmd c = list.getSelectedValue(); d.dispose(); if (c != null) SwingUtilities.invokeLater(c.run()); };
    q.addActionListener(e -> go.run());
    q.addKeyListener(new KeyAdapter() { @Override public void keyPressed(KeyEvent e) {
      int i = list.getSelectedIndex();
      if (e.getKeyCode() == KeyEvent.VK_DOWN && i < model.size() - 1) { list.setSelectedIndex(i + 1); list.ensureIndexIsVisible(i + 1); }
      if (e.getKeyCode() == KeyEvent.VK_UP && i > 0) { list.setSelectedIndex(i - 1); list.ensureIndexIsVisible(i - 1); }
      if (e.getKeyCode() == KeyEvent.VK_ESCAPE) d.dispose(); } });
    list.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) go.run(); } });
    JPanel root = new JPanel(new BorderLayout()); root.setBorder(BorderFactory.createLineBorder(Theme.MINT));
    root.add(q, BorderLayout.NORTH); JScrollPane sp = Theme.scroll(list); sp.setPreferredSize(new Dimension(620, 380)); root.add(sp);
    d.setContentPane(root); d.pack(); d.setLocation(getX() + (getWidth() - d.getWidth()) / 2, getY() + 110);
    filter.run();
    modal++; try { d.setVisible(true); } finally { modal--; }
  }
}
