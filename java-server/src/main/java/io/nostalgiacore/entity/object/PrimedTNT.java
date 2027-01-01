package io.nostalgiacore.entity.object;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.Binary;
import io.nostalgiacore.world.Level;

import java.util.Map;

/** Port of src/entity/object/PrimedTNT.php. */
public class PrimedTNT extends Entity {
    public static final int TYPE = OBJECT_PRIMEDTNT;
    public static final int CLASS_TYPE = ENTITY_OBJECT;

    public PrimedTNT(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        if (!this.data.containsKey("fuse")) {
            this.data.put("fuse", 0);
        }
        this.hasGravity = true;
        this.gravity = 0.04;
        setSize(0.98, 0.98);
        this.yOffset = this.height / 2;
        setHealth(10000000, "generic");
    }

    public boolean isPickable() {
        return !dead;
    }

    public Map<Integer, Binary.MetaValue> getMetadata() {
        Map<Integer, Binary.MetaValue> d = super.getMetadata();
        d.put(16, Binary.MetaValue.ofByte((int) doubleData("fuse", 0)));
        return d;
    }

    public Map<String, Object> createSaveData() {
        Map<String, Object> data = super.createSaveData();
        data.put("fuse", this.data.get("fuse"));
        data.put("power", this.data.get("power"));
        return data;
    }

    public boolean update(double now) {
        if (closed) {
            return false;
        }
        this.lastX = x;
        this.lastY = y;
        this.lastZ = z;

        this.speedY -= 0.04;
        move(speedX, speedY, speedZ);
        this.speedY *= 0.98;
        this.speedZ *= 0.98;

        if (onGround) {
            this.speedX *= 0.7;
            this.speedZ *= 0.7;
            this.speedY *= -0.5;
        }

        double tickDiff = (now - lastUpdate) / 0.05;
        this.data.put("fuse", doubleData("fuse", 0) - tickDiff);
        updateMetadata();
        if (doubleData("fuse", 0) <= 0) {
            close();
            io.nostalgiacore.world.Explosion explosion = new io.nostalgiacore.world.Explosion(this, doubleData("power", 4));
            explosion.explode();
        }

        this.lastUpdate = now;
        return true;
    }

    public void spawn(io.nostalgiacore.game.Player player) {
        Packets.AddEntityPacket pk = new Packets.AddEntityPacket();
        pk.eid = eid;
        pk.type = type;
        pk.x = (float) x;
        pk.y = (float) y;
        pk.z = (float) z;
        pk.did = 1;
        pk.speedX = speedX;
        pk.speedY = speedY;
        pk.speedZ = speedZ;
        player.dataPacket(pk);
    }
}
