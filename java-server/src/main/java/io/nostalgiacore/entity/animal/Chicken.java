package io.nostalgiacore.entity.animal;

import io.nostalgiacore.entity.Animal;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.ai.tasks.TaskFollowParent;
import io.nostalgiacore.entity.ai.tasks.TaskLookAround;
import io.nostalgiacore.entity.ai.tasks.TaskLookAtPlayer;
import io.nostalgiacore.entity.ai.tasks.TaskMate;
import io.nostalgiacore.entity.ai.tasks.TaskPanic;
import io.nostalgiacore.entity.ai.tasks.TaskRandomWalk;
import io.nostalgiacore.entity.ai.tasks.TaskSwimming;
import io.nostalgiacore.entity.ai.tasks.TaskTempt;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/animal/Chicken.php. */
public class Chicken extends Animal {
    public static final int TYPE = MOB_CHICKEN;
    public static final int CLASS_TYPE = ENTITY_MOB;

    public int timeUntilEgg;

    public Chicken(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        this.timeUntilEgg = MtRandom.mtRand(0, 6000) + 6000;
        setSize(0.4, 0.7);
        updateAABB();
        setHealth(intData("Health", 4), "generic");
        setName("Chicken");
        setSpeed(0.25);

        ai.addTask(new TaskRandomWalk(1.0));
        ai.addTask(new TaskLookAtPlayer(6));
        ai.addTask(new TaskPanic(1.5));
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskTempt(1.0));
        ai.addTask(new TaskMate(1.0));
        ai.addTask(new TaskFollowParent(1.0));
    }

    public boolean isFood(int id) {
        return id == Material.PUMPKIN_SEEDS || id == Material.MELON_SEEDS
                || id == Material.BEETROOT_SEEDS || id == Material.SEEDS;
    }

    public void updateEntityMovement() {
        super.updateEntityMovement();

        if (!onGround && speedY < 0) {
            speedY *= 0.6;
        }

        if (timeUntilEgg-- <= 0 && !isBaby()) {
            dropAnEgg();
            this.timeUntilEgg = MtRandom.mtRand(0, 6000) + 6000;
        }
    }

    public void fall() {
    }

    public void dropAnEgg() {
        if (closed) {
            return;
        }
        server.getEntityManager().drop(new Position(x + 0.5, y, z + 0.5, level),
                BlockRegistry.getItem(Material.EGG, 0, 1));
    }

    public List<int[]> getDrops() {
        if (isBaby()) {
            return super.getDrops();
        }
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.FEATHER, 0, MtRandom.mtRand(0, 2)});
        drops.add(new int[]{fire > 0 ? Material.COOKED_CHICKEN : Material.RAW_CHICKEN, 0, 1});
        return drops;
    }
}
