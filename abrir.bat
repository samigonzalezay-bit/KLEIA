@echo off
chcp 65001 >nul
cd /d "%~dp0"
set "DESTINO=build\KLEIA-redisenio.jar"
if not exist "%DESTINO%" set "DESTINO=KLEIA.jar"
if not "%~1"=="" set "DESTINO=%~1"
java -Dfile.encoding=UTF-8 -jar "%DESTINO%"
if errorlevel 1 pause
