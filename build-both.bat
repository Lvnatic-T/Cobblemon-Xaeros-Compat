@echo off
setlocal
pushd "%~dp0"
call gradlew.bat clean build
set "result=%errorlevel%"
if "%result%"=="0" echo Built both loaders in fabric\build\libs and neoforge\build\libs.
popd
pause
exit /b %result%
