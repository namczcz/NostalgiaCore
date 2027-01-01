package io.nostalgiacore.entity.ai.tasks;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.ai.EntityAI;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.Utils;

/** Port of src/entity/ai/tasks/TaskLookAtPlayer.php. */
public class TaskLookAtPlayer extends TaskBase {
    public Entity target = null;
    public double distance;

    public TaskLookAtPlayer(double distance) {
        this.distance = distance;
    }

    public boolean canBeExecuted(EntityAI ai) {
        boolean inPanic = ai.entity instanceof io.nostalgiacore.entity.Animal animal && animal.inPanic;
        return !inPanic && Utils.lcgValue() < 0.02 && !ai.entity.isMovingHorizontally()
                && !ai.isStarted("TaskMate") && !ai.isStarted("TaskLookAround") && !ai.isStarted("TaskTempt")
                && !ai.isStarted("TaskPanic") && !ai.entity.hasPath();
    }

    protected Entity findTarget(io.nostalgiacore.entity.Creature e, double r) {
        if (e.closestPlayerDist > r * r || e.closestPlayerEID == null) {
            return null;
        }
        return e.level.getEntity(e.closestPlayerEID);
    }

    public void onStart(EntityAI ai) {
        this.target = findTarget((io.nostalgiacore.entity.Creature) ai.entity, distance);
        if (!(target instanceof Entity) || !target.isPlayer()) {
            reset();
            onEnd(ai);
            return;
        }
        this.selfCounter = MtRandom.mtRand(20, 60);
    }

    public void onUpdate(EntityAI ai) {
        if (!(target instanceof Entity) || Utils.distance(ai.entity, target) > distance
                || !target.level.getName().equals(ai.entity.level.getName())) {
            reset();
            onEnd(ai);
            return;
        }
        ai.mobController.setLookPosition(target.x, target.y + target.getEyeHeight(), target.z, 10, ai.entity.getVerticalFaceSpeed());
        selfCounter--;
    }

    public void onEnd(EntityAI ai) {
        this.target = null;
        ai.entity.pitch = 0;
        ai.entity.sendMoveUpdate();
    }
}
