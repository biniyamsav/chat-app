import common.Config;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public class ProtocolTest {
    private static final String HOST = "127.0.0.1";
    private static boolean udp;
    private static int passed = 0;
    private static int failed = 0;

    private interface Endpoint {
        void send(String text) throws IOException;
        void close();
        BlockingQueue<String> inbox();
    }

    private static class TcpEndpoint implements Endpoint {
        private final Socket socket;
        private final PrintWriter out;
        private final BlockingQueue<String> inbox = new LinkedBlockingQueue<>();

        TcpEndpoint(int port) throws IOException {
            final Socket s = new Socket(HOST, port);
            socket = s;
            out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            Thread t = new Thread(() -> {
                try (BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = in.readLine()) != null) inbox.add(line);
                } catch (IOException ignored) { }
            });
            t.setDaemon(true);
            t.start();
        }

        public void send(String text) { out.println(text); }

        public void close() {
            try { socket.close(); } catch (IOException ignored) { }
        }

        public BlockingQueue<String> inbox() { return inbox; }
    }

    private static class UdpEndpoint implements Endpoint {
        private final DatagramSocket socket;
        private final InetAddress address;
        private final int port;
        private final BlockingQueue<String> inbox = new LinkedBlockingQueue<>();

        UdpEndpoint(int port) throws IOException {
            final DatagramSocket s = new DatagramSocket();
            socket = s;
            address = InetAddress.getByName(HOST);
            this.port = port;
            Thread t = new Thread(() -> {
                byte[] buf = new byte[Config.BUFFER_SIZE];
                while (!s.isClosed()) {
                    try {
                        DatagramPacket p = new DatagramPacket(buf, buf.length);
                        s.receive(p);
                        inbox.add(new String(p.getData(), p.getOffset(), p.getLength(), StandardCharsets.UTF_8));
                    } catch (IOException e) {
                        break;
                    }
                }
            });
            t.setDaemon(true);
            t.start();
        }

        public void send(String text) throws IOException {
            byte[] d = text.getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(d, d.length, address, port));
        }

        public void close() { socket.close(); }

        public BlockingQueue<String> inbox() { return inbox; }
    }

    private static Endpoint open() throws IOException {
        return udp ? new UdpEndpoint(Config.UDP_PORT) : new TcpEndpoint(Config.TCP_PORT);
    }

    // Collect everything that arrives until 700 ms of silence
    private static List<String> drain(Endpoint e) throws InterruptedException {
        List<String> got = new ArrayList<>();
        String s;
        while ((s = e.inbox().poll(700, TimeUnit.MILLISECONDS)) != null) got.add(s);
        return got;
    }

    private static boolean anyContains(List<String> list, String part) {
        for (String s : list) if (s.contains(part)) return true;
        return false;
    }

    private static void leave(Endpoint e) {
        if (udp) {
            try { e.send("LEAVE|"); } catch (IOException ignored) { }
        }
        e.close();
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !(args[0].equals("tcp") || args[0].equals("udp"))) {
            System.out.println("Usage: java ProtocolTest tcp|udp");
            System.exit(2);
        }
        udp = args[0].equals("udp");
        System.out.println("=== " + args[0].toUpperCase() + " protocol test (server must be running) ===");

        Endpoint a = open();
        a.send("JOIN|A");
        check("A joins and receives COUNT|1", drain(a).contains("COUNT|1"));

        Endpoint b = open();
        b.send("JOIN|B");
        List<String> ga = drain(a), gb = drain(b);
        check("B joins; A and B receive COUNT|2", ga.contains("COUNT|2") && gb.contains("COUNT|2"));

        Endpoint c = open();
        c.send("JOIN|C");
        ga = drain(a); gb = drain(b);
        List<String> gc = drain(c);
        check("C joins; A, B and C receive COUNT|3",
                ga.contains("COUNT|3") && gb.contains("COUNT|3") && gc.contains("COUNT|3"));

        Endpoint x = open();
        x.send("MSG|spam");
        ga = drain(a); gb = drain(b); gc = drain(c);
        check("Message from a sender that never joined is ignored",
                !anyContains(ga, "spam") && !anyContains(gb, "spam") && !anyContains(gc, "spam"));
        x.close();

        a.send("MSG|hello");
        ga = drain(a); gb = drain(b); gc = drain(c);
        check("Message from A reaches A, B and C",
                ga.contains("MSG|A: hello") && gb.contains("MSG|A: hello") && gc.contains("MSG|A: hello"));

        leave(c);
        ga = drain(a); gb = drain(b);
        check("C leaves; A and B receive COUNT|2", ga.contains("COUNT|2") && gb.contains("COUNT|2"));

        b.send("MSG|still here");
        ga = drain(a); gb = drain(b);
        check("A and B keep chatting after C left",
                ga.contains("MSG|B: still here") && gb.contains("MSG|B: still here"));

        Endpoint c2 = open();
        c2.send("JOIN|C2");
        ga = drain(a); gb = drain(b);
        List<String> gc2 = drain(c2);
        check("C rejoins; A, B and C2 receive COUNT|3",
                ga.contains("COUNT|3") && gb.contains("COUNT|3") && gc2.contains("COUNT|3"));

        a.send("MSG|welcome back");
        drain(a); drain(b);
        gc2 = drain(c2);
        check("Rejoined client receives new messages", gc2.contains("MSG|A: welcome back"));

        leave(a);
        leave(b);
        leave(c2);

        System.out.println("--- " + passed + " passed, " + failed + " failed ---");
        System.exit(failed == 0 ? 0 : 1);
    }
}
