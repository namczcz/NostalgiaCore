package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Animal;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Living;
import io.nostalgiacore.entity.ai.EntityAI;

/** Port of src/entity/ai/tasks/TaskTempt.php. */
public class TaskTempt extends TaskBase {
    public double speedMultiplier;
    public double targetDistance;

    public TaskTempt(double speed) {
        this.speedMultiplier = speed;
        this.targetDistance = 10 * 10;
    }

    public void onStart(EntityAI ai) {
        this.selfCounter = 1;
    }

    public void onEnd(EntityAI ai) {
        ai.entity.target = null;
    }

    public void onUpdate(EntityAI ai) {
        boolean inPanic = ai.entity instanceof Animal animal && animal.inPanic;
        if (!isTargetValid(ai) || inPanic || ai.isStarted("TaskMate")) {
            reset();
            onEnd(ai);
            return;
        }

        Entity target = ai.entity.target;
        double xdiff = target.x - ai.entity.x;
        double ydiff = target.y - ai.entity.y;
        double zdiff = target.z - ai.entity.z;
        double dist = xdiff * xdiff + ydiff * ydiff + zdiff * zdiff;
        ai.mobController.setLookPosition(target.x, target.y + target.getEyeHeight(), target.z, 30, ai.entity.getVerticalFaceSpeed());
        if (dist >= 6.25) {
            ai.mobController.setMovingTarget(target.x, target.y, target.z, speedMultiplier);
        } else {
            ai.mobController.headYawIsYaw = true;
        }
    }

    public boolean isTargetValid(EntityAI ai) {
        Living e = ai.entity;
        if (e.target instanceof Entity && !e.target.closed && e.target.player != null
                && e instanceof io.nostalgiacore.entity.Animal animal
                && animal.isFood(e.target.player.getHeldItem().getId())) {
            Entity t = e.target;
            double xDiff = t.x - e.x;
            double yDiff = t.y - e.y;
            double zDiff = t.z - e.z;
            return (xDiff * xDiff + yDiff * yDiff + zDiff * zDiff) <= targetDistance;
        }
        return false;
    }

    public boolean canBeExecuted(EntityAI ai) {
        boolean inPanic = ai.entity instanceof Animal animal && animal.inPanic;
        return !inPanic && !ai.isStarted("TaskMate") && tryTargeting(ai);
    }

    public boolean tryTargeting(EntityAI ai) {
        Living e = ai.entity;
        if (e.target instanceof Entity) {
            Entity t = e.target;
            double xDiff = t.x - e.x;
            double yDiff = t.y - e.y;
            double zDiff = t.z - e.z;
            if ((xDiff * xDiff + yDiff * yDiff + zDiff * zDiff) <= targetDistance) {
                return true;
            }
        }

        Entity closestTarget = null;
        if (e instanceof Animal animal && animal.closestPlayerThatCanFeedEID != null
                && animal.closestPlayerThatCanFeedDist <= targetDistance) {
            closestTarget = e.level.getEntity(animal.closestPlayerThatCanFeedEID);
        }
        if (closestTarget != null) {
            e.target = closestTarget;
            return true;
        }
        return false;
    }
}
