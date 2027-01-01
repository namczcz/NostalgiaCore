package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Arrow;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Living;
import io.nostalgiacore.entity.ai.EntityAI;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/entity/ai/tasks/TaskRangedAttack.php. */
public class TaskRangedAttack extends TaskBase {
    public double speedMultiplier;
    public double rangeSquared;
    public int attackCounter = 0;
    public int seenTicks = 0;
    public int ticksNoSeen = 0;

    public TaskRangedAttack(double speed, double range) {
        this.speedMultiplier = speed;
        this.rangeSquared = range * range;
    }

    public void onStart(EntityAI ai) {
        this.selfCounter = 1;
        this.ticksNoSeen = 0;
    }

    public void onEnd(EntityAI ai) {
        ai.entity.target = null;
    }

    public void onUpdate(EntityAI ai) {
        if (!isTargetValid(ai)) {
            reset();
            onEnd(ai);
            return;
        }
        --attackCounter;
        if (ai.canSee(ai.entity.target)) {
            ++seenTicks;
        } else {
            this.seenTicks = 0;
        }

        double dist = ai.entity.distanceSquared(ai.entity.target);
        if (dist > 100 || seenTicks < 20) {
            ai.mobController.setMovingTarget(ai.entity.target.x, ai.entity.target.y, ai.entity.target.z, speedMultiplier);
        } else {
            ai.mobController.headYawIsYaw = true;
        }

        ai.mobController.setLookPosition(ai.entity.target.x, ai.entity.target.y + 0.12, ai.entity.target.z, 10, ai.entity.getVerticalFaceSpeed());

        if (attackCounter <= 0 && seenTicks > 0) {
            rangedAttack(ai.entity, ai.entity.target);
            this.attackCounter = 60;
        }
    }

    public void rangedAttack(Entity selfEntity, Entity target) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("x", selfEntity.x);
        d.put("y", selfEntity.y + 1.6);
        d.put("z", selfEntity.z);
        d.put("yaw", (double) selfEntity.yaw);
        d.put("pitch", (double) selfEntity.pitch);
        Arrow arrow = (Arrow) selfEntity.server.getEntityManager().add(selfEntity.level, Entity.ENTITY_OBJECT, Entity.OBJECT_ARROW, d);
        arrow.shotByEntity = true;
        arrow.shooterEID = selfEntity.eid;
        double posY = target.y + target.getEyeHeight() - 0.1;
        double diffX = target.x - selfEntity.x;
        double diffY = (target.boundingBox.minY + (target.height / 3)) - posY;
        double diffZ = target.z - selfEntity.z;
        double v12 = Math.sqrt(diffX * diffX + diffZ * diffZ);
        if (v12 >= 0.0000001) {
            double yaw = ((Math.atan2(diffZ, diffX) * 180) / Math.PI) - 90;
            double pitch = -((Math.atan2(diffY, v12) * 180) / Math.PI);
            double v16 = diffX / v12;
            double v18 = diffZ / v12;
            arrow.x = selfEntity.x + v16;
            arrow.y = posY;
            arrow.z = selfEntity.z + v18;
            arrow.yaw = (float) yaw;
            arrow.pitch = (float) pitch;
            double v20 = v12 * 0.2;
            arrow.shoot(diffX, diffY + v20, diffZ, 1.6, 12);
            selfEntity.server.getEntityManager().spawnToAll(arrow);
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
        if (e instanceof io.nostalgiacore.entity.Monster monster && monster.closestPlayerToAttackEID != null
                && monster.closestPlayerToAttackDist <= rangeSquared) {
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
}
