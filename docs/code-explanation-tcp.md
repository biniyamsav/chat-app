# TCP Chat: Code Explanation

## Overview
The TCP chat has one server and many clients. TCP is connection-oriented: a client first opens a connection to the server (three-way handshake), and then both sides exchange a reliable, ordered stream of bytes. Our messages are simple text lines using a small protocol:

- Client to server: `JOIN|name` (first line after connecting), then `MSG|text`
- Server to client: `MSG|name: text` (a chat message) and `COUNT|n` (how many clients are connected)

Every line ends with a newline, so `readLine()` gives us one complete message at a time.

## Class-by-class explanation

### Config (common)
Holds constants shared by all programs: `TCP_PORT = 5000`, `UDP_PORT = 5001`, `BUFFER_SIZE = 1024`, `DEFAULT_HOST = "localhost"`.

### TCPServer
- Extends `JFrame`; shows a list of connected clients (name - IP:port) and a log of events.
- Creates a `ServerSocket` on port 5000.
- An **accept thread** loops on `serverSocket.accept()`. For every new connection it creates a `ClientHandler` and starts it in its own thread.
- Keeps all joined clients in a `CopyOnWriteArrayList<ClientHandler>`.
- `broadcast(text)` sends `MSG|text` to every client; `broadcastCount()` sends `COUNT|n` to every client.

### ClientHandler
- One instance and one thread per connected client.
- `run()` reads the first line, which must be `JOIN|name`, then registers the client with the server.
- Then it loops on `readLine()`; each `MSG|text` line is passed to `server.broadcast(name + ": " + text)`.
- When `readLine()` returns `null` (client closed) or throws an exception, the `finally` block removes the client from the server and closes the socket.
- `getAddress()` returns the client's IP and port, which the server displays.

### TCPClient
- Extends `JFrame`; has fields for host, port and name, a Connect/Disconnect button, a chat area, a message box and a Send button.
- `connect()` opens a `Socket`, sends `JOIN|name`, and starts the receive loop. It runs on a background thread so the window never freezes.
- `receiveLoop()` reads lines from the server: `MSG|` lines are shown in the chat area, `COUNT|` lines update the number of online users.
- `sendMessage()` sends `MSG|text`. It does nothing unless at least 2 users are connected (assignment rule: a client can send only if other clients are connected). The Send button and text box are also disabled in that case.

## Key methods
| Method | Purpose |
|---|---|
| `ServerSocket.accept()` | Blocks until a client connects; returns a `Socket` for that client |
| `new Socket(host, port)` | Client side: opens the TCP connection |
| `BufferedReader.readLine()` | Reads one text line; returns `null` when the other side closed |
| `PrintWriter.println()` | Sends one line (auto-flush is enabled) |
| `SwingUtilities.invokeLater()` | Runs GUI updates on the Swing thread |

## Threading
- **Server:** 1 accept thread + 1 thread per client. This lets the server wait for new clients and read from all existing clients at the same time. The GUI runs on the Swing event thread.
- **Client:** the Swing thread handles the GUI; one background thread connects and then loops on reading from the socket. Without it, `readLine()` would block and freeze the window.
- `CopyOnWriteArrayList` is safe to loop over while other threads add or remove clients.
- `ClientHandler.send()` is `synchronized` so two broadcasts cannot interleave their output.

## GUI
Built with Java Swing. Network threads never touch GUI components directly; they call `SwingUtilities.invokeLater(...)`, because Swing is not thread-safe. The server GUI shows the connected clients with their IP:port in a `JList`. The client GUI has top controls (host, port, name, connect), a chat area, and a bottom bar (message, Send, status).

## How disconnect is handled
- Normal disconnect: the client closes its socket (button or window close). The server's `readLine()` returns `null`, the handler's `finally` runs `removeClient`, the server updates its list and broadcasts the new `COUNT|n` to the remaining clients.
- Abrupt disconnect (crash, network loss): `readLine()` throws an `IOException`, which leads to the same cleanup.
- Other clients are unaffected because each client has its own thread and socket.
- Server shutdown: the server closes all sockets; each client's `readLine()` returns `null` and the client shows "Disconnected."
- A client can reconnect at any time by pressing Connect again.
