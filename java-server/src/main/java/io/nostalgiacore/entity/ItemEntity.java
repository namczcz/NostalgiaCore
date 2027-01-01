package io.nostalgiacore.entity;

import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.Aabb;
import io.nostalgiacore.util.Binary;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;

import java.util.Map;

/** Port of src/entity/object/ItemEntity.php. */
public class ItemEntity extends Entity {
    public static final int TYPE = ENTITY_ITEM_TYPE;
    public static final int CLASS_TYPE = ENTITY_ITEM;

    public static double searchRadiusX = 0.5;
    public static double searchRadiusY = 0.0;
    public static double searchRadiusZ = 0.5;

    public int meta;
    public int stack;
    public int itemId;

    public ItemEntity(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.25, 0.25);
        this.yOffset = this.height / 2;
        Object item = data == null ? null : data.get("item");
        if (item instanceof Item it) {
            this.meta = it.getMetadata();
            this.stack = it.getCount();
            this.itemId = it.getId();
        } else {
            this.meta = intData("meta", 0);
            this.stack = intData("stack", 0);
            this.itemId = intData("itemID", 0);
        }
        this.hasGravity = true;
        setHealth(5, "generic");
        this.gravity = 0.04;
        this.delayBeforePickup = 40;
        this.stepHeight = 0;
    }

    /** Convenience constructor used by the rest of the port. */
    public ItemEntity(Level level, int eid, int itemId, int meta, int stack) {
        this(level, eid, CLASS_TYPE, TYPE, new java.util.LinkedHashMap<>());
        this.itemId = itemId;
        this.meta = meta;
        this.stack = stack;
    }

    public void counterUpdate() {
        super.counterUpdate();
        if (delayBeforePickup > 0) {
            --delayBeforePickup;
        }
    }

    public void searchForOtherItemsNearby() {
        for (Entity e : level.getEntitiesInAABBOfType(
                boundingBox.expand(searchRadiusX, searchRadiusY, searchRadiusZ), ENTITY_ITEM)) {
            tryCombining(e);
        }
    }

    public void spawn(io.nostalgiacore.game.Player player) {
        Packets.AddItemEntityPacket pk = new Packets.AddItemEntityPacket();
        pk.eid = eid;
        pk.x = (float) x;
        pk.y = (float) y;
        pk.z = (float) z;
        pk.yaw = (int) yaw;
        pk.pitch = (int) pitch;
        pk.roll = 0;
        pk.item = new int[]{itemId, meta, stack};
        player.dataPacket(pk);

        Packets.SetEntityMotionPacket motion = new Packets.SetEntityMotionPacket();
        motion.eid = eid;
        motion.speedX = (float) speedX;
        motion.speedY = (float) speedY;
        motion.speedZ = (float) speedZ;
        player.dataPacket(motion);
    }

    public boolean tryCombining(Entity another) {
        if (another.eid == eid) {
            return false;
        }
        if (!another.closed && !closed) {
            if (another instanceof ItemEntity other && other.itemId == itemId && other.meta == meta) {
                if ((other.stack + stack) > 64) {
                    return false;
                }
                other.stack += stack;
                other.age = Math.min(age, other.age);
                close();
            }
        }
        return false;
    }

    public int checkInTile(double x, double y, double z) {
        int xFloor = (int) Math.floor(x);
        int yFloor = (int) Math.floor(y);
        int zFloor = (int) Math.floor(z);

        int id = level.getBlockId(xFloor, yFloor, zFloor);

        if (level.isSolidBlock(id)) {
            double xDiff = x - xFloor;

            boolean xNeg = level.isSolidBlock(level.getBlockId(xFloor - 1, yFloor, zFloor));
            boolean xPos = level.isSolidBlock(level.getBlockId(xFloor + 1, yFloor, zFloor));
            boolean yNeg = level.isSolidBlock(level.getBlockId(xFloor, yFloor - 1, zFloor));
            boolean yPos = level.isSolidBlock(level.getBlockId(xFloor, yFloor + 1, zFloor));
            boolean zNeg = level.isSolidBlock(level.getBlockId(xFloor - 1, yFloor, zFloor - 1));
            boolean zPos = level.isSolidBlock(level.getBlockId(xFloor + 1, yFloor, zFloor + 1));

            double v15;
            int v16;
            if (xNeg || xDiff >= 9999.0) {
                v15 = 9999.0;
                v16 = -1;
            } else {
                v15 = xDiff;
                v16 = 0;
            }

            if (!xPos) {
                double v17 = 1 - xDiff;
                if (v17 < v15) {
                    v15 = v17;
                    v16 = 1;
                }
            }

            double yDiff = y - yFloor;
            if (!yNeg && yDiff < v15) {
                v15 = yDiff;
                v16 = 2;
            }

            if (!yPos) {
                double v19 = 1.0 - yDiff;
                if (v19 < v15) {
                    v15 = v19;
                    v16 = 3;
                }
            }

            double zDiff = z - zFloor;
            if (!zNeg && zDiff < v15) {
                v15 = zDiff;
                v16 = 4;
            }

            if (!zPos && ((1.0 - zDiff) < v15)) {
                v16 = 5;
            }

            double v21 = Utils.lcgValue() * 0.2 + 0.1;
            switch (v16) {
                case 0 -> {
                    v21 = -v21;
                    this.speedX = v21;
                }
                case 1 -> this.speedX = v21;
                case 2 -> {
                    v21 = -v21;
                    this.speedY = v21;
                }
                case 3 -> this.speedY = v21;
                case 4 -> {
                    v21 = -v21;
                    this.speedZ = v21;
                }
                case 5 -> this.speedZ = v21;
                default -> {
                }
            }
            return 0;
        }
        return 0;
    }

    public boolean handleWaterMovement() {
        return level.handleMaterialAcceleration(boundingBox, 0, this);
    }

    public void updateEntityMovement() {
        this.speedY -= 0.04;
        checkInTile(this.x, this.y, this.z);
        move(speedX, speedY, speedZ);

        boolean var1 = (int) x != (int) lastX || (int) y != (int) lastY || (int) z != (int) lastZ;

        if (var1 || counter % 25 == 0) {
            int blockIDAt = level.getBlockId((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
            if (blockIDAt == Material.LAVA || blockIDAt == Material.STILL_LAVA) {
                this.speedY = 0.2;
                this.speedX = (Utils.lcgValue() - Utils.lcgValue()) * 0.2;
                this.speedZ = (Utils.lcgValue() - Utils.lcgValue()) * 0.2;
            }
        }

        if (closed) {
            return;
        }

        double friction = 0.98;
        if (onGround) {
            friction = 0.588;
            int v3 = level.getBlockId((int) Math.floor(x), (int) Math.floor(boundingBox.minY) - 1, (int) Math.floor(z));
            if (v3 > 0) {
                friction = level.getBlockSlipperiness(v3);
            }
        }

        this.speedX *= friction;
        this.speedY *= 0.98;
        this.speedZ *= friction;

        if (onGround) {
            this.speedY *= -0.5;
        }

        if (Math.abs(speedX) < MIN_POSSIBLE_SPEED) speedX = 0;
        if (Math.abs(speedZ) < MIN_POSSIBLE_SPEED) speedZ = 0;
        if (Math.abs(speedY) < MIN_POSSIBLE_SPEED) speedY = 0;

        ++age;
    }

    public Map<String, Object> createSaveData() {
        return super.createSaveData();
    }

    public Map<Integer, Binary.MetaValue> getMetadata() {
        return super.getMetadata();
    }
}
