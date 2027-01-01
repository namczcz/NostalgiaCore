package io.nostalgiacore.entity.object;

import io.nostalgiacore.entity.Projectile;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.MovingObjectPosition;

import java.util.Map;

/** Port of src/entity/object/ThrownSnowball.php. */
public class ThrownSnowball extends Projectile {
    public static final int TYPE = OBJECT_SNOWBALL;

    public ThrownSnowball(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
    }

    public void onHit(MovingObjectPosition hitResult) {
        if (hitResult.typeOfHit == 1) {
            hitResult.entityHit.harm(0, eid);
        }
        close();
    }
}
