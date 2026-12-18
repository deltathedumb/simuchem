#!/bin/sh
# Cross-compiles the Windows x64 sim DLLs on Linux with clang + lld-link, without Visual Studio or MinGW.
# The DLLs import only kernel32.dll and ucrtbase.dll (included with Windows 10 and later).
# win/ holds the small C runtime headers, setjmp/longjmp and stack probe this needs.
# Usage: native/build-windows-cross.sh [OUT]   (default ../build/include-win/base)
set -e
cd "$(dirname "$0")"
OUT=${1:-../build/include-win/base}
JAVA_HOME=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
TMP=$(mktemp -d)
mkdir -p "$OUT"
CC="clang --target=x86_64-pc-windows-msvc -nostdlibinc -isystem win/include -O2 -std=c11 -fno-stack-protector -fms-extensions -Wall -Wno-unused-function -Wno-pragma-pack"
llvm-dlltool -m i386:x86-64 -d win/ucrtbase.def -l "$TMP/ucrtbase.lib"
llvm-dlltool -m i386:x86-64 -d win/kernel32.def -l "$TMP/kernel32.lib"
clang --target=x86_64-pc-windows-msvc -c win/shim.S -o "$TMP/shim.obj"
link() { lld-link /nologo /dll /noentry /nodefaultlib /machine:x64 /out:"$1" "$2" "$TMP/shim.obj" "$TMP/ucrtbase.lib" "$TMP/kernel32.lib" $3; }
$CC -I"$JAVA_HOME/include" -c core/core.c -o "$TMP/core.obj"
$CC -I"$JAVA_HOME/include" -c core/jni.c -o "$TMP/jni.obj"
link "$OUT/core.dll" "$TMP/core.obj" "$TMP/jni.obj"
for src in modules/*.c; do
  name=$(basename "$src" .c)
  $CC -c "$src" -o "$TMP/$name.obj"
  link "$OUT/$name.dll" "$TMP/$name.obj"
done
rm -f "$OUT"/*.lib "$OUT"/*.exp
rm -rf "$TMP"
echo "Built $(ls "$OUT"/*.dll | wc -l) Windows DLLs in $OUT"
