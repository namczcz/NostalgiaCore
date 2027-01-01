package io.nostalgiacore.network.raknet;

import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.Binary;

/** Port of src/network/raknet/RakNetParser.php. */
public class RakNetParser {
    public RakNetPacket packet;

    public RakNetParser(byte[] buffer) {
        if (buffer == null || buffer.length == 0) {
            packet = null;
            return;
        }
        parse(buffer);
    }

    private void parse(byte[] buffer) {
        Binary.Reader r = new Binary.Reader(buffer);
        int pid = r.getByte();
        RakNetPacket p = new RakNetPacket(pid);
        p.buffer = buffer;
        packet = p;

        switch (pid) {
            case RakNetInfo.UNCONNECTED_PING, RakNetInfo.UNCONNECTED_PING_OPEN_CONNECTIONS -> {
                p.pingId = r.getLong();
                r.skip(16);
            }
            case RakNetInfo.OPEN_CONNECTION_REQUEST_1 -> {
                r.skip(16);
                p.structure = r.getByte();
                p.mtuSize = r.remaining();
            }
            case RakNetInfo.OPEN_CONNECTION_REQUEST_2 -> {
                r.skip(16);
                p.security = new String(r.getBytes(5), java.nio.charset.StandardCharsets.ISO_8859_1);
                p.port = r.getShort();
                p.mtuSize = r.getShort();
                p.clientId = r.getLong();
            }
            case RakNetInfo.NACK, RakNetInfo.ACK -> {
                int count = r.getShort();
                for (int i = 0; i < count && !r.eof(); i++) {
                    if (r.getByte() == 0) {
                        int start = r.getLTriad();
                        int end = r.getLTriad();
                        if (end - start > 4096) {
                            end = start + 4096;
                        }
                        for (int c = start; c <= end; c++) {
                            p.packets.add(c);
                        }
                    } else {
                        p.packets.add(r.getLTriad());
                    }
                }
            }
            default -> {
                if (pid >= 0x80 && pid <= 0x8F) {
                    p.seqNumber = r.getLTriad();
                    while (!r.eof()) {
                        RakNetDataPacket dp = parseDataPacket(r);
                        if (dp == null) {
                            break;
                        }
                        p.data.add(dp);
                    }
                } else {
                    packet = null;
                }
            }
        }
    }

    private RakNetDataPacket parseDataPacket(Binary.Reader r) {
        int packetFlags = r.getByte();
        int reliability = (packetFlags & 0xE0) >> 5;
        boolean hasSplit = (packetFlags & 0x10) > 0;
        int length = (int) Math.ceil(r.getShort() / 8.0);

        int messageIndex = -1;
        if (reliability == 2 || reliability == 3 || reliability == 4 || reliability == 6 || reliability == 7) {
            messageIndex = r.getLTriad();
        }

        int orderIndex = -1;
        int orderChannel = -1;
        if (reliability == 1 || reliability == 3 || reliability == 4 || reliability == 7) {
            orderIndex = r.getLTriad();
            orderChannel = r.getByte();
        }

        int splitCount = -1;
        int splitID = -1;
        int splitIndex = -1;
        if (hasSplit) {
            splitCount = r.getInt();
            splitID = r.getShort();
            splitIndex = r.getInt();
        }

        if (length <= 0 || orderChannel >= 32 || (hasSplit && splitIndex >= splitCount)) {
            return null;
        }

        int pid = r.getByte();
        byte[] payload = r.getBytes(length - 1);
        if (payload.length < length - 1) {
            return null;
        }

        RakNetDataPacket data = createPacket(pid);
        data.reliability = reliability;
        data.hasSplit = hasSplit;
        data.messageIndex = messageIndex == -1 ? null : messageIndex;
        data.orderIndex = orderIndex == -1 ? null : orderIndex;
        data.orderChannel = orderChannel == -1 ? null : orderChannel;
        data.splitCount = splitCount == -1 ? null : splitCount;
        data.splitID = splitID == -1 ? null : splitID;
        data.splitIndex = splitIndex == -1 ? null : splitIndex;
        data.setBuffer(payload);
        return data;
    }

