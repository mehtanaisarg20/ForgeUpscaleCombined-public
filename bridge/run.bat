@echo off
setlocal
set APP_ROOT=G:\FaceForgeBridge
set VENV=%APP_ROOT%\venv
set FACEFORGE_BRIDGE_PORT=8777
set TEMP=%APP_ROOT%\tmp
set TMP=%APP_ROOT%\tmp

echo FaceForgeBridge
echo ===============
echo Local URL: http://127.0.0.1:%FACEFORGE_BRIDGE_PORT%
echo Phone URL: http://10.0.0.70:%FACEFORGE_BRIDGE_PORT%
echo.

if not exist "%VENV%\Scripts\activate.bat" (
    powershell -NoProfile -Command "Write-Host '[FAIL] venv not found. Run install.bat first.' -ForegroundColor Red"
    pause & exit /b 1
)

call "%VENV%\Scripts\activate.bat"
python "%APP_ROOT%\server.py"
if errorlevel 1 (
    powershell -NoProfile -Command "Write-Host '[FAIL] FaceForgeBridge stopped with an error.' -ForegroundColor Red"
    pause & exit /b 1
)

powershell -NoProfile -Command "Write-Host '[SUCCESS] FaceForgeBridge stopped cleanly.' -ForegroundColor Green"
pause
exit /b 0
