@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not defined KLEIA_JAR set "KLEIA_JAR=build\KLEIA-redisenio.jar"
if not exist "%KLEIA_JAR%" set "KLEIA_JAR=KLEIA.jar"
if "%~1"=="" (
  java -Dfile.encoding=UTF-8 -jar "%KLEIA_JAR%" --tokens --reglas --tablas examples\integrador.kleia
) else (
  java -Dfile.encoding=UTF-8 -jar "%KLEIA_JAR%" --tokens --reglas --tablas "%~1"
)
exit /b %errorlevel%
