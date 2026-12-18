@echo off
rem Release build with GraalVM native-image (Windows). Produces:
rem   dist\simuchem\simuchem.exe        the program
rem   dist\simuchem\include\base\*.dll  simulation core and built-in modules; addons go in include\<addon>\
rem   dist\simuchem\*.dll            Java runtime libraries native-image copies next to the exe (awt, java...)
rem Requires GRAALVM_HOME and an "x64 Native Tools Command Prompt for VS".
rem First time, or after UI changes:  release.bat --trace  then use every window once and quit.
setlocal
cd /d "%~dp0"
if "%GRAALVM_HOME%"=="" ( echo Set GRAALVM_HOME to a GraalVM JDK & exit /b 1 )
set JAVA_HOME=%GRAALVM_HOME%
set PATH=%GRAALVM_HOME%\bin;%PATH%
call build.bat || exit /b 1
if "%~1"=="--trace" (
  java -agentlib:native-image-agent=config-merge-dir=packaging\graal\META-INF\native-image\vitra -jar build\simuchem.jar
  call build.bat || exit /b 1
)
if exist dist\simuchem rmdir /s /q dist\simuchem
mkdir dist\simuchem\include\base
call native-image -jar build\simuchem.jar -o dist\simuchem\simuchem -H:NativeLinkerOption=/SUBSYSTEM:WINDOWS -H:NativeLinkerOption=/ENTRY:mainCRTStartup || exit /b 1
copy /y build\include\base\*.dll dist\simuchem\include\base\ >nul
copy /y README.md dist\simuchem\ >nul
echo Release in dist\simuchem
