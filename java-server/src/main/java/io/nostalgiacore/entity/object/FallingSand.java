package io.nostalgiacore.entity.object;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.world.Level;

import java.util.Map;

/** Port of src/entity/object/FallingSand.php. */
public class FallingSand extends Entity {
    public static final int TYPE = FALLING_SAND;
    public static final int CLASS_TYPE = ENTITY_FALLING;

    public int fallTime = 0;

    public FallingSand(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setHealth(10000000, "generic");
        this.height = 0.98;
        this.width = 0.98;
        this.yOffset = this.height / 2;
        this.hasGravity = true;
        this.gravity = 0.04;
    }

    public boolean isPickable() {
        return !dead;
    }

    public boolean update(double now) {
        if (closed) {
            return false;
        }
        if (intData("Tile", 0) == Material.AIR) {
            close();
        } else {
            this.lastX = x;
            this.lastY = y;
            this.lastZ = z;
            ++fallTime;
            this.speedY -= 0.04;
            move(speedX, speedY, speedZ);

            this.speedX *= 0.98;
            this.speedY *= 0.98;
            this.speedZ *= 0.98;

            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(z);

            if (onGround) {
                this.speedX *= 0.7;
                this.speedZ *= 0.7;
                this.speedY *= -0.5;
                close();
                level.fastSetBlockUpdate(bx, by, bz, intData("Tile", 0), 0, true);
            } else {
                int blockAt = level.getBlockId(bx, by, bz);
                if (blockAt != 0) {
                    if (isTransparent(blockAt) && !level.isLiquid(blockAt)) {
                        close();
                        server.getEntityManager().drop(this, BlockRegistry.getItem(intData("Tile", 0), 0, 1));
                    }
                }
            }
        }
        return true;
    }

    private static boolean isTransparent(int id) {
        BlockRegistry.Def def = BlockRegistry.getDef(id);
        return def != null && def.is(BlockRegistry.TRANSPARENT);
    }
}
