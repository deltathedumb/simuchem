#!/bin/sh
# Release build with GraalVM native-image (Linux and macOS). Produces:
#   dist/simuchem/simuchem        the program
#   dist/simuchem/include/base/*.so   simulation core and built-in modules
#   dist/simuchem/include/<addon>/     one folder per addon
#   dist/simuchem/lib*.so      Java runtime libraries native-image copies next to the program (AWT)
# Requires GRAALVM_HOME (GraalVM for JDK 21 or newer).
#
# Swing needs reflection metadata that only the tracing agent can collect. The first time, or after
# UI changes, run:  ./release.sh --trace   then use every window once and quit. The agent merges what
# it saw into packaging/graal/META-INF/native-image/vitra/, which is bundled into the jar.
set -e
cd "$(dirname "$0")"
: "${GRAALVM_HOME:?Set GRAALVM_HOME to a GraalVM JDK}"
export JAVA_HOME="$GRAALVM_HOME" PATH="$GRAALVM_HOME/bin:$PATH"
./build.sh
if [ "$1" = "--trace" ]; then
  java -agentlib:native-image-agent=config-merge-dir=packaging/graal/META-INF/native-image/vitra -jar build/simuchem.jar
  ./build.sh
fi
rm -rf dist/simuchem && mkdir -p dist/simuchem/include/base
native-image -jar build/simuchem.jar -o dist/simuchem/simuchem
cp build/include/base/* dist/simuchem/include/base/
cp README.md dist/simuchem/ 2>/dev/null || true
echo "Release in dist/simuchem"
