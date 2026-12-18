package vitra.core;

import java.util.*;

/** A recorded data series: one x channel and any number of named y channels. */
public final class Scan {
  public String title, x, info;
  public final LinkedHashMap<String, String> axes = new LinkedHashMap<>();
  public final List<Map<String, Double>> points = new ArrayList<>();
  public Scan(String title, String x, String info) { this.title = title; this.x = x; this.info = info == null ? "" : info; }
  public Scan axis(String key, String label) { axes.put(key, label); return this; }
  public void add(double xv, Object... kv) {
    Map<String, Double> p = new LinkedHashMap<>(); p.put("x", xv);
    for (int i = 0; i < kv.length; i += 2) p.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
    points.add(p);
  }
  /** Sample-point layout produced by the core: x, rotation, pH, T, EC, solids, CO2 out, settled, mL, sucrose, glucose, fructose. */
  public static final String[] SAMPLE_KEYS = {"x", "rotation", "p", "t", "ec", "mg", "gas", "sed", "ml", "suc", "glc", "fru"};
  public static final String[] SAMPLE_LABELS = {"", "Rotation · °", "pH", "Temperature · °C", "Conductivity · mS/cm", "Solid mass · mg",
      "CO₂ out · mmol", "Settled mass · mg", "Volume · mL", "Sucrose · mM", "Glucose · mM", "Fructose · mM"};
  public Scan sampleAxes(String... firstKeys) {
    for (String k : firstKeys) for (int i = 1; i < SAMPLE_KEYS.length; i++) if (SAMPLE_KEYS[i].equals(k)) axes.put(k, SAMPLE_LABELS[i]);
    for (int i = 1; i < 9; i++) axes.putIfAbsent(SAMPLE_KEYS[i], SAMPLE_LABELS[i]);
    return this;
  }
  public void addSamples(double[] out, int offset, int stride, int count) {
    for (int j = 0; j < count; j++) {
      Map<String, Double> p = new LinkedHashMap<>();
      for (int i = 0; i < SAMPLE_KEYS.length && i < stride; i++) p.put(SAMPLE_KEYS[i], out[offset + j * stride + i]);
      if (stride > 12) p.put("der", out[offset + j * stride + 12]);
      points.add(p);
    }
  }
  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("title", title); m.put("x", x); m.put("axes", new LinkedHashMap<>(axes)); m.put("points", points); m.put("info", info);
    return m;
  }
  public static Scan fromJson(Object o) {
    if (o == null) return null;
    var m = Json.obj(o);
    Scan s = new Scan(Json.str(m.get("title"), ""), Json.str(m.get("x"), ""), Json.str(m.get("info"), ""));
    for (var e : Json.obj(m.get("axes")).entrySet()) s.axes.put(e.getKey(), String.valueOf(e.getValue()));
    for (Object p : Json.arr(m.get("points"))) {
      Map<String, Double> q = new LinkedHashMap<>();
      for (var e : Json.obj(p).entrySet()) q.put(e.getKey(), e.getValue() instanceof Number n ? n.doubleValue() : Double.NaN);
      s.points.add(q);
    }
    return s;
  }
}
