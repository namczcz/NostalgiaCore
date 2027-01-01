package io.nostalgiacore.entity.animal;

import io.nostalgiacore.entity.Animal;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.ai.tasks.TaskEatTileGoal;
import io.nostalgiacore.entity.ai.tasks.TaskFollowParent;
import io.nostalgiacore.entity.ai.tasks.TaskLookAround;
import io.nostalgiacore.entity.ai.tasks.TaskLookAtPlayer;
import io.nostalgiacore.entity.ai.tasks.TaskMate;
import io.nostalgiacore.entity.ai.tasks.TaskPanic;
import io.nostalgiacore.entity.ai.tasks.TaskRandomWalk;
import io.nostalgiacore.entity.ai.tasks.TaskSwimming;
import io.nostalgiacore.entity.ai.tasks.TaskTempt;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.Binary;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Port of src/entity/animal/Sheep.php. */
public class Sheep extends Animal {
    public static final int TYPE = MOB_SHEEP;

    public Sheep(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setSize(0.9, 1.3);
        updateAABB();
        setHealth(intData("Health", 8), "generic");
        setName("Sheep");
        this.data.put("Sheared", this.data.containsKey("Sheared") ? this.data.get("Sheared") : 0);
        this.data.put("Color", this.data.containsKey("Color") ? this.data.get("Color") : sheepColor());
        setSpeed(0.25);

        ai.addTask(new TaskRandomWalk(1.0));
        ai.addTask(new TaskLookAtPlayer(6));
        ai.addTask(new TaskPanic(1.5));
        ai.addTask(new TaskEatTileGoal());
        ai.addTask(new TaskLookAround());
        ai.addTask(new TaskSwimming());
        ai.addTask(new TaskTempt(1.0));
        ai.addTask(new TaskMate(1.0));
        ai.addTask(new TaskFollowParent(1.0));
    }

    public Map<String, Object> createSaveData() {
        Map<String, Object> data = super.createSaveData();
        data.put("Color", this.data.get("Color"));
        data.put("Sheared", this.data.get("Sheared"));
        return data;
    }

    public void eatGrass() {
        setSheared(false);
        if (isBaby()) {
            int age = getAge() + 1200;
            if (age > 0) {
                age = 0;
            }
            setAge(age);
        }
    }

    public void setSheared(Boolean v) {
        this.data.put("Sheared", v == null ? (isSheared() ? 0 : 1) : (v ? 1 : 0));
        updateMetadata();
    }

    public boolean isSheared() {
        Object v = this.data.get("Sheared");
        return v instanceof Number n ? n.intValue() != 0 : Boolean.TRUE.equals(v);
    }

    public int getColor() {
        Object v = this.data.get("Color");
        return v instanceof Number n ? n.intValue() : 0;
    }

    public int switchColorMeta(int meta) {
        return Math.abs(meta - 15);
    }

    public void setColor(int meta) {
        this.data.put("Color", meta);
    }

    public List<int[]> getDrops() {
        if (isBaby() || isSheared()) {
            return super.getDrops();
        }
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.WOOL, getColor(), 1});
        return drops;
    }

    public boolean isFood(int id) {
        return id == Material.WHEAT;
    }

    public boolean interactWith(Entity e, int action) {
        if (e.isPlayer() && action == 1) {
            io.nostalgiacore.material.Item slot = e.player.getHeldItem();
            if (slot.getId() == Material.SHEARS) {
                if (!isSheared() && !isBaby()) {
                    if (e.player.getGamemode() != 1) {
                        slot.useOn(false);
                    }
                    setSheared(true);
                    double speedX = (Utils.lcgValue() * 0.2 - 0.1) + (Utils.lcgValue() - Utils.lcgValue()) * 0.1;
                    double speedZ = (Utils.lcgValue() * 0.2 - 0.1) + (Utils.lcgValue() - Utils.lcgValue()) * 0.1;
                    double speedY = 0.2 + (Utils.lcgValue()) * 0.05;
                    server.getEntityManager().dropRawPos(level, x, y + 1, z,
                            BlockRegistry.getItem(Material.WOOL, getColor(), MtRandom.mtRand(1, 3)), speedX, speedY, speedZ);
                    if (slot.getMetadata() >= slot.getMaxDurability()) {
                        e.player.removeItem(slot.getId(), slot.getMetadata(), slot.getCount(), true);
                    } else {
                        e.player.setSlot(e.player.getSlotIndex(), slot, true);
                    }
                }
                return true;
            } else if (slot.getId() == Material.DYE) {
                setColor(switchColorMeta(slot.getMetadata()));
                if ((e.player.getGamemode() & 0x01) == 0) {
                    e.player.removeItem(slot.getId(), slot.getMetadata(), 1, true);
                }
            }
        }
        return super.interactWith(e, action);
    }

    public Map<Integer, Binary.MetaValue> getMetadata() {
        Map<Integer, Binary.MetaValue> d = super.getMetadata();
        if (!this.data.containsKey("Sheared")) {
            this.data.put("Sheared", 0);
        }
        int sheared = isSheared() ? 1 : 0;
        d.put(16, Binary.MetaValue.ofByte((sheared << 4) | (getColor() & 0x0F)));
        return d;
    }

    /** A method from 0.8.1. */
    public int sheepColor() {
        int c = MtRandom.mtRand(0, 100);
        if (c <= 4) {
            return 0xF;
        }
        if (c <= 9) {
            return 0x7;
        }
        if (c <= 14) {
            return 0x8;
        }
        if (c <= 17) {
            return 0xC;
        }
        if (MtRandom.mtRand(0, 500) != 0) {
            return 0x0;
        }
        return 0x6;
    }
}
