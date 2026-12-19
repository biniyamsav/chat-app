package udp;

import common.Config;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class UDPServer extends JFrame {

    // One entry per joined client: who it is and where to send datagrams
    private static class ClientInfo {
        final String name;
        final InetAddress address;
        final int port;

        ClientInfo(String name, InetAddress address, int port) {
            this.name = name;
            this.address = address;
            this.port = port;
        }

        String display() {
            return name + " - " + address.getHostAddress() + ":" + port;
        }
    }

    private final DefaultListModel<String> clientModel = new DefaultListModel<>();
    private final JTextArea logArea = new JTextArea();
    private final Map<String, ClientInfo> clients = new ConcurrentHashMap<>();
    private DatagramSocket socket;

    public UDPServer() {
        super("UDP Chat Server");
        buildGui();
        startServer();
    }

    private void buildGui() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(600, 400);
        setLocationRelativeTo(null);

        JList<String> clientList = new JList<>(clientModel);
        JScrollPane listScroll = new JScrollPane(clientList);
        listScroll.setBorder(BorderFactory.createTitledBorder("Joined clients (name - IP:port)"));
        listScroll.setPreferredSize(new Dimension(230, 0));

        logArea.setEditable(false);
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Server log"));

        add(listScroll, BorderLayout.WEST);
        add(logScroll, BorderLayout.CENTER);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopServer();
                dispose();
                System.exit(0);
            }
        });
    }

    private void startServer() {
        try {
            socket = new DatagramSocket(Config.UDP_PORT);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot start server on UDP port " + Config.UDP_PORT
                    + ":\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
        log("Server started on UDP port " + Config.UDP_PORT);

        Thread receiveThread = new Thread(this::receiveLoop);
        receiveThread.setDaemon(true);
        receiveThread.start();
    }

    private void receiveLoop() {
        byte[] buffer = new byte[Config.BUFFER_SIZE];
        while (!socket.isClosed()) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                String msg = new String(packet.getData(), packet.getOffset(), packet.getLength(),
                        StandardCharsets.UTF_8);
                handle(msg, packet.getAddress(), packet.getPort());
            } catch (IOException e) {
                if (!socket.isClosed()) log("Receive error: " + e.getMessage());
            }
        }
    }

    private void handle(String msg, InetAddress address, int port) {
        String key = address.getHostAddress() + ":" + port;

        if (msg.startsWith("JOIN|")) {
            String requested = msg.substring(5).trim();
            String name = requested.isEmpty() ? "Guest" : requested;
            ClientInfo previous = clients.put(key, new ClientInfo(name, address, port));
            if (previous == null) log(name + " joined from " + key);
            refreshClientList();
            broadcastCount();
        } else if (msg.startsWith("LEAVE|")) {
            ClientInfo removed = clients.remove(key);
            if (removed != null) {
                log(removed.name + " left (" + key + ")");
                refreshClientList();
                broadcastCount();
            }
        } else if (msg.startsWith("MSG|")) {
            ClientInfo sender = clients.get(key);
            if (sender == null) {
                log("Ignored message from client that has not joined: " + key);
                return;
            }
            broadcast(sender.name + ": " + msg.substring(4));
        }
    }

    private void broadcast(String text) {
        log(text);
        for (ClientInfo c : clients.values()) sendTo(c, "MSG|" + text);
    }

    private void broadcastCount() {
        int n = clients.size();
        for (ClientInfo c : clients.values()) sendTo(c, "COUNT|" + n);
    }

    private void sendTo(ClientInfo client, String text) {
        try {
            byte[] data = text.getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(data, data.length, client.address, client.port));
        } catch (IOException e) {
            log("Send error to " + client.display() + ": " + e.getMessage());
        }
    }

    private void stopServer() {
        for (ClientInfo c : clients.values()) sendTo(c, "BYE|");
        if (socket != null) socket.close();
    }

    private void refreshClientList() {
        SwingUtilities.invokeLater(() -> {
            clientModel.clear();
            for (ClientInfo c : clients.values()) clientModel.addElement(c.display());
        });
    }

    private void log(String text) {
        String time = new SimpleDateFormat("HH:mm:ss").format(new Date());
        SwingUtilities.invokeLater(() -> logArea.append("[" + time + "] " + text + "\n"));
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new UDPServer().setVisible(true));
    }
}
