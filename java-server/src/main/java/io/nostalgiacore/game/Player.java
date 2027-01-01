package io.nostalgiacore.game;

import io.nostalgiacore.Server;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Projectile;
import io.nostalgiacore.event.BaseEvent;
import io.nostalgiacore.event.EventHandler;
import io.nostalgiacore.event.server.DataPacketReceiveEvent;
import io.nostalgiacore.event.server.DataPacketSendEvent;
import io.nostalgiacore.material.Block;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.network.protocol.ProtocolInfo;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.network.raknet.RakNetDataPacket;
import io.nostalgiacore.network.raknet.RakNetInfo;
import io.nostalgiacore.network.raknet.RakNetPacket;
import io.nostalgiacore.recipes.CraftingRecipes;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.Position;
import io.nostalgiacore.world.Tile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Port of src/Player.php. Contains the session state machine, RakNet reliability
 * queues, login/spawn flow, chunk streaming and the main-chain data packet handlers.
 */
public class Player {
    private static final int MAX_CHUNK_RATE = 5; // 20 / max-chunks-per-second(4)

    private final Server server;
    private final long cid;
    private final long clientId;
    private final String ip;
    private final int port;
    private final int mtu;

    private boolean connected = true;
    private boolean loggedIn = false;
    private boolean spawned = false;
    private boolean blocked = true;
    private boolean allowFlight;

    private String username = "";
    private String iusername = "";
    private int gamemode;
    private Level level;
    private Entity entity;
    private int eid = -1;

    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;
    private Position spawnPosition;
    private Position lastCorrect;

