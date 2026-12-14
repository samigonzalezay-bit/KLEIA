@echo off
chcp 65001 >nul
cd /d "%~dp0"
if "%~1"=="" (
  java -Dfile.encoding=UTF-8 -jar KLEIA.jar --tokens --reglas --tablas examples\integrador.kleia
) else (
  java -Dfile.encoding=UTF-8 -jar KLEIA.jar --tokens --reglas --tablas "%~1"
)
exit /b %errorlevel%
