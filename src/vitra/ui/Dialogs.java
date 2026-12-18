package vitra.ui;

import vitra.core.*;
import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

/** Sample library, splitting, comparison, the module report, the manual and About. */
final class Dialogs {
  private Dialogs() {}

  static void saveSample(Workbench app) {
    Vessel v = app.session.lab.selected(); if (v == null) return;
    Form f = new Form(1); f.text("name", "Name", v.name.isEmpty() ? "Sample " + v.id + " · " + Fmt.time(app.session.lab.seconds) : v.name, true);
    f.note("A saved sample is an independent reference, including solids, indicators and liquid layers. It travels with the session file.");
    char id = v.id;
    app.askApply("Save sample " + v.id, f, "Save", () -> {
      String n = f.text("name").trim(); if (n.isEmpty() || n.length() > 40) throw new VitraException("Enter a name of up to 40 characters.");
      Lab l = app.session.lab; if (l.bank.size() >= 100) throw new VitraException("Up to 100 samples can be saved in one session.");
      Vessel s = l.vessel(id); if (s.empty()) throw new VitraException("Select a sample with material in it.");
      Vessel c = s.copy(); c.name = n; c.set("rpm", 0); c.set("air", 0); c.set("target", Double.NaN); c.set("q", 0); c.set("gas", 0); c.rx.clear();
      l.bank.add(0, c); return "Saved " + n + " from " + id;
    });
  }
  static void library(Workbench app) {
    Lab lab = app.session.lab;
    InspectorPanel.Table t = new InspectorPanel.Table(new String[]{"Name", "Glassware", "mL", "pH", "°C", "Solids · mg"});
    List<Object[]> rows = new ArrayList<>();
    for (Vessel v : lab.bank) rows.add(new Object[]{v.name, v.glass().name() + " · " + Fmt.num(v.cap()), v.v() + v.orgV(), v.v() > 0 ? v.read().pH() : Double.NaN, v.t(), v.totalMass()});
    t.setRows(rows, x -> x instanceof Double d ? (Double.isNaN(d) ? "—" : Fmt.fixed(d, 3)) : String.valueOf(x));
    JPanel body = new JPanel(new BorderLayout(0, 10)); body.setOpaque(false);
    JScrollPane sp = Theme.scroll(t); sp.setPreferredSize(new Dimension(640, 260)); body.add(sp);
    Form f = new Form(); f.num("scale", "Amount multiplier", 1);
    body.add(f, BorderLayout.SOUTH);
    JPanel btn = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); btn.setOpaque(false);
    JButton open = Theme.button("Create copy on bench", 1), cmp = Theme.button("Compare with selected", 0), del = Theme.button("Remove", 2);
    btn.add(open); btn.add(cmp); btn.add(del); body.add(btn, BorderLayout.NORTH);
    if (lab.bank.isEmpty()) body.add(Theme.label("No saved samples yet. Use Bench › Save selected sample.", Theme.UI, Theme.DIM), BorderLayout.NORTH);
    JDialog d = window(app, "Saved samples", body);
    open.addActionListener(e -> { int i = t.getSelectedRow(); if (i < 0) return; d.dispose();
      app.session.apply(() -> {
        Lab l = app.session.lab; double fct = f.num("scale"); Vessel ref = l.bank.get(i);
        if (!(fct >= .0001 && fct <= 10000)) throw new VitraException("Scale factor must be between 0.0001 and 10000.");
        if ((ref.v() + ref.orgV()) * fct > ref.cap() + 1e-8) throw new VitraException("Scaled volume exceeds this container’s capacity.");
        Vessel c = ref.copy(); c.id = l.nextId(); c.x = Double.NaN; c.name = ref.name; Ops.scale(c, fct); l.b.add(c); l.sel = l.b.size() - 1;
        return "Sandbox copy · " + ref.name + " × " + Fmt.num(fct) + " → " + c.id;
      }); });
    cmp.addActionListener(e -> { int i = t.getSelectedRow(); if (i >= 0) { d.dispose(); compare(app, lab.bank.get(i)); } });
    del.addActionListener(e -> { int i = t.getSelectedRow(); if (i < 0) return; d.dispose(); app.session.apply(() -> "Removed reference " + app.session.lab.bank.remove(i).name); });
    show(app, d);
  }
  static void split(Workbench app) {
    Vessel b = app.session.lab.selected(); if (b == null) return;
    Form f = new Form();
    f.num("parts", "Portions", 2); f.num("vol", "Each · mL", Math.floor(b.v() / 3 * 1e4) / 1e4);
    List<String[]> types = new ArrayList<>(); for (var g : Sim.cat.glass) types.add(new String[]{g.id(), g.name()});
    JComboBox<String> type = f.choice("type", "Container", "vial", false, types);
    JComboBox<String> capBox = f.choice("cap", "Capacity · mL", "", false);
    Runnable fill = () -> { capBox.removeAllItems(); for (double c : Sim.cat.glass.get(type.getSelectedIndex()).caps()) capBox.addItem(Fmt.num(c)); capBox.setSelectedIndex(capBox.getItemCount() - 1); };
    type.addActionListener(e -> fill.run()); fill.run();
    f.choice("mode", "Solids carried over", "mix", true, "mix", "Homogeneous suspension", "decant", "Suspended fraction only", "clear", "Clear liquid only");
    f.note("Available: " + Fmt.num(b.v()) + " mL. Each portion goes into new glassware; any remainder stays in " + b.id + ".");
    char id = b.id;
    app.askApply("Split sample " + b.id, f, "Split", () -> {
      Lab l = app.session.lab; Vessel src = l.vessel(id); double parts = f.num("parts"), vol = f.num("vol");
      if (src.hasOrg()) throw new VitraException("Separate the liquid layers before splitting. Use Liquid extraction to move a layer.");
      if (!(src.v() > 0)) throw new VitraException("A liquid sample is required.");
      if (parts != Math.floor(parts) || parts < 1 || parts > 26 - l.b.size()) throw new VitraException("Number of portions must be a whole number between 1 and " + (26 - l.b.size()) + ".");
      var g = Sim.cat.glass.get(type.getSelectedIndex()); double cap = Double.parseDouble((String) capBox.getSelectedItem());
      if (!(vol > 0 && vol <= Math.min(src.v() / parts, cap) + 1e-9)) throw new VitraException("Portion (mL) must be between 0.0001 and " + Fmt.num(Math.min(src.v() / parts, cap), 5) + ".");
      String mode = f.key("mode"); List<String> ids = new ArrayList<>(); int m = mode.equals("mix") ? Ops.MIX : mode.equals("clear") ? Ops.CLEAR : Ops.DECANT;
      { Lab t = Lab.fromJson(l.toJson()); Vessel ts = t.vessel(id); Vessel tp = t.add(g.id(), cap, "check"); Ops.transfer(t, ts, tp, Math.min(ts.v(), vol), m, 1); }   /* checked now */
      for (int j = 0; j < parts; j++) {
        Vessel p = l.add(g.id(), cap, (src.name.isEmpty() ? String.valueOf(src.id) : src.name) + " / " + (j + 1));
        l.jobs.add(new Ops.Pour(id, p.id, vol, m, "Portion " + id + " → " + p.id)); ids.add(String.valueOf(p.id));
      }
      return "Splitting " + id + " → " + String.join(", ", ids) + " · " + Fmt.num(vol, 5) + " mL each, poured on the bench clock";
    });
  }
  static void compare(Workbench app, Vessel reference) {
    Lab lab = app.session.lab; Vessel b = lab.selected(); if (b == null) return;
    List<Vessel> refs = new ArrayList<>(); List<String> names = new ArrayList<>();
    for (Vessel v : lab.b) if (v != b) { refs.add(v); names.add(v.label()); }
    for (Vessel v : lab.bank) { refs.add(v); names.add("Saved · " + v.name); }
    if (refs.isEmpty()) { app.toast("Add another vessel or saved sample to compare.", true); return; }
    JComboBox<String> pick = new JComboBox<>(names.toArray(new String[0]));
    if (reference != null && refs.contains(reference)) pick.setSelectedIndex(refs.indexOf(reference));
    InspectorPanel.Table t = new InspectorPanel.Table(new String[]{"Measurement", "Reference", b.id + "", "Δ vs reference"});
    Runnable fill = () -> {
      Vessel a = refs.get(pick.getSelectedIndex()); Result x = a.read(), y = b.read();
      List<Object[]> rows = new ArrayList<>();
      rows.add(new Object[]{"Water phase · mL", a.v(), b.v()}); rows.add(new Object[]{"Upper layer · mL", a.orgV(), b.orgV()});
      rows.add(new Object[]{"pH", x.pH(), y.pH()}); rows.add(new Object[]{"Temperature · °C", a.t(), b.t()}); rows.add(new Object[]{"Solid · mg", x.mass(), y.mass()});
      rows.add(new Object[]{"Conductivity · mS/cm", a.v() > 0 ? x.ec() : Double.NaN, b.v() > 0 ? y.ec() : Double.NaN});
      rows.add(new Object[]{"Ionic strength · M", a.v() > 0 ? x.ionic() : Double.NaN, b.v() > 0 ? y.ionic() : Double.NaN});
      for (var p : Sim.cat.phases) if (x.solid(p.index()) > 0 || y.solid(p.index()) > 0) rows.add(new Object[]{p.label() + " · mg", x.solid(p.index()) * p.mw(), y.solid(p.index()) * p.mw()});
      List<Object[]> sp = new ArrayList<>();
      for (var s : Sim.cat.species) { double cx = a.v() > 0 ? x.c(s.index()) : Double.NaN, cy = b.v() > 0 ? y.c(s.index()) : Double.NaN;
        double mx = Math.max(Double.isNaN(cx) ? 0 : cx, Double.isNaN(cy) ? 0 : cy); if (mx > 1e-12) sp.add(new Object[]{s.label() + " · mM", Double.isNaN(cx) ? 0 : cx * 1000, Double.isNaN(cy) ? 0 : cy * 1000}); }
      sp.sort((p, q) -> Double.compare(Math.abs((double) q[2] - (double) q[1]), Math.abs((double) p[2] - (double) p[1])));
      rows.addAll(sp);
      List<Object[]> out = new ArrayList<>();
      for (Object[] r : rows) { double m = (double) r[1], n = (double) r[2]; out.add(new Object[]{r[0], m, n, Double.isNaN(m) || Double.isNaN(n) ? Double.NaN : n - m}); }
      t.setRows(out, o -> o instanceof Double d ? (Double.isNaN(d) ? "—" : Fmt.num(d, 6)) : String.valueOf(o));
    };
    pick.addActionListener(e -> fill.run()); fill.run();
    JPanel body = new JPanel(new BorderLayout(0, 10)); body.setOpaque(false); body.add(pick, BorderLayout.NORTH);
    JScrollPane sp = Theme.scroll(t); sp.setPreferredSize(new Dimension(680, 420)); body.add(sp);
    body.add(Theme.label("Differences are the selected sample minus the reference. Concentrations refer to the water phase.", Theme.SMALL, Theme.DIM), BorderLayout.SOUTH);
    show(app, window(app, "Compare with " + b.label(), body));
  }
  static void modules(Workbench app) {
    InspectorPanel.Table t = new InspectorPanel.Table(new String[]{"Module", "Pack", "Kind", "Version", "Status", "Description"});
    List<Object[]> rows = new ArrayList<>();
    for (var m : Sim.cat.modules) rows.add(new Object[]{m.name(), m.pack().isEmpty() ? "—" : m.pack(), m.builtin() ? "Built-in" : m.kind().equals("library") ? "Library" : "Addon", m.version(), m.status(), m.description()});
    t.setRows(rows, String::valueOf);
    for (int i = 1; i < 5; i++) ((javax.swing.table.DefaultTableCellRenderer) t.getColumnModel().getColumn(i).getCellRenderer()).setHorizontalAlignment(SwingConstants.LEFT);
    t.getColumnModel().getColumn(4).setPreferredWidth(340);
    JPanel body = new JPanel(new BorderLayout(0, 10)); body.setOpaque(false);
    body.add(new JLabel("<html><div style='width:760px;color:#9daebf'>Libraries load from <b>" + Sim.simDir.toAbsolutePath() + "</b>. The " + Sim.cat.modules.stream().filter(Catalog.Module::builtin).count() + " built-in modules in its <b>base</b> folder are part of Simuchem: they load first, in a fixed order, and all of them are required. Every other folder in it is an addon: addons load afterwards, folder by folder in alphabetical order, may add chemistry or replace operations, and are skipped if they fail. Start with <b>--safe</b> to skip every addon.</div></html>"), BorderLayout.NORTH);
    JScrollPane sp = Theme.scroll(t); sp.setPreferredSize(new Dimension(800, 240)); body.add(sp);
    List<String> over = new ArrayList<>();
    for (String r : Sim.cat.report) { String[] f = r.split("\t"); if (f[0].equals("override")) over.add(f[1] + " replaced " + f[2] + " " + f[3]); else if (f[0].equals("log")) over.add(f[1] + ": " + f[2]); }
    JTextArea log = new JTextArea(over.isEmpty() ? "No overrides. Every operation is provided by a built-in module." : String.join("\n", over), 6, 60); log.setEditable(false); log.setFont(Theme.MONO);
    JPanel bottom = new JPanel(new BorderLayout(0, 4)); bottom.setOpaque(false); bottom.add(Theme.eyebrow("Overrides and module messages"), BorderLayout.NORTH); bottom.add(Theme.scroll(log));
    body.add(bottom, BorderLayout.SOUTH);
    show(app, window(app, "Modules", body));
  }
  static void about(Workbench app) {
    JLabel l = new JLabel("<html><div style='width:420px'><p style='font-size:14pt'><b>Simuchem " + Sim.cat.version + "</b></p><br>"
        + "<p>An analytical chemistry laboratory simulator. The interface is Java/Swing; all chemistry and physics run in native simulation modules loaded from <b>sim/</b>.</p><br>"
        + "<p style='color:#9daebf'>" + Sim.cat.reagents.size() + " stocks · " + Sim.cat.species.size() + " aqueous species · " + Sim.cat.phases.size() + " solid phases · "
        + Sim.cat.couples.size() + " redox couples · " + Sim.cat.ops.size() + " operations</p><br>"
        + "<p style='color:#9daebf'>A simulator for exploring models. It cannot establish real-world safety or predict arbitrary synthesis.</p></div></html>");
    l.setForeground(Theme.INK); show(app, window(app, "About Simuchem", l));
  }
  static void manual(Workbench app) {
    String html = "<html><body style='width:640px;font-family:sans-serif;color:#d8e4ef'>"
      + "<h2 style='color:#ecf3fa'>Simuchem lab manual</h2>"
      + "<h3 style='color:#75e9ca'>The workbench</h3><p>The <b>stockroom</b> on the left lists every reagent by shelf. Search by name or formula, star favorites, and set the delivery device, amount, concentration and temperature in the card below it. Drag a reagent onto any vessel to dispense it, or press <b>Add</b> to dispense into the selected vessel.</p>"
      + "<p>The <b>periodic table</b> (button above the stockroom, or Ctrl+Shift+E) holds all 118 elements in the form a laboratory really keeps them, with a realistic limit per dispense: grams of common metals, micrograms of radium. The superheavy elements (Rf to Og) have no stock at all: you order beam time at a heavy-ion accelerator, either collecting for a while and receiving the survivors, or running an online beam that feeds atoms into the vessel as the clock runs; the decay-event detector then shows each α decay and fission as superheavy atoms are really identified. Each card lists the element's data, aqueous chemistry, hazards and sources. Radioactive elements decay on the bench clock with their real half-lives; the inspector shows the activity and decay heat.</p>"
      + "<p>The <b>bench</b> holds your glassware. Click a vessel to select it, drag it to rearrange the bench, and drop it onto another vessel to pour. Right-click a vessel for every action, or press <b>Ctrl+K</b> for the command palette.</p>"
      + "<p>The <b>inspector</b> shows the selected sample: pH meter, temperature, conductivity, ionic strength and solids; dissolved species; solid phases and saturation; redox couples with their present potentials; and the history of every reading.</p>"
      + "<p>The <b>dock</b> holds the activity log, a table of every sample, the notebook and the active experiment.</p>"
      + "<h3 style='color:#75e9ca'>Time</h3><p>The bench clock runs in real time: hot samples cool, suspensions settle, stirred or open samples exchange CO₂, and pumps move liquid. Speeds run from 0.1× (slow motion) to 120×; pause with F5. Only the clock controls (and <b>Advance…</b> beside them) move time: every addition, pour and instrument runs on the clock at a realistic pace (a bottle dispenser about 4 mL/s, a beaker lip about 15 mL/s, a narrow neck about 3 mL/s unless you use a funnel, a spatula about 0.3 g/s). The clock pauses while a dialog is open.</p>"
      + "<h3 style='color:#75e9ca'>Units</h3><p><b>View › Units</b> sets how each quantity is shown: a fixed unit, or <b>Auto</b>, which picks the size that keeps the number readable (850 mg, 2.4 g, 12 kg). Every entry field has its own unit picker; switching it converts the number you typed.</p>"
      + "<h3 style='color:#75e9ca'>Heat, cold and dry solids</h3><p>There is no fixed temperature range. A solution boils at its own boiling point (salt water a little above 100 °C, more concentrated solutions higher, a stoppered vessel higher still) and the heat then boils water off; below its freezing point ice forms and the brine left behind concentrates. Salts, oxides and other solids can sit dry in glassware and be heated on the hot plate (to about 500 °C) or in a bath (−196 to 600 °C): hydrates lose water, sodium bicarbonate gives sodium carbonate and CO₂, ammonium chloride sublimes, copper(II) hydroxide turns to black CuO, uranium dioxide oxidizes to U₃O₈ in air.</p>"
      + "<h3 style='color:#75e9ca'>Stockroom shelves and forms</h3><p>The stockroom has three shelves: <b>Solids</b>, <b>Liquids</b> and <b>Gases</b> (gases with their solutions, and a rack of cylinders that connect to a gas inlet). Many solids come in several forms — powder, crystals, granules, pellets, flakes, beads, lumps, cubes; metals as powder, granules, mossy, foil, ribbon, wire, turnings, shot or wool. The form sets the surface: fine powders dissolve and react far faster than pellets or lumps, and each form looks like itself in the glass. Liquid bromine and mercury are measured by volume.</p>"
      + "<h3 style='color:#75e9ca'>Recipe book</h3><p>Experiments › Recipe book (Ctrl+R): type any substance the simulation knows — a solid, a salt, a gas, a metal, a complex in solution — and an amount. The book plans routes from the stockroom (acid + base, metal + acid, precipitation, crystallization, gas generators, displacement, heating a parent solid), carries every route out on a scratch bench, and ranks them by the yield and purity the simulation actually gives. <b>Make it on the bench</b> sets up the glassware and runs the steps on the bench clock.</p>"
      + "<h3 style='color:#75e9ca'>Vessels, materials and the furnace</h3><p>Glassware also comes in polypropylene, PTFE, fused quartz, stainless steel, porcelain, alumina, nickel and platinum. Each material has a service temperature, a thermal-shock limit, a volume tolerance (hover over the inspector's subtitle) and the chemicals that attack it: glass cracks above about 500 °C, plastics soften, a sudden chill cracks ceramics, HF etches glass, acids attack nickel, aqua regia eats platinum. A cracked vessel loses its contents. Instruments › Muffle furnace heats a vessel to 1200 °C.</p>"
      + "<h3 style='color:#75e9ca'>When something fails</h3><p>Rejected actions leave the bench exactly as it was. Numerical trouble is retried automatically in smaller portions or shorter clock steps; what still fails comes with buttons for the ways out, such as adding only what fits, using a larger vessel, letting it overflow, retrying, or undoing the previous step.</p>"
      + "<p>Reactions take time. Acid–base and complex formation are instantaneous, but a precipitate has to nucleate and grow, a weighed powder dissolves at a rate set by its surface area and the stirring, a supersaturated solution may wait minutes or stay metastable, metals dissolve in acid at their measured corrosion rates, and slow redox reactions (peroxide with iodide, permanganate with oxalate, catalysis on MnO₂, iodate with iodide) follow literature rate laws. Heat is released as each reaction proceeds. Vessels where something is still changing show <b>REACTING</b>; the inspector's <b>In progress</b> list says what and how long. Warm or stir a sample to speed things up.</p>"
      + "<h3 style='color:#75e9ca'>Instruments</h3><p>Every instrument opens in its own window with live readings, a schematic where useful, and a chart you can export as CSV or an image. They cover transfers, pipettes and calibration, the balance and volumetric flasks, automatic and manual burettes, filtration, centrifuge, stirrer, bath, hot plate and still, gas exchange, the four-channel pump manifold, liquid extraction, spectrometer, pH electrode, conductivity bridge, galvanic cell, polarimeter, liquid chromatography, calorimeter and the reaction explorer.</p>"
      + "<h3 style='color:#75e9ca'>Chemistry model</h3><p>The core minimizes a material-balance potential with phase saturation constraints and iterates Davies activity coefficients with ionic strength. pH is −log₁₀ a(H⁺). Water ionization varies with temperature, selected equilibria have van ’t Hoff corrections, and four bulk solubility curves are interpolated. Over sixty salts follow tabulated solubility curves from 0 to 100 °C, so they saturate and crystallize on cooling. Twenty-one redox couples react when a pair is favourable, with Nernst potentials from the model’s activities; gates stop reactions that do not happen in practice (hydrogen overpotential, passivation, nitrate in dilute acid, uncatalyzed peroxide).</p>"
      + "<h3 style='color:#75e9ca'>Sources</h3><p>The <b>reference</b> module checks the constants against published tables and supplies solubility curves, densities and rate constants. Each reagent's details list where its numbers come from, and <b>Help › Data sources</b> lists every reference. Values with no literature source are labelled as model estimates.</p>"
      + "<h3 style='color:#75e9ca'>Modules and addons</h3><p>Chemistry and physics live in libraries in the <b>include/</b> folder next to the program. <b>include/base/</b> is the built-in pack: core, chemistry, thermal, handling, kinetics, redox, solvents, equipment, optics, chromatography, electrochem, reference, elements, phases, stockroom and pyrolysis, which are required and load in that order. Each other folder (<b>include/myaddon/</b>) is an addon and loads afterwards; it can add components, species, solids, reagents and redox couples, or replace an operation by name. Help › Modules lists what loaded, from which pack, and what each addon replaced. Start with <b>--safe</b> to skip addons.</p>"
      + "<h3 style='color:#75e9ca'>Limits</h3><p>This simulator is for exploring models. It cannot establish real-world safety or predict arbitrary synthesis. Unlisted complexes, side reactions, redox couples outside the listed set (including sulfide and halogen oxidation), organic synthesis and nonaqueous equilibria are absent. Concentrated mixtures, mixed solvents and strongly complexing media can give large errors. Volumes add and solids do not displace liquid. Boiling points of very concentrated solutions (above about 10 M) are underestimated, and constants are extrapolated outside 0–100 °C. Optical bands, conductivity, particle behaviour and heat and mass transfer are approximate.</p>"
      + "<h3 style='color:#75e9ca'>Sessions</h3><p>Simuchem autosaves continuously and restores your bench on the next start. Sessions are JSON files compatible with Vitra 0.0.8 for the web, so you can move a bench between versions.</p>"
      + "<h3 style='color:#75e9ca'>Keyboard</h3><p>Ctrl+K commands · Ctrl+F find reagent · Ctrl+Z / Ctrl+Y undo and redo · F5 clock · F2 rename · ←/→ select vessel · Delete empty · Ctrl+Shift+N glassware · Ctrl+T advance time · Ctrl+E experiments · F1 manual</p></body></html>";
    JEditorPane p = new JEditorPane("text/html", html); p.setEditable(false); p.setBackground(Theme.PANEL); p.setCaretPosition(0);
    JScrollPane sp = Theme.scroll(p); sp.setPreferredSize(new Dimension(720, 600));
    show(app, window(app, "Lab manual", sp));
  }

  /** Where a reagent's numbers come from: its own citations, its solid phase and its metal. */
  static String sourcesHtml(Catalog.Reagent a) {
    List<String> keys = new ArrayList<>(List.of("reagent:" + a.id()));
    if (a.phase() >= 0) keys.add("mineral:" + Sim.cat.phases.get(a.phase()).id());
    if (a.metal() >= 0) keys.add("metal:" + Sim.cat.metals.get(a.metal()).id());
    StringBuilder s = new StringBuilder(); int n = 0;
    for (String k : keys) for (Catalog.Cite c : Sim.cat.cites(k)) {
      if (c.source().equals("nernst-einstein") || n >= 9) continue;
      Catalog.Source src = Sim.cat.sources.get(c.source());
      s.append("<p>• ").append(c.note()).append(" <font color='#9daebf'>— ").append(src == null ? c.source() : shortTitle(src.title())).append("</font></p>"); n++;
    }
    return s.length() == 0 ? "" : "<br><p><b>Sources</b></p>" + s;
  }
  static String shortTitle(String t) { return t.length() > 90 ? t.substring(0, 88) + "…" : t; }
  /** Every reference the simulation modules cite, and what each one supplies. */
  static void sources(Workbench app) {
    Map<String, List<Catalog.Cite>> by = new LinkedHashMap<>();
    for (var src : Sim.cat.sources.keySet()) by.put(src, new ArrayList<>());
    for (var l : Sim.cat.cites.values()) for (var c : l) by.computeIfAbsent(c.source(), k -> new ArrayList<>()).add(c);
    InspectorPanel.Table t = new InspectorPanel.Table(new String[]{"Source", "Values"});
    List<Object[]> rows = new ArrayList<>(); List<String> ids = new ArrayList<>();
    for (var e : by.entrySet()) { Catalog.Source s = Sim.cat.sources.get(e.getKey()); rows.add(new Object[]{s == null ? e.getKey() : s.title(), (double) e.getValue().size()}); ids.add(e.getKey()); }
    t.setRows(rows, x -> x instanceof Double d ? String.valueOf(d.intValue()) : String.valueOf(x));
    t.getColumnModel().getColumn(0).setPreferredWidth(640);
    JEditorPane detail = new JEditorPane("text/html", ""); detail.setEditable(false); detail.setBackground(Theme.PANEL);
    detail.addHyperlinkListener(e -> { if (e.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ACTIVATED) try { Desktop.getDesktop().browse(e.getURL().toURI()); } catch (Exception ignored) {} });
    t.getSelectionModel().addListSelectionListener(e -> {
      int i = t.getSelectedRow(); if (i < 0) return;
      String id = ids.get(t.convertRowIndexToModel(i)); Catalog.Source s = Sim.cat.sources.get(id);
      StringBuilder h = new StringBuilder("<html><body style='font-family:sans-serif;color:#d8e4ef;width:680px'>");
      if (s != null) { h.append("<p><b>").append(s.title()).append("</b></p>");
        if (!s.detail().isEmpty()) h.append("<p style='color:#9daebf'>").append(s.detail()).append("</p>");
        if (!s.url().isEmpty()) h.append("<p><a style='color:#85bffe' href='").append(s.url()).append("'>").append(s.url()).append("</a></p>"); }
      h.append("<br>"); int n = 0;
      for (var c : by.get(id)) { if (n++ >= 120) { h.append("<p>…</p>"); break; } h.append("<p><font color='#75e9ca'>").append(c.key()).append("</font> ").append(c.note()).append("</p>"); }
      detail.setText(h + "</body></html>"); detail.setCaretPosition(0);
    });
    JPanel body = new JPanel(new BorderLayout(0, 10)); body.setOpaque(false);
    body.add(new JLabel("<html><div style='width:760px;color:#9daebf'>Constants checked against published tables are marked verified or corrected; numbers with no literature source are listed under <b>Simuchem model estimate</b>. Select a source to see every value it supplies.</div></html>"), BorderLayout.NORTH);
    JScrollPane top = Theme.scroll(t); top.setPreferredSize(new Dimension(800, 230));
    JScrollPane bottom = Theme.scroll(detail); bottom.setPreferredSize(new Dimension(800, 260));
    JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, bottom); split.setBorder(null); Theme.divider(split);
    body.add(split);
    if (!rows.isEmpty()) t.setRowSelectionInterval(0, 0);
    show(app, window(app, "Data sources", body));
  }
  static JDialog window(Workbench app, String title, JComponent body) {
    JDialog d = new JDialog(app, title, true);
    JPanel root = new JPanel(new BorderLayout(0, 12)); root.setBackground(Theme.PANEL); root.setBorder(Theme.pad(18, 20, 16, 20));
    root.add(Theme.label(title, Theme.TITLE, Theme.INK), BorderLayout.NORTH); root.add(body, BorderLayout.CENTER);
    JButton close = Theme.button("Close", 0); close.addActionListener(e -> d.dispose());
    JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0)); b.setOpaque(false); b.add(close); root.add(b, BorderLayout.SOUTH);
    d.setContentPane(root); d.pack(); d.setLocationRelativeTo(app);
    d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    return d;
  }
  static void show(Workbench app, JDialog d) { Workbench.modal++; try { d.setVisible(true); } finally { Workbench.modal--; } }
}
