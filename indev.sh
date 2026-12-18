#!/bin/sh
# In-development x86-64 builds: ./indev.sh N  ->  dist/simuchem-0.2.0.0-indevN-{windows-x64,linux-x64}.zip
# Stamps the version "0.2.0.0-indevN" into the core, builds the Linux .so and the Windows .dll
# modules plus simuchem.jar, and packages both. Set the version back with ./indev.sh 0 (release).
set -e
cd "$(dirname "$0")"
N=${1:?usage: indev.sh N}
BASE=0.2.0.0
if [ "$N" = 0 ]; then V=$BASE; else V=$BASE-indev$N; fi
sed -i "s/^#define VITRA_VERSION \".*\"/#define VITRA_VERSION \"$V\"/" native/include/vitra.h
sh build.sh
sh native/build-windows-cross.sh "$PWD/build/sim-win"
[ "$N" = 0 ] && exit 0
mkdir -p dist
for os in windows-x64 linux-x64; do
  d=dist/simuchem-$V-$os; rm -rf "$d" "$d.zip"; mkdir -p "$d/sim" "$d/mods"
  cp build/simuchem.jar "$d/"; cp README.md "$d/"; cp -r mods/. "$d/mods/"; cp native/include/vitra.h "$d/mods/"
  if [ $os = windows-x64 ]; then
    cp build/sim-win/*.dll "$d/sim/"
    cat > "$d/Simuchem.bat" <<'EOF'
@echo off
rem Starts Simuchem. Needs Java 21 or newer (for example https://adoptium.net).
rem Pass --safe to start without mods.
setlocal
cd /d "%~dp0"
where javaw >nul 2>nul
if errorlevel 1 (
  echo Simuchem needs Java 21 or newer. Install it from https://adoptium.net and run this again.
  pause
  exit /b 1
)
start "" javaw -jar "%~dp0simuchem.jar" %*
EOF
    cat > "$d/Simuchem-console.bat" <<'EOF'
@echo off
rem Starts Simuchem with a console window that shows errors.
cd /d "%~dp0"
java -jar "%~dp0simuchem.jar" %*
pause
EOF
    sed -i 's/$/\r/' "$d"/*.bat
  else
    cp build/sim/*.so "$d/sim/"
    printf '#!/bin/sh\ncd "$(dirname "$0")" && exec java -jar simuchem.jar "$@"\n' > "$d/run.sh"; chmod +x "$d/run.sh"
  fi
  printf 'Simuchem %s (in-development build, %s)\n' "$V" "$(date -u +%Y-%m-%d)" > "$d/BUILD.txt"
  (cd dist && zip -qr "simuchem-$V-$os.zip" "simuchem-$V-$os")
done
ls -la dist/*.zip
