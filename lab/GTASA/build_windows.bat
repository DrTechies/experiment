@echo off
setlocal
cd /d "%~dp0"
where godot >nul 2>nul
if errorlevel 1 (
  echo Install Godot 4.3+ and add godot.exe to PATH.
  pause
  exit /b 1
)
godot --headless --path "%~dp0" --editor --quit
if errorlevel 1 exit /b 1
godot --headless --path "%~dp0" --export-release "Windows Desktop" "%~dp0SouthsideStories.exe"
if errorlevel 1 exit /b 1
echo Built SouthsideStories.exe
pause
