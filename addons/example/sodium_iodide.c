/* Example Simuchem addon: adds sodium iodide to the stockroom (with a citation) and one operation.
 * Build: see README.md (compile with -I pointing at the folder that holds vitra.h).
 * Put the library in include/example/ and restart Simuchem. */
#include "vitra.h"

static VitraHost *H;

VITRA_EXPORT int vitra_module_info(VitraModuleInfo *i) {
  i->name = "example";              /* must not be a built-in name */
  i->version = "1.0";
  i->description = "Example addon: sodium iodide";
  i->abi = VITRA_ABI;
  i->priority = 0;
  return 0;
}

/* Returns the dissolved mass in mg per mL of one vessel. Params: slot of the vessel. */
static int density(Vessel **vs, int nv, const int *slots, const double *p, int np, double *out, int cap) {
  (void)slots; (void)p; (void)np;
  if (nv < 1 || cap < 1) H->fail("example.density needs one vessel.");
  const Result *r = H->read(vs[0]);
  out[0] = vs[0]->v > 0 ? r->mass / vs[0]->v : 0;
  return 1;
}

VITRA_EXPORT void vitra_module_init(VitraHost *host) {
  H = host;
  H->addReagent("NaI", "Sodium iodide", "NaI", "Salts", H->nu("Na:1 I:1"), 149.89, 1, NULL, 1);
  H->addSource("example-iupac", "IUPAC standard atomic weights", "https://iupac.org/what-we-do/periodic-table-of-elements/", "Molar mass 149.89 g/mol");
  H->cite("reagent:NaI", "example-iupac", "Molar mass from standard atomic weights");
  H->addOp("example.density", density);
  H->log("example mod ready");
}
