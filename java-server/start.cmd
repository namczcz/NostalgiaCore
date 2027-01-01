@echo off
setlocal
title NostalgiaCore Java server
cd /d "%~dp0"

echo [start] NostalgiaCore (java-server)

where java >nul 2>nul
if errorlevel 1 goto nojava

echo [start] checking build ...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $classes='build\classes'; $need= -not (Test-Path (Join-Path $classes 'io\nostalgiacore\Bootstrap.class')); if(-not $need){ $s=(Get-ChildItem 'src' -Recurse -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime; $c=(Get-ChildItem $classes -Recurse -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime; if($s -gt $c){ $need=$true } }; if($need){ Write-Output '[start] building ...'; & .\build.ps1; if($LASTEXITCODE -ne 0){ exit 1 } } else { Write-Output '[start] build is up to date' }"
if errorlevel 1 goto buildfail

cd /d "%~dp0.."
echo.
echo [start] data directory: %CD%
echo [start] properties: %~dp0server.properties
echo [start] starting server ...
echo.
java -cp "%~dp0build\classes" io.nostalgiacore.Bootstrap --properties "%~dp0server.properties" %*
set "CODE=%ERRORLEVEL%"
echo.
if "%CODE%"=="0" echo [start] server stopped.
if not "%CODE%"=="0" echo [start] server exited with code %CODE%.
pause
exit /b %CODE%

:nojava
echo.
echo [start] ERROR: java not found in PATH. Install JDK 17+ and try again.
pause
exit /b 1

:buildfail
echo.
echo [start] ERROR: build failed, see messages above.
pause
exit /b 1
