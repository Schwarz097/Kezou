@echo off
cd /d "%~dp0"
call ..\gradlew.bat -p . clean check installDist
if errorlevel 1 (
    pause
    exit /b 1
)
echo.
echo build\install\kezou-desktop\bin\kezou-desktop.bat
pause
