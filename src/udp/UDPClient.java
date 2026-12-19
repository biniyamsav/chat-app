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

public class UDPClient extends JFrame {
    private static final int MAX_MESSAGE_CHARS = 200; // keeps datagrams well under BUFFER_SIZE

    private final JTextField hostField = new JTextField(Config.DEFAULT_HOST, 9);
    private final JTextField portField = new JTextField(String.valueOf(Config.UDP_PORT), 5);
    private final JTextField nameField = new JTextField("User", 8);
    private final JButton connectButton = new JButton("Join");
    private final JTextArea chatArea = new JTextArea();
    private final JTextField messageField = new JTextField();
    private final JButton sendButton = new JButton("Send");
    private final JLabel statusLabel = new JLabel("Not joined");

    private volatile DatagramSocket socket;
    private volatile InetAddress serverAddress;
    private volatile int serverPort;
    private volatile boolean connected = false;
    private volatile boolean serverReplied = false;
    private volatile int userCount = 0;

    public UDPClient() {
        super("UDP Chat Client");
        buildGui();
    }

    private void buildGui() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(520, 450);
        setLocationRelativeTo(null);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Host:"));
        top.add(hostField);
        top.add(new JLabel("Port:"));
        top.add(portField);
        top.add(new JLabel("Name:"));
        top.add(nameField);
        top.add(connectButton);

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);

        JPanel bottom = new JPanel(new BorderLayout(5, 5));
        bottom.add(messageField, BorderLayout.CENTER);
        bottom.add(sendButton, BorderLayout.EAST);
        bottom.add(statusLabel, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(chatArea), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        connectButton.addActionListener(e -> {
            if (connected) disconnect(); else connect();
        });
        sendButton.addActionListener(e -> sendMessage());
        messageField.addActionListener(e -> sendMessage());

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                disconnect();
                dispose();
                System.exit(0);
            }
        });
        updateUiState();
    }

    private void connect() {
        final String host = hostField.getText().trim();
        final String name = nameField.getText().trim();
        final int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Port must be a number.");
            return;
        }
        if (name.isEmpty() || name.contains("|") || name.length() > 20) {
            JOptionPane.showMessageDialog(this, "Enter a name (max 20 characters, without '|').");
            return;
        }

        connectButton.setEnabled(false);
        statusLabel.setText("Joining...");

        new Thread(() -> {
            try {
                InetAddress address = InetAddress.getByName(host);
                DatagramSocket s = new DatagramSocket(); // any free local port
                socket = s;
                serverAddress = address;
                serverPort = port;
                serverReplied = false;
                connected = true;
                sendRaw("JOIN|" + name);
                SwingUtilities.invokeLater(() -> {
                    append("Sent JOIN to " + host + ":" + port + " (UDP has no connection; waiting for server reply...)");
                    updateUiState();
                    startReplyTimer(s);
                });
                receiveLoop(s);
            } catch (IOException ex) {
                connected = false;
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "Could not join: " + ex.getMessage());
                    updateUiState();
                });
            }
        }).start();
    }

    // UDP gives no delivery confirmation, so warn if the server never answers
    private void startReplyTimer(DatagramSocket s) {
        javax.swing.Timer timer = new javax.swing.Timer(3000, e -> {
            if (socket == s && connected && !serverReplied) {
                append("No reply from server. Is it running and is the host/port correct?");
            }
        });
        timer.setRepeats(false);
        timer.start();
    }

    private void receiveLoop(DatagramSocket s) {
        byte[] buffer = new byte[Config.BUFFER_SIZE];
        while (!s.isClosed()) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                s.receive(packet);
                String line = new String(packet.getData(), packet.getOffset(), packet.getLength(),
                        StandardCharsets.UTF_8);
                if (line.startsWith("MSG|")) {
                    final String text = line.substring(4);
                    SwingUtilities.invokeLater(() -> append(text));
                } else if (line.startsWith("COUNT|")) {
                    serverReplied = true;
                    try {
                        userCount = Integer.parseInt(line.substring(6));
                    } catch (NumberFormatException ignored) { }
                    SwingUtilities.invokeLater(this::updateUiState);
                } else if (line.startsWith("BYE|")) {
                    SwingUtilities.invokeLater(() -> append("Server shut down."));
                    s.close();
                }
            } catch (IOException e) {
                break; // socket closed
            }
        }
        // Only react if this is still the active socket (not an old one after rejoin)
        SwingUtilities.invokeLater(() -> {
            if (socket == s) handleDisconnected();
        });
    }

    private void sendRaw(String text) throws IOException {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        socket.send(new DatagramPacket(data, data.length, serverAddress, serverPort));
    }

    private void sendMessage() {
        String text = messageField.getText().trim();
        if (!connected || userCount < 2 || text.isEmpty()) return;
        if (text.length() > MAX_MESSAGE_CHARS) text = text.substring(0, MAX_MESSAGE_CHARS);
        try {
            sendRaw("MSG|" + text);
            messageField.setText("");
        } catch (IOException e) {
            append("Send failed: " + e.getMessage());
        }
    }

    private void disconnect() {
        if (connected) {
            try {
                sendRaw("LEAVE|");
            } catch (IOException ignored) { }
        }
        if (socket != null) socket.close();
        handleDisconnected();
    }

    private void handleDisconnected() {
        if (!connected) {
            updateUiState();
            return;
        }
        connected = false;
        userCount = 0;
        append("Left the chat.");
        updateUiState();
    }

    private void updateUiState() {
        connectButton.setEnabled(true);
        connectButton.setText(connected ? "Leave" : "Join");
        hostField.setEnabled(!connected);
        portField.setEnabled(!connected);
        nameField.setEnabled(!connected);

        boolean canSend = connected && userCount >= 2;
        sendButton.setEnabled(canSend);
        messageField.setEnabled(canSend);

        if (!connected) statusLabel.setText("Not joined");
        else if (userCount < 2) statusLabel.setText("Joined. Waiting for another client to join...");
        else statusLabel.setText("Joined. " + userCount + " users online");
    }

    private void append(String text) {
        chatArea.append(text + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new UDPClient().setVisible(true));
    }
}
