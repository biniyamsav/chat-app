# Test Plan

Mark a box only when you actually verified it. Items marked (auto) are covered by `test/ProtocolTest.java`; items marked (GUI) must be checked by a person looking at the windows.

## TCP
- [x] 3 clients connect (auto)
- [x] A message from one client appears on all clients (auto)
- [x] One client disconnects without affecting the others (auto)
- [x] A disconnected client can rejoin (auto)
- [ ] Server window lists every client with its IP:port (GUI)
- [ ] Send button is disabled when the client is alone (GUI)
- [ ] Closing the server window closes the server cleanly and clients show "Disconnected." (GUI)

## UDP
- [x] 3 clients join (auto)
- [x] A message from one client appears on all clients (auto)
- [x] One client leaves without affecting the others (auto)
- [x] A client can rejoin (auto)
- [ ] Server window lists every client with its IP:port (GUI)
- [ ] Send button is disabled when the client is alone (GUI)
- [ ] Closing the server window sends BYE and clients show "Server shut down." (GUI)

## Extra checks (GUI)
- [ ] Two different computers on the same network work with the server's real IP
- [ ] Starting a client with the server stopped shows an error (TCP) or the "No reply" warning (UDP)
