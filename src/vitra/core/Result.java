package vitra.core;

/** One equilibrium solution of a sample, read from the core's result layout. NaN marks absent species. */
public final class Result {
  private final double[] r; private final Catalog c;
  Result(Catalog c, double[] r) { this.c = c; this.r = r; }
  private double f(String k) { return r[c.R.get(k)]; }
  public double pH() { return f("p"); }
  public double pk() { return f("pk"); }
  public double ionic() { return f("I"); }
  public double mass() { return f("mass"); }
  public double ec() { return f("ec"); }
  public double osm() { return f("osm"); }
  public double charge() { return f("q"); }
  public double residual() { return f("residual"); }
  public double iterations() { return f("iterations"); }
  public double logGamma() { return f("lg"); }
  public double c(int species) { return r[c.R.get("c") + species]; }
  public double a(int species) { return r[c.R.get("a") + species]; }
  public double solid(int phase) { return r[c.R.get("s") + phase]; }
  public double si(int phase) { return r[c.R.get("si") + phase]; }
  public double ksp(int phase) { return r[c.R.get("ksp") + phase]; }
  public double aqTotal(int comp) { return r[c.R.get("aqTotals") + comp]; }
  public double c(String id) { int s = c.species(id); return s < 0 || Double.isNaN(c(s)) ? 0 : c(s); }
}
