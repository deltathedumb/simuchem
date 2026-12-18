#!/bin/sh
# Builds sim/core and every module in native/modules into $1 (default: ../build/include/base).
# Linux and macOS. Windows: native/build.bat. JAVA_HOME must point to a JDK (for jni.h).
set -e
cd "$(dirname "$0")"
OUT=${1:-../build/include/base}
mkdir -p "$OUT"
case "$(uname)" in Darwin) EXT=dylib; SHARED="-dynamiclib -undefined dynamic_lookup"; JINC="$JAVA_HOME/include/darwin";;
                   *) EXT=so; SHARED="-shared"; JINC="$JAVA_HOME/include/linux";; esac
CC=${CC:-cc}
FLAGS="-O2 -std=c11 -D_GNU_SOURCE -fPIC -fvisibility=hidden -Wall -Wno-unused-function"
$CC $FLAGS $SHARED -I"$JAVA_HOME/include" -I"$JINC" -o "$OUT/core.$EXT" core/core.c core/jni.c -lm -ldl
for src in modules/*.c; do
  name=$(basename "$src" .c)
  $CC $FLAGS $SHARED -o "$OUT/$name.$EXT" "$src" -lm
done
echo "Built $(ls "$OUT" | wc -l) libraries in $OUT"
