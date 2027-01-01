package io.nostalgiacore.entity.object;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Projectile;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.MovingObjectPosition;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/entity/object/ThrownEgg.php. */
public class ThrownEgg extends Projectile {
    public static final int TYPE = OBJECT_EGG;

    public ThrownEgg(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
    }

    public void onHit(MovingObjectPosition hitResult) {
        if (hitResult.typeOfHit == 1) {
            hitResult.entityHit.harm(0, eid);
        }

        int rand = MtRandom.mtRand(0, 7);
        if (rand == 0) {
            int count = MtRandom.mtRand(0, 31) == 0 ? 4 : 1;
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("x", x);
            data.put("y", y);
            data.put("z", z);
            data.put("yaw", (double) yaw);
            data.put("pitch", 0.0);
            data.put("IsBaby", true);
            for (int i = 0; i < count; ++i) {
                Entity chicken = server.getEntityManager().add(level, ENTITY_MOB, MOB_CHICKEN, data);
                server.getEntityManager().spawnToAll(chicken);
            }
        }

        close();
    }
}
