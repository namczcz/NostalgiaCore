package io.nostalgiacore.network.protocol.packet;

import io.nostalgiacore.network.protocol.ProtocolInfo;
import io.nostalgiacore.network.raknet.RakNetDataPacket;
import io.nostalgiacore.util.Binary;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * All MCPE protocol-14 packets used by the main chain. Each nested class is a
 * direct port of the matching file in src/network/protocol/packet/.
 */
public final class Packets {

    private Packets() {
    }

    public static class PingPacket extends RakNetDataPacket {
        public long time;

        @Override
        public int pid() {
            return ProtocolInfo.PING_PACKET;
        }

        @Override
        public void decode() {
            time = getLong();
        }

        @Override
        public void encode() {
            reset();
            putLong(time);
            done();
        }
    }

    public static class PongPacket extends RakNetDataPacket {
        public long time;
        public long ptime;

        @Override
        public int pid() {
            return ProtocolInfo.PONG_PACKET;
        }

        @Override
        public void decode() {
            ptime = getLong();
            time = getLong();
        }

        @Override
        public void encode() {
            reset();
            putLong(ptime);
            putLong(time);
            done();
        }
    }

    public static class ClientConnectPacket extends RakNetDataPacket {
        public long clientId;
        public long session;
        public byte[] unknown1;

        @Override
        public int pid() {
            return ProtocolInfo.CLIENT_CONNECT_PACKET;
        }

        @Override
        public void decode() {
            clientId = getLong();
            session = getLong();
            unknown1 = get(1);
        }

        @Override
        public void encode() {
            reset();
            putLong(clientId);
            putLong(session);
            putBytes(unknown1 == null ? new byte[]{0} : unknown1);
            done();
        }
    }

    public static class ServerHandshakePacket extends RakNetDataPacket {
        public int port;
        public long session;
        public long session2;

