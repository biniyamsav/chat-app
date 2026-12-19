# Java TCP and UDP Chat Application

A client-server chat application written twice in Java, once with TCP sockets and once with UDP sockets, both with a Swing GUI.

## Features
- The server shows connected clients with their IP address and port
- A message from any client is delivered to all clients
- Clients can join and leave at any time without affecting the others
- A client can send messages only while at least one other client is connected

## Requirements
- JDK 17 or newer (Swing is built in)

## Compile
- Windows: `scripts\compile.bat`
- Linux/macOS: `./scripts/compile.sh`

## Run
Start the server first, then start as many clients as you want (each in its own terminal).

| Program | Windows | Linux/macOS |
|---|---|---|
| TCP server | `scripts\run-tcp-server.bat` | `./scripts/run-tcp-server.sh` |
| TCP client | `scripts\run-tcp-client.bat` | `./scripts/run-tcp-client.sh` |
| UDP server | `scripts\run-udp-server.bat` | `./scripts/run-udp-server.sh` |
| UDP client | `scripts\run-udp-client.bat` | `./scripts/run-udp-client.sh` |

Default ports: TCP `5000`, UDP `5001` (see `src/common/Config.java`). Clients connect to `localhost` by default; to use two computers, enter the server's IP address in the Host field and allow the port through the firewall.

## Automated protocol test
With a server running:

    javac -encoding UTF-8 -cp out -d out-test test/ProtocolTest.java
    java -cp "out-test;out" ProtocolTest tcp      (or udp)

Use `:` instead of `;` on Linux/macOS.

## Project structure
- `src/tcp` TCP server, client handler, client
- `src/udp` UDP server and client
- `src/common` shared constants
- `test` headless protocol test
- `docs` code explanations, TCP vs UDP comparison, test plan, demo script

## Team members
| Name | Role | Part |
|---|---|---|
|  |  |  |
|  |  |  |
|  |  |  |
|  |  |  |
|  |  |  |
