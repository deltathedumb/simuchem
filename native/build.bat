@echo off
rem Builds core.dll and every module into %1 (default ..\build\include\base).
rem Run from an "x64 Native Tools" prompt (MSVC) or with MinGW gcc on PATH. JAVA_HOME must be a JDK.
setlocal enabledelayedexpansion
cd /d "%~dp0"
set OUT=%~1
if "%OUT%"=="" set OUT=..\build\include\base
if not exist "%OUT%" mkdir "%OUT%"
where cl >nul 2>nul
if %errorlevel%==0 (
  cl /nologo /O2 /LD /D_CRT_SECURE_NO_WARNINGS /I"%JAVA_HOME%\include" /I"%JAVA_HOME%\include\win32" core\core.c core\jni.c /Fe:"%OUT%\core.dll" /Fo:"%TEMP%\\" || exit /b 1
  for %%f in (modules\*.c) do (
    cl /nologo /O2 /LD /D_CRT_SECURE_NO_WARNINGS %%f /Fe:"%OUT%\%%~nf.dll" /Fo:"%TEMP%\\" || exit /b 1
  )
) else (
  gcc -O2 -std=c11 -shared -I"%JAVA_HOME%\include" -I"%JAVA_HOME%\include\win32" -o "%OUT%\core.dll" core\core.c core\jni.c || exit /b 1
  for %%f in (modules\*.c) do (
    gcc -O2 -std=c11 -shared -o "%OUT%\%%~nf.dll" %%f || exit /b 1
  )
)
del /q "%OUT%\*.lib" "%OUT%\*.exp" 2>nul
echo Built libraries in %OUT%
