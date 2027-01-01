package io.nostalgiacore.entity;

import io.nostalgiacore.game.Player;
import io.nostalgiacore.world.Level;

import java.util.Map;

/** Port of src/entity/Monster.php. */
public class Monster extends Creature {

    public Integer closestPlayerToAttackEID = null;
    public double closestPlayerToAttackDist = Double.POSITIVE_INFINITY;

    protected Monster(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
    }

    public int getAttackDamage() {
        return 2;
    }

    public boolean attackEntity(Entity entity, double distance) {
        if (distance < 2.0 && entity.boundingBox.maxY > boundingBox.minY && entity.boundingBox.minY < boundingBox.maxY) {
            entity.harm(getAttackDamage(), eid);
            return true;
        }
        return false;
    }

    public boolean isPlayerValid(Player player) {
        return player.isSpawned() && player.getEntity() != null && !player.getEntity().dead;
    }

    public void handlePrePlayerSearcher() {
        super.handlePrePlayerSearcher();
        if (closestPlayerToAttackEID != null) {
            Entity player = level.getEntity(closestPlayerToAttackEID);
            if (!(player instanceof Entity) || player.player == null || !isPlayerValid(player.player)) {
                this.closestPlayerToAttackEID = null;
                this.closestPlayerToAttackDist = Double.POSITIVE_INFINITY;
            } else {
                double dx = x - player.x;
                double dy = y - player.y;
                double dz = z - player.z;
                this.closestPlayerToAttackDist = dx * dx + dy * dy + dz * dz;
            }
        }
    }

    public void handlePlayerSearcher(Player player, double dist) {
        super.handlePlayerSearcher(player, dist);
        if (closestPlayerToAttackDist >= dist && isPlayerValid(player) && player.getEntity() != null) {
            this.closestPlayerToAttackDist = dist;
            this.closestPlayerToAttackEID = player.getEntity().eid;
        }
    }

    /** Port of Zombie::updateBurning() / Skeleton::updateBurning(). */
    public boolean updateBurning() {
        if (fire > 0 || !level.isDay() || inWater) {
            return false;
        }
        int[] bm = level.getBlock((int) x, (int) y, (int) z);
        int block = bm[0];
        int meta = bm[1];
        if (block == io.nostalgiacore.material.Material.WATER || block == io.nostalgiacore.material.Material.STILL_WATER) {
            double v16 = ((int) y + 1) - Entity.percentAir(meta);
            if (boundingBox.intersectsWith(new io.nostalgiacore.util.Aabb((int) x, (int) y, (int) z,
                    (int) x + 1, v16, (int) z + 1))) {
                return false;
            }
        }

        for (int by = (int) y; by < 129; by++) {
            block = level.getBlockId((int) x, by, (int) z);
            if (level.isSolidBlock(block)) {
                return false;
            }
        }
        if (block == io.nostalgiacore.material.Material.AIR) {
            int oldFire = fire;
            this.fire = 160;
            if ((oldFire > 0 && fire <= 0) || (oldFire <= 0 && fire > 0)) {
                updateMetadata();
            }
            return true;
        }
        return false;
    }
}
