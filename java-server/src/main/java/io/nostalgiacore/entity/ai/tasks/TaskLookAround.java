package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.ai.EntityAI;
import io.nostalgiacore.util.Utils;

/** Port of src/entity/ai/tasks/TaskLookAround.php. */
public class TaskLookAround extends TaskBase {
    public double lookOffsetX;
    public double lookOffsetZ;

    public void onStart(EntityAI ai) {
        this.selfCounter = 20 + (int) Utils.lcgValue();
        double v = (Math.PI * 2) * Utils.lcgValue();
        this.lookOffsetX = Math.cos(v);
        this.lookOffsetZ = Math.sin(v);
    }

    public void onEnd(EntityAI ai) {
    }

    public boolean canBeExecuted(EntityAI ai) {
        return ai.entity instanceof io.nostalgiacore.entity.Animal animal && !animal.inPanic
                && !ai.entity.isMoving() && Utils.lcgValue() < 0.02
                && !ai.isStarted("TaskLookAtPlayer") && !ai.isStarted("TaskAttackPlayer")
                && !ai.isStarted("TaskMate") && !ai.isStarted("TaskTempt") && !ai.entity.hasPath();
    }

    public void onUpdate(EntityAI ai) {
        --selfCounter;
        ai.mobController.setLookPosition(ai.entity.x + lookOffsetX, ai.entity.y + ai.entity.getEyeHeight(),
                ai.entity.z + lookOffsetZ, 10, ai.entity.getVerticalFaceSpeed());
    }
}
