package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.ai.EntityAI;

/** Port of src/entity/ai/tasks/TaskBase.php. */
public abstract class TaskBase {
    public boolean isStarted = false;
    public int selfCounter = 0;

    public abstract void onStart(EntityAI ai);

    public abstract void onUpdate(EntityAI ai);

    public abstract void onEnd(EntityAI ai);

    public abstract boolean canBeExecuted(EntityAI ai);

    public int getIdleTimeAfterEnd() {
        return 0;
    }

    public void reset() {
        this.isStarted = false;
        this.selfCounter = 0;
    }

    /** Port of TaskBase::__toString() (the class name). */
    public String getName() {
        return getClass().getSimpleName();
    }
}
