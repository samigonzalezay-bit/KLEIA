@echo off
chcp 65001 >nul
cd /d "%~dp0"
java -Dfile.encoding=UTF-8 -jar KLEIA.jar
if errorlevel 1 pause
