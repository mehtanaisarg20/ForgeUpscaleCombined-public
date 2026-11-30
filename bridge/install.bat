@echo off
setlocal
set APP_ROOT=G:\FaceForgeBridge
set PYTHON=G:\Python310\python.exe
set VENV=%APP_ROOT%\venv

echo FaceForgeBridge Setup
echo ======================

if not exist "%PYTHON%" (
    powershell -NoProfile -Command "Write-Host '[FAIL] Python not found at %PYTHON%' -ForegroundColor Red"
    pause & exit /b 1
)

if exist "%VENV%\Scripts\activate.bat" (
    echo [OK] venv already exists, skipping creation
) else (
    echo Creating venv...
    "%PYTHON%" -m venv "%VENV%"
    if errorlevel 1 (
        powershell -NoProfile -Command "Write-Host '[FAIL] Could not create venv' -ForegroundColor Red"
        pause & exit /b 1
    )
)

call "%VENV%\Scripts\activate.bat"

if not exist "%APP_ROOT%\requirements.txt" (
    echo. > "%APP_ROOT%\requirements.txt"
)

echo Installing dependencies...
pip install -r "%APP_ROOT%\requirements.txt" --quiet
if errorlevel 1 (
    powershell -NoProfile -Command "Write-Host '[FAIL] Dependency installation failed' -ForegroundColor Red"
    pause & exit /b 1
)

powershell -NoProfile -Command "Write-Host '[SUCCESS] Setup complete.' -ForegroundColor Green"
pause
exit /b 0
