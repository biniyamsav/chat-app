# UDP Chat: Code Explanation

## Overview
UDP is connectionless: there is no handshake and no stream. Every message is an independent **datagram** (`DatagramPacket`) sent through a `DatagramSocket`. Because there are no connections, the server cannot tell who is "connected", so we built that ourselves with three text commands:

- Client to server: `JOIN|name` (register), `MSG|text` (chat message), `LEAVE|` (unregister)
- Server to client: `MSG|name: text`, `COUNT|n` (number of joined clients), `BYE|` (server is shutting down)

The server identifies a client by the **IP address and port** that appear in each datagram it receives.

## Class-by-class explanation

### UDPServer
- Extends `JFrame`; shows the joined clients (name - IP:port) and a log.
- Opens one `DatagramSocket` on port 5001.
- A single receive thread loops on `socket.receive(packet)`. For each datagram it reads the text and the sender's address and port, then calls `handle(...)`.
- Keeps joined clients in a `ConcurrentHashMap` keyed by `"ip:port"`; each value is a small `ClientInfo` (name, address, port).
- `JOIN`: adds the client, refreshes the GUI list, and broadcasts `COUNT|n`.
- `LEAVE`: removes the client, refreshes the list, and broadcasts `COUNT|n`.
- `MSG`: accepted only from a client that has joined; the server then **broadcasts by looping over all clients and sending one datagram to each** (UDP has no built-in broadcast to a group).
- On shutdown the server sends `BYE|` to everyone and closes the socket.

### UDPClient
- Extends `JFrame`; same layout as the TCP client (host, port, name, Join/Leave, chat, Send).
- `connect()` creates a `DatagramSocket` on any free local port and sends `JOIN|name` to the server. There is no connection, so "Join" just means "I sent a registration datagram".
- Because UDP gives no confirmation, the client waits for the server's `COUNT|n` reply. If nothing arrives within 3 seconds it shows a warning ("No reply from server").
- A receive thread loops on `socket.receive(...)` and updates the GUI.
- `disconnect()` sends `LEAVE|` and closes the socket.
- `sendMessage()` is blocked unless at least 2 users have joined, and messages are limited to 200 characters so the datagram stays well below the 1024-byte buffer.

## Key methods
| Method | Purpose |
|---|---|
| `new DatagramSocket(port)` | Server: binds to a known port. Client: `new DatagramSocket()` picks any free port |
| `socket.receive(packet)` | Blocks until a datagram arrives; fills the packet with data, sender IP and port |
| `socket.send(packet)` | Sends one datagram to the address and port stored in the packet |
| `packet.getAddress()` / `getPort()` | Tell us who sent the datagram |
| `SwingUtilities.invokeLater()` | Runs GUI updates on the Swing thread |

## Threading
- **Server:** one receive thread handles all clients. No thread per client is needed because there are no per-client connections. A `ConcurrentHashMap` keeps the client table safe when the GUI thread and the receive thread both use it.
- **Client:** the Swing thread runs the GUI; one background thread blocks on `receive`.
- GUI updates always go through `SwingUtilities.invokeLater`.

## GUI
Same design as the TCP version so the two can be compared directly. The server list shows each joined client's name with IP:port.

## How disconnect is handled
- Normal leave: the client sends `LEAVE|` and closes its socket. The server removes it and broadcasts the new `COUNT|n`.
- Abrupt crash: UDP cannot notice this. The server never receives `LEAVE|`, so the client stays in the list until the server restarts. A real application would add heartbeats and a timeout; this is a known limitation and a good point for the TCP vs UDP comparison.
- Datagrams can be lost or reordered. On a local network this almost never happens, but the code does not recover from it.
- Server shutdown: the server sends `BYE|`; clients show "Server shut down." and leave.
- A client can rejoin at any time by pressing Join again.
