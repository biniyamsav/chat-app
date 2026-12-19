@echo off
setlocal
pushd "%~dp0.."
java -cp out tcp.TCPServer
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