        @Override
        public int pid() {
            return ProtocolInfo.SERVER_HANDSHAKE_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putBytes(new byte[]{0x04, 0x3F, 0x57, (byte) 0xFE});
            putBytes(new byte[]{(byte) 0xCD});
            putShort(port);
            putDataArray(
                    new byte[]{(byte) 0xF5, (byte) 0xFF, (byte) 0xFF, (byte) 0xF5},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF},
                    new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF}
            );
            putBytes(new byte[]{0x00, 0x00});
            putLong(session);
            putLong(session2);
            done();
        }
    }

    public static class ClientHandshakePacket extends RakNetDataPacket {
        public byte[] cookie;
        public byte[] security;
        public int port;
        public byte[] dataArray0;
        public byte[][] dataArray;
        public byte[] timestamp;
        public long session2;
        public long session;

        @Override
        public int pid() {
            return ProtocolInfo.CLIENT_HANDSHAKE_PACKET;
        }

        @Override
        public void decode() {
            cookie = get(4);
            security = get(1);
            port = getShort();
            dataArray0 = get(getByte());
            dataArray = getDataArray(9);
            timestamp = get(2);
            session2 = getLong();
            session = getLong();
        }

        @Override
        public void encode() {
            reset();
            putBytes(cookie == null ? new byte[4] : cookie);
            putBytes(security == null ? new byte[]{0} : security);
            putShort(port);
            byte[] d0 = dataArray0 == null ? new byte[0] : dataArray0;
            putByte(d0.length);
            putBytes(d0);
            byte[][] arrays = dataArray == null ? new byte[9][] : dataArray;
            for (int i = 0; i < 9; i++) {
                byte[] e = i < arrays.length && arrays[i] != null ? arrays[i] : new byte[0];
                writer.writeTriad(e.length);
                writer.writeBytes(e);
            }
            putBytes(timestamp == null ? new byte[2] : timestamp);
            putLong(session2);
            putLong(session);
            done();
        }
    }

    public static class DisconnectPacket extends RakNetDataPacket {
        @Override
        public int pid() {
            return ProtocolInfo.DISCONNECT_PACKET;
        }

        @Override
        public void encode() {
            reset();
            done();
        }
    }

    public static class LoginPacket extends RakNetDataPacket {
        public String username;
        public int protocol1;
        public int protocol2;
        public int clientId;
        public String loginData;

        @Override
        public int pid() {
            return ProtocolInfo.LOGIN_PACKET;
        }

        @Override
        public void decode() {
            username = getString();
            protocol1 = getInt();
            protocol2 = getInt();
            clientId = getInt();
            loginData = getString();
        }

        @Override
        public void encode() {
            reset();
            putString(username == null ? "" : username);
            putInt(protocol1);
            putInt(protocol2);
            putInt(clientId);
            putString(loginData == null ? "" : loginData);
            done();
        }
    }

    public static class LoginStatusPacket extends RakNetDataPacket {
        public int status;

        @Override
        public int pid() {
            return ProtocolInfo.LOGIN_STATUS_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(status);
            done();
        }
    }

    public static class ReadyPacket extends RakNetDataPacket {
        public int status;

        @Override
        public int pid() {
            return ProtocolInfo.READY_PACKET;
        }

        @Override
        public void decode() {
            status = getByte();
        }

        @Override
        public void encode() {
            reset();
            putByte(status);
            done();
        }
    }

    public static class MessagePacket extends RakNetDataPacket {
        public String source;
        public String message;

        @Override
        public int pid() {
            return ProtocolInfo.MESSAGE_PACKET;
        }

        @Override
        public void decode() {
            source = getString();
            message = getString();
        }

        @Override
        public void encode() {
            reset();
            putString(source);
            putString(message);
            done();
        }
    }

    public static class SetTimePacket extends RakNetDataPacket {
        public int time;
        public boolean started = true;

        @Override
        public int pid() {
            return ProtocolInfo.SET_TIME_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(time);
            putByte(started ? 0x80 : 0x00);
            done();
        }
    }

    public static class StartGamePacket extends RakNetDataPacket {
        public int seed;
        public int generator;
        public int gamemode;
        public int eid;
        public float x;
        public float y;
        public float z;

        @Override
        public int pid() {
            return ProtocolInfo.START_GAME_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(seed);
            putInt(generator);
            putInt(gamemode);
            putInt(eid);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            done();
        }
    }

    public static class AddMobPacket extends RakNetDataPacket {
        public int eid;
        public int type;
        public float x;
        public float y;
        public float z;
        public int pitch;
        public int yaw;
        public Map<Integer, Binary.MetaValue> metadata = new LinkedHashMap<>();

        @Override
        public int pid() {
            return ProtocolInfo.ADD_MOB_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putInt(type);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putByte(yaw);
            putByte(pitch);
            putMetadata(metadata);
            done();
        }
    }

    public static class AddPlayerPacket extends RakNetDataPacket {
        public long clientID;
        public String username;
        public int eid;
        public float x;
        public float y;
        public float z;
        public int pitch;
        public int yaw;
        public int itemID;
        public int itemAuxValue;
        public Map<Integer, Binary.MetaValue> metadata = new LinkedHashMap<>();

        @Override
        public int pid() {
            return ProtocolInfo.ADD_PLAYER_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putLong(clientID);
            putString(username);
            putInt(eid);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putByte(yaw);
            putByte(pitch);
            putShort(itemID);
            putShort(itemAuxValue);
            putMetadata(metadata);
            done();
        }
    }

    public static class RemovePlayerPacket extends RakNetDataPacket {
        public int eid;
        public long clientID;

        @Override
        public int pid() {
            return ProtocolInfo.REMOVE_PLAYER_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putLong(clientID);
            done();
        }
    }

    public static class RemoveEntityPacket extends RakNetDataPacket {
        public int eid;

        @Override
        public int pid() {
            return ProtocolInfo.REMOVE_ENTITY_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            done();
        }
    }

    public static class MoveEntityPacketPosRot extends RakNetDataPacket {
        public int eid;
        public float x;
        public float y;
        public float z;
        public float yaw;
        public float pitch;

        @Override
        public int pid() {
            return ProtocolInfo.MOVE_ENTITY_PACKET_POSROT;
        }

        @Override
        public void decode() {
            get(7);
            eid = getInt();
            x = getFloat();
            y = getFloat();
            z = getFloat();
            yaw = getFloat();
            pitch = getFloat();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putFloat(yaw);
            putFloat(pitch);
            done();
        }
    }

    /** Port of src/network/protocol/packet/MoveEntityPacket.php (base packet, no payload). */
    public static class MoveEntityPacket extends RakNetDataPacket {
        @Override
        public int pid() {
            return ProtocolInfo.MOVE_ENTITY_PACKET;
        }

        @Override
        public void encode() {
            reset();
            done();
        }
    }

    /** Port of src/network/protocol/packet/HurtArmorPacket.php. */
    public static class HurtArmorPacket extends RakNetDataPacket {
        public int health;

        @Override
        public int pid() {
            return ProtocolInfo.HURT_ARMOR_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putByte(health);
            done();
        }
    }

    /** Port of src/network/protocol/packet/SendInventoryPacket.php. */
    public static class SendInventoryPacket extends RakNetDataPacket {
        public int eid;
        public int windowid;
        /** Each slot is {id, meta, count}, matching getSlot()/putSlot(). */
        public List<int[]> slots = new ArrayList<>();
        public List<int[]> armor = new ArrayList<>();

        @Override
        public int pid() {
            return ProtocolInfo.SEND_INVENTORY_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            windowid = getByte();
            int count = getShort();
            slots.clear();
            for (int s = 0; s < count && !reader.eof(); ++s) {
                slots.add(getSlot());
            }
            if (windowid == 1) {
                armor.clear();
                for (int s = 0; s < 4; ++s) {
                    armor.add(getSlot());
                }
            }
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putByte(windowid);
            putShort(slots.size());
            for (int[] slot : slots) {
                putSlot(slot[0], slot[2], slot[1]);
            }
            if (windowid == 1 && armor.size() == 4) {
                for (int s = 0; s < 4; ++s) {
                    int[] slot = armor.get(s);
                    putSlot(slot[0], slot[2], slot[1]);
                }
            }
            done();
        }
    }

    public static class RotateHeadPacket extends RakNetDataPacket {
        public int eid;
        public float yaw;
        public boolean rawYaw = false;

        @Override
        public int pid() {
            return ProtocolInfo.ROTATE_HEAD_PACKET;
        }

        @Override
        public void decode() {
            get(7);
            eid = getInt();
            yaw = getByte();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putByte(rawYaw ? (int) yaw : (int) (yaw / 360 / 0.0039062));
            done();
        }
    }

    public static class MovePlayerPacket extends RakNetDataPacket {
        public int eid;
        public float x;
        public float y;
        public float z;
        public float yaw;
        public float pitch;
        public float bodyYaw;

        @Override
        public int pid() {
            return ProtocolInfo.MOVE_PLAYER_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            x = getFloat();
            y = getFloat();
            z = getFloat();
            yaw = getFloat();
            pitch = getFloat();
            bodyYaw = getFloat();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putFloat(yaw);
            putFloat(pitch);
            putFloat(bodyYaw);
            done();
        }
    }

    public static class UpdateBlockPacket extends RakNetDataPacket {
        public int x;
        public int z;
        public int y;
        public int block;
        public int meta;

        @Override
        public int pid() {
            return ProtocolInfo.UPDATE_BLOCK_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(x);
            putInt(z);
            putByte(y);
            putByte(block);
            putByte(meta);
            done();
        }
    }

    public static class LevelEventPacket extends RakNetDataPacket {
        public int evid;
        public int x;
        public int y;
        public int z;
        public int data;

        @Override
        public int pid() {
            return ProtocolInfo.LEVEL_EVENT_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putShort(evid);
            putShort(x);
            putShort(y);
            putShort(z);
            putInt(data);
            done();
        }
    }

    public static class EntityEventPacket extends RakNetDataPacket {
        public int eid;
        public int event;

        public EntityEventPacket() {
        }

        public EntityEventPacket(int eid, int event) {
            this.eid = eid;
            this.event = event;
        }

        @Override
        public int pid() {
            return ProtocolInfo.ENTITY_EVENT_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            event = getByte();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putByte(event);
            done();
        }
    }

    public static class RequestChunkPacket extends RakNetDataPacket {
        public int chunkX;
        public int chunkZ;

        @Override
        public int pid() {
            return ProtocolInfo.REQUEST_CHUNK_PACKET;
        }

        @Override
        public void decode() {
            chunkX = getInt();
            chunkZ = getInt();
        }
    }

    public static class ChunkDataPacket extends RakNetDataPacket {
        public int chunkX;
        public int chunkZ;
        public byte[] data = new byte[0];

        @Override
        public int pid() {
            return ProtocolInfo.CHUNK_DATA_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(chunkX);
            putInt(chunkZ);
            putBytes(data);
            done();
        }
    }

    public static class PlayerEquipmentPacket extends RakNetDataPacket {
        public int eid;
        public int item;
        public int meta;
        public int slot;

        @Override
        public int pid() {
            return ProtocolInfo.PLAYER_EQUIPMENT_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            item = getShort();
            meta = getShort();
            slot = getSignedByte();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putShort(item);
            putShort(meta);
            putByte(slot);
            done();
        }
    }

    public static class PlayerArmorEquipmentPacket extends RakNetDataPacket {
        public int eid;
        public int[] slots = new int[]{0, 0, 0, 0};

        @Override
        public int pid() {
            return ProtocolInfo.PLAYER_ARMOR_EQUIPMENT_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            slots[0] = getByte();
            slots[1] = getByte();
            slots[2] = getByte();
            slots[3] = getByte();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            for (int i = 0; i < 4; i++) {
                putByte(slots[i]);
            }
            done();
        }
    }

    public static class SetEntityDataPacket extends RakNetDataPacket {
        public int eid;
        public Map<Integer, Binary.MetaValue> metadata = new LinkedHashMap<>();

        @Override
        public int pid() {
            return ProtocolInfo.SET_ENTITY_DATA_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putMetadata(metadata);
            done();
        }
    }

    public static class SetEntityMotionPacket extends RakNetDataPacket {
        public int eid;
        public float speedX;
        public float speedY;
        public float speedZ;

        @Override
        public int pid() {
            return ProtocolInfo.SET_ENTITY_MOTION_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putShort((int) (speedX * 8000));
            putShort((int) (speedY * 8000));
            putShort((int) (speedZ * 8000));
            done();
        }
    }

    public static class SetEntityLinkPacket extends RakNetDataPacket {
        public int rider;
        public int riding;
        public int type;

        @Override
        public int pid() {
            return ProtocolInfo.SET_ENTITY_LINK_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(rider);
            putInt(riding);
            putInt(type);
            done();
        }
    }

    public static class SetHealthPacket extends RakNetDataPacket {
        public int health;

        @Override
        public int pid() {
            return ProtocolInfo.SET_HEALTH_PACKET;
        }

        @Override
        public void decode() {
            health = getByte();
        }

        @Override
        public void encode() {
            reset();
            putByte(health);
            done();
        }
    }

    public static class SetSpawnPositionPacket extends RakNetDataPacket {
        public int x;
        public int z;
        public int y;

        @Override
        public int pid() {
            return ProtocolInfo.SET_SPAWN_POSITION_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(x);
            putInt(z);
            putByte(y);
            done();
        }
    }

    /** Port of src/network/protocol/packet/InteractPacket.php. */
    public static class InteractPacket extends RakNetDataPacket {
        public static final int ACTION_HOLD = 1;
        public static final int ACTION_ATTACK = 2;
        public static final int ACTION_VEHICLE_EXIT = 3;

        public int action;
        public int eid;
        public int target;

        @Override
        public int pid() {
            return ProtocolInfo.INTERACT_PACKET;
        }

        @Override
        public void decode() {
            action = getByte();
            eid = getInt();
            target = getInt();
        }

        @Override
        public void encode() {
            reset();
            putByte(action);
            putInt(eid);
            putInt(target);
            done();
        }
    }

    public static class AnimatePacket extends RakNetDataPacket {
        public static final int ANIM_SWING_HAND = 0x1;
        public static final int ANIM_STOP_SLEEP = 0x3;

        public int action;
        public int eid;

        @Override
        public int pid() {
            return ProtocolInfo.ANIMATE_PACKET;
        }

        @Override
        public void decode() {
            action = getByte();
            eid = getInt();
        }

        @Override
        public void encode() {
            reset();
            putByte(action);
            putInt(eid);
            done();
        }
    }

    public static class RespawnPacket extends RakNetDataPacket {
        public int eid;
        public float x;
        public float y;
        public float z;

        @Override
        public int pid() {
            return ProtocolInfo.RESPAWN_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            x = getFloat();
            y = getFloat();
            z = getFloat();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            done();
        }
    }

    public static class AddEntityPacket extends RakNetDataPacket {
        public int eid;
        public int type;
        public float x;
        public float y;
        public float z;
        public int did;
        public double speedX;
        public double speedY;
        public double speedZ;

        @Override
        public int pid() {
            return ProtocolInfo.ADD_ENTITY_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putByte(type);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putInt(did);
            if (did > 0) {
                putShort((int) (speedX * 8000));
                putShort((int) (speedY * 8000));
                putShort((int) (speedZ * 8000));
            }
            done();
        }
    }

    public static class AddItemEntityPacket extends RakNetDataPacket {
        public int eid;
        public int[] item = new int[]{0, 0, 0};
        public float x;
        public float y;
        public float z;
        public int yaw;
        public int pitch;
        public int roll;

        @Override
        public int pid() {
            return ProtocolInfo.ADD_ITEM_ENTITY_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putSlot(item[0], item[2], item[1]);
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putByte(yaw);
            putByte(pitch);
            putByte(roll);
            done();
        }
    }

    /** Port of src/network/protocol/packet/AddPaintingPacket.php. */
    public static class AddPaintingPacket extends RakNetDataPacket {
        public int eid;
        public int x;
        public int y;
        public int z;
        public int direction;
        public String title = "";

        @Override
        public int pid() {
            return ProtocolInfo.ADD_PAINTING_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putInt(x);
            putInt(y);
            putInt(z);
            putInt(direction);
            putString(title);
            done();
        }
    }

    public static class TakeItemEntityPacket extends RakNetDataPacket {        public int target;
        public int eid;

        @Override
        public int pid() {
            return ProtocolInfo.TAKE_ITEM_ENTITY_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(target);
            putInt(eid);
            done();
        }
    }

    public static class ContainerOpenPacket extends RakNetDataPacket {
        public int windowid;
        public int type;
        public int slots;
        public int x;
        public int y;
        public int z;

        @Override
        public int pid() {
            return ProtocolInfo.CONTAINER_OPEN_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putByte(windowid);
            putByte(type);
            putByte(slots);
            putInt(x);
            putInt(y);
            putInt(z);
            done();
        }
    }

    public static class ContainerSetDataPacket extends RakNetDataPacket {
        public int windowid;
        public int property;
        public int value;

        @Override
        public int pid() {
            return ProtocolInfo.CONTAINER_SET_DATA_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putByte(windowid);
            putShort(property);
            putShort(value);
            done();
        }
    }

    public static class TileEventPacket extends RakNetDataPacket {
        public int x;
        public int y;
        public int z;
        public int case1;
        public int case2;

        @Override
        public int pid() {
            return ProtocolInfo.TILE_EVENT_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(x);
            putInt(y);
            putInt(z);
            putInt(case1);
            putInt(case2);
            done();
        }
    }

    public static class ContainerSetSlotPacket extends RakNetDataPacket {
        public int windowid;
        public int slot;
        public int[] item = new int[]{0, 0, 0};

        @Override
        public int pid() {
            return ProtocolInfo.CONTAINER_SET_SLOT_PACKET;
        }

        @Override
        public void decode() {
            windowid = getByte();
            slot = getShort();
            item = getSlot();
        }

        @Override
        public void encode() {
            reset();
            putByte(windowid);
            putShort(slot);
            putSlot(item[0], item[2], item[1]);
            done();
        }
    }

    public static class ContainerClosePacket extends RakNetDataPacket {
        public int windowid;

        @Override
        public int pid() {
            return ProtocolInfo.CONTAINER_CLOSE_PACKET;
        }

        @Override
        public void decode() {
            windowid = getByte();
        }

        @Override
        public void encode() {
            reset();
            putByte(windowid);
            done();
        }
    }

    public static class UseItemPacket extends RakNetDataPacket {
        public int x;
        public int y;
        public int z;
        public int face;
        public int item;
        public int meta;
        public int eid;
        public float fx;
        public float fy;
        public float fz;
        public float posX;
        public float posY;
        public float posZ;

        @Override
        public int pid() {
            return ProtocolInfo.USE_ITEM_PACKET;
        }

        @Override
        public void decode() {
            x = getInt();
            y = getInt();
            z = getInt();
            face = getInt();
            item = getShort();
            meta = getByte();
            eid = getInt();
            fx = getFloat();
            fy = getFloat();
            fz = getFloat();
            posX = getFloat();
            posY = getFloat();
            posZ = getFloat();
        }

        @Override
        public void encode() {
            reset();
            putInt(x);
            putInt(y);
            putInt(z);
            putInt(face);
            putShort(item);
            putByte(meta);
            putInt(eid);
            putFloat(fx);
            putFloat(fy);
            putFloat(fz);
            putFloat(posX);
            putFloat(posY);
            putFloat(posZ);
            done();
        }
    }

    public static class RemoveBlockPacket extends RakNetDataPacket {
        public int eid;
        public int x;
        public int y;
        public int z;

        @Override
        public int pid() {
            return ProtocolInfo.REMOVE_BLOCK_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            x = getInt();
            z = getInt();
            y = getByte();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putInt(x);
            putInt(z);
            putByte(y);
            done();
        }
    }

    public static class PlayerActionPacket extends RakNetDataPacket {
        public int action;
        public int x;
        public int y;
        public int z;
        public int face;
        public int eid;

        @Override
        public int pid() {
            return ProtocolInfo.PLAYER_ACTION_PACKET;
        }

        @Override
        public void decode() {
            action = getInt();
            x = getInt();
            y = getInt();
            z = getInt();
            face = getInt();
            eid = getInt();
        }

        @Override
        public void encode() {
            reset();
            putInt(action);
            putInt(x);
            putInt(y);
            putInt(z);
            putInt(face);
            putInt(eid);
            done();
        }
    }

    public static class DropItemPacket extends RakNetDataPacket {
        public int eid;
        public int unknown;
        public int[] item = new int[]{0, 0, 0};

        @Override
        public int pid() {
            return ProtocolInfo.DROP_ITEM_PACKET;
        }

        @Override
        public void decode() {
            eid = getInt();
            unknown = getByte();
            item = getSlot();
        }

        @Override
        public void encode() {
            reset();
            putInt(eid);
            putByte(unknown);
            putSlot(item[0], item[2], item[1]);
            done();
        }
    }

    public static class ContainerSetContentPacket extends RakNetDataPacket {
        public int windowid;
        public List<int[]> slots = new ArrayList<>();
        public List<Integer> hotbar = new ArrayList<>();

        @Override
        public int pid() {
            return ProtocolInfo.CONTAINER_SET_CONTENT_PACKET;
        }

        @Override
        public void decode() {
            windowid = getByte();
            int count = getShort();
            slots.clear();
            for (int s = 0; s < count && !reader.eof(); ++s) {
                slots.add(getSlot());
            }
            if (windowid == 0) {
                count = getShort();
                hotbar.clear();
                for (int s = 0; s < count && !reader.eof(); ++s) {
                    hotbar.add(getInt());
                }
            }
        }

        @Override
        public void encode() {
            reset();
            putByte(windowid);
            putShort(slots.size());
            for (int[] slot : slots) {
                putSlot(slot[0], slot[2], slot[1]);
            }
            if (windowid == 0 && !hotbar.isEmpty()) {
                putShort(hotbar.size());
                for (int slot : hotbar) {
                    putInt(slot);
                }
            }
            done();
        }
    }

    public static class ChatPacket extends RakNetDataPacket {
        public String message;

        @Override
        public int pid() {
            return ProtocolInfo.CHAT_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putString(message);
            done();
        }
    }

    public static class AdventureSettingsPacket extends RakNetDataPacket {
        public int flags;

        @Override
        public int pid() {
            return ProtocolInfo.ADVENTURE_SETTINGS_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putInt(flags);
            done();
        }
    }

    public static class EntityDataPacket extends RakNetDataPacket {
        public int x;
        public int y;
        public int z;
        public byte[] namedtag = new byte[0];

        @Override
        public int pid() {
            return ProtocolInfo.ENTITY_DATA_PACKET;
        }

        @Override
        public void decode() {
            x = getSignedShort();
            y = getByte();
            z = getSignedShort();
            namedtag = reader.getRemaining();
        }

        @Override
        public void encode() {
            reset();
            putShort(x);
            putByte(y);
            putShort(z);
            putBytes(namedtag == null ? new byte[0] : namedtag);
            done();
        }
    }

    public static class PlayerInputPacket extends RakNetDataPacket {
        public float moveStrafe;
        public float moveForward;
        public boolean isJumping;
        public boolean isSneaking;

        @Override
        public int pid() {
            return ProtocolInfo.PLAYER_INPUT_PACKET;
        }

        @Override
        public void decode() {
            moveStrafe = getFloat();
            moveForward = getFloat();
            isJumping = getByte() != 0;
            isSneaking = getByte() != 0;
        }
    }

    public static class UnknownPacket extends RakNetDataPacket {
        public int packetID = -1;

        public UnknownPacket() {
        }

        public UnknownPacket(int packetID) {
            this.packetID = packetID;
        }

        @Override
        public int pid() {
            return packetID;
        }
    }

    /** Port of the explode packet used by 0.8.1 (Mirror ExplodePacket). */
    public static class ExplodePacket extends RakNetDataPacket {
        public float x;
        public float y;
        public float z;
        public float radius;
        public java.util.List<Integer> records = new java.util.ArrayList<>();

        @Override
        public int pid() {
            return ProtocolInfo.EXPLODE_PACKET;
        }

        @Override
        public void encode() {
            reset();
            putFloat(x);
            putFloat(y);
            putFloat(z);
            putFloat(radius);
            putInt(records.size());
            for (int record : records) {
                putByte(record >> 16 & 0xff);
                putByte(record & 0xff);
                putByte(record >> 8 & 0xff);
            }
            done();
        }
    }
}
