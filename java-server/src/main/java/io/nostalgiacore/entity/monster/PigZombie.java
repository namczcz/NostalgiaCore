package io.nostalgiacore.entity.monster;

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

/** Port of src/entity/monster/PigZombie.php. */
public class PigZombie extends Monster {
    public static final int TYPE = MOB_PIGMAN;

    public PigZombie(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.3, 1.95);
        updateAABB();
        setHealth(intData("Health", 12), "generic");
        setName("Pigman");
        setSpeed(0.25);
        this.isImmuneToFire = true;
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskRandomWalk(1.0));
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskAttackPlayer(1.0, 16));
    }

    public int getAttackDamage() {
        return 5;
    }

    public List<int[]> getDrops() {
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.COOKED_PORKCHOP, 0, MtRandom.mtRand(0, 2)});
        drops.add(new int[]{Material.GOLD_INGOT, 0, MtRandom.mtRand(0, 1)});
        return drops;
    }
}
