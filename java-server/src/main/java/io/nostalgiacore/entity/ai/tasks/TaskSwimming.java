package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.ai.EntityAI;
import io.nostalgiacore.util.Utils;

/** Port of src/entity/ai/tasks/TaskSwimming.php. */
public class TaskSwimming extends TaskBase {

    public void onStart(EntityAI ai) {
        this.selfCounter = 1;
    }

    public void onEnd(EntityAI ai) {
    }

    public void onUpdate(EntityAI ai) {
        if (!ai.entity.inWater && !ai.entity.inLava) {
            reset();
            return;
        }
        if (Utils.lcgValue() < 0.8) {
            ai.mobController.setJumping(true);
        }
    }

    public boolean canBeExecuted(EntityAI ai) {
        return ai.entity.inWater || ai.entity.inLava;
    }
}
