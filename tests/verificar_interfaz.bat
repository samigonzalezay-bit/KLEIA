@echo off
cd /d "%~dp0.."
if not exist tests\ui-build mkdir tests\ui-build
if not defined KLEIA_JAR set "KLEIA_JAR=KLEIA.jar"
javac -encoding UTF-8 --release 11 -cp "%KLEIA_JAR%" -d tests\ui-build tests\InterfazPrueba.java
if errorlevel 1 exit /b 1
java -Djava.awt.headless=true -cp "tests\ui-build;%KLEIA_JAR%" InterfazPrueba
exit /b %errorlevel%
