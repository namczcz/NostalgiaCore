package io.nostalgiacore.network;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;

/** Port of src/network/UDPSocket.php using a non-blocking DatagramChannel. */
public class UdpSocket {
    public record Datagram(byte[] data, String ip, int port) {
    }

    private DatagramChannel channel;
    private boolean connected;
    private final int port;
    /** Reused across reads: a fresh 64 KiB buffer per poll was pure garbage in the idle loop. */
    private final ByteBuffer readBuffer = ByteBuffer.allocate(65535);

    public UdpSocket(String serverIp, int port, boolean listen) throws IOException {
        this.port = port;
        channel = DatagramChannel.open();
        channel.setOption(StandardSocketOptions.SO_BROADCAST, true);
        if (listen) {
            channel.setOption(StandardSocketOptions.SO_REUSEADDR, false);
            channel.bind(new InetSocketAddress(serverIp, port));
            channel.setOption(StandardSocketOptions.SO_SNDBUF, 1024 * 1024 * 8);
            channel.setOption(StandardSocketOptions.SO_RCVBUF, 1024 * 1024);
        }
        channel.configureBlocking(false);
        connected = true;
    }

    public boolean isConnected() {
        return connected;
    }

    public Datagram read() throws IOException {
        if (!connected) {
            return null;
        }
        readBuffer.clear();
        SocketAddress source = channel.receive(readBuffer);
        if (source == null) {
            return null;
        }
        readBuffer.flip();
        byte[] data = new byte[readBuffer.remaining()];
        readBuffer.get(data);
        InetSocketAddress inet = (InetSocketAddress) source;
        return new Datagram(data, inet.getAddress().getHostAddress(), inet.getPort());
    }

    public int write(byte[] data, String dest, int destPort) throws IOException {
        if (!connected) {
            return -1;
        }
        return channel.send(ByteBuffer.wrap(data), new InetSocketAddress(dest, destPort));
    }

    public void close() {
        connected = false;
        try {
            channel.close();
        } catch (IOException ignored) {
        }
    }

    public int getPort() {
        return port;
    }
}
