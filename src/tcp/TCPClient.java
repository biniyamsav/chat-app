package tcp;

import common.Config;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class TCPClient extends JFrame {
    private final JTextField hostField = new JTextField(Config.DEFAULT_HOST, 9);
    private final JTextField portField = new JTextField(String.valueOf(Config.TCP_PORT), 5);
    private final JTextField nameField = new JTextField("User", 8);
    private final JButton connectButton = new JButton("Connect");
    private final JTextArea chatArea = new JTextArea();
    private final JTextField messageField = new JTextField();
    private final JButton sendButton = new JButton("Send");
    private final JLabel statusLabel = new JLabel("Not connected");

    private volatile Socket socket;
    private volatile PrintWriter out;
    private volatile boolean connected = false;
    private volatile int userCount = 0;

    public TCPClient() {
        super("TCP Chat Client");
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
        statusLabel.setText("Connecting...");

        // Connect off the GUI thread so the window never freezes
        new Thread(() -> {
            try {
                Socket s = new Socket(host, port);
                PrintWriter w = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
                socket = s;
                out = w;
                w.println("JOIN|" + name);
                connected = true;
                SwingUtilities.invokeLater(() -> {
                    append("Connected to " + host + ":" + port);
                    updateUiState();
                });
                receiveLoop(s);
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "Could not connect: " + ex.getMessage());
                    updateUiState();
                });
            }
        }).start();
    }

    private void receiveLoop(Socket s) {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("MSG|")) {
                    final String text = line.substring(4);
                    SwingUtilities.invokeLater(() -> append(text));
                } else if (line.startsWith("COUNT|")) {
                    try {
                        userCount = Integer.parseInt(line.substring(6));
                    } catch (NumberFormatException ignored) { }
                    SwingUtilities.invokeLater(this::updateUiState);
                }
            }
        } catch (IOException ignored) {
            // socket closed or server gone
        }
        // Only react if this is still the active socket (not an old one after reconnect)
        SwingUtilities.invokeLater(() -> {
            if (socket == s) handleDisconnected();
        });
    }

    private void sendMessage() {
        String text = messageField.getText().trim();
        if (!connected || userCount < 2 || text.isEmpty()) return;
        out.println("MSG|" + text);
        messageField.setText("");
    }

    private void disconnect() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) { }
        handleDisconnected();
    }

    private void handleDisconnected() {
        if (!connected) {
            updateUiState();
            return;
        }
        connected = false;
        userCount = 0;
        append("Disconnected.");
        updateUiState();
    }

    private void updateUiState() {
        connectButton.setEnabled(true);
        connectButton.setText(connected ? "Disconnect" : "Connect");
        hostField.setEnabled(!connected);
        portField.setEnabled(!connected);
        nameField.setEnabled(!connected);

        boolean canSend = connected && userCount >= 2;
        sendButton.setEnabled(canSend);
        messageField.setEnabled(canSend);

        if (!connected) statusLabel.setText("Not connected");
        else if (userCount < 2) statusLabel.setText("Connected. Waiting for another client to join...");
        else statusLabel.setText("Connected. " + userCount + " users online");
    }

    private void append(String text) {
        chatArea.append(text + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TCPClient().setVisible(true));
    }
}
