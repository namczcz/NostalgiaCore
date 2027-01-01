package io.nostalgiacore.entity.animal;

import io.nostalgiacore.entity.Animal;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Rideable;
import io.nostalgiacore.entity.ai.tasks.TaskFollowParent;
import io.nostalgiacore.entity.ai.tasks.TaskLookAround;
import io.nostalgiacore.entity.ai.tasks.TaskLookAtPlayer;
import io.nostalgiacore.entity.ai.tasks.TaskMate;
import io.nostalgiacore.entity.ai.tasks.TaskPanic;
import io.nostalgiacore.entity.ai.tasks.TaskRandomWalk;
import io.nostalgiacore.entity.ai.tasks.TaskSwimming;
import io.nostalgiacore.entity.ai.tasks.TaskTempt;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/animal/Pig.php. */
public class Pig extends Animal implements Rideable {
    public static final int TYPE = MOB_PIG;

    public Pig(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.9, 0.9);
        updateAABB();
        setHealth(intData("Health", 10), "generic");
        setName("Pig");
        setSpeed(0.25);

        ai.addTask(new TaskRandomWalk(1.0));
        ai.addTask(new TaskLookAtPlayer(6));
        ai.addTask(new TaskPanic(1.5));
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskTempt(1.0));
        ai.addTask(new TaskMate(1.0));
        ai.addTask(new TaskFollowParent(1.1));
    }

    public boolean isSaddled() {
        return getState() != 0;
    }

    public void setSaddled(Boolean value) {
        setState(value == null ? (getState() == 0 ? 1 : 0) : (value ? 1 : 0));
    }

    public boolean canRide(Entity e) {
        return isSaddled() && linkedEntity == 0 && e.linkedEntity == 0;
    }

    public boolean interactWith(Entity e, int action) {
        if (e.isPlayer() && action == 1) {
            io.nostalgiacore.material.Item slot = e.player.getHeldItem();
            if (canRide(e)) {
                e.setRiding(this, 0);
                return true;
            }
            if (slot.getId() == Material.SADDLE) {
                if (!isSaddled()) {
                    e.player.removeItem(slot.getId(), 0, 1, true);
                    setSaddled(true);
                }
                return true;
            }
        }
        return super.interactWith(e, action);
    }

    public boolean isFood(int id) {
        return id == Material.POTATO || id == Material.CARROT || id == Material.BEETROOT;
    }

    public List<int[]> getDrops() {
        if (isBaby()) {
            return super.getDrops();
        }
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{fire > 0 ? Material.COOKED_PORKCHOP : Material.RAW_PORKCHOP, 0, MtRandom.mtRand(0, 2)});
        if (isSaddled()) {
            drops.add(new int[]{Material.SADDLE, 0, 1});
        }
        return drops;
    }
}
