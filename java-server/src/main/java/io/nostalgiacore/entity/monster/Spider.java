package io.nostalgiacore.entity.monster;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Monster;
import io.nostalgiacore.entity.ai.tasks.TaskAttackPlayer;
import io.nostalgiacore.entity.ai.tasks.TaskLookAround;
import io.nostalgiacore.entity.ai.tasks.TaskRandomWalk;
import io.nostalgiacore.entity.ai.tasks.TaskSwimming;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/monster/Spider.php. */
public class Spider extends Monster {
    public static final int TYPE = MOB_SPIDER;

    public Spider(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(1.4, 0.9);
        updateAABB();
        setHealth(intData("Health", 8), "generic");
        setName("Spider");
        setSpeed(0.3);
        ai.addTask(new TaskRandomWalk(1.2));
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskAttackPlayer(1.2, 16));
    }

    public int getAttackDamage() {
        return 2;
    }

    public boolean attackEntity(Entity entity, double distance) {
        if (distance > 2.0 && distance < 6.0) {
            if (onGround) {
                double diffX = entity.x - x;
                double diffZ = entity.z - z;
                double dist = Math.sqrt(diffX * diffX + diffZ * diffZ);
                this.speedX = diffX / dist * 0.5 * 0.8 + this.speedX * 0.2;
                this.speedZ = diffZ / dist * 0.5 * 0.8 + this.speedZ * 0.2;
                this.speedY = 0.4;
            }
            return false;
        }
        return super.attackEntity(entity, distance);
    }

    public boolean isOnLadder() {
        return isCollidedHorizontally;
    }

    public List<int[]> getDrops() {
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.STRING, 0, MtRandom.mtRand(0, 2)});
        return drops;
    }
}
