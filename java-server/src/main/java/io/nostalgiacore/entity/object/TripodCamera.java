package io.nostalgiacore.entity.object;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.world.Level;

import java.util.Map;

/** Port of src/entity/object/TripodCamera.php. */
public class TripodCamera extends Entity {
    public static final int TYPE = OBJECT_TRIPOD_CAMERA;

    public TripodCamera(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        setHealth(10000000, "generic");
    }

    public boolean isPickable() {
        return !dead;
    }

    public boolean interactWith(Entity e, int action) {
        if (e.isPlayer() && action == 1) {
            server.schedule(40, this::close, false);
        }
        return super.interactWith(e, action);
    }
}
