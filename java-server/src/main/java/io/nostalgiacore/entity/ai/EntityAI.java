package io.nostalgiacore.entity.ai;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Living;
import io.nostalgiacore.entity.ai.tasks.TaskBase;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/entity/ai/EntityAI.php. */
public class EntityAI {
    public MobController mobController;
    public Living entity;

    protected final Map<String, TaskBase> tasks = new LinkedHashMap<>();

    public TaskBase lastTask;

    public EntityAI(Living entity) {
        this.entity = entity;
        this.mobController = new MobController(entity);
    }

    public boolean canSee(Entity entity) {
        return this.entity.canSee(entity);
    }

    public void addTask(TaskBase task) {
        tasks.put(task.getName(), task);
    }

    public boolean removeTask(String name) {
        return tasks.remove(name) != null;
    }

    public TaskBase getTask(String id) {
        return tasks.get(id);
    }

    public boolean isStarted(String id) {
        TaskBase task = getTask(id);
        return task != null && task.isStarted;
    }

    public void updateTasks() {
        if (entity == null) {
            return;
        }
        for (TaskBase t : tasks.values()) {
            if (!t.isStarted && t.canBeExecuted(this)) {
                t.isStarted = true;
                t.onStart(this);
            }
            if (t.isStarted) {
                t.onUpdate(this);
                if (t.selfCounter <= 0) {
                    t.isStarted = false;
                    t.onEnd(this);
                }
            }
        }
    }
}
