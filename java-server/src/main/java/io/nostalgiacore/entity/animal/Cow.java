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
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/animal/Cow.php. */
public class Cow extends Animal {
    public static final int TYPE = MOB_COW;
    public static final int CLASS_TYPE = ENTITY_MOB;

    public Cow(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.9, 1.3);
        updateAABB();
        setHealth(intData("Health", 10), "generic");
        setName("Cow");
        setSpeed(0.2);
        ai.addTask(new TaskRandomWalk(0.8));
        ai.addTask(new TaskLookAtPlayer(6));
        ai.addTask(new TaskPanic(1.5));
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskTempt(1.0));
        ai.addTask(new TaskMate(1.0));
        ai.addTask(new TaskFollowParent(1.1));
    }

    public boolean isFood(int id) {
        return id == Material.WHEAT;
    }

    public boolean interactWith(Entity e, int action) {
        if (e.isPlayer() && action == 1) {
            io.nostalgiacore.material.Item slot = e.player.getHeldItem();
            if (slot.getId() == Material.BUCKET && slot.getMetadata() == 0) {
                e.player.removeItem(slot.getId(), slot.getMetadata(), 1, true);
                e.player.addItem(Material.BUCKET, 1, 1, true);
                return true;
            }
        }
        return super.interactWith(e, action);
    }

    public List<int[]> getDrops() {
        if (isBaby()) {
            return super.getDrops();
        }
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.LEATHER, 0, MtRandom.mtRand(0, 2)});
        drops.add(new int[]{fire > 0 ? Material.STEAK : Material.BEEF, 0, MtRandom.mtRand(0, 3)});
        return drops;
    }
}
