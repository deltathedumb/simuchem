#!/bin/sh
# Fallback when GraalVM is not available: a self-contained app image with a bundled runtime.
# jpackage puts the jar in app/; include/ goes beside it, where vitra.App looks for it.
set -e
cd "$(dirname "$0")"
./build.sh
rm -rf dist/jpackage && mkdir -p dist/jpackage/input
cp build/simuchem.jar dist/jpackage/input/ && cp -r build/include dist/jpackage/input/include
# macOS rejects app versions that start with 0, so the image uses 1.0.0 there; the program reports 0.1.0.0.
VER=0.1.0; [ "$(uname)" = Darwin ] && VER=1.0.0
jpackage --type app-image --name Simuchem --app-version $VER --input dist/jpackage/input --main-jar simuchem.jar \
  --main-class vitra.App --dest dist/jpackage --java-options "-Dvitra.sim=\$APPDIR/include"
echo "App image in dist/jpackage/Vitra"
