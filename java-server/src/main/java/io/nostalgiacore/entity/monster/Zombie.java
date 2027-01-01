package io.nostalgiacore.entity.monster;

import io.nostalgiacore.entity.Monster;
import io.nostalgiacore.entity.ai.tasks.TaskAttackPlayer;
import io.nostalgiacore.entity.ai.tasks.TaskRandomWalk;
import io.nostalgiacore.entity.ai.tasks.TaskSwimming;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/monster/Zombie.php. */
public class Zombie extends Monster {
    public static final int TYPE = MOB_ZOMBIE;

    public Zombie(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.6, 1.85);
        updateAABB();
        setHealth(intData("Health", 12), "generic");
        setName("Zombie");
        setSpeed(0.23);
        ai.addTask(new TaskRandomWalk(1.0));
        ai.addTask(new io.nostalgiacore.entity.ai.tasks.TaskLookAround());
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskAttackPlayer(1.0, 16));
    }

    public int getArmorValue() {
        return 2;
    }

    public int getAttackDamage() {
        return 4;
    }

    public void updateEntityMovement() {
        updateBurning();
        super.updateEntityMovement();
    }

    public List<int[]> getDrops() {
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.CARROT, 0, Utils.chance(0.83) ? 1 : 0});
        drops.add(new int[]{Material.POTATO, 0, Utils.chance(0.83) ? 1 : 0});
        drops.add(new int[]{Material.FEATHER, 0, MtRandom.mtRand(0, 2)});
        return drops;
    }
}
