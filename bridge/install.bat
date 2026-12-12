@echo off
setlocal
for %%I in ("%~dp0.") do set "APP_ROOT=%%~fI"
set "VENV=%APP_ROOT%\venv"
set "FACEFORGE_PYTHON="
if not defined FACEFORGE_ROOT for %%I in ("%APP_ROOT%\..\..\..") do set "CANDIDATE_ROOT=%%~fI"
if not defined FACEFORGE_ROOT if exist "%CANDIDATE_ROOT%\app.py" set "FACEFORGE_ROOT=%CANDIDATE_ROOT%"
if defined FACEFORGE_ROOT if exist "%FACEFORGE_ROOT%\venv\Scripts\python.exe" set "FACEFORGE_PYTHON=%FACEFORGE_ROOT%\venv\Scripts\python.exe"

echo FaceForgeBridge Setup
echo ======================

if defined FACEFORGE_PYTHON (
    echo [OK] Reusing FaceForge Python environment: %FACEFORGE_PYTHON%
    set "BRIDGE_PYTHON=%FACEFORGE_PYTHON%"
    goto install_dependencies
)

if not exist "%VENV%\Scripts\python.exe" (
    py -3.10 -m venv "%VENV%"
    if errorlevel 1 (
        echo [FAIL] Python 3.10 x64 is required when no FaceForge environment is available.
        if /I not "%~1"=="/nopause" pause
        exit /b 1
    )
)
set "BRIDGE_PYTHON=%VENV%\Scripts\python.exe"

:install_dependencies
if not exist "%APP_ROOT%\tmp" mkdir "%APP_ROOT%\tmp"
set "TEMP=%APP_ROOT%\tmp"
set "TMP=%APP_ROOT%\tmp"

echo Checking bridge dependencies...
"%BRIDGE_PYTHON%" -m pip install -r "%APP_ROOT%\requirements.txt" --quiet
if errorlevel 1 (
    echo [FAIL] Bridge dependency installation failed.
    if /I not "%~1"=="/nopause" pause
    exit /b 1
)

echo [SUCCESS] Bridge setup complete.
if /I not "%~1"=="/nopause" pause
exit /b 0
