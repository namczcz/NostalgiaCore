package io.nostalgiacore.entity;

import io.nostalgiacore.world.Level;

/** Port of src/entity/Vehicle.php. */
public abstract class Vehicle extends Entity implements Rideable {
    public static final int CLASS_TYPE = ENTITY_OBJECT;

    protected Vehicle(Level level, int eid, int classType, int type, java.util.Map<String, Object> data) {
        super(level, eid, classType, type, data);
    }
}
