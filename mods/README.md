# Writing a Simuchem mod

Every shared library in `sim/` is loaded when Simuchem starts (`.dll` on Windows, `.so` on Linux,
`.dylib` on macOS). Eleven of them are **built-in**, and core knows them by name:

    chemistry thermal handling kinetics redox solvents equipment optics chromatography electrochem reference elements

Built-ins load first, in that order. They are required: if one is missing or fails, Simuchem reports
a damaged installation and does not start. Every other library is a **mod**. Mods load afterwards
in alphabetical order. A mod that fails (wrong ABI, an error during init) is rolled back
completely and skipped, and the bench still opens. A mod may not take a built-in's name. To update
a built-in, replace its file.

A mod can add reagents, species, minerals, couples and other data, or replace any of them by id.
It can also add or replace operations (`addOp`), services (`provide`) and hooks. Every replacement
is listed under **Help › Modules**. Start with `vitra --safe` to skip all mods.

## Minimum

```c
#include "vitra.h"
VITRA_EXPORT int  vitra_module_info(VitraModuleInfo *i);  /* name, version, description, abi = VITRA_ABI */
VITRA_EXPORT void vitra_module_init(VitraHost *host);     /* register things */
VITRA_EXPORT void vitra_module_ready(VitraHost *host);    /* optional: runs after every module is registered */
```

The module interface is ABI 4 (Simuchem 0.1.3.0). A mod built for an older ABI is refused; rebuild it
against the new `vitra.h`. ABI 4 adds tags: per-vessel amounts (`tag[]`) carried along with a group
of components, metals or solids (`addTagGroup`, `addTag`). The interface moves tags with their
carrier when material moves; a module that changes a carrier in place records the change in
`tagInt[group]`. The elements module uses tags for nuclides and for Ra held in barite. ABI 3 raised the table limits (256 components, 1280 species, 384 solids,
128 metals, 16 gases, 512 reagents, 128 couples), added `trace` to `Basis` and `ElSolid` (amounts
kept down to single atoms), `kW` (direct reaction with water) and `oxPassive` to `ElSolid`, a
`"decay"` hook kind that runs on every clock step in wet and dry vessels, and `addInfo(table, line)`
for reference rows the interface shows (the periodic table uses table `element`).

Temperature: a species' `logK` moves with `dh` (ΔH° of its formation reaction, kJ/mol, van 't Hoff),
and a solid's `logK` with its `dh` (ΔH° of dissolution) plus `oh`·pKw(T). A solid with
`hasPoints = 1` instead takes its whole solubility from `points[]` (g per 100 mL at 0, 10 … 100 °C);
since 0.1.3.3, `hasPoints = 2` keeps `logK` at 25 °C and uses `points[]` only for the temperature
dependence (`ions` = ions per formula unit), which suits sparingly soluble solids with ion pairs.

Time-dependent chemistry: `read()` gives the state now (solids as they are in `cake[]`, the rest
dissolved) and `target()` gives where the vessel is heading (full equilibrium). A `"time"` hook
runs on every clock step with `b->step` seconds; set `b->kin = 1` while your process is still
changing. Rate constants can come from the rate-law table (`addRate`, `rate`), and data can carry
citations (`addSource`, `cite`) that appear in the app.

Report errors with `host->fail("message", ...)`. This unwinds to core, so a mod must not hold memory
or open files across a call that can fail. Vessels, pumps and results are flat blocks of doubles
whose layout is fixed in `vitra.h`.

## Build the example

    # Linux
    cc -O2 -shared -fPIC -fvisibility=hidden -o sim/example.so mods/example/sodium_iodide.c
    # macOS
    cc -O2 -dynamiclib -undefined dynamic_lookup -o sim/example.dylib mods/example/sodium_iodide.c
    # Windows (MSVC developer prompt)
    cl /O2 /LD mods\example\sodium_iodide.c /Fe:sim\example.dll
    # Windows (MinGW)
    gcc -O2 -shared -o sim/example.dll mods/example/sodium_iodide.c

Restart Simuchem. Sodium iodide appears under Salts.
