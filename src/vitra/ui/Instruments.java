package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.function.*;

/** Instrument windows. Each is non-modal, follows the selected sample, keeps its settings while open,
 *  and shows its latest reading and trace. Specialized instruments live in {@link Specials}. */
final class Instruments {
  private Instruments() {}
  /** Menu layout: a one-element row is a section heading. */
  static final String[][] GROUPS = {
    {"Measurement & handling"},
    {"elements", "Periodic table", "ctrl shift E"}, {"transfer", "Transfer", "ctrl shift T"}, {"pipette", "Pipettes"}, {"weigh", "Analytical balance"}, {"flask", "Volumetric flask"},
    {"titrate", "Automatic titrator"}, {"manual", "Manual burette"}, {"cal", "Calibration bench"}, {"glass", "Add glassware"},
    {"Preparation & separation"},
    {"rig", "Pump manifold"}, {"filter", "Filtration"}, {"spin", "Centrifuge"}, {"stir", "Magnetic stirrer"}, {"bath", "Circulating bath"}, {"furnace", "Muffle furnace"},
    {"lamp", "Hot plate"}, {"distill", "Distillation train"}, {"air", "Gas exchange"}, {"cake", "Solid transfer"}, {"extract", "Liquid extraction"}, {"time", "Time controller"},
    {"Analysis & electrical"},
    {"analysis", "Full analysis", "ctrl shift A"}, {"optics", "Spectrophotometer"}, {"probe", "pH electrode"}, {"conduct", "Conductivity bridge"}, {"cell", "Galvanic cell"},
    {"polar", "Polarimeter"}, {"lc", "Liquid chromatography"}, {"cup", "Calorimeter"}, {"counter", "Radiation counter"}, {"events", "Decay-event detector"}, {"rx", "Reaction explorer"}, {"graph", "Data logger"}};
  static String title(String id) { for (String[] g : GROUPS) if (g.length > 1 && g[0].equals(id)) return g[1]; return id.equals("solvent") ? "Toluene" : id; }

  /** Base window: header line for the current sample, a body, and refresh on every bench change. */
  static abstract class Window extends JDialog {
    final Workbench app; final String id;
    final JLabel sample = Theme.label(" ", Theme.UI_BOLD, Theme.INK), sampleInfo = Theme.label(" ", Theme.SMALL, Theme.DIM);
    final JPanel body = new JPanel(new BorderLayout(0, 12));
    private String structure = "";
    Window(Workbench app, String id) {
      super(app, title(id), false); this.app = app; this.id = id;
      JPanel root = new JPanel(new BorderLayout(0, 12)); root.setBackground(Theme.PANEL); root.setBorder(Theme.pad(14, 18, 14, 18));
      JPanel head = Theme.card(new BorderLayout(10, 0));
      JPanel names = new JPanel(new GridLayout(0, 1)); names.setOpaque(false); names.add(sample); names.add(sampleInfo);
      head.add(names, BorderLayout.CENTER);
      JButton other = Theme.button("Other instruments", 2); other.addActionListener(e -> app.instrumentMenu().show(other, 0, other.getHeight()));
      head.add(other, BorderLayout.EAST);
      root.add(head, BorderLayout.NORTH); body.setOpaque(false); root.add(body, BorderLayout.CENTER);
      setContentPane(root);
      getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
      /* Closing disposes the window (Swing's default only hides it, and a hidden window could not be
         reopened from the menus) and detaches it from the live clock. */
      setDefaultCloseOperation(DISPOSE_ON_CLOSE);
      Session.Listener l = tick -> { if (isDisplayable() && isVisible()) update(tick); };
      app.session.listen(l);
      addWindowListener(new WindowAdapter() { @Override public void windowClosed(WindowEvent e) {
        app.session.unlisten(l); if (app.instruments.get(id) == Window.this) app.instruments.remove(id); } });
    }
    Lab lab() { return app.session.lab; }
    Vessel b() { return lab().selected(); }
    void update(boolean tick) {
      Vessel v = b(); if (v == null) return;
      sample.setText(v.label());
      sampleInfo.setText(v.glass().name() + " · " + Fmt.num(v.v()) + " mL" + (v.hasOrg() ? " + " + Fmt.num(v.orgV()) + " mL upper layer" : "") + " · " + Fmt.fixed(v.t(), 2) + " °C"
          + (v.v() > 0 ? " · pH " + Fmt.fixed(v.read().pH(), 3) : ""));
      String s = structureKey();
      if (!s.equals(structure)) { structure = s; rebuild(); revalidate(); repaint(); }
      else live(tick);
    }
    String structureKey() { StringBuilder s = new StringBuilder(); for (Vessel v : lab().b) s.append(v.id).append(v.type()).append(v.cap()); return s.toString(); }
    /** Builds the body; called again when glassware is added or removed. */
    abstract void rebuild();
    /** Updates live readouts without rebuilding. */
    void live(boolean tick) {}
    void open() { update(false); pack(); setMinimumSize(new Dimension(Math.max(540, getWidth()), getHeight())); setLocationRelativeTo(app); setVisible(true); }
  }

