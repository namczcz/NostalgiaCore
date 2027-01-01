package io.nostalgiacore.network;

import io.nostalgiacore.Server;
import io.nostalgiacore.util.Console;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Port of src/network/RCON.php: an implementation of the Source RCON protocol
 * (https://developer.valvesoftware.com/wiki/Source_RCON_Protocol).
 *
 * <p>The original runs the socket handling on worker threads and executes commands on
 * the server thread through {@code schedule(2, [$this, "check"])}; the same split is
 * kept here with a pending-command queue drained by {@link #check()}.</p>
 */
public class RconServer {
    private static final class Pending {
        final String cmd;
        String response = "";
        final CountDownLatch done = new CountDownLatch(1);

        Pending(String cmd) {
            this.cmd = cmd;
        }
    }

    private final Server server;
    private final String password;
    private final int threads;
    private final int clientsPerThread;
    private final BlockingQueue<Pending> queue = new LinkedBlockingQueue<>();
    private final List<Socket> clients = new ArrayList<>();
    private final List<Thread> workers = new ArrayList<>();

    private ServerSocket socket;
    private volatile boolean running = true;

    public RconServer(Server server, String password, int port, String host, int threads, int clientsPerThread) {
        this.server = server;
        this.password = password == null ? "" : password;
        this.threads = Math.max(1, threads);
        this.clientsPerThread = Math.max(1, clientsPerThread);
        Console.info("Starting remote control listener");
        if (this.password.isEmpty()) {
            Console.error("RCON can't be started: Empty password");
            return;
        }
        try {
            this.socket = new ServerSocket();
            this.socket.bind(new InetSocketAddress(host, port));
        } catch (IOException e) {
            Console.error("RCON can't be started: " + e.getMessage());
            this.socket = null;
            return;
        }
        Console.info("RCON running on " + host + ":" + this.socket.getLocalPort());
        server.schedule(2, this::check, true);

        Thread acceptor = new Thread(this::acceptLoop, "rcon-acceptor");
        acceptor.setDaemon(true);
        acceptor.start();
        workers.add(acceptor);
    }

    /** The bound port (useful when the server was started on port 0). */
    public int getPort() {
        return socket == null ? -1 : socket.getLocalPort();
    }

    /** Port of RCON::check(): runs the pending commands on the server thread. */
    public void check() {
        Pending pending;
        while ((pending = queue.poll()) != null) {
            String response = server.getConsole().run(pending.cmd, "rcon", null);
            pending.response = response == null ? "" : response;
            pending.done.countDown();
        }
    }

    public void stop() {
        running = false;
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        synchronized (clients) {
            for (Socket client : new ArrayList<>(clients)) {
                try {
                    client.close();
                } catch (IOException ignored) {
                }
            }
            clients.clear();
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket client = socket.accept();
                synchronized (clients) {
                    if (clients.size() >= clientsPerThread * threads) {
                        client.close();
                        continue;
                    }
                    clients.add(client);
                }
                Thread worker = new Thread(() -> handleClient(client), "rcon-client");
                worker.setDaemon(true);
                worker.start();
            } catch (IOException e) {
                if (running) {
                    Console.error("RCON accept failed: " + e.getMessage());
                }
                return;
            }
        }
    }

    /** Port of RCONInstance::run() for a single client. */
    private void handleClient(Socket client) {
        String address = client.getInetAddress().getHostAddress();
        int port = client.getPort();
        boolean authenticated = false;
        try {
            client.setSoTimeout(5000);
            client.setKeepAlive(true);
            DataInputStream in = new DataInputStream(client.getInputStream());
            OutputStream out = client.getOutputStream();
            while (running && !client.isClosed()) {
                byte[] head;
                try {
                    head = readFully(in, 4);
                } catch (SocketTimeoutException e) {
                    if (!authenticated) {
                        break; // unauthenticated clients time out after 5s
                    }
                    continue;
                }
                if (head == null) {
                    break;
                }
                int size = readLInt(head, 0);
                if (size < 10 || size > 65535) {
                    break;
                }
                // The length covers requestID + packetType + payload + two null bytes.
                byte[] body = readFully(in, size);
                if (body == null) {
                    break;
                }
                int requestID = readLInt(body, 0);
                int packetType = readLInt(body, 4);
                String payload = new String(body, 8, size - 10, StandardCharsets.ISO_8859_1).trim();

                if (packetType == 3) { // Login
                    if (authenticated) {
                        break;
                    }
                    if (payload.equals(password)) {
                        Console.info("Successful Rcon connection from: /" + address + ":" + port);
                        writePacket(out, requestID, 2, "");
                        authenticated = true;
                    } else {
                        writePacket(out, -1, 2, "");
                        Console.info("Unsuccessful connection from: /" + address + ":" + port + " (wrong password)");
                        break;
                    }
                } else if (packetType == 2) { // Command
                    if (!authenticated) {
                        break;
                    }
                    if (!payload.isEmpty()) {
                        Pending pending = new Pending(payload.replaceFirst("^\\s+", ""));
                        queue.offer(pending);
                        try {
                            pending.done.await();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                        String response = pending.response.trim().replace("\n", "\r\n");
                        writePacket(out, requestID, 0, response);
                    }
                }
            }
        } catch (IOException ignored) {
        } finally {
            synchronized (clients) {
                clients.remove(client);
            }
            disconnectClient(client, address, port);
        }
    }

    /** Port of RCONInstance::disconnectClient(). */
    private void disconnectClient(Socket client, String address, int port) {
        try {
            client.close();
        } catch (IOException ignored) {
        }
        Console.info("Disconnected client: /" + address + ":" + port);
    }

    /** Port of RCONInstance::readPacket()/writePacket(). */
    private static byte[] readFully(DataInputStream in, int length) throws IOException {
        byte[] data = new byte[length];
        int offset = 0;
        while (offset < length) {
            int read = in.read(data, offset, length - offset);
            if (read < 0) {
                return null;
            }
            offset += read;
        }
        return data;
    }

    private static void writePacket(OutputStream out, int requestID, int packetType, String payload)
            throws IOException {
        byte[] text = payload.getBytes(StandardCharsets.ISO_8859_1);
        byte[] body = new byte[4 + 4 + text.length + 2];
        byte[] id = writeLInt(requestID);
        byte[] type = writeLInt(packetType);
        System.arraycopy(id, 0, body, 0, 4);
        System.arraycopy(type, 0, body, 4, 4);
        System.arraycopy(text, 0, body, 8, text.length);
        byte[] header = writeLInt(body.length);
        out.write(header);
        out.write(body);
        out.flush();
    }

    private static int readLInt(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    private static byte[] writeLInt(int value) {
        return new byte[]{(byte) value, (byte) (value >>> 8), (byte) (value >>> 16), (byte) (value >>> 24)};
    }
}
