#!/bin/bash
cd "$(dirname "$0")/.." || exit 1
rm -rf out
javac -encoding UTF-8 -sourcepath src -d out src/tcp/TCPServer.java src/tcp/TCPClient.java src/udp/UDPServer.java src/udp/UDPClient.java || { echo "Compile FAILED"; exit 1; }
echo "Compile OK"
