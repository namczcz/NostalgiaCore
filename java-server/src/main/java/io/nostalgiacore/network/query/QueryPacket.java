package io.nostalgiacore.network.query;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Port of src/network/query/QueryPacket.php (the UT3 / GameSpy query packet). */
public class QueryPacket {
    public static final int HANDSHAKE = 9;
    public static final int STATISTICS = 0;

    public String ip;
    public int port;
    /** Packet::$buffer already starts with the 0xFE 0xFD query header. */
    public byte[] buffer = {(byte) 0xFE, (byte) 0xFD};

    public int packetType;
    public int sessionID;
    public byte[] payload = new byte[0];

    /** Port of QueryPacket::decode(). */
    public void decode() {
        packetType = buffer.length > 2 ? buffer[2] & 0xFF : 0;
        sessionID = readLInt(buffer, 3);
        payload = buffer.length > 7 ? Arrays.copyOfRange(buffer, 7, buffer.length) : new byte[0];
    }

    /** Port of QueryPacket::encode(): the two header bytes of the request are kept. */
    public void encode() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < 2 && i < buffer.length; i++) {
            out.write(buffer[i]);
        }
        out.write(packetType);
        out.write(sessionID & 0xFF);
        out.write((sessionID >>> 8) & 0xFF);
        out.write((sessionID >>> 16) & 0xFF);
        out.write((sessionID >>> 24) & 0xFF);
        out.write(payload, 0, payload.length);
        buffer = out.toByteArray();
    }

    public static int readLInt(byte[] data, int offset) {
        if (data == null || offset + 4 > data.length) {
            return 0;
        }
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    public static byte[] writeLInt(int value) {
        return new byte[]{(byte) value, (byte) (value >>> 8), (byte) (value >>> 16), (byte) (value >>> 24)};
    }

    /** Port of Utils::writeLShort(). */
    public static byte[] writeLShort(int value) {
        return new byte[]{(byte) value, (byte) (value >>> 8)};
    }

    public static byte[] ascii(String value) {
        return value == null ? new byte[0] : value.getBytes(StandardCharsets.ISO_8859_1);
    }
}
