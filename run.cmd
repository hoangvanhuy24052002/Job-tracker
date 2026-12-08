@echo off
rem Double-click this file in File Explorer to start Job Tracker.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0run.ps1" %*
echo.
pause
