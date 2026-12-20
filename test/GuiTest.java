import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Opens the real server and client windows, drives them like a user would
 * (type, click) and checks what the GUI shows. Usage: java GuiTest tcp|udp
 */
public class GuiTest {
    private static boolean udp;
    private static int passed = 0;
    private static int failed = 0;
    private static volatile boolean dialogSeen = false;

    private interface Cond { boolean ok() throws Exception; }

    // ---------- helpers ----------

    private static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    private static <T> T get(Callable<T> c) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(c.call());
            } catch (Throwable t) {
                error.set(t);
            }
        });
        if (error.get() != null) throw new Exception(error.get());
        return result.get();
    }

    private static void run(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    private static boolean waitFor(Cond c, long millis) throws Exception {
        long end = System.currentTimeMillis() + millis;
        while (System.currentTimeMillis() < end) {
            try {
                if (c.ok()) return true;
            } catch (Exception ignored) { }
            Thread.sleep(100);
        }
        return false;
    }

    private static boolean waitFor(Cond c) throws Exception {
        return waitFor(c, 5000);
    }

    private static <T> T field(Object o, String name, Class<T> type) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return type.cast(f.get(o));
    }

    private static JFrame open(String className) throws Exception {
        return get(() -> {
            JFrame f = (JFrame) Class.forName(className).getConstructor().newInstance();
            f.setVisible(true);
            return f;
        });
    }

    private static void shot(JFrame f, String fileName) throws Exception {
        run(() -> {
            try {
                f.validate();
                BufferedImage img = new BufferedImage(f.getWidth(), f.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                f.paint(g);
                g.dispose();
                new File("out-test", "screenshots").mkdirs();
                ImageIO.write(img, "png", new File(new File("out-test", "screenshots"), fileName));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    // ---------- wrapper around one client window ----------

    private static class Client {
        final JFrame frame;
        final JTextField nameField;
        final JTextField messageField;
        final JButton connectButton;
        final JButton sendButton;
        final JTextArea chatArea;
        final JLabel statusLabel;

        Client() throws Exception {
            frame = open(udp ? "udp.UDPClient" : "tcp.TCPClient");
            nameField = field(frame, "nameField", JTextField.class);
            messageField = field(frame, "messageField", JTextField.class);
            connectButton = field(frame, "connectButton", JButton.class);
            sendButton = field(frame, "sendButton", JButton.class);
            chatArea = field(frame, "chatArea", JTextArea.class);
            statusLabel = field(frame, "statusLabel", JLabel.class);
        }

        void join(String name) throws Exception {
            run(() -> {
                nameField.setText(name);
                connectButton.doClick();
            });
        }

        void toggle() throws Exception { run(connectButton::doClick); }

        void say(String text) throws Exception {
            run(() -> {
                messageField.setText(text);
                sendButton.doClick();
            });
        }

        String chat() throws Exception { return get(chatArea::getText); }
        String status() throws Exception { return get(statusLabel::getText); }
        String buttonText() throws Exception { return get(connectButton::getText); }
        boolean canSend() throws Exception { return get(() -> sendButton.isEnabled() && messageField.isEnabled()); }
        boolean inputEmpty() throws Exception { return get(() -> messageField.getText().isEmpty()); }
    }

    private static boolean allChatsContain(String text, Client... clients) throws Exception {
        return waitFor(() -> {
            for (Client c : clients) if (!c.chat().contains(text)) return false;
            return true;
        });
    }

    private static List<String> serverList(DefaultListModel<?> model) throws Exception {
        return get(() -> {
            List<String> l = new ArrayList<>();
            for (int i = 0; i < model.getSize(); i++) l.add(String.valueOf(model.getElementAt(i)));
            return l;
        });
    }

    private static boolean listHasSize(DefaultListModel<?> model, int n) throws Exception {
        return waitFor(() -> serverList(model).size() == n);
    }

    private static boolean listHas(List<String> list, String namePrefix) {
        for (String s : list) if (s.startsWith(namePrefix + " - ")) return true;
        return false;
    }

    // ---------- the test ----------

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !(args[0].equals("tcp") || args[0].equals("udp"))) {
            System.out.println("Usage: java GuiTest tcp|udp");
            System.exit(2);
        }
        udp = args[0].equals("udp");
        final String shortName = args[0];
        final String connectLabel = udp ? "Join" : "Connect";
        final String leaveLabel = udp ? "Leave" : "Disconnect";
        final String serverGoneText = udp ? "Server shut down." : "Disconnected.";
        final String leftText = udp ? "Left the chat." : "Disconnected.";
        System.out.println("=== " + shortName.toUpperCase() + " GUI test ===");

        // Close any modal error dialog automatically and remember that one appeared
        Thread watcher = new Thread(() -> {
            while (true) {
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog && w.isShowing()) {
                        dialogSeen = true;
                        SwingUtilities.invokeLater(w::dispose);
                    }
                }
                try {
                    Thread.sleep(150);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        watcher.setDaemon(true);
        watcher.start();

        // 1. Server window
        JFrame server = open(udp ? "udp.UDPServer" : "tcp.TCPServer");
        DefaultListModel<?> model = field(server, "clientModel", DefaultListModel.class);
        check("Server window opens with an empty client list", serverList(model).isEmpty());

        // 2. One client alone
        Client alice = new Client();
        alice.join("Alice");
        check("Alice's button changes to " + leaveLabel, waitFor(() -> alice.buttonText().equals(leaveLabel)));
        check("Alone: status says waiting for another client",
                waitFor(() -> alice.status().contains("Waiting for another client")));
        check("Alone: Send button and message box are disabled", !alice.canSend());

        // 3. Two more clients
        Client bob = new Client();
        bob.join("Bob");
        Client carol = new Client();
        carol.join("Carol");
        check("Server list shows 3 clients", listHasSize(model, 3));
        List<String> list = serverList(model);
        check("Server list has Alice, Bob and Carol",
                listHas(list, "Alice") && listHas(list, "Bob") && listHas(list, "Carol"));
        boolean ipOk = true;
        for (String s : list) if (!s.matches(".* - .+:\\d+")) ipOk = false;
        check("Every server list entry shows IP:port  " + list, ipOk);
        check("With 3 clients everyone can send",
                waitFor(() -> alice.canSend() && bob.canSend() && carol.canSend()));
        check("Status shows 3 users online", waitFor(() -> alice.status().contains("3 users online")));

        // 4. Messages
        alice.say("hello everyone");
        check("Alice's message appears on all 3 windows", allChatsContain("Alice: hello everyone", alice, bob, carol));
        check("Alice's message box is cleared after sending", alice.inputEmpty());
        bob.say("hi from Bob");
        check("Bob's message appears on all 3 windows", allChatsContain("Bob: hi from Bob", alice, bob, carol));

        // 5. One client leaves
        carol.toggle();
        check("Server list drops to 2 clients", listHasSize(model, 2));
        check("Carol is gone from the server list", !listHas(serverList(model), "Carol"));
        check("Carol's window shows she left and the button is back to " + connectLabel,
                waitFor(() -> carol.chat().contains(leftText) && carol.buttonText().equals(connectLabel)));
        check("Alice and Bob now see 2 users online",
                waitFor(() -> alice.status().contains("2 users online") && bob.status().contains("2 users online")));
        alice.say("still here");
        check("Alice and Bob keep chatting after Carol left", allChatsContain("Alice: still here", alice, bob));

        // 6. Rejoin
        carol.join("Carol");
        check("Carol rejoins: server list has 3 clients again", listHasSize(model, 3));
        bob.say("welcome back");
        check("Rejoined Carol receives new messages", allChatsContain("Bob: welcome back", carol));

        // 7. Screenshots while everything is on screen
        shot(server, shortName + "-server.png");
        shot(alice.frame, shortName + "-client-alice.png");
        shot(bob.frame, shortName + "-client-bob.png");
        shot(carol.frame, shortName + "-client-carol.png");
        check("Screenshots saved in the screenshots folder", new File(new File("out-test", "screenshots"), shortName + "-server.png").exists());

        // 8. Server shuts down (calls the same stopServer() the window X button calls)
        Method stop = server.getClass().getDeclaredMethod("stopServer");
        stop.setAccessible(true);
        run(() -> {
            try {
                stop.invoke(server);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        check("After server shutdown all clients show: " + serverGoneText,
                waitFor(() -> alice.chat().contains(serverGoneText)
                        && bob.chat().contains(serverGoneText)
                        && carol.chat().contains(serverGoneText), 6000));
        check("After server shutdown the buttons return to " + connectLabel,
                waitFor(() -> alice.buttonText().equals(connectLabel) && bob.buttonText().equals(connectLabel)));

        // 9. Client started while the server is not running
        Client dave = new Client();
        dave.join("Dave");
        if (udp) {
            check("No server: UDP client shows the 'No reply from server' warning",
                    waitFor(() -> dave.chat().contains("No reply from server"), 7000));
        } else {
            check("No server: TCP client shows a 'Could not connect' error dialog",
                    waitFor(() -> dialogSeen, 6000));
            check("No server: TCP button stays on " + connectLabel,
                    waitFor(() -> dave.buttonText().equals(connectLabel)));
        }

        System.out.println("--- " + passed + " passed, " + failed + " failed ---");
        System.exit(failed == 0 ? 0 : 1);
    }
}
