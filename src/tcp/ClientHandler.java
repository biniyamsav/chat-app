package tcp;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final TCPServer server;
    private volatile PrintWriter out;
    private volatile String name = "Guest";

    public ClientHandler(Socket socket, TCPServer server) {
        this.socket = socket;
        this.server = server;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }

    public synchronized void send(String message) {
        PrintWriter w = out;
        if (w != null) w.println(message);
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            String line = in.readLine();
            if (line == null || !line.startsWith("JOIN|")) return;
            String requested = line.substring(5).trim();
            if (!requested.isEmpty()) name = requested;
            server.addClient(this);

            while ((line = in.readLine()) != null) {
                if (line.startsWith("MSG|")) {
                    server.broadcast(name + ": " + line.substring(4));
                }
            }
        } catch (IOException e) {
            // connection dropped; cleanup happens in finally
        } finally {
            server.removeClient(this);
            close();
        }
    }

    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) { }
    }
}
