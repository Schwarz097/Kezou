@echo off
cd /d "%~dp0"
call ..\gradlew.bat -p . run
if errorlevel 1 pause
