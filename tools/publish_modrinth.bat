@echo off
setlocal
pushd "%~dp0"
call gradlew.bat publishMods
set "result=%errorlevel%"
popd
pause
exit /b %result%
