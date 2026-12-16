@echo off
chcp 65001 >nul
cd /d "%~dp0"
setlocal EnableDelayedExpansion
set "DESTINO=build\KLEIA-redisenio.jar"
if not "%~1"=="" set "DESTINO=%~1"
if not exist build mkdir build
set "SESION=build\compilar-%RANDOM%-%RANDOM%"
if exist "%SESION%" exit /b 1
mkdir "%SESION%\parser" "%SESION%\clases"
if errorlevel 1 exit /b 1
java -cp tools\javacc-7.0.13.jar javacc -OUTPUT_DIRECTORY="%SESION%\parser" grammar\Kleia.jj
if errorlevel 1 exit /b 1
set "FUENTES="
for %%F in (src\*.java) do if not exist "%SESION%\parser\%%~nxF" set "FUENTES=!FUENTES! %%F"
javac -encoding UTF-8 --release 11 -d "%SESION%\clases" "%SESION%\parser\*.java" !FUENTES!
if errorlevel 1 exit /b 1
set "JH="
for /f "tokens=2 delims==" %%i in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /i "java.home"') do set "JH=%%i"
set "JH=%JH:~1%"
set "JARBIN=%JH%\bin\jar.exe"
if not exist "%JARBIN%" set "JARBIN=jar"
"%JARBIN%" cfe "%DESTINO%" Analizador -C "%SESION%\clases" .
if errorlevel 1 exit /b 1
echo KLEIA 1.4 reconstruido correctamente: %DESTINO%