    private int slot = 0;
    private int slotCount = 7;
    /** Port of Player::$achievements. */
    public final Map<String, Boolean> achievements = new LinkedHashMap<>();
    private double packetLoss = 0;
    private double bandwidth = 0;
    private final int[] hotbar = new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8};
    private int windowCnt = 2;
    private final Map<Integer, Object> windows = new LinkedHashMap<>();
    private Map<String, Object> data;
    private final Map<Integer, Item> inventory = new LinkedHashMap<>();
    private final Item[] armor = new Item[4];
    private double lastBreak = 0;
    private double lastCraft = 0;
    private boolean startAction = false;
    private int startActionCounter = 0;
    private final Map<Integer, Item> craftingItems = new HashMap<>();
    private final Map<Integer, Item> toCraft = new HashMap<>();
    private int craftType = 0;
    private boolean craftMarker = false;

    private void resetCrafting() {
        craftingItems.clear();
        toCraft.clear();
        craftMarker = false;
        craftType = 0;
    }

    private final int[] counter = new int[4];
    private RakNetPacket sendQueue;
    private int sendQueueLength;

    private final TreeMap<Integer, List<RakNetDataPacket>> receiveQueue = new TreeMap<>();
    private final TreeMap<Integer, RakNetPacket> recoveryQueue = new TreeMap<>();
    private final TreeMap<Integer, RakNetPacket> resendQueue = new TreeMap<>();
    private final List<Integer> ackQueue = new ArrayList<>();
    private final Set<Integer> received = new HashSet<>();
    private int receiveCount = -1;
    private double timeout;

    private final List<String> chunksOrder = new ArrayList<>();
    private final Map<String, Double> chunkDist = new HashMap<>();
    private final Set<String> chunksLoaded = new HashSet<>();
    private final Set<Integer> chunkCount = new HashSet<>();
    private int lastOrderX;
    private int lastOrderZ;
    private int[] lastChunk;
    private int lastMovement = 0;
    private int bigCnt = 0;

    private final int[] packetStats = new int[2];
    private boolean isJumping;
    private boolean isSneaking;

    public Player(Server server, long clientId, String ip, int port, int mtu) {
        this.server = server;
        this.clientId = clientId;
        this.cid = Server.clientId(ip, port);
        this.ip = ip;
        this.port = port;
        this.mtu = Math.min(mtu, 1100);
        this.timeout = now() + 20;
        this.gamemode = server.getGamemode();
        this.allowFlight = server.isAllowFlight();
        this.level = server.getLevelManager().getDefault();
        this.spawnPosition = server.getSpawn();
        if (spawnPosition != null) {
            this.x = spawnPosition.x();
            this.y = spawnPosition.y();
            this.z = spawnPosition.z();
        }
        this.sendQueue = newDataPacket();
        for (int i = 0; i < armor.length; i++) {
            armor[i] = BlockRegistry.getItem(Material.AIR, 0, 0);
        }
        Console.debug("New Session started with " + ip + ":" + port + ". MTU " + this.mtu + ", Client ID " + clientId);
    }

    private RakNetPacket newDataPacket() {
        RakNetPacket pk = new RakNetPacket(RakNetInfo.DATA_PACKET_0);
        pk.data = new ArrayList<>();
        return pk;
    }

    private static double now() {
        return System.currentTimeMillis() / 1000.0;
    }

    public long getCid() {
        return cid;
    }

    public long getClientId() {
        return clientId;
    }

    public String getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }

    public String getUsername() {
        return username;
    }

    public String getIusername() {
        return iusername;
    }

    public boolean isConnected() {
        return connected;
    }

    public boolean isSpawned() {
        return spawned;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    /** Port of Player::$isSleeping (a Vector3 in the original, false when awake). */
    private Position sleeping;
    private int sleepingTime;

    public boolean isSleeping() {
        return sleeping != null;
    }

    public Position getSleepingPosition() {
        return sleeping;
    }

    public int getSleepingTime() {
        return sleepingTime;
    }

    /** Port of Player::sleepOn(). */
    public boolean sleepOn(Position pos) {
        for (Player p : server.getPlayerManager().getAll(level)) {
            if (p.sleeping != null) {
                double dx = pos.x() - p.sleeping.x();
                double dy = pos.y() - p.sleeping.y();
                double dz = pos.z() - p.sleeping.z();
                if (Math.sqrt(dx * dx + dy * dy + dz * dz) <= 0.1) {
                    return false;
                }
            }
        }
        this.sleeping = pos;
        this.sleepingTime = 0;
        teleport(new Position(pos.x() + 0.5, pos.y() + 1, pos.z() + 0.5, level), false);
        if (entity != null) {
            entity.updateMetadata();
        }
        Position spawnPoint = io.nostalgiacore.material.Block.findStandUpPosition(level,
                (int) pos.x(), (int) pos.y(), (int) pos.z());
        if (spawnPoint == null) {
            spawnPoint = new Position(pos.x() + 0.5, pos.y() + 1, pos.z() + 0.5, level);
        } else {
            spawnPoint = new Position(spawnPoint.x() + 0.5, spawnPoint.y(), spawnPoint.z() + 0.5, level);
        }
        setSpawn(spawnPoint);
        return true;
    }

    /** Port of Player::stopSleep(). */
    public void stopSleep() {
        this.sleeping = null;
        this.sleepingTime = 0;
        if (entity != null) {
            entity.updateMetadata();
        }
    }

    /** Port of Player::entityTick(): the sleeping counter. */
    public void entityTick() {
        if (sleeping != null) {
            ++sleepingTime;
        }
    }

    /** Port of Player::setSpawn(). */
    public void setSpawn(Position pos) {
        Level spawnLevel = pos.level() != null ? pos.level() : (entity != null ? entity.level : level);
        this.spawnPosition = new Position(pos.x(), pos.y(), pos.z(), spawnLevel);
        Packets.SetSpawnPositionPacket pk = new Packets.SetSpawnPositionPacket();
        pk.x = (int) spawnPosition.x();
        pk.y = (int) spawnPosition.y();
        pk.z = (int) spawnPosition.z();
        dataPacket(pk);
    }

    /** Port of Player::hasSpace(). */
    public boolean hasSpace(int type, int damage, int count) {
        Map<Integer, Item> inv = new LinkedHashMap<>(inventory);
        while (count > 0) {
            int add = 0;
            for (Map.Entry<Integer, Item> e : inv.entrySet()) {
                Item item = e.getValue();
                if (item.getId() == Material.AIR) {
                    add = Math.min(item.getMaxStackSize(), count);
                    inv.put(e.getKey(), BlockRegistry.getItem(type, damage, add));
                    break;
                } else if (item.getId() == type && item.getMetadata() == damage) {
                    add = Math.min(item.getMaxStackSize() - item.getCount(), count);
                    if (add <= 0) {
                        continue;
                    }
                    inv.put(e.getKey(), BlockRegistry.getItem(type, damage, item.getCount() + add));
                    break;
                }
            }
            if (add <= 0) {
                return false;
            }
            count -= add;
        }
        return true;
    }

    public int getEid() {
        return eid;
    }

    public Level getLevel() {
        return level;
    }

    public Entity getEntity() {
        return entity;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public int getGamemode() {
        return gamemode;
    }

    /** Port of Player::getGamemode(): the console facing name of the current mode. */
    public String getGamemodeName() {
        switch (gamemode) {
            case 0:
                return "survival";
            case 1:
                return "creative";
            case 2:
                return "adventure";
            case 3:
                return "view";
            default:
                return "";
        }
    }

    public int getSlotCount() {
        return slotCount;
    }

    /** Port of Player::setSlotCount(). */
    public void setSlotCount(int count) {
        this.slotCount = count;
        if (data != null) {
            data.put("slot-count", count);
        }
    }

    public double getPacketLoss() {
        return packetLoss;
    }

    public double getBandwidth() {
        return bandwidth;
    }

    /** Port of Player::setGamemode(). */
    public boolean setGamemode(int gm) {
        if (gm < 0 || gm > 3 || this.gamemode == gm) {
            return false;
        }
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("player", this);
        event.put("gamemode", gm);
        if (server.dhandle("player.gamemode.change", event) == Boolean.FALSE) {
            return false;
        }

        if (gm == 3) {
            for (int i = 0; i < armor.length; i++) {
                armor[i] = BlockRegistry.getItem(Material.AIR, 0, 0);
            }
            sendArmor();
        }
        boolean sameParity = (this.gamemode & 0x01) == (gm & 0x01);
        this.gamemode = gm;
        if (sameParity) {
            if ((gm & 0x01) == 0x01 && (gm & 0x02) == 0x02) {
                inventory.clear();
                int slot = 0;
                for (int[] ignored : BlockRegistry.CREATIVE) {
                    inventory.put(slot++, BlockRegistry.getItem(0, 0, 1));
                }
            } else if ((gm & 0x01) == 0x01) {
                inventory.clear();
                int slot = 0;
                for (int[] item : BlockRegistry.CREATIVE) {
                    inventory.put(slot++, BlockRegistry.getItem(item[0], item[1], 1));
                }
            }
            sendChat("Your gamemode has been changed to " + getGamemodeName() + ".\n");
        } else {
            // The original keeps every slot in place and only replaces the stack with air,
            // so the survival inventory keeps its slot count (hasSpace()/addItem() need them).
            for (Map.Entry<Integer, Item> entry : inventory.entrySet()) {
                entry.setValue(BlockRegistry.getItem(Material.AIR, 0, 0));
            }
            for (int i = 0; i < hotbar.length; i++) {
                hotbar[i] = i;
            }
            lastCorrect = new Position(x, y, z, level);
            blocked = true;
            sendChat("Your gamemode has been changed to " + getGamemodeName()
                    + ", you've to do a forced reconnect.\n");
            server.schedule(30, () -> close("gamemode change"), false);
        }

        if (gamemode == 3) {
            Packets.RemoveEntityPacket remove = new Packets.RemoveEntityPacket();
            remove.eid = entity.eid;
            server.getPlayerManager().broadcastPacket(level.getPlayers(), remove);
        }
        if (gamemode == 1) {
            server.getPlayerManager().spawnToAllPlayers(this);
        }
        sendSettings();
        sendInventory();
        return true;
    }

    public void setCraftType(int type) {
        this.craftType = type;
        this.craftMarker = true;
    }

    public int getSlotIndex() {
        return slot;
    }

    // -------------------------------------------------------------- windows

    /** Port of the window counter in Tile::openInventory(). */
    public int allocateWindowId() {
        windowCnt++;
        windowCnt = Math.max(2, windowCnt % 99);
        return windowCnt;
    }

    public void setWindow(int id, Object window) {
        windows.put(id, window);
    }

    public Object getWindow(int id) {
        return windows.get(id);
    }

    public void removeWindow(int id) {
        windows.remove(id);
    }

    public Map<Integer, Object> getWindows() {
        return windows;
    }

    /** Port of the "tile.update" player event handler. */
    public void onTileUpdate(Tile tile) {
        if (tile.level != level || !tile.isFurnace()) {
            return;
        }
        for (Map.Entry<Integer, Object> entry : windows.entrySet()) {
            if (entry.getValue() == tile) {
                Packets.ContainerSetDataPacket cook = new Packets.ContainerSetDataPacket();
                cook.windowid = entry.getKey();
                cook.property = 0; // Smelting
                cook.value = (int) Math.floor(tile.getCookTime());
                dataPacket(cook);

                Packets.ContainerSetDataPacket fire = new Packets.ContainerSetDataPacket();
                fire.windowid = entry.getKey();
                fire.property = 1; // Fire icon
                fire.value = tile.getBurnTicks();
                dataPacket(fire);
            }
        }
    }

    /** Port of the "tile.container.slot" player event handler. */
    public void onTileSlot(Tile tile, int slotIndex, int offset, Item item) {
        if (tile.level != level) {
            return;
        }
        for (Map.Entry<Integer, Object> entry : windows.entrySet()) {
            if (entry.getValue() == tile) {
                Packets.ContainerSetSlotPacket pk = new Packets.ContainerSetSlotPacket();
                pk.windowid = entry.getKey();
                pk.slot = slotIndex + offset;
                pk.item = new int[]{item.getId(), item.getMetadata(), item.getCount()};
                dataPacket(pk);
            }
        }
    }

    public Item getHeldItem() {
        return getSlot(slot);
    }

    // ------------------------------------------------------------ inventory

    public Item getSlot(int s) {
        Item item = inventory.get(s);
        return item != null ? item : BlockRegistry.getItem(Material.AIR, 0, 0);
    }

    /** Port of Player::getArmor(). */
    public Item getArmor(int s) {
        Item item = armor[s];
        return item != null ? item : BlockRegistry.getItem(Material.AIR, 0, 0);
    }

    /** Port of Player::setArmor() without the network part. */
    public void setArmor(int s, Item item) {
        armor[s] = item;
    }

    /** Port of Player::damageArmorPart(). */
    public void damageArmorPart(int slot, Item part) {
        part.useOn(true, true);
        if (part.getMetadata() >= part.getMaxDurability()) {
            setArmor(slot, BlockRegistry.getItem(Material.AIR, 0, 0));
            return;
        }
        setArmor(slot, part);
    }

    public void setSlot(int s, Item item, boolean send) {
        inventory.put(s, item);
        if (send) {
            sendInventorySlot(s);
        }
    }

    public void sendInventorySlot(int s) {
        sendInventory();
    }

    public int hasItem(int type, int damage, boolean checkDamage) {
        for (Map.Entry<Integer, Item> e : inventory.entrySet()) {
            Item item = e.getValue();
            if (item.getId() == type && (!checkDamage || item.getMetadata() == damage) && item.getCount() > 0) {
                return e.getKey();
            }
        }
        return -1;
    }

    public boolean addItem(int type, int damage, int count, boolean send) {
        for (Map.Entry<Integer, Item> e : inventory.entrySet()) {
            Item item = e.getValue();
            if (item.getId() == type && item.getMetadata() == damage) {
                int add = Math.min(item.getMaxStackSize() - item.getCount(), count);
                if (add <= 0) {
                    continue;
                }
                item.setCount(item.getCount() + add);
                if (send) {
                    sendInventorySlot(e.getKey());
                }
                count -= add;
                if (count <= 0) {
                    return true;
                }
            }
        }
        Item toAdd = BlockRegistry.getItem(type, damage, count);
        for (Map.Entry<Integer, Item> e : inventory.entrySet()) {
            if (e.getValue().getId() == Material.AIR) {
                int add = Math.min(toAdd.getMaxStackSize(), count);
                inventory.put(e.getKey(), BlockRegistry.getItem(type, damage, add));
                if (send) {
                    sendInventorySlot(e.getKey());
                }
                count -= add;
                if (count <= 0) {
                    return true;
                }
            }
        }
        return count <= 0;
    }

    public boolean removeItem(int type, int damage, int count, boolean send) {
        while (count > 0) {
            int remove = 0;
            for (Map.Entry<Integer, Item> e : inventory.entrySet()) {
                Item item = e.getValue();
                if (item.getId() == type && item.getMetadata() == damage) {
                    remove = Math.min(count, item.getCount());
                    if (remove < item.getCount()) {
                        item.setCount(item.getCount() - remove);
                    } else {
                        inventory.put(e.getKey(), BlockRegistry.getItem(Material.AIR, 0, 0));
                    }
                    if (send) {
                        sendInventorySlot(e.getKey());
                    }
                    break;
                }
            }
            if (remove <= 0) {
                return false;
            }
            count -= remove;
        }
        return true;
    }

    // ---------------------------------------------------------------- queues

    public void handleRakNetPacket(RakNetPacket packet) {
        if (!connected) {
            return;
        }
        double time = now();
        timeout = time + 20;
        switch (packet.pid()) {
            case RakNetInfo.NACK -> {
                for (int count : packet.packets) {
                    RakNetPacket data = recoveryQueue.remove(count);
                    if (data != null) {
                        resendQueue.put(count, data);
                    }
                    packetStats[1]++;
                }
            }
            case RakNetInfo.ACK -> {
                for (int count : packet.packets) {
                    recoveryQueue.remove(count);
                    resendQueue.remove(count);
                    packetStats[0]++;
                }
            }
            default -> {
                if (packet.pid() >= RakNetInfo.DATA_PACKET_0 && packet.pid() <= 0x8F) {
                    ackQueue.add(packet.seqNumber);
                    receiveQueue.put(packet.seqNumber, new ArrayList<>(packet.data));
                }
            }
        }
    }

    public void handlePacketQueues() {
        if (!connected) {
            return;
        }
        double time = now();
        if (time > timeout) {
            close("timeout");
            return;
        }

        if (!ackQueue.isEmpty()) {
            List<Integer> sorted = new ArrayList<>(ackQueue);
            sorted.sort(Collections.reverseOrder());
            int safeCount = Math.max(1, (mtu - 1) / 4);
            int total = sorted.size();
            for (int off = 0; off < total; off += safeCount) {
                RakNetPacket ack = new RakNetPacket(RakNetInfo.ACK);
                ack.packets = new ArrayList<>();
                for (int c = off; c < off + safeCount && c < total; c++) {
                    ack.packets.add(sorted.get(c));
                }
                if (!ack.packets.isEmpty()) {
                    send(ack);
                }
            }
            ackQueue.clear();
        }

        if (!receiveQueue.isEmpty()) {
            TreeMap<Integer, List<RakNetDataPacket>> ordered = new TreeMap<>(receiveQueue);
            receiveQueue.clear();
            for (List<RakNetDataPacket> packets : ordered.values()) {
                for (RakNetDataPacket p : packets) {
                    if (!p.hasSplit) {
                        if (p.messageIndex != null) {
                            int idx = p.messageIndex;
                            if (idx > receiveCount) {
                                receiveCount = idx;
                            } else if (idx != 0) {
                                if (received.contains(idx)) {
                                    continue;
                                }
                            }
                            received.add(idx);
                        }
                        try {
                            p.decode();
                            handleDataPacket(p);
                        } catch (RuntimeException e) {
                            // A malformed packet from one client must not take the whole tick down.
                            Console.warn("Failed to handle packet 0x" + Integer.toHexString(p.pid())
                                    + " from " + username + ": " + e);
                        }
                    }
                }
            }
        }

        if (sendQueueLength > 0) {
            sendBuffer();
        }

        double limit = time - 5;
        while (!recoveryQueue.isEmpty()) {
            Map.Entry<Integer, RakNetPacket> e = recoveryQueue.firstEntry();
            if (e.getValue().sendTime > limit) {
                break;
            }
            recoveryQueue.pollFirstEntry();
            resendQueue.put(e.getKey(), e.getValue());
        }

        if (!resendQueue.isEmpty()) {
            TreeMap<Integer, RakNetPacket> resend = new TreeMap<>(resendQueue);
            resendQueue.clear();
            for (Map.Entry<Integer, RakNetPacket> e : resend.entrySet()) {
                packetStats[1]++;
                RakNetPacket data = e.getValue();
                data.sendTime = time;
                send(data);
                chunkCount.remove(e.getKey());
            }
        }
    }

    public void sendBuffer() {
        if (sendQueueLength > 0 && sendQueue != null) {
            sendQueue.seqNumber = counter[0]++;
            send(sendQueue);
        }
        sendQueueLength = 0;
        sendQueue = newDataPacket();
    }

    public void send(RakNetPacket packet) {
        if (!connected) {
            return;
        }
        packet.ip = ip;
        packet.port = port;
        server.getInterface().writePacket(packet);
    }

    public List<Integer> dataPacket(RakNetDataPacket packet) {
        if (!connected) {
            return null;
        }
        if (BaseEvent.hasHandlers(DataPacketSendEvent.class)
                && EventHandler.callEvent(new DataPacketSendEvent(this, packet)) == BaseEvent.DENY) {
            return null;
        }
        packet.encode();
        int len = packet.buffer.length + 1;
        int max = mtu - 24;
        if (len > max) {
            return directBigRawPacket(packet);
        }
        if (sendQueueLength + len >= max) {
            sendBuffer();
        }
        packet.messageIndex = counter[3]++;
        packet.reliability = 2;
        sendQueue.data.add(copyOf(packet));
        sendQueueLength += 6 + len;
        return List.of();
    }

    /** Copy the encoded packet so broadcasted packet instances are not mutated later. */
    private RakNetDataPacket copyOf(RakNetDataPacket packet) {
        Packets.UnknownPacket copy = new Packets.UnknownPacket(packet.pid());
        copy.buffer = packet.buffer.clone();
        copy.reliability = packet.reliability;
        copy.hasSplit = packet.hasSplit;
        copy.messageIndex = packet.messageIndex;
        copy.orderIndex = packet.orderIndex;
        copy.orderChannel = packet.orderChannel;
        copy.splitCount = packet.splitCount;
        copy.splitID = packet.splitID;
        copy.splitIndex = packet.splitIndex;
        return copy;
    }

    public List<Integer> directDataPacket(RakNetDataPacket packet) {
        return directDataPacket(packet, 0, true);
    }

    public List<Integer> directDataPacket(RakNetDataPacket packet, int reliability, boolean recover) {
        if (!connected) {
            return null;
        }
        if (BaseEvent.hasHandlers(DataPacketSendEvent.class)
                && EventHandler.callEvent(new DataPacketSendEvent(this, packet)) == BaseEvent.DENY) {
            return List.of();
        }
        packet.encode();
        RakNetPacket pk = newDataPacket();
        pk.data.add(copyOf(packet));
        pk.seqNumber = counter[0]++;
        pk.sendTime = now();
        if (recover) {
            recoveryQueue.put(pk.seqNumber, pk);
        }
        send(pk);
        return List.of(pk.seqNumber);
    }

    private List<Integer> directBigRawPacket(RakNetDataPacket packet) {
        if (!connected) {
            return null;
        }
        double sendTime = now();
        int size = mtu - 34;
        if (size <= 0) {
            return null;
        }
        List<Integer> counts = new ArrayList<>();
        int total = (packet.buffer.length + size - 1) / size;
        int splitId = bigCnt;
        bigCnt = (bigCnt + 1) % 0x10000;
        for (int i = 0; i < total; i++) {
            int off = i * size;
            int len = Math.min(size, packet.buffer.length - off);
            byte[] chunk = new byte[len];
            System.arraycopy(packet.buffer, off, chunk, 0, len);

            Packets.UnknownPacket pk = new Packets.UnknownPacket(packet.pid());
            pk.reliability = 2;
            pk.hasSplit = true;
            pk.splitCount = total;
            pk.splitID = splitId;
            pk.splitIndex = i;
            pk.buffer = chunk;
            pk.messageIndex = counter[3]++;

            RakNetPacket rk = newDataPacket();
            rk.data.add(pk);
            rk.seqNumber = counter[0]++;
            rk.sendTime = sendTime;
            recoveryQueue.put(rk.seqNumber, rk);
            counts.add(rk.seqNumber);
            send(rk);
        }
        return counts;
    }

    // ----------------------------------------------------------- game packets

    public void handleDataPacket(RakNetDataPacket packet) {
        if (!connected) {
            return;
        }
        if (BaseEvent.hasHandlers(DataPacketReceiveEvent.class)
                && EventHandler.callEvent(new DataPacketReceiveEvent(this, packet)) == BaseEvent.DENY) {
            return;
        }
        switch (packet.pid()) {
            case ProtocolInfo.PING_PACKET -> {
                Packets.PingPacket ping = (Packets.PingPacket) packet;
                Packets.PongPacket pong = new Packets.PongPacket();
                pong.ptime = ping.time;
                pong.time = (long) Math.abs(now() * 1000);
                directDataPacket(pong);
            }
            case ProtocolInfo.PONG_PACKET -> {
            }
            case ProtocolInfo.DISCONNECT_PACKET -> close("client disconnect");
            case ProtocolInfo.CLIENT_CONNECT_PACKET -> {
                if (loggedIn) {
                    break;
                }
                Packets.ClientConnectPacket connect = (Packets.ClientConnectPacket) packet;
                Packets.ServerHandshakePacket handshake = new Packets.ServerHandshakePacket();
                handshake.port = port;
                handshake.session = connect.session;
                handshake.session2 = 0x0000000004440BA9L;
                dataPacket(handshake);
            }
            case ProtocolInfo.CLIENT_HANDSHAKE_PACKET -> {
            }
            case ProtocolInfo.LOGIN_PACKET -> handleLogin((Packets.LoginPacket) packet);
            case ProtocolInfo.READY_PACKET -> handleReady((Packets.ReadyPacket) packet);
            case ProtocolInfo.ROTATE_HEAD_PACKET -> {
                if (!spawned || entity == null) {
                    break;
                }
                entity.yaw = ((Packets.RotateHeadPacket) packet).yaw;
                yaw = (float) entity.yaw;
            }
            case ProtocolInfo.MOVE_PLAYER_PACKET -> handleMove((Packets.MovePlayerPacket) packet);
            case ProtocolInfo.PLAYER_EQUIPMENT_PACKET -> handleEquipment((Packets.PlayerEquipmentPacket) packet);
            case ProtocolInfo.PLAYER_ARMOR_EQUIPMENT_PACKET -> handleArmorEquipment((Packets.PlayerArmorEquipmentPacket) packet);
            case ProtocolInfo.USE_ITEM_PACKET -> handleUseItem((Packets.UseItemPacket) packet);
            case ProtocolInfo.REMOVE_BLOCK_PACKET -> handleRemoveBlock((Packets.RemoveBlockPacket) packet);
            case ProtocolInfo.PLAYER_ACTION_PACKET -> handlePlayerAction((Packets.PlayerActionPacket) packet);
            case ProtocolInfo.DROP_ITEM_PACKET -> handleDropItem((Packets.DropItemPacket) packet);
            case ProtocolInfo.CONTAINER_SET_SLOT_PACKET -> handleContainerSetSlot((Packets.ContainerSetSlotPacket) packet);
            case ProtocolInfo.CONTAINER_CLOSE_PACKET -> {
                int windowId = ((Packets.ContainerClosePacket) packet).windowid;
                resetCrafting();
                Object window = windows.get(windowId);
                if (window instanceof Tile[] tiles) {
                    for (Tile tile : tiles) {
                        Packets.TileEventPacket event = new Packets.TileEventPacket();
                        event.x = tile.x;
                        event.y = tile.y;
                        event.z = tile.z;
                        event.case1 = 1;
                        event.case2 = 0;
                        server.getPlayerManager().broadcastPacket(level.getPlayers(), event);
                    }
                } else if (window instanceof Tile tile && tile.isChest()) {
                    Packets.TileEventPacket event = new Packets.TileEventPacket();
                    event.x = tile.x;
                    event.y = tile.y;
                    event.z = tile.z;
                    event.case1 = 1;
                    event.case2 = 0;
                    server.getPlayerManager().broadcastPacket(level.getPlayers(), event);
                }
                removeWindow(windowId);

                Packets.ContainerClosePacket close = new Packets.ContainerClosePacket();
                close.windowid = windowId;
                dataPacket(close);
            }
            case ProtocolInfo.ENTITY_EVENT_PACKET -> handleEntityEvent((Packets.EntityEventPacket) packet);
            case ProtocolInfo.ENTITY_DATA_PACKET -> handleTileEntityData((Packets.EntityDataPacket) packet);
            case ProtocolInfo.REQUEST_CHUNK_PACKET -> {
                // Original server ignores client chunk requests and streams chunks itself.
            }
            case ProtocolInfo.MESSAGE_PACKET -> handleMessage((Packets.MessagePacket) packet);
            case ProtocolInfo.PLAYER_INPUT_PACKET -> {
                Packets.PlayerInputPacket input = (Packets.PlayerInputPacket) packet;
                isJumping = input.isJumping;
                isSneaking = input.isSneaking;
                if (entity != null) {
                    entity.moveForward = input.moveForward;
                    entity.moveStrafing = input.moveStrafe;
                }
                if (entity != null && entity.linkedEntity != 0) {
                    // Port of Player::handleDataPacket() PLAYER_INPUT_PACKET: sneaking dismounts.
                    if (isSneaking) {
                        entity.stopRiding();
                    } else if (entity.level == null || entity.level.getEntity(entity.linkedEntity) == null) {
                        entity.stopRiding();
                    }
                }
            }
            case ProtocolInfo.INTERACT_PACKET -> {
                if (!spawned) {
                    break;
                }
                Packets.InteractPacket interact = (Packets.InteractPacket) packet;
                interact.eid = eid;
                Map<String, Object> interactData = new LinkedHashMap<>();
                interactData.put("target", interact.target);
                interactData.put("eid", interact.eid);
                interactData.put("action", interact.action);
                craftingItems.clear();
                toCraft.clear();
                Entity target = server.getEntityManager().get(interact.target);
                if (target != null && entity != null && gamemode != 1 && !blocked
                        && entity.distanceSquared(target) <= 64) {
                    interactData.put("targetentity", interact.target);
                    interactData.put("entity", entity);
                    interactData.put("player", this);
                    if (server.dhandle("player.interact", interactData) != Boolean.FALSE) {
                        target.interactWith(entity, interact.action);
                    }
                }
            }
            case ProtocolInfo.ANIMATE_PACKET -> {
            }
            case ProtocolInfo.RESPAWN_PACKET -> {
                if (!spawned || entity == null || !entity.dead) {
                    break;
                }
                entity.dead = false;
                entity.health = 20;
                teleport(spawnPosition, true);
                Packets.SetHealthPacket health = new Packets.SetHealthPacket();
                health.health = 20;
                dataPacket(health);
            }
            default -> {
            }
        }
    }

    private void handleLogin(Packets.LoginPacket packet) {
        if (loggedIn) {
            return;
        }
        username = packet.username == null ? "" : packet.username;
        iusername = username.toLowerCase();
        if (username.isEmpty() || !username.matches("[A-Za-z0-9_]+") || iusername.length() > 16
                || iusername.equals("rcon") || iusername.equals("console") || iusername.equals("server")) {
            close("Bad username", false);
            return;
        }
        if (server.getClients().size() > server.getMaxClients() && !server.isOp(iusername)) {
            close("server is full!", false);
            return;
        }
        if (packet.protocol1 != ProtocolInfo.CURRENT_PROTOCOL) {
            Packets.LoginStatusPacket status = new Packets.LoginStatusPacket();
            status.status = packet.protocol1 < ProtocolInfo.CURRENT_PROTOCOL ? 1 : 2;
            directDataPacket(status);
            close("Incorrect protocol #" + packet.protocol1, false);
            return;
        }
        if (server.handle("player.connect", this) == Boolean.FALSE) {
            close("Unknown reason", false);
            return;
        }
        if (server.isWhitelist() && !server.isWhitelisted(iusername)) {
            close("Server is white-listed", false);
            return;
        }
        if (server.isBanned(iusername) || server.isIPBanned(ip)) {
            close("You are banned!", false);
            return;
        }
        Player existing = server.getPlayerManager().get(iusername);
        if (existing != null && existing != this) {
            existing.close("this player already in game", false);
        }

        loggedIn = true;
        data = PlayerData.load(server, iusername, username);
        gamemode = PlayerData.integer(data, "gamemode", server.getGamemode());

        Map<String, Object> position = PlayerData.map(data, "position");
        Level savedLevel = server.getLevelManager().get(PlayerData.string(position, "level"));
        if (savedLevel == null) {
            level = server.getLevelManager().getDefault();
            Map<String, Object> reset = new LinkedHashMap<>();
            reset.put("level", level.getName());
            reset.put("x", level.getSpawn().x());
            reset.put("y", level.getSpawn().y());
            reset.put("z", level.getSpawn().z());
            data.put("position", reset);
            position = reset;
        } else {
            level = savedLevel;
        }
        x = PlayerData.number(position, "x", x);
        y = PlayerData.number(position, "y", y);
        z = PlayerData.number(position, "z", z);
        yaw = (float) PlayerData.number(position, "yaw", yaw);
        pitch = (float) PlayerData.number(position, "pitch", pitch);
        Map<String, Object> savedSpawn = PlayerData.map(data, "spawn");
        Level spawnLevel = server.getLevelManager().get(PlayerData.string(savedSpawn, "level"));
        if (spawnLevel != null) {
            spawnPosition = new Position(PlayerData.number(savedSpawn, "x", spawnPosition.x()),
                    PlayerData.number(savedSpawn, "y", spawnPosition.y()),
                    PlayerData.number(savedSpawn, "z", spawnPosition.z()), spawnLevel);
        }

        server.getPlayerManager().add(this);
        if (server.handle("player.join", this) == Boolean.FALSE) {
            close("join cancelled", false);
            return;
        }

        inventory.clear();
        List<Object> savedInventory = PlayerData.list(data, "inventory");
        if ((gamemode & 0x01) == 0x01) {
            List<Object> creative = new ArrayList<>();
            for (int[] d : BlockRegistry.CREATIVE) {
                if ((gamemode & 0x02) == 0x02) {
                    creative.add(entry(0, 0, 1));
                } else {
                    creative.add(entry(d[0], d[1], 1));
                }
            }
            data.put("inventory", creative);
            savedInventory = creative;
        }
        for (int i = 0; i < savedInventory.size(); i++) {
            List<Object> entry = savedInventory.get(i) instanceof List<?> list ? castList(list) : new ArrayList<>();
            int id = entry.size() > 0 && entry.get(0) instanceof Number number ? number.intValue() : Material.AIR;
            int meta = entry.size() > 1 && entry.get(1) instanceof Number number ? number.intValue() : 0;
            int count = entry.size() > 2 && entry.get(2) instanceof Number number ? number.intValue() : 0;
            inventory.put(i, BlockRegistry.getItem(id, meta, count));
        }
        List<Object> savedArmor = PlayerData.list(data, "armor");
        for (int i = 0; i < armor.length && i < savedArmor.size(); i++) {
            List<Object> entry = savedArmor.get(i) instanceof List<?> list ? castList(list) : new ArrayList<>();
            int id = entry.size() > 0 && entry.get(0) instanceof Number number ? number.intValue() : Material.AIR;
            int meta = entry.size() > 1 && entry.get(1) instanceof Number number ? number.intValue() : 0;
            armor[i] = BlockRegistry.getItem(id, meta, id == Material.AIR ? 0 : 1);
        }
        data.put("caseusername", username);
        data.put("lastIP", ip);
        data.put("lastID", clientId);
        PlayerData.save(server, iusername, data);

        if ((gamemode & 0x01) == 0x01) {
            slot = 0;
        } else {
            List<Object> savedHotbar = PlayerData.list(data, "hotbar");
            for (int i = 0; i < hotbar.length && i < savedHotbar.size(); i++) {
                if (savedHotbar.get(i) instanceof Number number) {
                    hotbar[i] = number.intValue();
                }
            }
            slot = hotbar[0];
        }
        for (int i = 0; i < hotbar.length; i++) {
            if (hotbar[i] > 36) {
                hotbar[i] = -1;
            }
            if (hotbar[i] < -1) {
                hotbar[i] = -1;
            }
        }
        slotCount = PlayerData.integer(data, "slot-count", slotCount);
        data.put("slot-count", slotCount);
        Object savedAchievements = data.get("achievements");
        achievements.clear();
        if (savedAchievements instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                achievements.put(String.valueOf(entry.getKey()), Boolean.TRUE.equals(entry.getValue()));
            }
        } else if (savedAchievements instanceof List<?> list) {
            for (Object id : list) {
                achievements.put(String.valueOf(id), true);
            }
        }

        Packets.LoginStatusPacket status = new Packets.LoginStatusPacket();
        status.status = 0;
        dataPacket(status);

        Packets.StartGamePacket start = new Packets.StartGamePacket();
        start.seed = level.getSeed();
        start.generator = 0;
        start.gamemode = gamemode & 0x01;
        start.eid = 0;
        start.x = (float) x;
        start.y = (float) y;
        start.z = (float) z;
        dataPacket(start);

        entity = new Entity(level, server.nextEid(), Entity.ENTITY_PLAYER, 0, entityData(x, y, z, yaw, pitch));
        entity.player = this;
        entity.name = username;
        eid = entity.eid;
        server.getEntityManager().addRaw(entity);
        entity.health = Math.min(127, Math.max(-127, PlayerData.integer(data, "health", 20)));

        if (!level.getPlayers().contains(this)) {
            level.getPlayers().add(this);
        }

        Packets.SetSpawnPositionPacket spawn = new Packets.SetSpawnPositionPacket();
        spawn.x = (int) spawnPosition.x();
        spawn.y = (int) spawnPosition.y();
        spawn.z = (int) spawnPosition.z();
        dataPacket(spawn);

        Packets.SetTimePacket time = new Packets.SetTimePacket();
        time.time = level.getTime();
        time.started = !level.isTimeStopped();
        dataPacket(time);

        Console.info(username + "[/" + ip + ":" + port + "] logged in with entity id " + eid
                + " at (" + level.getName() + ", " + x + ", " + y + ", " + z + ")");
    }

    private static List<Object> castList(List<?> list) {
        return new ArrayList<>(list);
    }

    private static List<Object> entry(int id, int meta, int count) {
        List<Object> list = new ArrayList<>(3);
        list.add(id);
        list.add(meta);
        list.add(count);
        return list;
    }

    private static List<Object> entry(int id, int meta) {
        List<Object> list = new ArrayList<>(2);
        list.add(id);
        list.add(meta);
        return list;
    }

    private void handleReady(Packets.ReadyPacket packet) {
        if (!loggedIn) {
            return;
        }
        if (packet.status == 1) {
            if (spawned) {
                return;
            }
            spawned = true;
            teleport(new Position(x, y, z, level), true);

            Packets.SetHealthPacket health = new Packets.SetHealthPacket();
            health.health = entity.health;
            dataPacket(health);

            server.getPlayerManager().spawnAllPlayers(this);
            server.getPlayerManager().spawnToAllPlayers(this);

            sendArmor();
            for (String msg : server.getMotd().split("@n")) {
                sendChat(msg + "\n");
            }
            sendInventory();
            level.spawnEntitiesTo(this);
            sendSettings();
            server.schedule(50, () -> {
                if (connected) {
                    orderChunks();
                }
            }, false);
            blocked = false;
            server.handle("player.spawn", this);
            server.broadcastChat(username + " joined the game");
        } else if (packet.status == 2) {
            // chunk loaded ack
        }
    }

    private Map<String, Object> entityData(double x, double y, double z, float yaw, float pitch) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("player", this);
        data.put("x", x);
        data.put("y", y);
        data.put("z", z);
        data.put("yaw", (double) yaw);
        data.put("pitch", (double) pitch);
        return data;
    }

    private void handleMove(Packets.MovePlayerPacket packet) {
        if (!spawned || entity == null) {
            return;
        }
        if (sleeping != null) {
            return;
        }
        if (packet.messageIndex != null && packet.messageIndex <= lastMovement) {
            return;
        }
        lastMovement = packet.messageIndex == null ? lastMovement : packet.messageIndex;
        double nx = packet.x;
        double ny = packet.y;
        double nz = packet.z;
        double distance = Math.sqrt((nx - x) * (nx - x) + (ny - y) * (ny - y) + (nz - z) * (nz - z));
        boolean invalid = blocked || (!allowFlight && distance > 7)
                || server.handle("player.move", entity) == Boolean.FALSE;
        if (invalid) {
            if (lastCorrect != null && !entity.dead) {
                teleport(lastCorrect, false);
            }
            return;
        }
        x = nx;
        y = ny;
        z = nz;
        yaw = packet.yaw;
        pitch = packet.pitch;
        entity.x = nx;
        entity.y = ny;
        entity.z = nz;
        entity.yaw = packet.yaw;
        entity.pitch = packet.pitch;
        entity.headYaw = packet.bodyYaw;
        entity.updateAABB();
        if (level.isInfinite()) {
            // Make sure the chunk the player just entered exists before physics reads it.
            level.ensureChunkPopulated(((int) Math.floor(nx)) >> 4, ((int) Math.floor(nz)) >> 4);
        }
    }

    private void handleEquipment(Packets.PlayerEquipmentPacket packet) {
        if (!spawned) {
            return;
        }
        packet.eid = eid;
        if (packet.slot == 0) {
            slot = -1;
            broadcastEquipment(BlockRegistry.getItem(Material.AIR, 0, 0));
            return;
        } else if (packet.slot > 0) {
            packet.slot -= 9;
        }

        Item dataItem;
        if ((gamemode & 0x01) == 0) {
            dataItem = getSlot(packet.slot);
        } else if ((gamemode & 0x01) == 1) {
            int found = -1;
            for (int i = 0; i < BlockRegistry.CREATIVE.length; i++) {
                int[] d = BlockRegistry.CREATIVE[i];
                if (d[0] == packet.item && d[1] == packet.meta) {
                    found = i;
                }
            }
            if (found < 0) {
                return;
            }
            packet.slot = found;
            dataItem = getSlot(found);
        } else {
            return;
        }

        if ((gamemode & 0x01) == 0) {
            slot = packet.slot;
            boolean has = false;
            int slotPos = 0;
            int packetSlotPos = 0;
            for (int i = 0; i < slotCount; i++) {
                if (slot == hotbar[i]) {
                    slotPos = i;
                }
                if (packet.slot == hotbar[i]) {
                    packetSlotPos = i;
                    has = true;
                    break;
                }
            }
            if (!has) {
                slotPos = 0;
                System.arraycopy(hotbar, 0, hotbar, 1, hotbar.length - 1);
                hotbar[0] = slot;
            }
        } else {
            slot = packet.slot;
        }
        broadcastEquipment(dataItem);
        if (entity != null && entity.inAction) {
            entity.inAction = false;
            entity.inActionCounter = 0;
        }
    }

    private void handleArmorEquipment(Packets.PlayerArmorEquipmentPacket packet) {
        if (!spawned || blocked) {
            return;
        }
        resetCrafting();
        packet.eid = eid;
        for (int i = 0; i < 4; i++) {
            int s = packet.slots[i];
            Item incoming = (s == 0 || s == 255)
                    ? BlockRegistry.getItem(Material.AIR, 0, 0)
                    : BlockRegistry.getItem(s + 256, 0, 1);
            Item current = armor[i];
            if (current.getId() != Material.AIR && incoming.getId() == Material.AIR) {
                addItem(current.getId(), current.getMetadata(), 1, false);
                armor[i] = BlockRegistry.getItem(Material.AIR, 0, 0);
                packet.slots[i] = 255;
            } else if (incoming.getId() != Material.AIR && current.getId() == Material.AIR
                    && (hasItem(incoming.getId(), 0, false)) >= 0) {
                int invSlot = findArmorItem(incoming.getId());
                armor[i] = getSlot(invSlot);
                setSlot(invSlot, BlockRegistry.getItem(Material.AIR, 0, 0), false);
            } else if (incoming.getId() != Material.AIR && current.getId() != Material.AIR
                    && (current.getId() != incoming.getId() || current.getMetadata() != incoming.getMetadata())) {
                int invSlot = findArmorItem(incoming.getId());
                if (invSlot >= 0) {
                    Item item = armor[i];
                    armor[i] = getSlot(invSlot);
                    setSlot(invSlot, item, false);
                } else {
                    packet.slots[i] = 255;
                }
            } else {
                packet.slots[i] = 255;
            }
        }
        sendArmor();
        sendArmor(null);
        if (server.getPlayerManager() != null) {
            for (Player other : server.getPlayerManager().getAll()) {
                if (other != this) {
                    sendArmor(other);
                }
            }
        }
        if (entity.inAction) {
            entity.inAction = false;
            entity.inActionCounter = 0;
        }
    }

    private int findArmorItem(int type) {
        for (Map.Entry<Integer, Item> e : inventory.entrySet()) {
            if (e.getValue().getId() == type) {
                return e.getKey();
            }
        }
        return -1;
    }

    private void broadcastEquipment(Item item) {
        Packets.PlayerEquipmentPacket pk = new Packets.PlayerEquipmentPacket();
        pk.eid = eid;
        pk.item = item.getId();
        pk.meta = item.getMetadata();
        pk.slot = 0;
        for (Player p : level.getPlayers()) {
            if (p != this) {
                p.dataPacket(pk);
            }
        }
    }

    private void handleMessage(Packets.MessagePacket packet) {
        if (!spawned) {
            return;
        }
        String message = packet.message == null ? "" : packet.message;
        if (message.trim().isEmpty() || message.length() > 255) {
            return;
        }
        if (message.charAt(0) == '/') {
            server.runCommand(this, message.substring(1));
        } else {
            Map<String, Object> data = eventData("player", this, "message", message);
            if (server.handle("player.chat", data) != Boolean.FALSE) {
                Object edited = data.get("message");
                String out = edited == null ? message : String.valueOf(edited);
                server.broadcastChat("<" + username + "> " + out);
            }
        }
    }

    public void teleport(Position pos, boolean terrain) {
        if (pos == null || entity == null) {
            return;
        }
        if (server.dhandle("player.teleport", eventData("player", this, "target", pos)) == Boolean.FALSE) {
            return;
        }
        x = pos.x();
        y = pos.y();
        z = pos.z();
        entity.x = x;
        entity.y = y;
        entity.z = z;
        lastCorrect = pos;

        Packets.SetEntityMotionPacket motion = new Packets.SetEntityMotionPacket();
        motion.eid = 0;
        dataPacket(motion);

        Packets.MovePlayerPacket move = new Packets.MovePlayerPacket();
        move.eid = 0;
        move.x = (float) x;
        move.y = (float) y;
        move.z = (float) z;
        move.yaw = yaw;
        move.pitch = pitch;
        move.bodyYaw = yaw;
        dataPacket(move);

        if (terrain) {
            if (level.isInfinite()) {
                level.ensureChunkPopulated(((int) Math.floor(x)) >> 4, ((int) Math.floor(z)) >> 4);
            }
            orderChunks();
            getNextChunk();
        }
    }

    // ------------------------------------------------------------- world view

    public void orderChunks() {
        if (entity == null || !connected) {
            return;
        }
        int cx = ((int) Math.floor(entity.x)) >> 4;
        int cz = ((int) Math.floor(entity.z)) >> 4;
        chunksOrder.clear();
        chunkDist.clear();
        lastOrderX = cx;
        lastOrderZ = cz;
        if (level.isInfinite()) {
            // Stream chunks in a radius around the player; chunks that leave the radius are
            // forgotten so they are sent again when the player comes back.
            int radius = server.getProperties().getInt("infinite-world-radius", 4);
            if (radius < 1) {
                radius = 1;
            } else if (radius > 15) {
                radius = 15;
            }
            java.util.Iterator<String> it = chunksLoaded.iterator();
            while (it.hasNext()) {
                String[] parts = it.next().split(":");
                int kx = Integer.parseInt(parts[0]);
                int kz = Integer.parseInt(parts[1]);
                if (Math.abs(kx - cx) > radius || Math.abs(kz - cz) > radius) {
                    it.remove();
                }
            }
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    String key = (cx + dx) + ":" + (cz + dz);
                    if (!chunksLoaded.contains(key)) {
                        chunksOrder.add(key);
                        chunkDist.put(key, Math.sqrt(dx * (double) dx + dz * (double) dz));
                    }
                }
            }
        } else {
            // Legacy finite world: the whole 16x16 chunk grid is sent once.
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    double dist = Math.sqrt((x - cx) * (double) (x - cx) + (z - cz) * (double) (z - cz));
                    String key = x + ":" + z;
                    if (!chunksLoaded.contains(key)) {
                        chunksOrder.add(key);
                        chunkDist.put(key, dist);
                    }
                }
            }
        }
        chunksOrder.sort(Comparator.comparingDouble(chunkDist::get));
    }

    public void getNextChunk() {
        if (!connected || entity == null) {
            return;
        }
        int currentChunkX = ((int) Math.floor(entity.x)) >> 4;
        int currentChunkZ = ((int) Math.floor(entity.z)) >> 4;
        if (lastOrderX != currentChunkX || lastOrderZ != currentChunkZ) {
            orderChunks();
        }
        if (!chunkCount.isEmpty()) {
            boolean waiting = false;
            for (int seq : chunkCount) {
                if (recoveryQueue.containsKey(seq) || resendQueue.containsKey(seq)) {
                    waiting = true;
                    break;
                }
            }
            if (waiting) {
                server.schedule(MAX_CHUNK_RATE, () -> {
                    if (connected) {
                        getNextChunk();
                    }
                }, false);
                return;
            }
            chunkCount.clear();
        }

        // Port of Player::getNextChunk(): the tiles of the previously sent chunk are spawned
        // here, i.e. only after every fragment of that chunk has been acknowledged and at
        // least MAX_CHUNK_RATE ticks have passed (same order as the PHP server).
        if (lastChunk != null) {
            level.spawnTilesInChunk(this, lastChunk[0], lastChunk[1]);
            lastChunk = null;
        }

        if (chunksOrder.isEmpty()) {
            server.schedule(40, () -> {
                if (connected) {
                    getNextChunk();
                }
            }, false);
            return;
        }

        String key = chunksOrder.remove(0);
        chunkDist.remove(key);
        chunksLoaded.add(key);
        String[] parts = key.split(":");
        int chunkX = Integer.parseInt(parts[0]);
        int chunkZ = Integer.parseInt(parts[1]);
        int yndex = 0xFF;

        // Infinite worlds: generate (and populate) the chunk on demand before sending it.
        level.ensureChunkPopulated(chunkX, chunkZ);
        Packets.ChunkDataPacket chunk = new Packets.ChunkDataPacket();
        chunk.chunkX = chunkX;
        chunk.chunkZ = chunkZ;
        chunk.data = level.getOrderedChunk(chunkX, chunkZ, yndex);
        List<Integer> counts = dataPacket(chunk);
        if (counts == null) {
            return;
        }
        chunkCount.clear();
        chunkCount.addAll(counts);
        lastChunk = new int[]{chunkX, chunkZ};

        server.schedule(MAX_CHUNK_RATE, () -> {
            if (connected) {
                getNextChunk();
            }
        }, false);
    }

    // --------------------------------------------------------- block actions

    private Block blockAt(int bx, int by, int bz) {
        int[] b = level.getBlock(bx, by, bz);
        return BlockRegistry.get(b[0], b[1]).position(level, bx, by, bz);
    }

    public void cancelAction(Block block, boolean sendInventory) {
        Packets.UpdateBlockPacket pk = new Packets.UpdateBlockPacket();
        pk.x = block.x;
        pk.y = block.y;
        pk.z = block.z;
        pk.block = block.id;
        pk.meta = block.getMetadata();
        dataPacket(pk);
        if (sendInventory) {
            sendInventorySlot(slot);
        }
    }

    /** Port of BlockAPI::playerBlockAction(). */
    private boolean activateBucket(Item item, Block block, Block target) {
        if (item.getMetadata() == 0) {
            if (target.isLiquid() && target.getMetadata() == 0) {
                level.setBlock(target.x, target.y, target.z, Material.AIR, 0);
                level.updateNeighborsAt(target.x, target.y, target.z, target.getId());
                if ((gamemode & 0x01) == 0) {
                    int collected = switch (target.getId()) {
                        case Material.WATER, Material.STILL_WATER -> Material.WATER;
                        case Material.LAVA, Material.STILL_LAVA -> Material.LAVA;
                        default -> 0;
                    };
                    item.setMeta(collected);
                }
                return true;
            }
        } else if (item.getMetadata() == Material.WATER) {
            if (block.getId() == Material.AIR || block.isLiquid()) {
                level.setBlock(block.x, block.y, block.z, Material.WATER, 0);
                level.updateNeighborsAt(block.x, block.y, block.z, Material.WATER);
                io.nostalgiacore.material.LiquidBlock.onPlace(level, block.x, block.y, block.z, Material.WATER);
                if ((gamemode & 0x01) == 0) {
                    item.setMeta(0);
                }
                return true;
            }
        } else if (item.getMetadata() == Material.LAVA) {
            if (block.getId() == Material.AIR || block.isLiquid()) {
                level.setBlock(block.x, block.y, block.z, Material.LAVA, 0);
                level.updateNeighborsAt(block.x, block.y, block.z, Material.LAVA);
                io.nostalgiacore.material.LiquidBlock.onPlace(level, block.x, block.y, block.z, Material.LAVA);
                if ((gamemode & 0x01) == 0) {
                    item.setMeta(0);
                }
                return true;
            }
        }
        return false;
    }

    public void playerBlockAction(Position pos, int face, double fx, double fy, double fz) {
        if (face < 0 || face > 5) {
            return;
        }
        Block target = blockAt((int) pos.x(), (int) pos.y(), (int) pos.z());
        Block block = target.getSide(face);
        Item item = getSlot(slot);

        Map<String, Object> base = eventData("player", this, "block", block, "target", target, "item", item);
        if (target.getId() == Material.AIR && server.dhandle("player.block.place.invalid", base) != Boolean.TRUE) {
            if (server.dhandle("player.block.place.bypass", base) != Boolean.TRUE) {
                cancelAction(target, true);
                cancelAction(block, true);
                return;
            }
        }

        Map<String, Object> touch = new LinkedHashMap<>(base);
        touch.put("type", "place");
        if (server.dhandle("player.block.touch", touch) == Boolean.FALSE) {
            if (server.dhandle("player.block.place.bypass", base) != Boolean.TRUE) {
                cancelAction(block, false);
                return;
            }
        }

        if (target.isActivable() && (server.dhandle("player.block.activate", base) != Boolean.FALSE
                && target.onActivate(item, this))) {
            return;
        }

        if ((gamemode & 0x02) == 0x02) {
            if (server.dhandle("player.block.place.bypass", base) != Boolean.TRUE) {
                cancelAction(block, false);
                return;
            }
        }

        if (block.y > 127 || block.y < 0) {
            return;
        }

        if (item.getId() == Material.BUCKET && activateBucket(item, block, target)) {
            return;
        }
        if (item.getId() == Material.FLINT_STEEL) {
            if ((gamemode & 0x01) == 0) {
                item.useOn(false);
                if (item.getMetadata() >= item.getMaxDurability()) {
                    setSlot(slot, BlockRegistry.getItem(Material.AIR, 0, 0), false);
                }
            }
            if (block.getId() == Material.AIR && target.isSolid()) {
                // Port of FlintSteelItem::onActivate() + FireBlock::onPlace().
                level.fastSetBlockUpdate(block.x, block.y, block.z, Material.FIRE, 0, false, true);
                io.nostalgiacore.material.BlockUpdate.onPlace(level, block.x, block.y, block.z);
                return;
            }
        }

        Block hand;
        if (item.isPlaceable()) {
            hand = item.getBlock();
            hand.position(level, block.x, block.y, block.z);
        } else if (block.getId() == Material.FIRE) {
            level.setBlock(block.x, block.y, block.z, Material.AIR, 0);
            return;
        } else {
            cancelAction(block, false);
            return;
        }

        if (!(block.isReplaceable() || (hand.getId() == Material.SLAB && block.getId() == Material.SLAB)
                || (hand.getId() == Material.WOOD_SLAB && block.getId() == Material.WOOD_SLAB))) {
            cancelAction(block, false);
            return;
        }

        if (target.isReplaceable()) {
            block = target;
            hand.position(level, block.x, block.y, block.z);
        }

        if (hand.isSolid() && entity.inBlock(block) && hand.getId() != Material.BED_BLOCK) {
            cancelAction(block, false);
            return;
        }

        if (server.dhandle("player.block.place", base) == Boolean.FALSE) {
            cancelAction(block, true);
            return;
        }
        if (!hand.place(item, this, block, target, face, fx, fy, fz)) {
            cancelAction(block, false);
            return;
        }
        // Port of the $updateBlocksAround=true writes done by the block place() methods.
        int placedId = level.getBlockId(block.x, block.y, block.z);
        level.updateNeighborsAt(block.x, block.y, block.z, placedId);
        if (io.nostalgiacore.material.LiquidBlock.isLiquid(placedId)) {
            io.nostalgiacore.material.LiquidBlock.onPlace(level, block.x, block.y, block.z, placedId);
        }

        if ((gamemode & 0x01) == 0) {
            item.setCount(item.getCount() - 1);
            if (item.getCount() <= 0) {
                setSlot(slot, BlockRegistry.getItem(Material.AIR, 0, 0), false);
            }
        }
    }

    private void dropBlockDrops(Block target, List<int[]> drops) {
        for (int[] drop : drops) {
            Item dropItem = BlockRegistry.getItem(drop[0] & 0xFFFF, drop[1] & 0xFFFF, drop[2] & 0xFF);
            level.dropItem(new Position(target.x + 0.5, target.y, target.z + 0.5, level), dropItem, 10);
        }
    }

    /** Builds an event data map from alternating key/value arguments. */
    private static Map<String, Object> eventData(Object... pairs) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            data.put((String) pairs[i], pairs[i + 1]);
        }
        return data;
    }

    /** Port of BlockAPI::playerBlockBreak(). */
    public void playerBlockBreak(Position pos) {
        Block target = blockAt((int) pos.x(), (int) pos.y(), (int) pos.z());
        Item item = getSlot(slot);

        Map<String, Object> base = eventData("player", this, "target", target, "item", item);
        Map<String, Object> touch = new LinkedHashMap<>(base);
        touch.put("type", "break");
        if (server.dhandle("player.block.touch", touch) == Boolean.FALSE) {
            if (server.dhandle("player.block.break.bypass", base) != Boolean.TRUE) {
                cancelAction(target, false);
                return;
            }
        }

        double now = now();
        if ((!target.isBreakable(item, this) && server.dhandle("player.block.break.invalid", base) != Boolean.TRUE)
                || (gamemode & 0x02) == 0x02
                || (lastBreak + getLag() / 1000.0) + target.getBreakTime(item, this) - 0.2 >= now) {
            if (server.dhandle("player.block.break.bypass", base) != Boolean.TRUE) {
                cancelAction(target, false);
                return;
            }
        }
        lastBreak = now;

        List<int[]> drops;
        if (server.dhandle("player.block.break", base) != Boolean.FALSE) {
            drops = target.getDrops(item, this);
            if (!target.onBreak(item, this)) {
                cancelAction(target, false);
                return;
            }
            if ((gamemode & 0x01) == 0 && item.useOn(false) && item.getMetadata() >= item.getMaxDurability()) {
                setSlot(slot, BlockRegistry.getItem(Material.AIR, 0, 0), false);
            }
        } else {
            cancelAction(target, false);
            return;
        }
        if ((gamemode & 0x01) == 0 && drops != null && !drops.isEmpty()) {
            dropBlockDrops(target, drops);
        }
        level.updateNeighborsAt(target.x, target.y, target.z, target.getId());
    }

    public double getLag() {
        return 0;
    }

    /** Port of Player::craftItems(). */
    private boolean craftItems(Map<Integer, Item> craft, Map<Integer, Item> recipe, int type) {
        int resultId = 0;
        boolean metaInit = true;
        boolean metaMismatch = false;
        int meta = 0;
        int total = 0;
        for (Map.Entry<Integer, Item> e : craft.entrySet()) {
            if (e.getKey() == -1) {
                continue;
            }
            Item item = e.getValue();
            resultId = item.getId();
            if (metaInit) {
                meta = item.getMetadata();
                metaInit = false;
            } else if (item.getMetadata() != meta) {
                metaMismatch = true;
            }
            total += item.getCount();
        }
        int craftMeta = metaMismatch ? -1 : meta;

        Map<Integer, int[]> recipeItems = new LinkedHashMap<>();
        for (Item item : recipe.values()) {
            int[] existing = recipeItems.get(item.getId());
            if (existing == null) {
                recipeItems.put(item.getId(), new int[]{item.getId(), item.getMetadata(), item.getCount()});
            } else {
                if (item.getMetadata() != existing[1]) {
                    existing[1] = -1;
                }
                existing[2] += item.getCount();
            }
        }

        List<int[]> aggregated = new ArrayList<>();
        for (int[] it : recipeItems.values()) {
            aggregated.add(new int[]{it[0], it[1], it[2]});
        }

        boolean res = CraftingRecipes.canCraft(new int[]{resultId, craftMeta, total}, aggregated, type);
        if (!res && type == 1) {
            res = CraftingRecipes.canCraft(new int[]{resultId, craftMeta, total}, aggregated, 0);
        }

        if (res) {
            for (Map.Entry<Integer, Item> e : recipe.entrySet()) {
                item_remove:
                {
                    Item s = getSlot(e.getKey());
                    s.setCount(s.getCount() - e.getValue().getCount());
                    if (s.getCount() <= 0) {
                        setSlot(e.getKey(), BlockRegistry.getItem(Material.AIR, 0, 0), false);
                    }
                }
            }
            for (Map.Entry<Integer, Item> e : craft.entrySet()) {
                if (e.getKey() == -1) {
                    continue;
                }
                Item item = e.getValue();
                Item s = getSlot(e.getKey());
                if (s.getCount() <= 0 || s.getId() == Material.AIR) {
                    setSlot(e.getKey(), BlockRegistry.getItem(item.getId(), item.getMetadata(), item.getCount()), false);
                } else if (s.getId() == item.getId() && s.getMetadata() == item.getMetadata()
                        && s.getCount() + item.getCount() <= s.getMaxStackSize()) {
                    setSlot(e.getKey(), BlockRegistry.getItem(item.getId(), item.getMetadata(), s.getCount() + item.getCount()), false);
                } else {
                    // Original drops the leftover item entity here; suppressed for this phase.
                }
            }
            sendInventory();
            return true;
        }
        return false;
    }

    private void handleUseItem(Packets.UseItemPacket packet) {
        if (entity == null) {
            return;
        }
        Position blockVector = new Position(packet.x, packet.y, packet.z, level);
        if ((!spawned || blocked) && packet.face >= 0 && packet.face <= 5) {
            Block target = blockAt(packet.x, packet.y, packet.z);
            Block block = target.getSide(packet.face);
            sendBlockUpdate(target);
            sendBlockUpdate(block);
            return;
        }
        resetCrafting();
        packet.eid = eid;

        if (packet.face >= 0 && packet.face <= 5) {
            if (entity.inAction) {
                entity.inAction = false;
                entity.inActionCounter = 0;
            }
            double dist = Math.sqrt((packet.x - entity.x) * (packet.x - entity.x)
                    + (packet.y - entity.y) * (packet.y - entity.y)
                    + (packet.z - entity.z) * (packet.z - entity.z));
            if (blocked || dist > 10) {
                // resend below
            } else {
                Item held = getSlot(slot);
                if (held.getId() != packet.item || (!held.isTool() && held.getMetadata() != packet.meta)) {
                    sendInventorySlot(slot);
                } else {
                    playerBlockAction(blockVector, packet.face, packet.fx, packet.fy, packet.fz);
                    return;
                }
            }
            Block target = blockAt(packet.x, packet.y, packet.z);
            Block block = target.getSide(packet.face);
            sendBlockUpdate(target);
            sendBlockUpdate(block);
        } else if (packet.face == 0xff) {
            Item slotItem = getHeldItem();
            if (slotItem.getId() == Material.SNOWBALL || slotItem.getId() == Material.EGG) {
                double x = packet.x * 0.000030518;
                double y = packet.y * 0.000030518;
                double z = packet.z * 0.000030518;
                double d = Math.sqrt(x * x + y * y + z * z);
                if (d >= 0.0001) {
                    double shootX = x / d;
                    double shootY = y / d;
                    double shootZ = z / d;
                    int type = slotItem.getId() == Material.EGG
                            ? Entity.OBJECT_EGG : Entity.OBJECT_SNOWBALL;
                    if ((gamemode & 0x01) == 0) {
                        if (slotItem.getCount() == 1) {
                            inventory.put(slot, BlockRegistry.getItem(Material.AIR, 0, 0));
                        } else {
                            slotItem.setCount(slotItem.getCount() - 1);
                        }
                    }
                    spawnProjectile(type, shootX, shootY, shootZ, 1.5, 1.0);
                }
            } else {
                entity.inAction = true;
                entity.inActionCounter = 0;
                startAction = true;
                startActionCounter = 0;
            }
        }
    }

    private Projectile spawnProjectile(int type, double dirX, double dirY, double dirZ, double power, double spread) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", entity.x);
        data.put("y", entity.y + 1.62);
        data.put("z", entity.z);
        data.put("yaw", (double) entity.yaw);
        data.put("pitch", (double) entity.pitch);
        data.put("shooter", eid);
        Projectile projectile;
        if (type == Entity.OBJECT_EGG) {
            projectile = new io.nostalgiacore.entity.object.ThrownEgg(level, server.nextEid(),
                    Entity.ENTITY_OBJECT, type, data);
        } else {
            projectile = new io.nostalgiacore.entity.object.ThrownSnowball(level, server.nextEid(),
                    Entity.ENTITY_OBJECT, type, data);
        }
        projectile.shooterEID = eid;
        double yawRad = Math.toRadians(entity.yaw);
        projectile.x = entity.x - Math.cos(yawRad) * 0.16;
        projectile.y = entity.y + 1.62 - 0.1;
        projectile.z = entity.z - Math.cos(yawRad) * 0.16;
        projectile.updateAABB();
        projectile.yaw = entity.yaw;
        projectile.pitch = entity.pitch;
        projectile.shoot(dirX, dirY, dirZ, power, spread);
        level.addEntity(projectile);
        level.spawnToAll(projectile);
        return projectile;
    }

    private void sendBlockUpdate(Block block) {
        Packets.UpdateBlockPacket pk = new Packets.UpdateBlockPacket();
        pk.x = block.x;
        pk.y = block.y;
        pk.z = block.z;
        pk.block = block.id;
        pk.meta = block.getMetadata();
        dataPacket(pk);
    }

    private void handleRemoveBlock(Packets.RemoveBlockPacket packet) {
        Position blockVector = new Position(packet.x, packet.y, packet.z, level);
        double dist = Math.sqrt((packet.x - entity.x) * (packet.x - entity.x)
                + (packet.y - entity.y) * (packet.y - entity.y)
                + (packet.z - entity.z) * (packet.z - entity.z));
        if (!spawned || blocked || dist > 8) {
            sendBlockUpdate(blockAt(packet.x, packet.y, packet.z));
            return;
        }
        resetCrafting();
        playerBlockBreak(blockVector);
    }

    private void handleDropItem(Packets.DropItemPacket packet) {
        if (!spawned || blocked) {
            return;
        }
        if ((gamemode & 0x01) == 1) {
            Console.warn(iusername + " tried dropping item while in creative!");
            return;
        }
        packet.eid = eid;
        int[] prev = packet.item;
        Item held = getSlot(slot);
        boolean sendOnDrop = false;
        if (prev[0] != held.getId() || prev[1] != held.getMetadata()) {
            if (inventory.size() >= 36) {
                boolean space = false;
                for (Item item : inventory.values()) {
                    if (item.getId() == 0) {
                        space = true;
                        break;
                    }
                }
                if (!space) {
                    toCraft.put(0, BlockRegistry.getItem(prev[0], prev[1], prev[2]));
                    lastCraft = now();
                    return;
                }
                sendOnDrop = true;
            } else {
                sendOnDrop = true;
            }
        }
        resetCrafting();
        Map<String, Object> dropData = eventData("eid", packet.eid, "unknown", packet.unknown, "item", held, "player", this);
        if (server.handle("player.drop", dropData) != Boolean.FALSE) {
            double f1 = 0.3;
            double sX = -Math.sin(Math.toRadians(entity.yaw)) * Math.cos(Math.toRadians(entity.pitch)) * f1;
            double sZ = Math.cos(Math.toRadians(entity.yaw)) * Math.cos(Math.toRadians(entity.pitch)) * f1;
            double sY = -Math.sin(Math.toRadians(entity.pitch)) * f1 + 0.1;
            double f2 = 0.02;
            double f3 = Math.random() * Math.PI * 2.0;
            f2 *= Math.random();
            sX += Math.cos(f3) * f2;
            sY += (Math.random() - Math.random()) * 0.1;
            sZ += Math.sin(f3) * f2;
            level.dropItemRawPos(entity.x, entity.y - 0.3 + entity.height - 0.12, entity.z, held, sX, sY, sZ);
        } else {
            sendInventory();
        }
        setSlot(slot, BlockRegistry.getItem(Material.AIR, 0, 0), sendOnDrop);
        if (entity.inAction) {
            entity.inAction = false;
            entity.inActionCounter = 0;
        }
    }

    private void handleContainerSetSlot(Packets.ContainerSetSlotPacket packet) {
        if (!spawned || blocked) {
            return;
        }
        double now = now();
        if (lastCraft <= now - 1) {
            toCraft.clear();
            if (!craftMarker) {
                craftType = 0;
            }
            craftingItems.clear();
        }
        if (packet.windowid != 0) {
            resetCrafting();
            handleTileSetSlot(packet);
            return;
        }
        int[] packetItem = packet.item; // {id, meta, count}
        int pId = packetItem[0];
        int pMeta = packetItem[1];
        int pCount = packetItem[2];

        boolean craft = false;
        Item slotItem = getSlot(packet.slot);
        boolean same = slotItem.getId() == pId && slotItem.getMetadata() == pMeta;
        if (slotItem.getCount() >= pCount && (same || (pId == Material.AIR && pCount == 0))
                && !craftingItems.containsKey(packet.slot)) {
            Item use = BlockRegistry.getItem(slotItem.getId(), slotItem.getMetadata(), slotItem.getCount() - pCount);
            craftingItems.put(packet.slot, use);
            craft = true;
        } else if (slotItem.getCount() <= pCount && (slotItem.getId() == Material.AIR || same)) {
            Item craftItem = BlockRegistry.getItem(pId, pMeta, pCount - slotItem.getCount());
            if (toCraft.isEmpty() && !craftMarker) {
                craftType = 0;
                craftMarker = true;
            }
            toCraft.put(packet.slot, craftItem);
            craft = true;
        } else if (toCraft.isEmpty()
                && slotItem.getCount() > 0 && slotItem.getId() > Material.AIR && !same) {
            Item craftItem = BlockRegistry.getItem(pId, pMeta, pCount);
            if (!craftMarker) {
                craftType = 0;
                craftMarker = true;
            }
            Item use = BlockRegistry.getItem(slotItem.getId(), slotItem.getMetadata(), slotItem.getCount());
            craftingItems.put(packet.slot, use);
            toCraft.put(packet.slot, craftItem);
            craft = true;
        }

        if (craft) {
            lastCraft = now;
        }
        if (craft && !craftingItems.isEmpty() && !toCraft.isEmpty()) {
            boolean res = craftItems(toCraft, craftingItems, craftType);
            if (!res) {
                sendInventory();
                toCraft.clear();
                craftMarker = false;
                craftType = 0;
            } else {
                toCraft.clear();
            }
            craftingItems.clear();
        }
    }

    /** Port of the window &gt; 0 branch of the CONTAINER_SET_SLOT_PACKET handler. */
    private void handleTileSetSlot(Packets.ContainerSetSlotPacket packet) {
        Object window = windows.get(packet.windowid);
        if (window instanceof Tile[] tiles) {
            Tile tile;
            int slotNumber;
            int offset;
            if (packet.slot >= 0 && packet.slot < Tile.CHEST_SLOTS) {
                tile = tiles[0];
                slotNumber = packet.slot;
                offset = 0;
            } else if (packet.slot >= Tile.CHEST_SLOTS && packet.slot <= (Tile.CHEST_SLOTS << 1)) {
                tile = tiles[1];
                slotNumber = packet.slot - Tile.CHEST_SLOTS;
                offset = Tile.CHEST_SLOTS;
            } else {
                return;
            }
            Item item = BlockRegistry.getItem(packet.item[0], packet.item[1], packet.item[2]);
            Item slotItem = tile.getSlot(slotNumber);
            if (!moveContainerItem(item, slotItem)) {
                return;
            }
            tile.setSlot(slotNumber, item, true, offset);
        } else if (window instanceof Tile tile) {
            if ((!tile.isChest() && !tile.isFurnace()) || packet.slot < 0
                    || (tile.isChest() && packet.slot >= Tile.CHEST_SLOTS)
                    || (tile.isFurnace() && packet.slot >= Tile.FURNACE_SLOTS)) {
                return;
            }
            Item item = BlockRegistry.getItem(packet.item[0], packet.item[1], packet.item[2]);
            Item slotItem = tile.getSlot(packet.slot);
            if (!moveContainerItem(item, slotItem)) {
                return;
            }
            tile.setSlot(packet.slot, item);
        }
    }

    /** Shared inventory/tile slot transfer used by the container handlers. */
    private boolean moveContainerItem(Item item, Item slotItem) {
        if (item.getId() != Material.AIR && slotItem.getId() == item.getId()) {
            if (slotItem.getCount() < item.getCount()) {
                return removeItem(item.getId(), item.getMetadata(), item.getCount() - slotItem.getCount(), false);
            } else if (slotItem.getCount() > item.getCount()) {
                addItem(item.getId(), item.getMetadata(), slotItem.getCount() - item.getCount(), false);
            }
        } else {
            if (!removeItem(item.getId(), item.getMetadata(), item.getCount(), false)) {
                return false;
            }
            addItem(slotItem.getId(), slotItem.getMetadata(), slotItem.getCount(), false);
        }
        return true;
    }

    private void handlePlayerAction(Packets.PlayerActionPacket packet) {
        if (!spawned || blocked) {
            return;
        }
        packet.eid = eid;
        resetCrafting();
        if (packet.action == 5) {
            if (entity.inAction) {
                int arrowSlot = hasItem(Material.ARROW, 0, false);
                Item held = getSlot(slot);
                if (held.getId() == Material.BOW
                        && ((gamemode & 0x01) == 0x01 || arrowSlot != -1)) {
                    if (startAction) {
                        int initialPower = entity.inActionCounter;
                        double power = initialPower / 20.0;
                        power = (power * power + power * 2) / 3;
                        if (power >= 0.1) {
                            if (power > 1) {
                                power = 1;
                            }
                            double yawRad = Math.toRadians(entity.yaw);
                            double pitchRad = Math.toRadians(entity.pitch);
                            double dirX = -Math.sin(yawRad) * Math.cos(pitchRad);
                            double dirZ = Math.cos(yawRad) * Math.cos(pitchRad);
                            double dirY = -Math.sin(pitchRad);
                            spawnProjectile(Entity.OBJECT_ARROW, dirX, dirY, dirZ,
                                    (power + power) * 1.5, 1.0);
                            if ((gamemode & 0x01) == 0) {
                                Item bow = getSlot(slot);
                                bow.setMeta(bow.getMetadata() + 1);
                                if (bow.getMetadata() >= bow.getMaxDurability()) {
                                    inventory.put(slot, BlockRegistry.getItem(Material.AIR, 0, 0));
                                }
                                removeItem(Material.ARROW, 0, 1, false);
                                sendInventory();
                            }
                        }
                    }
                }
            }
            startAction = false;
            entity.inAction = false;
            entity.inActionCounter = 0;
        } else if (packet.action == 6) {
            // get out of bed
        }
    }

    private void handleEntityEvent(Packets.EntityEventPacket packet) {
        if (!spawned || blocked) {
            return;
        }
        packet.eid = eid;
        resetCrafting();
        if (entity.inAction) {
            entity.inAction = false;
            entity.inActionCounter = 0;
        }
        if (packet.event == 9) {
            Item slotItem = getSlot(slot);
            int foodHeal = slotItem.getFoodHeal();
            if (entity.health < 20 && foodHeal != 0) {
                Packets.EntityEventPacket pk = new Packets.EntityEventPacket();
                pk.eid = 0;
                pk.event = 9;
                dataPacket(pk);
                entity.health = Math.min(20, entity.health + foodHeal);
                slotItem.setCount(slotItem.getCount() - 1);
                if (slotItem.getCount() <= 0) {
                    setSlot(slot, BlockRegistry.getItem(Material.AIR, 0, 0), false);
                }
                if (slotItem.getId() == Material.MUSHROOM_STEW || slotItem.getId() == Material.BEETROOT_SOUP) {
                    addItem(Material.BOWL, 0, 1, false);
                }
            }
        }
    }

    /** Port of the ENTITY_DATA_PACKET (sign edit) branch of Player::handleDataPacket(). */
    private void handleTileEntityData(Packets.EntityDataPacket packet) {
        if (!spawned || blocked) {
            return;
        }
        resetCrafting();
        Tile tile = level.getTile(packet.x, packet.y, packet.z);
        if (tile == null || !tile.isSign()) {
            return;
        }
        Object creator = tile.data.get("creator");
        if (creator == null || !username.equals(String.valueOf(creator))) {
            tile.spawn(this);
            return;
        }
        try {
            Map<String, Object> root = io.nostalgiacore.util.Nbt.read(packet.namedtag);
            if (!(root.get("value") instanceof Map<?, ?> compound)) {
                tile.spawn(this);
                return;
            }
            if (!Tile.CLASS_SIGN.equals(compound.get("id"))) {
                tile.spawn(this);
                return;
            }
            tile.setText(text(compound.get("Text1")), text(compound.get("Text2")),
                    text(compound.get("Text3")), text(compound.get("Text4")));
        } catch (java.io.IOException e) {
            tile.spawn(this);
        }
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    // ---------------------------------------------------------------- display

    public void sendInventory() {
        if ((gamemode & 0x01) == 1) {
            return;
        }
        Packets.ContainerSetContentPacket pk = new Packets.ContainerSetContentPacket();
        pk.windowid = 0;
        for (Item item : inventory.values()) {
            pk.slots.add(new int[]{item.getId(), item.getMetadata(), item.getCount()});
        }
        for (int h : hotbar) {
            pk.hotbar.add(h <= -1 ? -1 : h + 9);
        }
        dataPacket(pk);
    }

    public void sendSettings() {
        int flags = 0;
        if ((gamemode & 0x02) == 0x02) {
            flags |= 0x01;
        }
        flags |= 0x20;
        Packets.AdventureSettingsPacket pk = new Packets.AdventureSettingsPacket();
        pk.flags = flags;
        dataPacket(pk);
    }

    public void sendArmor() {
        sendArmor(this);
    }

    /** Port of Player::sendArmor($player = false). */
    public void sendArmor(Player target) {
        int[] slots = new int[4];
        for (int i = 0; i < 4; ++i) {
            Item part = armor[i];
            if (part != null && part.getId() > Material.AIR) {
                slots[i] = part.getId() != Material.AIR ? part.getId() - 256 : 0;
            } else {
                armor[i] = BlockRegistry.getItem(Material.AIR, 0, 0);
                slots[i] = 255;
            }
        }
        if (target != null) {
            if (target == this) {
                Packets.ContainerSetContentPacket pk = new Packets.ContainerSetContentPacket();
                pk.windowid = 0x78;
                for (int i = 0; i < 4; i++) {
                    Item item = armor[i] != null ? armor[i] : BlockRegistry.getItem(Material.AIR, 0, 0);
                    pk.slots.add(new int[]{item.getId(), item.getMetadata(), item.getCount()});
                }
                dataPacket(pk);
            } else {
                Packets.PlayerArmorEquipmentPacket pk = new Packets.PlayerArmorEquipmentPacket();
                pk.eid = eid;
                pk.slots = slots;
                target.dataPacket(pk);
            }
        } else {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("player", this);
            data.put("eid", eid);
            data.put("slots", slots);
            server.dhandle("player.armor", data);
        }
    }

    public void sendChat(String message) {
        Packets.ChatPacket pk = new Packets.ChatPacket();
        pk.message = message;
        dataPacket(pk);
    }

    /** Port of Player::save(). */
    public void save() {
        if (entity == null || data == null) {
            return;
        }
        Map<String, Object> position = new LinkedHashMap<>();
        position.put("level", entity.level.getName());
        position.put("x", entity.x);
        position.put("y", entity.y);
        position.put("z", entity.z);
        position.put("yaw", entity.yaw);
        position.put("pitch", entity.pitch);
        data.put("position", position);

        Map<String, Object> spawn = new LinkedHashMap<>();
        spawn.put("level", spawnPosition.level() != null ? spawnPosition.level().getName() : level.getName());
        spawn.put("x", spawnPosition.x());
        spawn.put("y", spawnPosition.y());
        spawn.put("z", spawnPosition.z());
        data.put("spawn", spawn);

        int limit = (gamemode & 0x01) == 0 ? PlayerData.PLAYER_SURVIVAL_SLOTS : PlayerData.PLAYER_CREATIVE_SLOTS;
        int last = -1;
        for (int key : inventory.keySet()) {
            if (key >= 0 && key < limit) {
                last = Math.max(last, key);
            }
        }
        List<Object> inventoryData = new ArrayList<>();
        for (int s = 0; s <= last; s++) {
            Item item = inventory.containsKey(s) ? inventory.get(s) : BlockRegistry.getItem(Material.AIR, 0, 0);
            inventoryData.add(entry(item.getId(), item.getMetadata(), item.getCount()));
        }
        data.put("inventory", inventoryData);
        data.put("hotbar", new ArrayList<>(java.util.Arrays.stream(hotbar).boxed().toList()));

        List<Object> armorData = new ArrayList<>();
        for (Item item : armor) {
            armorData.add(entry(item.getId(), item.getMetadata()));
        }
        data.put("armor", armorData);
        data.put("health", entity.health);
        data.put("gamemode", gamemode);
        data.put("achievements", new LinkedHashMap<>(achievements));
        PlayerData.save(server, iusername, data);
    }

    public void close(String reason) {
        close(reason, true);
    }

    public void close(String reason, boolean msg) {
        if (!connected) {
            return;
        }
        if (!username.isEmpty()) {
            server.handle("player.quit", this);
            save();
        }
        String r = (reason == null || reason.isEmpty()) ? "server stop" : reason;
        sendChat("You have been kicked. Reason: " + r + "\n");
        sendBuffer();
        directDataPacket(new Packets.DisconnectPacket(), 0, false);
        connected = false;
        loggedIn = false;
        spawned = false;
        if (level != null) {
            level.getPlayers().remove(this);
        }
        if (entity != null && !entity.closed) {
            entity.close();
        }
        server.getPlayerManager().remove(cid);
        if (msg && !username.isEmpty()) {
            server.broadcastChat(username + " left the game: " + r);
        }
        Console.info(username + "[/" + ip + ":" + port + "] logged out due to " + r);
        receiveQueue.clear();
        recoveryQueue.clear();
        resendQueue.clear();
        ackQueue.clear();
        chunksOrder.clear();
        chunkDist.clear();
        chunksLoaded.clear();
        chunkCount.clear();
    }
}
