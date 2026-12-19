# Demo Script

## Before starting
1. Run `scripts\compile.bat`.
2. Have 3 terminal windows ready for clients and 1 for the server.

## Part 1: TCP
1. Run `scripts\run-tcp-server.bat`. Point out the server window (client list and log).
2. Run `scripts\run-tcp-client.bat` three times. Join as Alice, Bob and Carol.
3. Show the server list with names and IP:port.
4. With only Alice connected, point out that Send is disabled and the status says "Waiting for another client".
5. Alice sends a message; show that it appears on all three clients.
6. Bob sends a message; show that it appears on all three.
7. Close Carol. Show the server list updating and that Alice and Bob can still chat.
8. Reconnect Carol; show she receives new messages.
9. Explain the code: accept thread, `ClientHandler` per client, receive thread in the client, `invokeLater`.

## Part 2: UDP
1. Run `scripts\run-udp-server.bat`.
2. Run `scripts\run-udp-client.bat` three times. Join as Alice, Bob and Carol.
3. Repeat the same checks as the TCP part (list with IPs, messages to all, leave and rejoin).
4. Explain the code: JOIN/LEAVE messages, client table keyed by IP:port, one receive thread, broadcast loop.
5. Show the limitation: a client that is killed (not closed) stays in the server list.

## Part 3: Comparison
Walk through `docs/tcp-vs-udp-comparison.md`: connection, reliability, data transmission, error handling, with examples from the two apps.
