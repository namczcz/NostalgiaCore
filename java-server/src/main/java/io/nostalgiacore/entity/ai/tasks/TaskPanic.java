package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Animal;
import io.nostalgiacore.entity.ai.EntityAI;
import io.nostalgiacore.util.MtRandom;

/** Port of src/entity/ai/tasks/TaskPanic.php. */
public class TaskPanic extends TaskBase {
    protected int randX = 2;
    protected int randZ = 2;

    public double speedMultiplier;

    public TaskPanic(double speedMultiplier) {
        this.speedMultiplier = speedMultiplier;
    }

    public void onStart(EntityAI ai) {
        this.selfCounter = 60;
        regenerateRandXZ();
    }

    public void onEnd(EntityAI ai) {
        if (ai.entity instanceof Animal animal) {
            animal.inPanic = false;
        }
        reset();
    }

    public void regenerateRandXZ() {
        this.randX = MtRandom.mtRand(0, 1) != 0 ? -1 : 1;
        this.randZ = MtRandom.mtRand(0, 1) != 0 ? -1 : 1;
    }

    public void reset() {
        this.randX = this.randZ = 2;
    }

    public void onUpdate(EntityAI ai) {
        --selfCounter;
        if (selfCounter % 20 == 0) {
            regenerateRandXZ();
        }
        ai.mobController.setMovingOffset(randX, 0, randZ, speedMultiplier);
    }

    public boolean canBeExecuted(EntityAI ai) {
        return ai.entity instanceof Animal animal && animal.inPanic && ai.entity.knockbackTime <= 0;
    }
}
