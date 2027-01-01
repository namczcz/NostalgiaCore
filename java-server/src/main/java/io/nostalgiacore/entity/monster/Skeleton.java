package io.nostalgiacore.entity.monster;

import io.nostalgiacore.entity.Monster;
import io.nostalgiacore.entity.ai.tasks.TaskLookAround;
import io.nostalgiacore.entity.ai.tasks.TaskRandomWalk;
import io.nostalgiacore.entity.ai.tasks.TaskRangedAttack;
import io.nostalgiacore.entity.ai.tasks.TaskSwimming;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/monster/Skeleton.php. */
public class Skeleton extends Monster {
    public static final int TYPE = MOB_SKELETON;

    public Skeleton(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.6, 1.99);
        updateAABB();
        setHealth(intData("Health", 10), "generic");
        setName("Skeleton");
        ai.removeTask("TaskAttackPlayer");
        setSpeed(0.25);
        ai.addTask(new TaskRandomWalk(1.0));
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskRangedAttack(1.0, 16));
    }

    public int getAttackDamage() {
        return 0;
    }

    public void updateEntityMovement() {
        updateBurning();
        super.updateEntityMovement();
    }

    public List<int[]> getDrops() {
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.ARROW, 0, MtRandom.mtRand(0, 2)});
        drops.add(new int[]{Material.BONE, 0, MtRandom.mtRand(0, 2)});
        return drops;
    }
}
