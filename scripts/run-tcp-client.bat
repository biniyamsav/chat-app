@echo off
setlocal
pushd "%~dp0.."
java -cp out tcp.TCPClient
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
