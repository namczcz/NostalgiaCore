package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Living;
import io.nostalgiacore.entity.ai.EntityAI;

/** Port of src/entity/ai/tasks/TaskAttackPlayer.php. */
public class TaskAttackPlayer extends TaskBase {
    public double speedMultiplier;
    public double rangeSquared;
    public int attackCounter;

    public TaskAttackPlayer(double speed, double range) {
        this.speedMultiplier = speed;
        this.rangeSquared = range * range;
    }

    public void onStart(EntityAI ai) {
        this.selfCounter = 1;
    }

    public void onUpdate(EntityAI ai) {
        if (!isTargetValid(ai)) {
            reset();
            onEnd(ai);
            return;
        }
        Living e = ai.entity;
        Entity t = e.target;
        ai.mobController.setMovingTarget(t.x, t.y, t.z, speedMultiplier);
        ai.mobController.setLookPosition(t.x, t.y + 0.12, t.z, 10, ai.entity.getVerticalFaceSpeed());

        --attackCounter;
        double v1 = e.width * e.width * 4;
        if (e instanceof io.nostalgiacore.entity.monster.Creeper) {
            v1 = 9;
        }
        double xDiff = t.x - e.x;
        double yDiff = t.y - e.y;
        double zDiff = t.z - e.z;
        double dist = xDiff * xDiff + yDiff * yDiff + zDiff * zDiff;
        if (dist <= v1) {
            if (attackCounter <= 0) {
                attackCounter = e.attackEntity(t, Math.sqrt(dist)) ? 20 : 0;
            }
        }
    }

    public boolean isTargetValid(EntityAI ai) {
        Living e = ai.entity;
        if (e.target instanceof Entity && !e.target.closed && !e.target.dead) {
            Entity t = e.target;
            double xDiff = t.x - e.x;
            double yDiff = t.y - e.y;
            double zDiff = t.z - e.z;
            return (xDiff * xDiff + yDiff * yDiff + zDiff * zDiff) <= rangeSquared;
        }
        return false;
    }

    public boolean tryTargeting(EntityAI ai) {
        Living e = ai.entity;
        if (e.target instanceof Entity) {
            Entity t = e.target;
            double xDiff = t.x - e.x;
            double yDiff = t.y - e.y;
            double zDiff = t.z - e.z;
            if ((xDiff * xDiff + yDiff * yDiff + zDiff * zDiff) <= rangeSquared) {
                return true;
            }
        }

        Entity closestTarget = null;
        if (e instanceof io.nostalgiacore.entity.Monster monster
                && monster.closestPlayerToAttackDist <= rangeSquared && monster.closestPlayerToAttackEID != null) {
            closestTarget = e.level.getEntity(monster.closestPlayerToAttackEID);
        }
        if (closestTarget != null) {
            e.target = closestTarget;
            return true;
        }
        return false;
    }

    public boolean canBeExecuted(EntityAI ai) {
        return tryTargeting(ai);
    }

    public void onEnd(EntityAI ai) {
        ai.entity.target = null;
    }
}
