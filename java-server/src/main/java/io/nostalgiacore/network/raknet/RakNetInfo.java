package io.nostalgiacore.network.raknet;

/** Port of src/network/raknet/RakNetInfo.php. */
public final class RakNetInfo {
    public static final int STRUCTURE = 5;
    public static final byte[] MAGIC = {
            0x00, (byte) 0xFF, (byte) 0xFF, 0x00, (byte) 0xFE, (byte) 0xFE, (byte) 0xFE, (byte) 0xFE,
            (byte) 0xFD, (byte) 0xFD, (byte) 0xFD, (byte) 0xFD, 0x12, 0x34, 0x56, 0x78
    };

    public static final int UNCONNECTED_PING = 0x01;
    public static final int UNCONNECTED_PING_OPEN_CONNECTIONS = 0x02;
    public static final int OPEN_CONNECTION_REQUEST_1 = 0x05;
    public static final int OPEN_CONNECTION_REPLY_1 = 0x06;
    public static final int OPEN_CONNECTION_REQUEST_2 = 0x07;
    public static final int OPEN_CONNECTION_REPLY_2 = 0x08;
    public static final int INCOMPATIBLE_PROTOCOL_VERSION = 0x1A;
    public static final int UNCONNECTED_PONG = 0x1C;
    public static final int ADVERTISE_SYSTEM = 0x1D;

    public static final int DATA_PACKET_0 = 0x80;

    public static final int NACK = 0xA0;
    public static final int ACK = 0xC0;

    private RakNetInfo() {
    }

    public static boolean isValid(int pid) {
        return (pid >= 0x01 && pid <= 0x08)
                || pid == INCOMPATIBLE_PROTOCOL_VERSION
                || pid == UNCONNECTED_PONG
                || pid == ADVERTISE_SYSTEM
                || (pid >= 0x80 && pid <= 0x8F)
                || pid == NACK
                || pid == ACK;
    }
}
