package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Animal;
import io.nostalgiacore.entity.ai.EntityAI;
import io.nostalgiacore.entity.monster.Creeper;
import io.nostalgiacore.util.MtRandom;

/** Port of src/entity/ai/tasks/TaskRandomWalk.php. */
public class TaskRandomWalk extends TaskBase {
    private int x;
    private int z;
    public double speedMultiplier;

    public TaskRandomWalk(double speedMultiplier) {
        this.speedMultiplier = speedMultiplier;
    }

    public void onStart(EntityAI ai) {
        this.x = MtRandom.mtRand(-1, 1);
        this.z = MtRandom.mtRand(-1, 1);
        if (this.x == 0 && this.z == 0) {
            reset();
            return;
        }
        this.selfCounter = MtRandom.mtRand(80, 100);
    }

    public void onEnd(EntityAI ai) {
        this.x = this.z = 0;
    }

    public void onUpdate(EntityAI ai) {
        if ((ai.entity instanceof Creeper creeper && creeper.isIgnited())
                || ai.isStarted("TaskTempt") || ai.isStarted("TaskFollowParent") || ai.isStarted("TaskRangedAttack")) {
            reset();
            return;
        }
        --selfCounter;
        ai.mobController.setMovingOffset(x, 0, z, speedMultiplier);
    }

    public boolean canBeExecuted(EntityAI ai) {
        if ((ai.entity instanceof Creeper creeper && creeper.isIgnited()) || ai.entity.hasPath()
                || ai.isStarted("TaskTempt") || ai.isStarted("TaskAttackPlayer") || ai.isStarted("TaskRangedAttack")) {
            return false;
        }
        boolean inPanic = ai.entity instanceof Animal animal && animal.inPanic;
        return !inPanic && !ai.isStarted("TaskMate") && !ai.isStarted("TaskEatTileGoal")
                && !ai.isStarted("TaskLookAround") && !ai.isStarted("TaskFollowParent")
                && !ai.isStarted("TaskLookAtPlayer") && MtRandom.mtRand(0, 120) == 0;
    }
}
