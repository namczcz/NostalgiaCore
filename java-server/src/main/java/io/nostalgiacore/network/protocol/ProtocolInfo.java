package io.nostalgiacore.network.protocol;

/** Port of src/network/protocol/ProtocolInfo.php (protocol 14 / MCPE 0.8.1). */
public final class ProtocolInfo {
    public static final int CURRENT_PROTOCOL = 14;

    public static final int PING_PACKET = 0x00;
    public static final int PONG_PACKET = 0x03;
    public static final int CLIENT_CONNECT_PACKET = 0x09;
    public static final int SERVER_HANDSHAKE_PACKET = 0x10;
    public static final int CLIENT_HANDSHAKE_PACKET = 0x13;
    public static final int DISCONNECT_PACKET = 0x15;
    public static final int LOGIN_PACKET = 0x82;
    public static final int LOGIN_STATUS_PACKET = 0x83;
    public static final int READY_PACKET = 0x84;
    public static final int MESSAGE_PACKET = 0x85;
    public static final int SET_TIME_PACKET = 0x86;
    public static final int START_GAME_PACKET = 0x87;
    public static final int ADD_MOB_PACKET = 0x88;
    public static final int ADD_PLAYER_PACKET = 0x89;
    public static final int REMOVE_PLAYER_PACKET = 0x8A;
    public static final int ADD_ENTITY_PACKET = 0x8C;
    public static final int REMOVE_ENTITY_PACKET = 0x8D;
    public static final int ADD_ITEM_ENTITY_PACKET = 0x8E;
    public static final int TAKE_ITEM_ENTITY_PACKET = 0x8F;
    public static final int MOVE_ENTITY_PACKET = 0x90;
    public static final int MOVE_ENTITY_PACKET_POSROT = 0x93;
    public static final int ROTATE_HEAD_PACKET = 0x94;
    public static final int MOVE_PLAYER_PACKET = 0x95;
    public static final int REMOVE_BLOCK_PACKET = 0x97;
    public static final int UPDATE_BLOCK_PACKET = 0x98;
    public static final int ADD_PAINTING_PACKET = 0x99;
    public static final int EXPLODE_PACKET = 0x9A;
    public static final int LEVEL_EVENT_PACKET = 0x9B;
    public static final int TILE_EVENT_PACKET = 0x9C;
    public static final int ENTITY_EVENT_PACKET = 0x9D;
    public static final int REQUEST_CHUNK_PACKET = 0x9E;
    public static final int CHUNK_DATA_PACKET = 0x9F;
    public static final int PLAYER_EQUIPMENT_PACKET = 0xA0;
    public static final int PLAYER_ARMOR_EQUIPMENT_PACKET = 0xA1;
    public static final int INTERACT_PACKET = 0xA2;
    public static final int USE_ITEM_PACKET = 0xA3;
    public static final int PLAYER_ACTION_PACKET = 0xA4;
    public static final int HURT_ARMOR_PACKET = 0xA6;
    public static final int SET_ENTITY_DATA_PACKET = 0xA7;
    public static final int SET_ENTITY_MOTION_PACKET = 0xA8;
    public static final int SET_ENTITY_LINK_PACKET = 0xA9;
    public static final int SET_HEALTH_PACKET = 0xAA;
    public static final int SET_SPAWN_POSITION_PACKET = 0xAB;
    public static final int ANIMATE_PACKET = 0xAC;
    public static final int RESPAWN_PACKET = 0xAD;
    public static final int SEND_INVENTORY_PACKET = 0xAE;
    public static final int DROP_ITEM_PACKET = 0xAF;
    public static final int CONTAINER_OPEN_PACKET = 0xB0;
    public static final int CONTAINER_CLOSE_PACKET = 0xB1;
    public static final int CONTAINER_SET_SLOT_PACKET = 0xB2;
    public static final int CONTAINER_SET_DATA_PACKET = 0xB3;
    public static final int CONTAINER_SET_CONTENT_PACKET = 0xB4;
    public static final int CHAT_PACKET = 0xB6;
    public static final int ADVENTURE_SETTINGS_PACKET = 0xB7;
    public static final int ENTITY_DATA_PACKET = 0xB8;
    public static final int PLAYER_INPUT_PACKET = 0xB9;

    private ProtocolInfo() {
    }
}
