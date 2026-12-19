# TCP vs UDP

| Aspect | TCP | UDP |
|---|---|---|
| **Connection** | Connection-oriented. A three-way handshake (SYN, SYN-ACK, ACK) sets up the connection before data flows, and it is closed explicitly. In Java: `ServerSocket`/`Socket`. | Connectionless. No handshake and no session; each datagram is independent. In Java: `DatagramSocket`/`DatagramPacket`. |
| **Reliability** | Reliable. Sequence numbers, acknowledgments and retransmission guarantee delivery. Data arrives in order and without duplicates. | Unreliable. Datagrams can be lost, duplicated or arrive out of order, and the sender is not told. |
| **Data transmission** | A continuous byte stream with no message boundaries (we use newline-terminated lines to mark them). Includes flow control and congestion control. Higher overhead (20-byte header or more). | Discrete datagrams with preserved boundaries (one `send` = one `receive`). Small 8-byte header, low latency and overhead. Size limited (we use a 1024-byte buffer; the hard maximum is about 64 KB). |
| **Error handling** | Built in: checksum, acknowledgments, timeouts, retransmission. A broken connection raises an `IOException` or `readLine()` returns `null`, so disconnects are detected immediately. | Checksum only (corrupted datagrams are dropped). No retransmission or ordering; the application must handle loss and timeouts itself. A crashed client is not detected. |

## How this shows up in our chat apps
- **Connect/disconnect:** TCP gets it for free (accept, then `null` or an exception on close). In UDP we invented `JOIN|`, `LEAVE|` and `BYE|` messages and keep our own client table.
- **Threads:** the TCP server needs one thread per client; the UDP server needs just one receive thread.
- **Broadcast:** in both cases the server loops over its clients; in UDP it sends one datagram to each address and port.
- **Failure behaviour:** if a TCP client crashes, the server notices and removes it. If a UDP client crashes, it stays in the list.
- **Server not running:** TCP fails immediately with "connection refused". UDP silently sends into the void, so our client has to use a timeout warning.

## Use cases
- **TCP:** web (HTTP/HTTPS), email, file transfer, remote login, databases: anything where correctness matters more than speed.
- **UDP:** DNS lookups, video and voice calls, online games, live streaming, IoT sensors: anything where low latency matters and a lost packet is acceptable.

## Summary
TCP trades speed and overhead for reliability, ordering and automatic connection handling. UDP trades guarantees for simplicity and low latency, and leaves reliability to the application. For a chat application TCP is the natural choice because messages must not be lost or reordered; UDP is workable on a local network but needs extra code for joining, leaving and detecting dead clients.
