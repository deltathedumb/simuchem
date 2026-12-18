@echo off
rem Development build: sim DLLs + simuchem.jar in build\. Run with run.bat
setlocal
cd /d "%~dp0"
call native\build.bat build\include\base || exit /b 1
if exist build\classes rmdir /s /q build\classes
mkdir build\classes
dir /s /b src\*.java > build\sources.txt
javac -encoding UTF-8 --release 21 -d build\classes @build\sources.txt || exit /b 1
echo Main-Class: vitra.App> build\manifest.txt
jar --create --file build\simuchem.jar --manifest build\manifest.txt -C build\classes . -C packaging\graal . || exit /b 1
echo Built build\simuchem.jar and build\include\base\
