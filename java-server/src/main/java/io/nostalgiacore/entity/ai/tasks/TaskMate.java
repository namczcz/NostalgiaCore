package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Animal;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.ai.EntityAI;

/** Port of src/entity/ai/tasks/TaskMate.php. */
public class TaskMate extends TaskBase {
    public double speedMultiplier;
    public Integer targetMateID;

    public TaskMate(double speed) {
        this.speedMultiplier = speed;
    }

    public void onStart(EntityAI ai) {
        this.selfCounter = 60;
    }

    public void onEnd(EntityAI ai) {
        this.selfCounter = 0;
        this.targetMateID = null;
    }

    public void onUpdate(EntityAI ai) {
        Entity movTo = targetMateID == null ? null : ai.entity.level.getEntity(targetMateID);
        if (!(movTo instanceof Animal mate) || movTo.dead || !mate.isInLove()) {
            reset();
            onEnd(ai);
            return;
        }

        ai.mobController.setLookPosition(movTo.x, movTo.y + movTo.getEyeHeight(), movTo.z, 10, ai.entity.getVerticalFaceSpeed());
        ai.mobController.setMovingTarget(movTo.x, movTo.y, movTo.z, speedMultiplier);

        --selfCounter;
        if (selfCounter <= 0 && ai.entity.distanceSquared(movTo) < 9) {
            createBaby(ai, movTo);
        }
    }

    public void createBaby(EntityAI ai, Entity entpar2) {
        Animal self = (Animal) ai.entity;
        Animal other = (Animal) entpar2;
        Animal baby = (Animal) self.breed();

        self.loveTimeout = 6000;
        other.loveTimeout = 6000;

        self.resetInLove();
        other.resetInLove();
        if (baby != null) {
            baby.setAge(-24000);
        }
    }

    public Integer findMate(EntityAI ai) {
        double distance = 8.0 * 8.0;
        double minDist = distance;
        Integer matedEID = null;

        for (Integer eid : ai.entity.level.entitiesInLove.keySet()) {
            Entity e = ai.entity.level.getEntity(eid);
            if (e != null) {
                double d = ai.entity.distanceSquared(e);
                Animal self = (Animal) ai.entity;
                if (self.canMate(e) && d < minDist) {
                    minDist = d;
                    matedEID = e.eid;
                }
            }
        }
        return matedEID;
    }

    public boolean canBeExecuted(EntityAI ai) {
        if (!(ai.entity instanceof Animal animal) || !animal.isInLove()) {
            return false;
        }
        Integer mate = findMate(ai);
        if (mate == null) {
            return false;
        }
        this.targetMateID = mate;
        return true;
    }
}
