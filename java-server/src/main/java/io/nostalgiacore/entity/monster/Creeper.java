package io.nostalgiacore.entity.monster;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Monster;
import io.nostalgiacore.entity.ai.tasks.TaskAttackPlayer;
import io.nostalgiacore.entity.ai.tasks.TaskLookAround;
import io.nostalgiacore.entity.ai.tasks.TaskRandomWalk;
import io.nostalgiacore.entity.ai.tasks.TaskSwimming;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.Binary;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/monster/Creeper.php. */
public class Creeper extends Monster {
    public static final int TYPE = MOB_CREEPER;
    public static final int EXPL_TIME = 30;

    public int timeUntilExplode;
    public boolean activatedByPlayer = false;
    public int ignited = 0;

    public Creeper(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.6, 1.7);
        updateAABB();
        setHealth(intData("Health", 16), "generic");
        setName("Creeper");
        this.ignited = 0;
        setSpeed(0.25);
        this.timeUntilExplode = isIgnited() ? EXPL_TIME : 0;
        ai.addTask(new TaskRandomWalk(1.0));
        ai.addTask(new TaskAttackPlayer(1.25, 16));
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskSwimming());
    }

    public int getAttackDamage() {
        return 0;
    }

    public void setIgnited(Boolean v) {
        setState(v == null ? (getState() == 0 ? 1 : 0) : (v ? 1 : 0));
    }

    public boolean isIgnited() {
        return getState() > 0;
    }

    public boolean interactWith(Entity e, int action) {
        if (e.isPlayer() && action == 1) {
            io.nostalgiacore.material.Item slot = e.player.getHeldItem();
            if (slot.getId() == Material.FLINT_STEEL && !isIgnited()) {
                if (slot.useOn(true) && slot.getMetadata() >= slot.getMaxDurability()) {
                    e.player.removeItem(slot.getId(), slot.getMetadata(), slot.getCount(), true);
                }
                ignite();
                return true;
            }
        }
        return super.interactWith(e, action);
    }

    public void ignite() {
        setIgnited(true);
        this.timeUntilExplode = EXPL_TIME;
    }

    public boolean attackEntity(Entity entity, double distance) {
        if (Utils.distanceNoRoot(entity, this) <= 49 && !isIgnited() && ai.canSee(entity)) {
            ignite();
            return true;
        }
        return false;
    }

    public boolean update(double now) {
        if (isIgnited() && target != null && Utils.distanceNoRoot(target, this) > 49) {
            setIgnited(false);
            this.timeUntilExplode = 0;
        }
        if (timeUntilExplode == 1) {
            explode();
        }
        if (timeUntilExplode >= 0) {
            --timeUntilExplode;
        }
        return super.update(now);
    }

    public void explode() {
        if (closed || dead) {
            return;
        }
        setIgnited(false);
        io.nostalgiacore.world.Explosion explosion = new io.nostalgiacore.world.Explosion(this, 3);
        close();
        explosion.explode();
    }

    public List<int[]> getDrops() {
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.GUNPOWDER, 0, MtRandom.mtRand(0, 2)});
        return drops;
    }

    public Map<Integer, Binary.MetaValue> getMetadata() {
        Map<Integer, Binary.MetaValue> d = super.getMetadata();
        d.put(16, Binary.MetaValue.ofByte(isIgnited() ? 1 : -1));
        return d;
    }
}
