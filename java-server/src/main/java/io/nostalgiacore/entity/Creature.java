package io.nostalgiacore.entity;

import io.nostalgiacore.game.Player;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.world.Level;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/entity/Creature.php. */
public abstract class Creature extends Living {
    public static final int CLASS_TYPE = ENTITY_MOB;

    public boolean inPanic;
    public Integer closestPlayerEID = null;
    public double closestPlayerDist = Double.POSITIVE_INFINITY;

    protected Creature(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        this.inPanic = false;
        setHealth(intData("Health", 1), "generic");
        this.enableAutojump = true;
        this.searchForClosestPlayers = true;
    }

    public boolean update(double now) {
        handlePrePlayerSearcher();
        return super.update(now);
    }

    public void handlePrePlayerSearcher() {
        super.handlePrePlayerSearcher();
        if (closestPlayerEID != null) {
            Entity player = level.getEntity(closestPlayerEID);
            if (player == null) {
                this.closestPlayerEID = null;
                this.closestPlayerDist = Double.POSITIVE_INFINITY;
            } else {
                double dx = x - player.x;
                double dy = y - player.y;
                double dz = z - player.z;
                this.closestPlayerDist = dx * dx + dy * dy + dz * dz;
            }
        }
    }

    public void handlePlayerSearcher(Player player, double dist) {
        super.handlePlayerSearcher(player, dist);
        if (closestPlayerDist >= dist && player.getEntity() != null) {
            this.closestPlayerEID = player.getEntity().eid;
            this.closestPlayerDist = dist;
        }
    }

    public Map<String, Object> createSaveData() {
        Map<String, Object> data = super.createSaveData();
        data.put("State", getState());
        return data;
    }

    public double getSpeedModifier() {
        return 0.7;
    }

    public int getArmorValue() {
        return 0;
    }

    public void spawn(Player player) {
        if (player == null || player.getEid() == eid || closed) {
            return;
        }
        if (player.getLevel() != level && classType != ENTITY_PLAYER) {
            return;
        }
        Packets.AddMobPacket pk = new Packets.AddMobPacket();
        pk.eid = eid;
        pk.type = type;
        pk.x = (float) x;
        pk.y = (float) y;
        pk.z = (float) z;
        pk.yaw = (int) yaw;
        pk.pitch = (int) pitch;
        pk.metadata = getMetadata();
        player.dataPacket(pk);

        Packets.SetEntityMotionPacket motion = new Packets.SetEntityMotionPacket();
        motion.eid = eid;
        motion.speedX = (float) speedX;
        motion.speedY = (float) speedY;
        motion.speedZ = (float) speedZ;
        player.dataPacket(motion);

        if (linkedEntity != 0 && isRider) {
            Packets.SetEntityLinkPacket link = new Packets.SetEntityLinkPacket();
            link.rider = eid;
            link.riding = linkedEntity;
            link.type = 0;
            player.dataPacket(link);
        }
    }
}
