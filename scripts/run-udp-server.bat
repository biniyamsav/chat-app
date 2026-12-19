@echo off
setlocal
pushd "%~dp0.."
java -cp out udp.UDPServer
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
