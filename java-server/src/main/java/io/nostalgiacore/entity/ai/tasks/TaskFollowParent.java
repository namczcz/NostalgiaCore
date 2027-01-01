package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Ageable;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.ai.EntityAI;

/** Port of src/entity/ai/tasks/TaskFollowParent.php. */
public class TaskFollowParent extends TaskBase {
    public double speedMultiplier;

    public TaskFollowParent(double speed) {
        this.speedMultiplier = speed;
    }

    public void onStart(EntityAI ai) {
        this.selfCounter = 1;
    }

    public void onEnd(EntityAI ai) {
        this.selfCounter = 0;
    }

    public void onUpdate(EntityAI ai) {
        Ageable self = (Ageable) ai.entity;
        Entity parent = ai.entity instanceof io.nostalgiacore.entity.Animal animal ? animal.parent : null;
        if (!self.isBaby() || parent == null || parent.dead) {
            reset();
            if (ai.entity instanceof io.nostalgiacore.entity.Animal animal) {
                animal.parent = null;
            }
            return;
        }

        double dist = ai.entity.distanceSquared(parent);
        if (dist > 256 || dist < 9) {
            reset();
            return;
        }

        ai.mobController.setLookPosition(parent.x, parent.y + parent.getEyeHeight(), parent.z, 10, ai.entity.getVerticalFaceSpeed());
        ai.mobController.setMovingTarget(parent.x, parent.y, parent.z, speedMultiplier);
    }

    public boolean canBeExecuted(EntityAI ai) {
        Entity parent = ai.entity instanceof io.nostalgiacore.entity.Animal animal ? animal.parent : null;
        return ai.entity instanceof Ageable ageable && ageable.isBaby() && parent != null && !parent.dead;
    }
}
