package io.nostalgiacore.entity;

import io.nostalgiacore.game.Player;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.Binary;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/entity/Animal.php. */
public abstract class Animal extends Creature implements Ageable, Breedable {

    public Entity parent;
    public int inLove;
    public int age;
    public int loveTimeout;

    public Integer closestPlayerThatCanFeedEID = null;
    public double closestPlayerThatCanFeedDist = Double.POSITIVE_INFINITY;

    protected Animal(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setAge(intData("Age", 0));
        if (boolData("IsBaby", false) && getAge() >= 0) {
            setAge(-24000);
        }
        this.searchForClosestPlayers = true;
    }

    public boolean isPlayerValid(Player player) {
        return player.isSpawned() && isFood(player.getHeldItem().getId())
                && player.getEntity() != null && !player.getEntity().dead;
    }

    public void handlePrePlayerSearcher() {
        super.handlePrePlayerSearcher();
        if (closestPlayerThatCanFeedEID != null) {
            Entity player = level.getEntity(closestPlayerThatCanFeedEID);
            if (player == null || player.player == null || !isPlayerValid(player.player)) {
                this.closestPlayerThatCanFeedEID = null;
                this.closestPlayerThatCanFeedDist = Double.POSITIVE_INFINITY;
            } else {
                double dx = x - player.x;
                double dy = y - player.y;
                double dz = z - player.z;
                this.closestPlayerThatCanFeedDist = dx * dx + dy * dy + dz * dz;
            }
        }
    }

    public void handlePlayerSearcher(Player player, double dist) {
        super.handlePlayerSearcher(player, dist);
        if (closestPlayerThatCanFeedDist >= dist) {
            if (isPlayerValid(player) && player.getEntity() != null) {
                this.closestPlayerThatCanFeedDist = dist;
                this.closestPlayerThatCanFeedEID = player.getEntity().eid;
            }
        }
    }

    public boolean harm(double dmg, Object cause, boolean force) {
        boolean ret = super.harm(dmg, cause, force);
        this.inPanic |= (ret && cause instanceof Number);
        this.inLove = 0;
        return ret;
    }

    public boolean isBaby() {
        return getAge() < 0;
    }

    public Entity breed() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("parent", this);
        if (server.dhandle("entity.animal.breed", data) != Boolean.FALSE) {
            Entity c = spawnChild();
            if (c != null) {
                if (c instanceof Animal animal) {
                    animal.parent = this;
                }
                server.getEntityManager().spawnToAll(c);
            }
            return c;
        }
        return null;
    }

    public void resetInLove() {
        this.inLove = 0;
    }

    public boolean canMate(Entity ent) {
        return ent.eid != eid && type == ent.type && isInLove()
                && ent instanceof Animal other && other.isInLove();
    }

    public boolean update(double now) {
        boolean result = super.update(now);

        if (loveTimeout > 0) {
            --loveTimeout;
        }

        int age = getAge() + 1;
        if (age >= 0 && isBaby()) {
            setAge(age);
            updateMetadata();
        } else {
            setAge(age);
        }
        if (isInLove() && !level.entitiesInLove.containsKey(eid)) {
            level.entitiesInLove.put(eid, true);
        } else if (!isInLove() && level.entitiesInLove.containsKey(eid)) {
            level.entitiesInLove.remove(eid);
        }
        return result;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int i) {
        this.age = i;
    }

    public Entity spawnChild() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", x + Utils.lcgValue() * MtRandom.mtRand(-1, 1));
        data.put("y", y);
        data.put("z", z + Utils.lcgValue() * MtRandom.mtRand(-1, 1));
        data.put("IsBaby", true);
        data.put("Age", -24000);
        return server.getEntityManager().add(level, classType, type, data);
    }

    public Map<Integer, Binary.MetaValue> getMetadata() {
        Map<Integer, Binary.MetaValue> d = super.getMetadata();
        d.put(14, Binary.MetaValue.ofByte(isBaby() ? 1 : 0));
        return d;
    }

    public Map<String, Object> createSaveData() {
        Map<String, Object> data = super.createSaveData();
        data.put("IsBaby", isBaby());
        data.put("Age", getAge());
        return data;
    }

    public boolean isInLove() {
        return inLove > 0;
    }

    public boolean interactWith(Entity e, int action) {
        if (e.isPlayer() && action == 1) {
            io.nostalgiacore.material.Item slot = e.player.getHeldItem();
            if (isFood(slot.getId()) && inLove <= 0 && !isBaby() && loveTimeout <= 0) {
                if ((e.player.getGamemode() & 0x01) == 0) {
                    e.player.removeItem(slot.getId(), slot.getMetadata(), 1, true);
                }
                this.inLove = 600;
                return true;
            }
        }
        return super.interactWith(e, action);
    }

    public void counterUpdate() {
        super.counterUpdate();
        if (isInLove()) {
            --inLove;
        }
    }

    public java.util.List<int[]> getDrops() {
        if (isBaby()) {
            return new java.util.ArrayList<>();
        }
        return super.getDrops();
    }
}
