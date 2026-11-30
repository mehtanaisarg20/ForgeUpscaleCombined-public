@echo off
setlocal
set APP_ROOT=G:\FaceForgeBridge
set VENV=%APP_ROOT%\venv

echo FaceForgeBridge Update
echo ======================

if not exist "%VENV%\Scripts\activate.bat" (
    powershell -NoProfile -Command "Write-Host '[FAIL] venv not found. Run install.bat first.' -ForegroundColor Red"
    pause & exit /b 1
)

call "%VENV%\Scripts\activate.bat"
pip install -r "%APP_ROOT%\requirements.txt" --upgrade --quiet
if errorlevel 1 (
    powershell -NoProfile -Command "Write-Host '[FAIL] Dependency update failed' -ForegroundColor Red"
    pause & exit /b 1
)

powershell -NoProfile -Command "Write-Host '[SUCCESS] Update complete.' -ForegroundColor Green"
pause
exit /b 0
