@echo off
setlocal
for %%I in ("%~dp0.") do set "APP_ROOT=%%~fI"
if not defined FACEFORGE_ROOT for %%I in ("%APP_ROOT%\..\..\..") do set "CANDIDATE_ROOT=%%~fI"
if not defined FACEFORGE_ROOT if exist "%CANDIDATE_ROOT%\app.py" set "FACEFORGE_ROOT=%CANDIDATE_ROOT%"
if defined FACEFORGE_ROOT if exist "%FACEFORGE_ROOT%\venv\Scripts\python.exe" set "BRIDGE_PYTHON=%FACEFORGE_ROOT%\venv\Scripts\python.exe"
if not defined BRIDGE_PYTHON set "BRIDGE_PYTHON=%APP_ROOT%\venv\Scripts\python.exe"
if not defined FACEFORGE_BRIDGE_PORT set "FACEFORGE_BRIDGE_PORT=8777"
set "TEMP=%APP_ROOT%\tmp"
set "TMP=%APP_ROOT%\tmp"
if not exist "%TEMP%" mkdir "%TEMP%"
cd /d "%APP_ROOT%"

echo FaceForgeBridge
echo ===============
echo Local URL: http://127.0.0.1:%FACEFORGE_BRIDGE_PORT%
echo Phone URL: use this laptop's Wi-Fi IPv4 address with port %FACEFORGE_BRIDGE_PORT%.
ipconfig | findstr /i "IPv4"
echo.

if not exist "%BRIDGE_PYTHON%" (
    echo [FAIL] Python environment not found. Run bridge install.bat first.
    pause & exit /b 1
)

"%BRIDGE_PYTHON%" "%APP_ROOT%\server.py"
if errorlevel 1 (
    echo [FAIL] FaceForge Bridge stopped with an error.
    pause & exit /b 1
)

echo [SUCCESS] FaceForge Bridge stopped cleanly.
pause
exit /b 0
