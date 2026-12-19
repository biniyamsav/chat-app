@echo off
setlocal
pushd "%~dp0.."
if exist out rmdir /s /q out
javac -encoding UTF-8 -sourcepath src -d out src\tcp\TCPServer.java src\tcp\TCPClient.java src\udp\UDPServer.java src\udp\UDPClient.java
set RC=%ERRORLEVEL%
popd
if not "%RC%"=="0" (
  echo Compile FAILED
  exit /b %RC%
)
echo Compile OK
exit /b 0
