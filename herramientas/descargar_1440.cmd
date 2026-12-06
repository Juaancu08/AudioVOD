@echo off
chcp 65001 >nul
title VOD de Twitch a 1440p con audio completo
"%~dp0.venv\Scripts\python.exe" "%~dp0vod_1440.py" %*
echo.
pause
