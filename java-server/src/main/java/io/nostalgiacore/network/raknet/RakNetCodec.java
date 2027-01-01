package io.nostalgiacore.network.raknet;

import io.nostalgiacore.util.Binary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Port of src/network/raknet/RakNetCodec.php. */
public final class RakNetCodec {

    private RakNetCodec() {
    }

    public static byte[] encode(RakNetPacket packet) {
        Binary.Writer w = new Binary.Writer();
        w.writeByte(packet.packetId);

        switch (packet.packetId) {
            case RakNetInfo.OPEN_CONNECTION_REPLY_1 -> {
                w.writeBytes(RakNetInfo.MAGIC);
                w.writeLong(packet.serverId);
                w.writeByte(0);
                w.writeShort(packet.mtuSize);
            }
            case RakNetInfo.OPEN_CONNECTION_REPLY_2 -> {
                w.writeBytes(RakNetInfo.MAGIC);
                w.writeLong(packet.serverId);
                w.writeShort(packet.port);
                w.writeShort(packet.mtuSize);
                w.writeByte(0);
            }
            case RakNetInfo.INCOMPATIBLE_PROTOCOL_VERSION -> {
                w.writeByte(RakNetInfo.STRUCTURE);
                w.writeBytes(RakNetInfo.MAGIC);
                w.writeLong(packet.serverId);
            }
            case RakNetInfo.UNCONNECTED_PONG, RakNetInfo.ADVERTISE_SYSTEM -> {
                w.writeLong(packet.pingId);
                w.writeLong(packet.serverId);
                w.writeBytes(RakNetInfo.MAGIC);
                w.writeString(packet.serverType);
            }
            case RakNetInfo.NACK, RakNetInfo.ACK -> {
                List<Integer> packets = new ArrayList<>(packet.packets);
                Collections.sort(packets);
                Binary.Writer payload = new Binary.Writer();
                int records = 0;
                int pointer = 0;
                int max = packets.size();

                while (pointer < max) {
                    boolean single = true;
                    int start = packets.get(pointer);
                    int curr = start;
                    int end = start;
                    for (int i = start + 1; i < max; i++) {
                        int n = packets.get(i);
                        if (n - curr == 1) {
                            curr = end = n;
                            single = false;
                            pointer = i + 1;
                        } else {
                            break;
                        }
                    }
                    pointer++;
                    if (!single) {
                        payload.writeByte(0x00);
                        payload.writeLTriad(start);
                        payload.writeLTriad(end);
                    } else {
                        payload.writeByte(0x01);
                        payload.writeLTriad(start);
                    }
                    records++;
                }
                w.writeShort(records);
                w.writeBytes(payload.toByteArray());
            }
            default -> {
                if (packet.packetId >= 0x80 && packet.packetId <= 0x8F) {
                    w.writeLTriad(packet.seqNumber);
                    for (RakNetDataPacket pk : packet.data) {
                        encodeDataPacket(w, pk);
                    }
                }
            }
        }
        return w.toByteArray();
    }

    private static void encodeDataPacket(Binary.Writer w, RakNetDataPacket pk) {
        w.writeByte((pk.reliability << 5) | (pk.hasSplit ? 0x10 : 0));
        w.writeShort(pk.buffer.length << 3);

        if (pk.reliability == 2 || pk.reliability == 3 || pk.reliability == 4 || pk.reliability == 6 || pk.reliability == 7) {
            w.writeLTriad(pk.messageIndex == null ? 0 : pk.messageIndex);
        }
        if (pk.reliability == 1 || pk.reliability == 3 || pk.reliability == 4 || pk.reliability == 7) {
            w.writeLTriad(pk.orderIndex == null ? 0 : pk.orderIndex);
            w.writeByte(pk.orderChannel == null ? 0 : pk.orderChannel);
        }
        if (pk.hasSplit) {
            w.writeInt(pk.splitCount == null ? 0 : pk.splitCount);
            w.writeShort(pk.splitID == null ? 0 : pk.splitID);
            w.writeInt(pk.splitIndex == null ? 0 : pk.splitIndex);
        }
        w.writeBytes(pk.buffer);
    }
}
