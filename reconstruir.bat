@echo off
chcp 65001 >nul
cd /d "%~dp0"
java -cp tools\javacc-7.0.13.jar javacc -OUTPUT_DIRECTORY=src grammar\Kleia.jj
if errorlevel 1 exit /b 1
if exist build rmdir /s /q build
mkdir build
javac -encoding UTF-8 --release 11 -d build src\*.java
if errorlevel 1 exit /b 1
set "JH="
for /f "tokens=2 delims==" %%i in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /i "java.home"') do set "JH=%%i"
set "JH=%JH:~1%"
set "JARBIN=%JH%\bin\jar.exe"
if not exist "%JARBIN%" set "JARBIN=jar"
"%JARBIN%" cfe KLEIA.jar Analizador -C build .
if errorlevel 1 exit /b 1
echo KLEIA 1.4 reconstruido correctamente.