    private RakNetDataPacket createPacket(int pid) {
        return switch (pid) {
            case 0x00 -> new Packets.PingPacket();
            case 0x03 -> new Packets.PongPacket();
            case 0x09 -> new Packets.ClientConnectPacket();
            case 0x10 -> new Packets.ServerHandshakePacket();
            case 0x13 -> new Packets.ClientHandshakePacket();
            case 0x15 -> new Packets.DisconnectPacket();
            case 0x82 -> new Packets.LoginPacket();
            case 0x83 -> new Packets.LoginStatusPacket();
            case 0x84 -> new Packets.ReadyPacket();
            case 0x85 -> new Packets.MessagePacket();
            case 0x86 -> new Packets.SetTimePacket();
            case 0x87 -> new Packets.StartGamePacket();
            case 0x88 -> new Packets.AddMobPacket();
            case 0x89 -> new Packets.AddPlayerPacket();
            case 0x8A -> new Packets.RemovePlayerPacket();
            case 0x8C -> new Packets.AddEntityPacket();
            case 0x8D -> new Packets.RemoveEntityPacket();
            case 0x8E -> new Packets.AddItemEntityPacket();
            case 0x8F -> new Packets.TakeItemEntityPacket();
            case 0x90 -> new Packets.MoveEntityPacket();
            case 0x93 -> new Packets.MoveEntityPacketPosRot();
            case 0x94 -> new Packets.RotateHeadPacket();
            case 0x95 -> new Packets.MovePlayerPacket();
            case 0x97 -> new Packets.RemoveBlockPacket();
            case 0x98 -> new Packets.UpdateBlockPacket();
            case 0x99 -> new Packets.AddPaintingPacket();
            case 0x9A -> new Packets.ExplodePacket();
            case 0x9B -> new Packets.LevelEventPacket();
            case 0x9C -> new Packets.TileEventPacket();
            case 0x9D -> new Packets.EntityEventPacket();
            case 0x9E -> new Packets.RequestChunkPacket();
            case 0x9F -> new Packets.ChunkDataPacket();
            case 0xA0 -> new Packets.PlayerEquipmentPacket();
            case 0xA1 -> new Packets.PlayerArmorEquipmentPacket();
            case 0xA2 -> new Packets.InteractPacket();
            case 0xA3 -> new Packets.UseItemPacket();
            case 0xA4 -> new Packets.PlayerActionPacket();
            case 0xA6 -> new Packets.HurtArmorPacket();
            case 0xA7 -> new Packets.SetEntityDataPacket();
            case 0xA8 -> new Packets.SetEntityMotionPacket();
            case 0xA9 -> new Packets.SetEntityLinkPacket();
            case 0xAA -> new Packets.SetHealthPacket();
            case 0xAB -> new Packets.SetSpawnPositionPacket();
            case 0xAC -> new Packets.AnimatePacket();
            case 0xAD -> new Packets.RespawnPacket();
            case 0xAE -> new Packets.SendInventoryPacket();
            case 0xAF -> new Packets.DropItemPacket();
            case 0xB0 -> new Packets.ContainerOpenPacket();
            case 0xB1 -> new Packets.ContainerClosePacket();
            case 0xB2 -> new Packets.ContainerSetSlotPacket();
            case 0xB3 -> new Packets.ContainerSetDataPacket();
            case 0xB4 -> new Packets.ContainerSetContentPacket();
            case 0xB6 -> new Packets.ChatPacket();
            case 0xB7 -> new Packets.AdventureSettingsPacket();
            case 0xB8 -> new Packets.EntityDataPacket();
            case 0xB9 -> new Packets.PlayerInputPacket();
            default -> new Packets.UnknownPacket(pid);
        };
    }
}
