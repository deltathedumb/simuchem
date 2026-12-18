#!/bin/sh
# Development build: sim libraries + simuchem.jar in build/. Run with ./run.sh
set -e
cd "$(dirname "$0")"
: "${JAVA_HOME:=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"; export JAVA_HOME
rm -rf build/sim; sh native/build.sh "$PWD/build/include/base"
rm -rf build/classes && mkdir -p build/classes
javac -encoding UTF-8 --release 21 -d build/classes $(find src -name '*.java')
printf 'Main-Class: vitra.App\n' > build/manifest.txt
jar --create --file build/simuchem.jar --manifest build/manifest.txt -C build/classes . -C packaging/graal .
echo "Built build/simuchem.jar and build/include/base/"
