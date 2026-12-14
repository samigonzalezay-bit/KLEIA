@echo off
cd /d "%~dp0.."
if not exist tests\ui-build mkdir tests\ui-build
javac -encoding UTF-8 --release 11 -cp build -d tests\ui-build tests\InterfazPrueba.java
if errorlevel 1 exit /b 1
java -Djava.awt.headless=true -cp tests\ui-build;build InterfazPrueba
exit /b %errorlevel%
