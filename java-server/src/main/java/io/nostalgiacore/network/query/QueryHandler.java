package io.nostalgiacore.network.query;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.network.raknet.RakNetPacket;
import io.nostalgiacore.util.Console;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Map;

/** Port of src/network/query/QueryHandler.php (UT3 / GameSpy query protocol). */
public class QueryHandler {
    private final Server server;
    private final QueryAPI queryApi;
    private final SecureRandom random = new SecureRandom();

    private int lastToken;
    private int token;
    private byte[] longData = new byte[0];
    private double timeout;

    public QueryHandler(Server server) {
        Console.info("Starting GS4 status listener");
        this.server = server;
        this.queryApi = new QueryAPI(server);
        String ip = server.getProperties().get("server-ip", "");
        String addr = ip.isEmpty() ? "0.0.0.0" : ip;
        int port = server.getProperties().getInt("server-port", 19132);
        Console.info("Setting query port to " + port);

        server.schedule(20 * 30, this::regenerateToken, true);
        regenerateToken();
        this.lastToken = this.token;
        regenerateInfo();
        Console.info("Query running on " + addr + ":" + port);
    }

    public QueryAPI getQueryApi() {
        return queryApi;
    }

    /** Port of QueryHandler::regenerateToken(). */
    public void regenerateToken() {
        this.lastToken = this.token;
        byte[] raw = new byte[4];
        random.nextBytes(raw);
        raw[0] = 0; // Utils::readInt("\x00" . Utils::getRandomBytes(3))
        this.token = QueryPacket.readLInt(raw, 0);
    }

    /** Port of QueryHandler::regenerateInfo(). */
    public void regenerateInfo() {
        String plist = "NostalgiaCore " + Server.MAJOR_VERSION;
        if (server.getExtraProperties().getBoolean("query-plugins", false)) {
            java.util.List<Map<String, Object>> plugins = server.getPluginManager().getList();
            if (!plugins.isEmpty()) {
                plist += ":";
                StringBuilder builder = new StringBuilder(plist);
                for (Map<String, Object> plugin : plugins) {
                    builder.append(' ').append(String.valueOf(plugin.get("name")).replace(";", "").replace(":", "").replace(" ", "_"))
                            .append(' ').append(String.valueOf(plugin.get("version")).replace(";", "").replace(":", "").replace(" ", "_"))
                            .append(';');
                }
                plist = builder.substring(0, builder.length() - 1);
            }
        }
        queryApi.updateQueryData("plugins", plist);
        queryApi.updateQueryData("map", server.getLevelManager().getDefault().getName());
        queryApi.updateQueryData("numplayers", server.getClients().size());
        queryApi.updateQueryData("tps", server.debugInfo(false).get("tps"));
        server.dhandle("query.update", null);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (Map.Entry<String, Object> entry : queryApi.getQueryData().entrySet()) {
            write(out, entry.getKey() + "\u0000" + (entry.getValue() == null ? "" : entry.getValue()) + "\u0000");
        }
        write(out, "\u0000\u0001player_\u0000\u0000");
        for (Player player : server.getClients().values()) {
            if (!player.getUsername().isEmpty()) {
                write(out, player.getUsername() + "\u0000");
            }
        }
        write(out, "\u0000");
        this.longData = out.toByteArray();
        this.timeout = System.currentTimeMillis() / 1000.0 + 5;
    }

    private static void write(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.ISO_8859_1);
        out.write(bytes, 0, bytes.length);
    }

    /** Port of QueryHandler::handle(). */
    public void handle(QueryPacket packet) {
        packet.decode();
        switch (packet.packetType) {
            case QueryPacket.HANDSHAKE: {
                QueryPacket reply = new QueryPacket();
                reply.ip = packet.ip;
                reply.port = packet.port;
                reply.packetType = QueryPacket.HANDSHAKE;
                reply.sessionID = packet.sessionID;
                reply.payload = (token + "\u0000").getBytes(StandardCharsets.ISO_8859_1);
                reply.encode();
                send(reply);
                break;
            }
            case QueryPacket.STATISTICS: {
                int received = QueryPacket.readLInt(packet.payload, 0);
                if (received != token && received != lastToken) {
                    break;
                }
                QueryPacket reply = new QueryPacket();
                reply.ip = packet.ip;
                reply.port = packet.port;
                reply.packetType = QueryPacket.STATISTICS;
                reply.sessionID = packet.sessionID;
                if (packet.payload.length == 8) {
                    if (timeout < System.currentTimeMillis() / 1000.0) {
                        regenerateInfo();
                    }
                    reply.payload = longData;
                } else {
                    String shortData = server.getName() + "\u0000"
                            + ((server.getGamemode() & 0x01) == 0 ? "SMP" : "CMP") + "\u0000"
                            + server.getLevelManager().getDefault().getName() + "\u0000"
                            + server.getClients().size() + "\u0000"
                            + server.getMaxClients() + "\u0000";
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    write(out, shortData);
                    byte[] port = QueryPacket.writeLShort(
                            server.getProperties().getInt("server-port", 19132));
                    out.write(port, 0, port.length);
                    write(out, server.getProperties().get("server-ip", "0.0.0.0") + "\u0000");
                    reply.payload = out.toByteArray();
                }
                reply.encode();
                send(reply);
                break;
            }
            default:
                break;
        }
    }

    /** The query protocol writes raw datagrams through the MCPE interface. */
    private void send(QueryPacket packet) {
        RakNetPacket raw = new RakNetPacket(0xfe);
        raw.buffer = packet.buffer;
        raw.ip = packet.ip;
        raw.port = packet.port;
        server.getInterface().writePacket(raw);
    }
}
