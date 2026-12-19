package tcp;

import common.Config;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class TCPServer extends JFrame {
    private final DefaultListModel<String> clientModel = new DefaultListModel<>();
    private final JTextArea logArea = new JTextArea();
    private final List<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private ServerSocket serverSocket;

    public TCPServer() {
        super("TCP Chat Server");
        buildGui();
        startServer();
    }

    private void buildGui() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(600, 400);
        setLocationRelativeTo(null);

        JList<String> clientList = new JList<>(clientModel);
        JScrollPane listScroll = new JScrollPane(clientList);
        listScroll.setBorder(BorderFactory.createTitledBorder("Connected clients (name - IP:port)"));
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
            serverSocket = new ServerSocket(Config.TCP_PORT);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot start server on port " + Config.TCP_PORT
                    + ":\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
        log("Server started on port " + Config.TCP_PORT);

        Thread acceptThread = new Thread(() -> {
            while (!serverSocket.isClosed()) {
                try {
                    Socket socket = serverSocket.accept();
                    new Thread(new ClientHandler(socket, this)).start();
                } catch (IOException e) {
                    if (!serverSocket.isClosed()) log("Accept error: " + e.getMessage());
                }
            }
        });
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    private void stopServer() {
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) { }
        for (ClientHandler c : clients) c.close();
    }

    // Called by ClientHandler after it receives JOIN
    public void addClient(ClientHandler handler) {
        clients.add(handler);
        log(handler.getName() + " joined from " + handler.getAddress());
        refreshClientList();
        broadcastCount();
    }

    // Called by ClientHandler when its connection ends
    public void removeClient(ClientHandler handler) {
        if (clients.remove(handler)) {
            log(handler.getName() + " left (" + handler.getAddress() + ")");
            refreshClientList();
            broadcastCount();
        }
    }

    public void broadcast(String text) {
        log(text);
        for (ClientHandler c : clients) c.send("MSG|" + text);
    }

    private void broadcastCount() {
        for (ClientHandler c : clients) c.send("COUNT|" + clients.size());
    }

    private void refreshClientList() {
        SwingUtilities.invokeLater(() -> {
            clientModel.clear();
            for (ClientHandler c : clients) {
                clientModel.addElement(c.getName() + " - " + c.getAddress());
            }
        });
    }

    private void log(String text) {
        String time = new SimpleDateFormat("HH:mm:ss").format(new Date());
        SwingUtilities.invokeLater(() -> logArea.append("[" + time + "] " + text + "\n"));
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TCPServer().setVisible(true));
    }
}
