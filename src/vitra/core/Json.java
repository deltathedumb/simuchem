package vitra.core;

import java.util.*;

/** Minimal JSON reader and writer for session files (objects map to LinkedHashMap, arrays to ArrayList). */
public final class Json {
  private final String s; private int i;
  private Json(String s) { this.s = s; }
  public static Object parse(String text) {
    Json j = new Json(text); Object v = j.value(); j.ws();
    if (j.i != j.s.length()) throw new VitraException("Unexpected text after JSON value.");
    return v;
  }
  private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
  private Object value() {
    ws(); if (i >= s.length()) throw new VitraException("Unexpected end of JSON.");
    char c = s.charAt(i);
    if (c == '{') { i++; Map<String, Object> m = new LinkedHashMap<>(); ws(); if (s.charAt(i) == '}') { i++; return m; }
      for (;;) { ws(); String k = str(); ws(); expect(':'); m.put(k, value()); ws(); if (s.charAt(i) == ',') { i++; continue; } expect('}'); return m; } }
    if (c == '[') { i++; List<Object> l = new ArrayList<>(); ws(); if (s.charAt(i) == ']') { i++; return l; }
      for (;;) { l.add(value()); ws(); if (s.charAt(i) == ',') { i++; continue; } expect(']'); return l; } }
    if (c == '"') return str();
    if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
    if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
    if (s.startsWith("null", i)) { i += 4; return null; }
    int st = i; while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
    if (st == i) throw new VitraException("Invalid JSON near position " + i + ".");
    return Double.parseDouble(s.substring(st, i));
  }
  private void expect(char c) { if (i >= s.length() || s.charAt(i) != c) throw new VitraException("Expected '" + c + "' in JSON."); i++; }
  private String str() {
    expect('"'); StringBuilder b = new StringBuilder();
    while (s.charAt(i) != '"') {
      char c = s.charAt(i++);
      if (c == '\\') { char e = s.charAt(i++);
        switch (e) { case 'n' -> b.append('\n'); case 't' -> b.append('\t'); case 'r' -> b.append('\r'); case 'b' -> b.append('\b'); case 'f' -> b.append('\f');
          case 'u' -> { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; } default -> b.append(e); }
      } else b.append(c);
    }
    i++; return b.toString();
  }
  public static String write(Object o) { StringBuilder b = new StringBuilder(); write(b, o); return b.toString(); }
  private static void write(StringBuilder b, Object o) {
    if (o == null) b.append("null");
    else if (o instanceof String str) quote(b, str);
    else if (o instanceof Boolean) b.append(o);
    else if (o instanceof Number n) { double d = n.doubleValue(); if (!Double.isFinite(d)) b.append("null"); else if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d); else b.append(d); }
    else if (o instanceof Map<?, ?> m) { b.append('{'); boolean f = true; for (var e : m.entrySet()) { if (!f) b.append(','); f = false; quote(b, String.valueOf(e.getKey())); b.append(':'); write(b, e.getValue()); } b.append('}'); }
    else if (o instanceof Collection<?> c) { b.append('['); boolean f = true; for (Object x : c) { if (!f) b.append(','); f = false; write(b, x); } b.append(']'); }
    else if (o instanceof double[] a) { b.append('['); for (int k = 0; k < a.length; k++) { if (k > 0) b.append(','); write(b, a[k]); } b.append(']'); }
    else quote(b, o.toString());
  }
  private static void quote(StringBuilder b, String s) {
    b.append('"');
    for (char c : s.toCharArray()) switch (c) {
      case '"' -> b.append("\\\""); case '\\' -> b.append("\\\\"); case '\n' -> b.append("\\n"); case '\r' -> b.append("\\r"); case '\t' -> b.append("\\t");
      default -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
    }
    b.append('"');
  }
  /* typed helpers */
  @SuppressWarnings("unchecked") public static Map<String, Object> obj(Object o) { if (o instanceof Map) return (Map<String, Object>) o; throw new VitraException("Invalid Simuchem session."); }
  @SuppressWarnings("unchecked") public static List<Object> arr(Object o) { if (o instanceof List) return (List<Object>) o; throw new VitraException("Invalid Simuchem session."); }
  public static double num(Object o, double def) { return o instanceof Number n ? n.doubleValue() : def; }
  public static double num(Object o) { if (o instanceof Number n) return n.doubleValue(); throw new VitraException("Invalid Simuchem session."); }
  public static String str(Object o, String def) { return o instanceof String s ? s : def; }
}