  /** Form-based instrument: help text, form, primary action, result readout and an optional trace. */
  static final class FormWindow extends Window {
    final String help, action;
    final BiConsumer<Form, Lab> fields;
    final BiFunction<Form, FormWindow, String> run;
    Form form; final JLabel result = new JLabel(" "); Chart chart; Scan lastScan;
    Consumer<FormWindow> liveHook;
    final Map<String, String> kept = new HashMap<>();
    FormWindow(Workbench app, String id, String help, String action, BiConsumer<Form, Lab> fields, BiFunction<Form, FormWindow, String> run) {
      super(app, id); this.help = help; this.action = action; this.fields = fields; this.run = run;
      result.setFont(Theme.MONO.deriveFont(12.5f)); result.setForeground(Theme.MINT);
    }
    @Override void rebuild() {
      if (form != null) for (var c : form.getComponents()) keep(c);
      body.removeAll();
      JLabel h = new JLabel("<html><div style='width:500px'>" + help + "</div></html>"); h.setForeground(Theme.DIM);
      form = new Form(); fields.accept(form, lab());
      for (var c : form.getComponents()) restore(c);
      JPanel north = new JPanel(new BorderLayout(0, 12)); north.setOpaque(false);
      north.add(h, BorderLayout.NORTH); north.add(form, BorderLayout.CENTER);
      JButton go = Theme.button(action, 1); go.addActionListener(e -> execute());
      JPanel act = new JPanel(new BorderLayout(10, 0)); act.setOpaque(false); act.add(go, BorderLayout.WEST); act.add(result, BorderLayout.CENTER);
      north.add(act, BorderLayout.SOUTH);
      body.add(north, BorderLayout.NORTH);
      if (lastScan != null) { chart = new Chart(lastScan); body.add(chart, BorderLayout.CENTER); }
      getRootPane().setDefaultButton(go);
      if (liveHook != null) liveHook.accept(this);
    }
    private void keep(Component c) {
      if (c instanceof JTextField f && f.getName() != null) kept.put(f.getName(), f.getText());
      if (c instanceof JComboBox<?> b && b.getName() != null) kept.put(b.getName(), String.valueOf(b.getSelectedIndex()));
      if (c instanceof Container k) for (var x : k.getComponents()) keep(x);
    }
    private void restore(Component c) {
      if (c instanceof Container k) for (var x : k.getComponents()) restore(x);
    }
    void execute() {
      String[] msg = new String[1];
      boolean ok = app.session.apply(() -> msg[0] = run.apply(form, this));
      if (!ok) { String err = app.session.lastError == null ? "The action was not applied." : app.session.lastError;
        result.setText("<html><div style='width:380px;color:#ff968e'><b>Not applied.</b> " + err.replace("<", "&lt;") + "</div></html>"); pack(); return; }
      if (ok) { result.setText(msg[0] == null ? " " : "<html><div style='width:380px'>" + msg[0] + "</div></html>");
        if (lastScan != null) { if (chart == null) { chart = new Chart(lastScan); body.add(chart, BorderLayout.CENTER); } else chart.setScan(lastScan); lab().scan = lastScan; }
        pack(); }
    }
    @Override void live(boolean tick) { if (liveHook != null) liveHook.accept(this); }
    void scan(Scan s) { lastScan = s; }
  }

  static void open(Workbench app, String id) { open(app, id, null); }
  /** Opens (or raises) an instrument; for the periodic table, select names the element to show. */
  static void open(Workbench app, String id, Catalog.Element select) {
    if (id.equals("glass")) { app.newVesselDialog(); return; }
    JDialog existing = app.instruments.get(id);
    if (existing instanceof PeriodicTable pt && pt.isDisplayable() && select != null) pt.select(select);
    if (existing != null && existing.isDisplayable()) {
      if (!existing.isVisible()) { if (existing instanceof Window w) w.update(false); existing.setVisible(true); }
      existing.toFront(); existing.requestFocus(); return;
    }
    Window w = create(app, id);
    if (w instanceof PeriodicTable && select != null) ((PeriodicTable) w).select(select);
    if (w == null) return;
    app.instruments.put(id, w); w.open();
  }
  private static Vessel recv(Form f, Lab l) { return f.vessel("to", l); }
  private static int mode(String k) { return switch (k) { case "clear" -> Ops.CLEAR; case "decant" -> Ops.DECANT; default -> Ops.MIX; }; }
  private static Scan samples(String title, String x, double[] out, String info, String... first) {
    Scan s = new Scan(title, x, info).sampleAxes(first); s.addSamples(out, 0, 12, out.length / 12); return s;
  }

