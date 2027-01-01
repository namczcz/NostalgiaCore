package io.nostalgiacore.world;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.util.Vec3;

/** Port of src/world/MovingObjectPosition.php. */
public class MovingObjectPosition {
    /** 0 = block, 1 = entity, 2 = none. */
    public int typeOfHit = 2;

    public int blockX;
    public int blockY;
    public int blockZ;

    /** Bottom = 0, Top = 1, East = 2, West = 3, North = 4, South = 5. */
    public int sideHit;

    public Vec3 hitVector;

    public Entity entityHit = null;

    private MovingObjectPosition() {
    }

    public static MovingObjectPosition fromBlock(int x, int y, int z, int side, Vec3 hitVector) {
        MovingObjectPosition ob = new MovingObjectPosition();
        ob.typeOfHit = 0;
        ob.blockX = x;
        ob.blockY = y;
        ob.blockZ = z;
        ob.sideHit = side;
        ob.hitVector = new Vec3(hitVector.x, hitVector.y, hitVector.z);
        return ob;
    }

    public static MovingObjectPosition fromEntity(Entity entity) {
        MovingObjectPosition ob = new MovingObjectPosition();
        ob.typeOfHit = 1;
        ob.entityHit = entity;
        ob.hitVector = new Vec3(entity.x, entity.y, entity.z);
        return ob;
    }
}
