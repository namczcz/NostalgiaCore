package io.nostalgiacore.network;

import io.nostalgiacore.Server;
import io.nostalgiacore.event.BaseEvent;
import io.nostalgiacore.event.EventHandler;
import io.nostalgiacore.event.server.PacketReceiveEvent;
import io.nostalgiacore.event.server.PacketSendEvent;
import io.nostalgiacore.network.raknet.RakNetCodec;
import io.nostalgiacore.network.raknet.RakNetInfo;
import io.nostalgiacore.network.raknet.RakNetPacket;
import io.nostalgiacore.network.raknet.RakNetParser;
import io.nostalgiacore.util.Console;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/network/MinecraftInterface.php. */
public class MinecraftInterface {
    private final UdpSocket socket;
    private Server server;
    public final double[] bandwidth = new double[]{0, 0, System.currentTimeMillis() / 1000.0};

    public MinecraftInterface(String broadcastIp, int port, String serverIp) throws IOException {
        socket = new UdpSocket(serverIp, port, true);
        if (!socket.isConnected()) {
            throw new IOException("Couldn't bind to " + serverIp + ":" + port);
        }
    }

    public void setServer(Server server) {
        this.server = server;
    }

    public RakNetPacket readPacket() {
        try {
            UdpSocket.Datagram datagram = socket.read();
            if (datagram == null) {
                return null;
            }
            bandwidth[0] += datagram.data().length;
            if (server != null && server.hasListeners("mcinterface.read")) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("buffer", datagram.data());
                data.put("source", datagram.ip());
                data.put("port", datagram.port());
                server.dhandle("mcinterface.read", data);
            }
            return parsePacket(datagram.data(), datagram.ip(), datagram.port());
        } catch (IOException e) {
            Console.error("UDP read failed: " + e.getMessage());
            return null;
        } catch (RuntimeException e) {
            // Truncated / malformed datagrams must not kill the main loop.
            Console.error("Dropped malformed datagram: " + e);
            return null;
        }
    }

    private RakNetPacket parsePacket(byte[] buffer, String source, int port) {
        if (buffer.length == 0) {
            return null;
        }
        int pid = buffer[0] & 0xFF;
        if (RakNetInfo.isValid(pid)) {
            RakNetParser parser = new RakNetParser(buffer);
            if (parser.packet != null) {
                parser.packet.ip = source;
                parser.packet.port = port;
                if (BaseEvent.hasHandlers(PacketReceiveEvent.class)
                        && EventHandler.callEvent(new PacketReceiveEvent(parser.packet)) == BaseEvent.DENY) {
                    return null;
                }
                return parser.packet;
            }
            return null;
        }
        if (pid == 0xfe && buffer.length > 1 && (buffer[1] & 0xFF) == 0xfd
                && server != null && server.getQueryHandler() != null) {
            // Port of MinecraftInterface::parsePacket(): 0xFE 0xFD query packets are handed to
            // the query handler and removed from the MCPE packet queue.
            io.nostalgiacore.network.query.QueryPacket packet = new io.nostalgiacore.network.query.QueryPacket();
            packet.ip = source;
            packet.port = port;
            packet.buffer = buffer;
            if (BaseEvent.hasHandlers(PacketReceiveEvent.class)) {
                RakNetPacket raw = new RakNetPacket(pid);
                raw.ip = source;
                raw.port = port;
                raw.buffer = buffer;
                if (EventHandler.callEvent(new PacketReceiveEvent(raw)) == BaseEvent.DENY) {
                    return null;
                }
            }
            server.getQueryHandler().handle(packet);
            return null;
        }
        // The original still fires PacketReceiveEvent for every other protocol and drops the
        // data before reaching the RakNet handler.
        if (BaseEvent.hasHandlers(PacketReceiveEvent.class)) {
            RakNetPacket raw = new RakNetPacket(pid);
            raw.ip = source;
            raw.port = port;
            raw.buffer = buffer;
            EventHandler.callEvent(new PacketReceiveEvent(raw));
        }
        return null;
    }

    public int writePacket(RakNetPacket packet) {
        if (BaseEvent.hasHandlers(PacketSendEvent.class)
                && EventHandler.callEvent(new PacketSendEvent(packet)) == BaseEvent.DENY) {
            return 0;
        }
        try {
            if (packet.buffer == null) {
                packet.buffer = RakNetCodec.encode(packet);
            }
            int written = socket.write(packet.buffer, packet.ip, packet.port);
            bandwidth[1] += Math.max(0, written);
            return written;
        } catch (IOException e) {
            Console.error("UDP write failed: " + e.getMessage());
            return -1;
        }
    }

    public void close() {
        socket.close();
    }
}
