@echo off
setlocal
for %%I in ("%~dp0.") do set "APP_ROOT=%%~fI"
if not defined FACEFORGE_ROOT for %%I in ("%APP_ROOT%\..\..\..") do set "CANDIDATE_ROOT=%%~fI"
if not defined FACEFORGE_ROOT if exist "%CANDIDATE_ROOT%\app.py" set "FACEFORGE_ROOT=%CANDIDATE_ROOT%"
if defined FACEFORGE_ROOT if exist "%FACEFORGE_ROOT%\venv\Scripts\python.exe" set "BRIDGE_PYTHON=%FACEFORGE_ROOT%\venv\Scripts\python.exe"
if not defined BRIDGE_PYTHON set "BRIDGE_PYTHON=%APP_ROOT%\venv\Scripts\python.exe"
cd /d "%APP_ROOT%"

echo FaceForgeBridge Update
echo ======================

if not exist "%BRIDGE_PYTHON%" (
    echo [FAIL] Python environment not found. Run install.bat first.
    pause & exit /b 1
)

"%BRIDGE_PYTHON%" -m pip install -r "%APP_ROOT%\requirements.txt" --quiet
if errorlevel 1 (
    echo [FAIL] Dependency update failed.
    pause & exit /b 1
)

echo [SUCCESS] Update complete.
pause
exit /b 0