  static Window create(Workbench app, String id) {
    switch (id) {
      case "elements": return new PeriodicTable(app);
      case "counter": return new RadiationCounter(app);
      case "events": return new EventDetector(app);
      case "transfer": return new FormWindow(app, id,
          "A mixed transfer resuspends and moves a proportional share of solids. Decanting carries suspended particles and leaves the settled fraction. Clear draws exclude all solids.",
          "Transfer", (f, l) -> { f.vessel("to", "Receiver", l, l.selected().id, null, true); f.num("v", "Volume · mL", Math.min(l.selected().v(), 25));
            f.choice("mode", "Sampling", "mix", false, "mix", "Mix and pour", "decant", "Decant supernatant", "clear", "Clear liquid only"); },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b(), d = recv(f, l); double v = f.num("v"); String m = f.key("mode");
            if (!(v > 0 && v <= b.v() + 1e-9)) throw new VitraException("Volume must be between 0 and " + Fmt.num(b.v(), 5) + " mL.");
            if (v > d.space() + 1e-9) throw new VitraException("Insufficient capacity. Free volume is " + Fmt.num(d.space(), 4) + " mL.");
            l.jobs.add(new Ops.Pour(b.id, d.id, v, mode(m), "Transferring " + Fmt.num(v, 5) + " mL " + b.id + " → " + d.id));
            return m + " · " + Fmt.num(v, 5) + " mL " + b.id + " → " + d.id + " · about " + Fmt.num(Math.max(1, v / 10), 2) + " s"; });
      case "pipette": return new FormWindow(app, id,
          "Draws a clear aliquot from the selected sample. Deliveries are nominal unless measurement errors are enabled on the calibration bench.",
          "Deliver aliquot", (f, l) -> { f.vessel("to", "Receiver", l, l.selected().id, null, true); f.num("v", "Volume · mL", 1);
            f.choice("pip", "Pipette", "p1000", false, "p20", "P20 micropipette", "p200", "P200 micropipette", "p1000", "P1000 micropipette", "bulb", "Class A pipette"); },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b(), d = recv(f, l); String p = f.key("pip"); double v = f.num("v"), tol = Ops.delivered(p, v);
            v = Ops.metered(l, p, v, b.t());
            if (v > b.v() + 1e-9) throw new VitraException("Only " + Fmt.num(b.v(), 5) + " mL to draw from.");
            if (v > d.space() + 1e-9) throw new VitraException("Insufficient capacity. Free volume is " + Fmt.num(d.space(), 4) + " mL.");
            double rate = Ops.deliveryRate(p, v); char a = b.id, c = d.id; double vv = v;
            l.jobs.add(new Sliced(c, "Pipetting " + Fmt.num(v, 5) + " mL " + a + " → " + c, Math.max(.5, v / rate), .2, (lab, dt, t0) -> {
                double part = Math.min(vv * dt / Math.max(.5, vv / rate), lab.vessel(a).v()); if (part > 1e-9) Ops.transfer(lab, lab.vessel(a), lab.vessel(c), part, Ops.CLEAR, 1); }, null));
            return Sim.cat.meters.get(Sim.cat.meter(p)).name() + " · " + Fmt.num(v, 5) + " ± " + Fmt.num(tol, 6) + " mL " + b.id + " → " + d.id; });
      case "weigh": {
        List<String[]> pow = new ArrayList<>(); for (var r : Sim.cat.reagents) if (r.powder()) pow.add(new String[]{r.id(), r.name() + " · " + r.formula()});
        FormWindow w = new FormWindow(app, id,
          "Dose a powder from the gross reading minus the boat tare. Material is anhydrous unless a hydrate is named. Metals and MnO₂ can go into an empty vessel; other powders need solvent first.",
          "Add net mass", (f, l) -> { var cur = Sim.cat.reagentOf(l.stock); f.choice("powder", "Powder", cur != null && cur.powder() ? l.stock : "NaCl", true, pow);
            f.num("tare", "Boat tare · g", 1.5321); f.num("gross", "Gross mass · g", 1.6321);
            f.choice("res", "Readability", "0.1", false, "0.01", "0.01 mg", "0.1", "0.1 mg", "1", "1 mg", "10", "10 mg"); f.note(" "); },
          (f, fw) -> { Lab l = fw.lab(); Vessel b = fw.b(); double res = Double.parseDouble(f.key("res"));
            double mg = Math.round((f.num("gross") - f.num("tare")) * 1000 / res) * res; String r = f.key("powder");
            var a = Sim.cat.reagentOf(r); if (!(mg > 0)) throw new VitraException("The net mass must be positive.");
            Lab trial = Lab.fromJson(l.toJson()); Ops.weigh(trial, trial.vessel(b.id), r, mg);   /* checked now; tipped in from the boat as the clock runs */
            l.jobs.add(new Ops.Addition(b.id, r, mg, 0, 25, 500, true, Fmt.num(mg) + " mg " + a.name()));
            return "Weighed " + Fmt.num(mg) + " mg " + a.name() + " (" + Fmt.num(mg / a.mw(), 5) + " mmol) → " + b.id; });
        return w;
      }
      case "flask": return new FormWindow(app, id,
          "Brings a volumetric flask to its calibration mark with deionized water. Volumes are additive and the mark is temperature independent.",
          "Make to mark", (f, l) -> { f.num("t", "Water temperature · °C", 25); f.note("Free capacity: " + Fmt.num(l.selected().space(), 5) + " mL"); },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b();
            if (!b.glass().id().equals("volumetric")) throw new VitraException("Select a volumetric flask. Add one with Bench › Add glassware.");
            double v = b.cap() - b.v(); if (!(v > 0)) throw new VitraException("The flask is already at the mark.");
            /* the wash bottle fills fast to the neck, then it is made to the mark dropwise */
            l.jobs.add(new Ops.Addition(b.id, "water", v, 0, f.num("t"), Math.max(.15, v / Math.max(4, v / 3 + 6)), false, Fmt.num(v) + " mL water to the mark"));
            return "Making " + b.id + " up to " + Fmt.num(b.cap()) + " mL with " + Fmt.num(v) + " mL of water"; });
      case "titrate": {
        List<String[]> t = new ArrayList<>(); for (var r : Sim.cat.reagents) if (r.max() > 0 && !r.indicator() && !r.id().equals("Tol")) t.add(new String[]{r.id(), r.name()});
        return new FormWindow(app, id,
          "Dispenses a stock in successive increments, waiting after each one before reading pH and temperature. Slow reactions (permanganate with cold oxalate, slow precipitates) lag behind the burette, as at the bench; warm or wait longer. Preview runs on a copy of the sample; applying it runs on the bench clock. The steepest pH slope estimates the end point. One burette fill holds 50 mL.",
          "Run titration", (f, l) -> { var cur = Sim.cat.reagentOf(l.stock); f.choice("tit", "Burette solution", cur != null && cur.max() > 0 && !cur.indicator() ? l.stock : "NaOH", true, t);
            f.num("M", "Stock · mol/L", l.M > 0 ? l.M : .1); f.num("total", "Total delivered · mL", Math.min(50, l.selected().space()));
            f.num("step", "Increment · mL", .25); f.num("wait", "Wait after each · s", 10); f.choice("apply", "Delivery", "0", false, "0", "Preview only", "1", "Apply to sample"); },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b(); boolean apply = f.key("apply").equals("1"); String tit = f.key("tit");
            double m = f.num("M"), v = f.num("total");
            double wait = f.num("wait"); if (!(wait >= 0 && wait <= 600)) throw new VitraException("Wait must be between 0 and 600 s.");
            if (apply) {   /* the burette delivers on the bench clock: one increment, then the wait, then a reading */
              double step = f.num("step"); if (!(step > 0 && step <= v)) throw new VitraException("Increment must be between 0 and the total volume.");
              if (v > b.space() + 1e-9) throw new VitraException("Insufficient capacity. Free volume is " + Fmt.num(b.space(), 4) + " mL.");
              Ops.titrate(Lab.fromJson(l.toJson()), Lab.fromJson(l.toJson()).vessel(b.id), tit, m, Math.min(v, step), step, l.temp, false, 0);   /* inputs checked now */
              char vid = b.id; int nInc = (int) Math.ceil(v / step - 1e-9); double per = Math.max(1, wait + step / .6);
              Scan s = new Scan("Titration · " + b.id, "Titrant · mL", "").axis("p", "pH").axis("t", "Temperature · °C");
              double[] given = {0}; double T0 = l.temp;
              l.jobs.add(new Sliced(vid, "Titrating " + vid, nInc * per, per, (lab, dt, el) -> {
                  int due = (int) Math.min(nInc, Math.floor((el + dt) / per + 1e-9)), had = (int) Math.round(given[0] / step);
                  for (int k = had; k < due; k++) { double inc = Math.min(step, v - given[0]); if (inc <= 0) break; Ops.dose(lab, lab.vessel(vid), tit, inc, m, T0); given[0] += inc;
                    Vessel x = lab.vessel(vid); s.add(given[0], "p", x.read().pH(), "t", x.t()); } },
                () -> { s.info = "Delivered " + Fmt.num(given[0]) + " mL " + Fmt.num(m) + " M " + Sim.cat.reagentOf(tit).name(); w.scan(s); w.result.setText(s.info); }));
              return "Automatic titration started · " + Fmt.num(v) + " mL in " + nInc + " increments · about " + Fmt.num(nInc * per / 60, 2) + " min of bench time";
            }
            double[] o = Ops.titrate(l, b, tit, m, v, f.num("step"), l.temp, false, wait); int n = (int) o[0];
            Scan s = new Scan("Titration · " + b.id, "Titrant · mL", "").sampleAxes("p"); s.axis("der", "dpH/dV · mL⁻¹");
            s.addSamples(Arrays.copyOfRange(o, 3, o.length), 0, 13, n);
            String msg = (apply ? "Delivered " : "Preview · ") + Fmt.num(v) + " mL " + Fmt.num(m) + " M " + Sim.cat.reagentOf(tit).name() + " · " + (o[2] > .01 ? "max |ΔpH/ΔV| near " + Fmt.num(o[1]) + " mL" : "no clear pH break");
            s.info = msg; w.scan(s); return apply ? msg : msg; });
      }
      case "filter": return new FormWindow(app, id,
          "The retained cake stays in the selected vessel; the filtrate goes to the receiver. Vacuum filtration needs a filter flask. Retention and flow time are estimated from a single particle size.",
          "Filter", (f, l) -> { f.vessel("to", "Receiver", l, l.selected().id, null, true); f.choice("kind", "Funnel", "gravity", false, "gravity", "Gravity · folded paper", "vacuum", "Vacuum · Büchner");
            f.num("v", "Slurry volume · mL", l.selected().v()); f.num("pore", "Pore rating · µm", .45); f.num("part", "Particle size · µm", 8); f.num("area", "Filter area · cm²", 20); f.num("dp", "Vacuum ΔP · kPa", 35); },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b(), d = recv(f, l); boolean vac = f.key("kind").equals("vacuum"); double pore = f.num("pore"), part = f.num("part"), dp = f.num("dp"), area = f.num("area"), v = f.num("v");
            Lab trial = Lab.fromJson(l.toJson()); double[] est = Ops.filtration(trial, trial.vessel(b.id), trial.vessel(d.id), vac, pore, part, dp, area, v);   /* capture and flow time */
            char a = b.id, c = d.id; double flowTime = Math.max(2, est[1]); double[] got = {0};
            l.jobs.add(new Sliced(a, "Filtering " + a + " → " + c, flowTime, 1, (lab, dt, t0) -> {
                Vessel x = lab.vessel(a); double portion = Math.min(x.v(), v * dt / flowTime); if (portion <= 1e-9) return;
                double[] o = Ops.filtration(lab, x, lab.vessel(c), vac, pore, part, dp, area, portion); got[0] += o[2]; },
              () -> w.result.setText("Filtered " + a + " → " + c + " · " + Fmt.num(got[0]) + " mg caught")));
            return "Filtering " + b.id + " → " + d.id + " · " + Fmt.fixed(est[0] * 100, 2) + "% capture expected · about " + Fmt.num(flowTime, 2) + " s"; });
      case "spin": {
        FormWindow w = new FormWindow(app, id,
          "Use a centrifuge tube. The ideal Stokes estimate assumes a dilute suspension of spheres and a balanced rotor.",
          "Spin sample", (f, l) -> { f.num("rpm", "Rotor speed · rpm", 3000); f.num("radius", "Radius · cm", 9); f.num("sec", "Spin time · s", 60);
            f.num("diam", "Particle diameter · µm", 2); f.num("rho", "Particle − fluid · g/cm³", 1.7); },
          (f, fw) -> { Lab l = fw.lab(); Vessel b = fw.b(); double rpm = f.num("rpm"), rad = f.num("radius"), sec = f.num("sec"), d = f.num("diam"), rho = f.num("rho");
            if (!(sec >= 1 && sec <= 7200)) throw new VitraException("Spin time must be between 1 and 7200 s.");
            Ops.centrifuge(Lab.fromJson(l.toJson()), Lab.fromJson(l.toJson()).vessel(b.id), rpm, rad, 1, d, rho);   /* settings checked now */
            double[][] last = new double[1][]; char id2 = b.id;
            l.jobs.add(new Sliced(id2, "Centrifuging " + id2, sec, 1, (lab, dt, el) -> last[0] = Ops.centrifuge(lab, lab.vessel(id2), rpm, rad, dt, d, rho),
              () -> { if (last[0] != null) fw.result.setText("Spun " + Fmt.num(sec) + " s · " + Fmt.fixed(last[0][0], 1) + " × g · " + Fmt.fixed(last[0][2] * 100, 2) + "% in pellet"); }));
            return "Centrifuge started · " + b.id + " · " + Fmt.num(sec) + " s at " + Fmt.num(rpm) + " rpm"; });
        return w;
      }
      case "stir": case "bath": case "furnace": case "air": case "time": return timed(app, id);
      case "lamp": case "distill": {
        boolean still = id.equals("distill");
        return new FormWindow(app, id, still
            ? "Select a round-bottom flask. A 1 atm batch still with ethanol–water equilibrium, heat input and a finite condenser. Other solutes stay in the pot."
            : "A hot plate under the selected vessel. The liquid heats as the bench clock runs, boils at its boiling point and boils away; the plate switches off before the vessel runs dry. Zero turns it off.",
          still ? "Start distillation" : "Set hot plate", (f, l) -> {
            if (still) { f.vessel("to", "Receiver", l, l.selected().id, null, true); f.num("cool", "Coolant · L/min", 1); f.num("inlet", "Coolant inlet · °C", 15); }
            f.num("power", "Input · W", still ? 220 : l.selected().heater() > 0 ? l.selected().heater() : 300);
            if (still) { f.num("sec", "Run for · s", 400); f.num("eff", "Heater efficiency · %", 70); f.num("loss", "Heat loss · W/K", .45); f.num("cp", "Vessel heat capacity · J/K", 65); } },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b();
            if (!still) { double p = f.num("power"); if (!(p >= 0 && p <= 5000)) throw new VitraException("Power must be between 0 and 5000 W.");
              if (p > 0) b.set("target", Double.NaN); b.set("heater", p); b.set("kin", 1);
              return p > 0 ? "Hot plate " + Fmt.num(p) + " W under " + b.id + " · it heats as the clock runs, then boils" : "Hot plate off under " + b.id; }
            Vessel d = recv(f, l); char a = b.id, c = d.id; double sec = f.num("sec"), pw = f.num("power"), eff = f.num("eff") / 100, loss = f.num("loss"), cool = f.num("cool"), inlet = f.num("inlet"), cp = f.num("cp");
            if (!(sec >= 1 && sec <= 21600)) throw new VitraException("Run time must be between 1 and 21600 s.");
            double[] tot = new double[2];
            Scan s = new Scan(title(id), "Process time · s", "").axis("t", "Pot temperature · °C").axis("ml", "Distillate · mL").axis("frac", "Liquid ethanol · mol%").axis("vap", "Vapor ethanol · mol%");
            l.jobs.add(new Sliced(a, "Distilling " + a + " → " + c, sec, 1, (lab, dt, el) -> {
                double[] o = Ops.heatRun(lab, lab.vessel(a), lab.vessel(c), dt, pw, eff, loss, cool, inlet, cp); tot[0] += o[2]; tot[1] += o[5];
                int n = (int) o[6]; if (n > 0) { int k = 7 + (n - 1) * 5; s.add(el + dt, "t", o[k + 1], "ml", tot[0], "frac", o[k + 3], "vap", o[k + 4]); } },
              () -> { s.info = Fmt.num(tot[0]) + " mL in " + c + (tot[0] > 0 ? " · " + Fmt.fixed(tot[1] * .05837 / tot[0] * 100, 2) + " vol% ethanol" : ""); w.scan(s); w.result.setText(s.info); }));
            return "Distillation started · " + a + " → " + c + " · " + Fmt.num(sec) + " s on the bench clock"; });
      }
      case "cake": return new FormWindow(app, id,
          "Moves dry, isolated solids by mass. The portion has the composition of the whole cake; a wet receiver re-equilibrates at once.",
          "Move dry solids", (f, l) -> { f.vessel("to", "Receiver", l, l.selected().id, null, true); f.num("mg", "Mass · mg", l.selected().totalMass()); },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b(), d = recv(f, l); double mg = f.num("mg"), tot = b.totalMass();
            if (!(tot > 0)) throw new VitraException("Filter off the liquid first.");
            Ops.moveCake(l, b, d, mg / tot); return "Transferred " + Fmt.num(mg) + " mg of residue " + b.id + " → " + d.id; });
      case "optics": {
        return new FormWindow(app, id,
          "Reads a virtual flow cell from any sample. A reference subtracts its absorbance. Bands are synthetic; suspended solids scatter. Above A ≈ 2 readings lose precision.",
          "Scan 380–900 nm", (f, l) -> { List<String[]> bl = new ArrayList<>(); bl.add(new String[]{"none", "Solvent blank"});
            for (Vessel v : l.b) if (v.v() > 0 && v != l.selected()) bl.add(new String[]{String.valueOf(v.id), v.label()});
            f.choice("blank", "Reference", "none", true, bl); f.num("path", "Optical path · cm", 1); f.num("nm", "Readout · nm", 447); },
          (f, w) -> { Vessel b = w.b(); String bk = f.key("blank"); Vessel blank = bk.equals("none") ? null : w.lab().vessel(bk.charAt(0));
            double nm = f.num("nm"); double[] o = Ops.optics(b, blank, nm, f.num("path"));
            String msg = Fmt.num(nm) + " nm · A = " + Fmt.fixed(o[0], 4) + " · " + Fmt.fixed(o[1], 3) + "% T · peak " + Fmt.num(o[2]) + " nm" + (o[0] > 2 ? " · high absorbance" : "");
            Scan s = new Scan("UV–Vis · " + b.id, "Wavelength · nm", msg).axis("abs", "Absorbance").axis("tr", "Transmittance · %");
            int n = (int) o[3]; for (int i = 0; i < n; i++) { int k = 4 + i * 3; s.add(o[k], "abs", o[k + 1], "tr", o[k + 2]); }
            w.scan(s); return msg; });
      }
      case "probe": return new FormWindow(app, id,
          "Calibrate from two buffer voltages at 25 °C. The simulated electrode has a +2 mV offset and a 58.5 mV/pH slope; temperature compensation pivots at pH 7.",
          "Measure", (f, l) -> { f.num("p1", "Buffer 1 · pH", 4); f.num("e1", "Buffer 1 · mV", 177.5); f.num("p2", "Buffer 2 · pH", 7); f.num("e2", "Buffer 2 · mV", 2);
            f.choice("atc", "Compensation", "1", false, "1", "Automatic", "0", "Off"); },
          (f, w) -> { Vessel b = w.b(); if (b.v() <= 0) throw new VitraException("Select a liquid sample.");
            double slope = (f.num("e1") - f.num("e2")) / (f.num("p2") - f.num("p1"));
            if (!(slope >= 20 && slope <= 90)) throw new VitraException("Slope must be between 20 and 90 mV/pH.");
            double off = f.num("e1") - slope * (7 - f.num("p1")), fct = (273.15 + b.t()) / 298.15, E = 2 + 58.5 * fct * (7 - b.read().pH());
            double p = 7 - (E - off) / (slope * (f.key("atc").equals("1") ? fct : 1));
            return "Electrode · " + Fmt.fixed(E, 3) + " mV · " + Fmt.fixed(slope, 2) + " mV/pH · measured pH " + Fmt.fixed(p, 4); });
      case "conduct": return new FormWindow(app, id,
          "A virtual conductivity cell. The calibrated constant converts conductance to conductivity; the model includes ionic mobility, concentration effects and temperature.",
          "Measure", (f, l) -> { f.num("K", "Actual cell K · cm⁻¹", 1); f.num("Kset", "Calibrated K · cm⁻¹", 1); f.num("coeff", "Compensation · %/°C", 1.9); },
          (f, w) -> { Vessel b = w.b(); if (b.v() <= 0) throw new VitraException("Select a liquid sample.");
            double K = f.num("K"), Ks = f.num("Kset"), c = f.num("coeff");
            if (!(K >= .01 && K <= 100 && Ks >= .01 && Ks <= 100)) throw new VitraException("Cell constants must be between 0.01 and 100 cm⁻¹.");
            if (!(c >= 0 && c <= 4)) throw new VitraException("Compensation must be between 0 and 4 %/°C.");
            double g = b.read().ec() / K, val = g * Ks / (1 + c / 100 * (b.t() - 25));
            return "Bridge · " + Fmt.num(g, 5) + " mS · " + Fmt.num(val, 5) + " mS/cm at 25 °C"; });
      case "cell": {
        List<String[]> el = new ArrayList<>(); for (var e : Sim.cat.electrodes) el.add(new String[]{e.id(), e.id() + " / " + Sim.cat.components.get(e.basis()).label()});
        return new FormWindow(app, id,
          "The selected sample is the left half-cell. An ideal KNO₃ salt bridge keeps both sides neutral, and a resistive load draws current that changes both samples. Use zero seconds for open circuit.",
          "Connect cell", (f, l) -> { f.vessel("to", "Right half-cell", l, l.selected().id, null, true); f.choice("L", "Left electrode", "Zn", false, el); f.choice("R", "Right electrode", "Cu", false, el);
            f.num("load", "Load · Ω", 20); f.num("int", "Internal resistance · Ω", 5); f.num("sec", "Discharge · s", 600); },
          (f, w) -> { Lab l = w.lab(); Vessel b = w.b(), d = recv(f, l); String L = f.key("L"), R = f.key("R"); double load = f.num("load"), rin = f.num("int"), sec = f.num("sec");
            double[] o0 = Ops.cellRun(l, b, d, L, R, load, rin, 0);   /* open circuit now */
            if (sec <= 0) return Fmt.fixed(o0[0], 4) + " V open circuit";
            if (!(sec <= 86400)) throw new VitraException("Discharge must be at most 86400 s.");
            char a = b.id, c = d.id; double[] tot = new double[3];
            Scan s = new Scan("Galvanic cell", "Discharge · s", "").axis("emf", "EMF · V").axis("amp", "Current · mA").axis("work", "Energy · J");
            l.jobs.add(new Sliced(a, "Galvanic cell " + a + " | " + c, sec, 1, (lab, dt, t0) -> {
                double[] o = Ops.cellRun(lab, lab.vessel(a), lab.vessel(c), L, R, load, rin, dt); tot[0] += o[1]; tot[1] += o[2];
                int n = (int) o[6]; if (n > 0) { int k = 7 + (n - 1) * 4; s.add(t0 + dt, "emf", o[k + 1], "amp", o[k + 2], "work", tot[1]); } },
              () -> { s.info = Fmt.num(tot[0]) + " C · " + Fmt.num(tot[1]) + " J to load"; w.scan(s); w.result.setText("Discharged " + Fmt.num(sec) + " s · " + s.info); }));
            return "Cell connected · " + Fmt.fixed(o0[0], 4) + " V open circuit · discharging " + Fmt.num(sec) + " s on the bench clock"; });
      }
      case "polar": {
        FormWindow w = new FormWindow(app, id,
          "Optical rotation of sucrose, glucose and fructose. In acid, sucrose hydrolyzes to equal amounts of glucose and fructose as the clock advances. Sodium D-line values; no mutarotation.",
          "Record while the clock runs", (f, l) -> { f.num("path", "Tube length · dm", 1); f.num("offset", "Zero offset · °", 0); f.num("sec", "Record for · s", 600); f.num("angle", "Analyzer angle · °", 0); f.note(" "); },
          (f, fw) -> { Lab l = fw.lab(); Vessel b = fw.b(); if (b.v() <= 0) throw new VitraException("Load the polarimeter sample first.");
            double path = f.num("path"), off = f.num("offset"), sec = f.num("sec");
            if (!(path >= .05 && path <= 10)) throw new VitraException("Tube length must be between 0.05 and 10 dm.");
            if (!(sec >= 1 && sec <= 86400)) throw new VitraException("Recording time must be between 1 and 86400 s.");
            char id2 = b.id; Scan s = new Scan("Polarimetry · " + b.id, "Time · s", "").axis("rotation", "Optical rotation · °").axis("t", "Temperature · °C");
            l.jobs.add(new Sliced(id2, "Polarimeter recording " + id2, sec, Math.max(1, sec / 200), (lab, dt, el) -> {
                Vessel v = lab.vessel(id2); s.add(el + dt, "rotation", Ops.rotation(v, path) + off, "t", v.t()); },
              () -> { s.info = s.points.isEmpty() ? "" : "Rotation " + Fmt.fixed(s.points.get(0).get("rotation"), 3) + "° → " + Fmt.fixed(s.points.get(s.points.size() - 1).get("rotation"), 3) + "° · " + Fmt.num(path) + " dm";
                      fw.scan(s); fw.result.setText(s.info); }));
            return "Recording " + b.id + " for " + Fmt.num(sec) + " s of bench time"; });
        w.liveHook = fw -> { Vessel b = fw.b(); if (b == null || fw.form == null) return;
          try { double a = Ops.rotation(b, fw.form.num("path")) + fw.form.num("offset");
            fw.result.setText("Rotation " + Fmt.fixed(a, 4) + "° · analyzer transmission " + Fmt.fixed(100 * Math.pow(Math.cos((a - fw.form.num("angle")) * Math.PI / 180), 2), 2) + "%");
          } catch (RuntimeException ignored) {} };
        return w;
      }
      case "graph": return Specials.logger(app);
      case "analysis": return Specials.analysis(app);
      case "rx": return Specials.reactions(app);
      case "manual": return Specials.burette(app);
      case "cal": return Specials.calibration(app);
      case "rig": return Specials.pumps(app);
      case "extract": return Specials.extraction(app);
      case "lc": return Specials.chromatography(app);
      case "cup": return Specials.calorimeter(app);
      case "solvent": return Specials.toluene(app);
      default: return null;
    }
  }
  /** Stirrer, bath, gas exchange and the time controller: set a condition, then advance the bench. */
  private static FormWindow timed(Workbench app, String id) {
    boolean clock = id.equals("time");
    String help = switch (id) {
      case "bath" -> "The sample approaches the bath temperature as the bench clock runs; stirring speeds heat transfer. Other vessels keep their own conditions.";
      case "furnace" -> "An electric muffle furnace, 50–1200 °C. Use crucibles, boats, quartz or metal ware: glass softens past about 500 °C and plastics far sooner. Liquids boil away; solids dehydrate, decompose and oxidize in the air inside. Take a hot crucible out onto a ceramic mat and let it cool slowly; a sudden chill cracks most ceramics.";
      case "stir" -> "Speed sets suspension, heat transfer and gas exchange, and thins the layer that dissolving solids and growing crystals must diffuse through: stirred samples dissolve and precipitate faster. Zero stops stirring.";
      case "air" -> "Open vessels exchange gases with the room through the surface (CO₂, O₂, and anything volatile in the sample). A watch glass slows that a lot; a stopper seals the vessel. All open vessels share the room CO₂ setting.";
      default -> "Advances every vessel on the bench and records the selected sample. This is the only way to skip time; everything else runs on the bench clock.";
    };
    return new FormWindow(app, id, help, clock ? "Advance and record" : "Apply", (f, l) -> {
        Vessel b = l.selected();
        if (id.equals("bath")) { f.choice("on", "Bath mode", "1", false, "1", "Thermostatic", "0", "Remove from bath"); f.qty("target", "Set point", Units.Q.TEMP, Double.isNaN(b.target()) ? 50 : b.target());
          f.note("Water bath 5–95 °C; ice–water 0 °C; ice–salt to −20 °C; dry ice–acetone −78 °C; liquid nitrogen −196 °C; oil bath to 250 °C; sand bath to 600 °C."); }
        if (id.equals("furnace")) { boolean in = l.furnace.contains(b.id);
          f.choice("on", "Furnace", in ? "1" : "1", false, "1", "In the furnace", "0", "Take it out");
          f.qty("target", "Set point", Units.Q.TEMP, in && !Double.isNaN(b.target()) ? b.target() : 600);
          Catalog.Material m = Sim.cat.material(b.glass().id());
          f.note(m == null ? "" : b.glass().name() + ": " + m.name() + ", good to " + Units.fmt(m.maxT(), Units.Q.TEMP) + (m.maxT() < 600 ? ". Not furnace ware." : ".")); }
        if (id.equals("stir")) f.num("rpm", "Stirrer · rpm", b.rpm() > 0 ? b.rpm() : 600);
        if (id.equals("air")) { f.choice("air", "Mouth of the vessel", b.closure() == 1 ? "0" : "1", false, "1", "Open to the room", "0", "Covered with a watch glass"); f.num("ppm", "Room CO₂ · ppm", l.ppm); }
        if (clock) f.num("sec", "Advance bench · s", 60);
      }, (f, w) -> {
        Lab l = w.lab(); Vessel b = w.b();
        if (id.equals("bath")) { if (f.key("on").equals("1")) { double t = f.qty("target"); if (!(t >= -196 && t <= 600)) throw new VitraException("A bath runs from −196 °C (liquid nitrogen) to 600 °C (sand bath)."); b.set("target", t); b.set("heater", 0); } else b.set("target", Double.NaN); b.set("kin", 1); }
        if (id.equals("furnace")) { if (f.key("on").equals("1")) { double t = f.qty("target"); if (!(t >= 50 && t <= 1200)) throw new VitraException("The muffle furnace runs from 50 to 1200 °C.");
            b.set("target", t); b.set("heater", 0); l.furnace.add(b.id); }
          else { l.furnace.remove(b.id); b.set("target", Double.NaN); } b.set("kin", 1); }
        if (id.equals("stir")) { double r = f.num("rpm"); if (!(r >= 0 && r <= 3000)) throw new VitraException("A magnetic stirrer turns at 0–3000 rpm."); b.set("rpm", r); b.set("kin", 1); }
        if (id.equals("air")) { double p = f.num("ppm"); if (!(p >= 0 && p <= 1e5)) throw new VitraException("CO₂ must be between 0 and 100000."); l.ppm = p;
          if (b.closure() <= 1) Ops.close(l, b, f.key("air").equals("1") ? 0 : 1, false); b.set("kin", 1); }
        if (!clock) return title(id) + " · " + b.id + " · " + Fmt.fixed(b.t(), 2) + " °C";
        double sec = f.num("sec"); if (!(sec > 0 && sec <= 86400)) throw new VitraException("Time must be between 0 and 86400 s.");
        double[] o = Ops.timedRun(l, sec, b, 1); l.seconds += sec;
        w.scan(samples(title(id) + " · " + b.id, "Time · s", o, Fmt.num(b.t()) + " °C · " + Fmt.num(b.rpm()) + " rpm", "p"));
        return "Advanced " + Fmt.num(sec) + " s · " + b.id + " " + Fmt.fixed(b.t(), 2) + " °C";
      });
  }
  /** A process that runs in slices as the bench clock runs (at least minStep seconds per slice, because
   *  the underlying operation integrates over whole seconds). */
  static final class Sliced implements Lab.Job {
    interface Slice { void run(Lab l, double sec, double elapsed); }
    final char vessel; final String label; final double total, minStep; final Slice slice; final Runnable finish; double done, owed;
    Sliced(char vessel, String label, double total, double minStep, Slice slice, Runnable finish) {
      this.vessel = vessel; this.label = label; this.total = total; this.minStep = minStep; this.slice = slice; this.finish = finish; }
    public char vessel() { return vessel; }
    public String label() { return label; }
    public double fraction() { return total > 0 ? done / total : 1; }
    public boolean step(Lab l, double sec) {
      owed += sec; double left = total - done;
      if (owed < minStep && owed < left - 1e-9) return false;
      double run = Math.min(owed, left); owed = 0;
      if (run > 0) slice.run(l, run, done); done += run;
      if (done >= total - 1e-9) { if (finish != null) finish.run(); return true; }
      return false;
    }
  }
}
