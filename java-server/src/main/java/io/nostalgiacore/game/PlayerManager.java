package io.nostalgiacore.game;

import io.nostalgiacore.Server;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.network.raknet.RakNetDataPacket;
import io.nostalgiacore.world.Level;

import java.util.List;

/** Port of the main-chain parts of src/API/PlayerAPI.php. */
public class PlayerManager {
    private final Server server;

    public PlayerManager(Server server) {
        this.server = server;
    }

    public void add(Player player) {
        server.getClients().put(player.getCid(), player);
        if (!player.getLevel().getPlayers().contains(player)) {
            player.getLevel().getPlayers().add(player);
        }
    }

    /** Port of PlayerAPI::get(): exact match wins, otherwise the first prefix match. */
    public Player get(String name) {
        if (name == null) {
            return null;
        }
        String lower = name.trim().toLowerCase();
        if (lower.isEmpty()) {
            return null;
        }
        Player prefix = null;
        for (Player player : server.getClients().values()) {
            if (player.getIusername().equals(lower)) {
                return player;
            }
            if (prefix == null && player.getIusername().startsWith(lower)) {
                prefix = player;
            }
        }
        return prefix;
    }

    public List<Player> getAll(Level level) {
        return level.getPlayers();
    }

    /** Every connected player, used by the "entity.link" broadcast of the original. */
    public List<Player> getAll() {
        return new java.util.ArrayList<>(server.getClients().values());
    }

    public void remove(long cid) {
        Player player = server.getClients().remove(cid);
        if (player != null) {
            player.getLevel().getPlayers().remove(player);
        }
    }

    public void spawnAllPlayers(Player to) {
        for (Player other : to.getLevel().getPlayers()) {
            if (other != to && other.isSpawned() && other.isConnected() && other.getEntity() != null) {
                spawnEntityTo(other.getEntity(), to);
            }
        }
    }

    public void spawnToAllPlayers(Player player) {
        if (!player.isSpawned() || player.getEntity() == null) {
            return;
        }
        for (Player other : player.getLevel().getPlayers()) {
            if (other != player && other.isConnected() && other.isSpawned()) {
                spawnEntityTo(player.getEntity(), other);
            }
        }
    }

    public void spawnEntityTo(Entity entity, Player to) {
        if (entity == null || entity.eid == to.getEid()) {
            return;
        }
        Packets.AddPlayerPacket pk = new Packets.AddPlayerPacket();
        pk.clientID = 0;
        pk.username = entity.name;
        pk.eid = entity.eid;
        pk.x = (float) entity.x;
        pk.y = (float) entity.y;
        pk.z = (float) entity.z;
        pk.yaw = 0;
        pk.pitch = 0;
        pk.itemID = 0;
        pk.itemAuxValue = 0;
        pk.metadata = entity.getMetadata();
        to.directDataPacket(pk, 2, true);

        Packets.SetEntityMotionPacket motion = new Packets.SetEntityMotionPacket();
        motion.eid = entity.eid;
        to.dataPacket(motion);

        Packets.PlayerEquipmentPacket equipment = new Packets.PlayerEquipmentPacket();
        equipment.eid = entity.eid;
        equipment.item = 0;
        equipment.meta = 0;
        equipment.slot = 0;
        to.dataPacket(equipment);

        Packets.PlayerArmorEquipmentPacket armor = new Packets.PlayerArmorEquipmentPacket();
        armor.eid = entity.eid;
        to.dataPacket(armor);
    }

    public void broadcastPacket(List<Player> players, RakNetDataPacket packet) {
        for (Player player : players) {
            if (player.isConnected()) {
                player.dataPacket(packet);
            }
        }
    }

    public void broadcastPacketAll(RakNetDataPacket packet) {
        broadcastPacket(List.copyOf(server.getClients().values()), packet);
    }
}
