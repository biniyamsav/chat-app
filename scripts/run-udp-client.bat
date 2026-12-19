@echo off
setlocal
pushd "%~dp0.."
java -cp out udp.UDPClient
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
