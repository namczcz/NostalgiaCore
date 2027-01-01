package io.nostalgiacore.entity.object;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Vehicle;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.world.Level;

import java.util.List;
import java.util.Map;

/** Port of src/entity/object/Minecart.php. */
public class Minecart extends Vehicle {
    public static final int TYPE = OBJECT_MINECART;

    private static final int[][][] MATRIX = {
            {{0, 0, -1}, {0, 0, 1}},
            {{-1, 0, 0}, {1, 0, 0}},
            {{-1, -1, 0}, {1, 0, 0}},
            {{-1, 0, 0}, {1, -1, 0}},
            {{0, 0, -1}, {0, -1, 1}},
            {{0, -1, -1}, {0, 0, 1}},
            {{0, 0, 1}, {1, 0, 0}},
            {{0, 0, 1}, {-1, 0, 0}},
            {{0, 0, -1}, {-1, 0, 0}},
            {{0, 0, -1}, {1, 0, 0}},
    };

    private int hurtTime = 0;
    private double damage = 0;
    private int minecartX = 0;
    private int minecartY = 0;
    private int minecartZ = 0;
    private int turnProgress = 0;
    public boolean isInReverse = false;

    public Minecart(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        this.canBeAttacked = true;
        this.x = doubleData("TileX", this.x);
        this.y = doubleData("TileY", this.y);
        this.z = doubleData("TileZ", this.z);
        setHealth(1, "generic");
        setSize(0.98, 0.7);
        this.yOffset = this.height / 2;
        this.stepHeight = 0;
    }

    public boolean isPickable() {
        return !dead;
    }

    public List<int[]> getDrops() {
        java.util.List<int[]> drops = new java.util.ArrayList<>();
        drops.add(new int[]{Material.MINECART, 0, 1});
        return drops;
    }

    public static boolean isRailID(int id) {
        // DETECTOR_RAIL has no Material constant in this port yet (id 28).
        return id == Material.POWERED_RAIL || id == Material.RAIL || id == 28;
    }

    public static boolean isRailBlock(Level level, int x, int y, int z) {
        return isRailID(level.getBlockId(x, y, z));
    }

    /** Port of Minecart::getPos(). Returns null when not on a rail. */
    public double[] getPos(double x, double y, double z) {
        int blockX = (int) Math.floor(x);
        int blockY = (int) Math.floor(y);
        int blockZ = (int) Math.floor(z);

        if (isRailBlock(level, blockX, blockY - 1, blockZ)) {
            --blockY;
        }

        int[] idm = level.getBlock(blockX, blockY, blockZ);
        int id = idm[0];
        int meta = idm[1];
        if (isRailID(id)) {
            if (id == Material.POWERED_RAIL) {
                meta &= 7;
            }
            if (meta < 0 || meta >= MATRIX.length) {
                meta = 0;
            }
            int[][] mat = MATRIX[meta];
            double v13;
            double v15 = blockX + 0.5 + mat[0][0] * 0.5;
            double v17 = blockY + 0.5 + mat[0][1] * 0.5;
            double v19 = blockZ + 0.5 + mat[0][2] * 0.5;

            double v21 = blockX + 0.5 + mat[1][0] * 0.5;
            double v23 = blockY + 0.5 + mat[1][1] * 0.5;
            double v25 = blockZ + 0.5 + mat[1][2] * 0.5;

            double v27 = v21 - v15;
            double v29 = (v23 - v17) * 2;
            double v31 = v25 - v19;

            if (v27 == 0) {
                x = blockX + 0.5;
                v13 = z - blockZ;
            } else if (v31 == 0) {
                z = blockZ + 0.5;
                v13 = x - blockX;
            } else {
                double v33 = x - v15;
                double v35 = z - v19;
                v13 = (v33 * v27 + v35 * v31) * 2;
            }

            x = v15 + v27 * v13;
            y = v17 + v29 * v13;
            z = v19 + v31 * v13;

            if (v29 < 0) ++y;
            if (v29 > 0) y += 0.5;
            return new double[]{x, y, z};
        }

        return null;
    }

    public void moveAlongTrack(int x, int y, int z, double maxSpeed, double boost, int id, int meta) {
        this.fallDistance = 0;
        double[] vec = getPos(this.x, this.y, this.z);
        this.y = y;

        if (id == Material.POWERED_RAIL) {
            meta &= 7;
        }
        if (meta < 0 || meta >= MATRIX.length) {
            meta = 0;
        }

        if (meta >= 2 && meta <= 5) {
            this.y = y + 1;
        }

        switch (meta) {
            case 2 -> this.speedX -= boost;
            case 3 -> this.speedX += boost;
            case 4 -> this.speedZ += boost;
            case 5 -> this.speedZ -= boost;
            default -> {
            }
        }

        int[][] mat = MATRIX[meta];
        double matXDiff = mat[1][0] - mat[0][0];
        double matZDiff = mat[1][2] - mat[0][2];
        double matDiffTotal = Math.sqrt(matXDiff * matXDiff + matZDiff * matZDiff);

        if ((speedZ * matZDiff + speedX * matXDiff) < 0) {
            matXDiff = -matXDiff;
            matZDiff = -matZDiff;
        }
        double speedTotal = Math.sqrt(speedZ * speedZ + speedX * speedX);
        if (speedTotal > 2) {
            speedTotal = 2;
        }
        this.speedX = (speedTotal * matXDiff) / matDiffTotal;
        this.speedZ = (speedTotal * matZDiff) / matDiffTotal;

        if (linkedEntity != 0 && !isRider) {
            Entity rider = level.getEntity(linkedEntity);
            if (rider != null && (rider.isPlayer() || rider.classType == ENTITY_MOB)) {
                if (rider.moveForward > 0) {
                    double v32 = Math.sin(yaw * Math.PI / 180);
                    double v33 = Math.cos(yaw * Math.PI / 180);
                    if (speedZ * speedZ + speedX * speedX < 0.01) {
                        this.speedX -= v32 * 0.1;
                        this.speedZ += v33 * 0.1;
                    }
                }
            }
        }

        double v38 = (x + 0.5) + (mat[0][0] * 0.5);
        double v39 = (z + 0.5) + (mat[0][2] * 0.5);
        double v40 = ((x + 0.5) + (mat[1][0] * 0.5)) - v38;
        double v41 = ((z + 0.5) + (mat[1][2] * 0.5)) - v39;

        double v42;
        if (v40 == 0) {
            v42 = this.z - z;
        } else if (v41 == 0) {
            v42 = this.x - x;
        } else {
            double v44 = ((this.z - v39) * v41) + ((this.x - v38) * v40);
            v42 = v44 + v44;
        }

        this.x = v38 + (v40 * v42);
        this.z = v39 + (v41 * v42);

        setPos(this.x, this.y + this.yOffset + 0.00001, this.z);
        double dx = this.speedX;
        double dz = this.speedZ;
        if (linkedEntity != 0 && !isRider) {
            dx *= 0.75;
            dz *= 0.75;
        }
        if (dx < -maxSpeed) dx = -maxSpeed;
        else if (dx > maxSpeed) dx = maxSpeed;
        if (dz < -maxSpeed) dz = -maxSpeed;
        else if (dz > maxSpeed) dz = maxSpeed;

        move(dx, 0, dz);

        if (mat[0][1] != 0) {
            if (((int) Math.floor(this.x) - x) == mat[0][0] && ((int) Math.floor(this.z) - z) == mat[0][2]) {
                setPos(this.x, mat[0][1] + this.y, this.z);
            } else if (mat[1][1] != 0) {
                if (((int) Math.floor(this.x) - x) == mat[1][0] && ((int) Math.floor(this.z) - z) == mat[1][2]) {
                    setPos(this.x, mat[1][1] + this.y, this.z);
                }
            }
        } else if (mat[1][1] != 0) {
            if (((int) Math.floor(this.x) - x) == mat[1][0] && ((int) Math.floor(this.z) - z) == mat[1][2]) {
                setPos(this.x, mat[1][1] + this.y, this.z);
            }
        }

        applyNaturalSlowdown();
        double[] vec2 = getPos(this.x, this.y, this.z);
        if (vec2 != null && vec != null) {
            double yDiff = (vec[1] - vec2[1]) * 0.05;
            double totalSpeed = Math.sqrt(speedZ * speedZ + speedX * speedX);
            if (totalSpeed > 0) {
                this.speedX = (speedX / totalSpeed) * (totalSpeed + yDiff);
                this.speedZ = (speedZ / totalSpeed) * (totalSpeed + yDiff);
            }
            setPos(this.x, vec2[1], this.z);
        }

        if ((int) Math.floor(this.x) != x || (int) Math.floor(this.z) != z) {
            double totalSpeed = Math.sqrt(speedZ * speedZ + speedX * speedX);
            this.speedX = ((int) Math.floor(this.x) - x) * totalSpeed;
            this.speedZ = ((int) Math.floor(this.z) - z) * totalSpeed;
        }

        if (id == Material.POWERED_RAIL) {
            double totalSpeed = Math.sqrt(speedZ * speedZ + speedX * speedX);
            if (totalSpeed > 0.01) {
                this.speedX += ((speedX / totalSpeed) * 0.06);
                this.speedZ += ((speedZ / totalSpeed) * 0.06);
                return;
            }

            if (meta == 1) {
                double v63;
                if (level.isSolidBlock(level.getBlockId(x - 1, y, z))) {
                    v63 = 0.02;
                } else {
                    if (!level.isSolidBlock(level.getBlockId(x + 1, y, z))) {
                        return;
                    }
                    v63 = -0.02;
                }
                this.speedX = v63;
            } else if (meta == 0) {
                if (level.isSolidBlock(level.getBlockId(x, y, z - 1))) {
                    return;
                }
                if (!level.isSolidBlock(level.getBlockId(x, y, z + 1))) {
                    return;
                }
                this.speedZ = -0.02;
            }
        }
    }

    public void applyNaturalSlowdown() {
        double mult = linkedEntity != 0 && !isRider ? 0.997 : 0.96;
        this.speedX *= mult;
        this.speedY = 0;
        this.speedZ *= mult;
    }

    public void comeOffTrack(double topSpeed) {
        if (speedX < -topSpeed) speedX = -topSpeed;
        else if (speedX > topSpeed) speedX = topSpeed;
        if (speedZ < -topSpeed) speedZ = -topSpeed;
        else if (speedZ > topSpeed) speedZ = topSpeed;

        if (onGround) {
            this.speedX *= 0.5;
            this.speedY *= 0.5;
            this.speedZ *= 0.5;
        }

        move(speedX, speedY, speedZ);

        if (!onGround) {
            this.speedX *= 0.95;
            this.speedY *= 0.95;
            this.speedZ *= 0.95;
        }
    }

    public void applyCollision(Entity collided) {
        double diffX = collided.x - this.x;
        double diffZ = collided.z - this.z;
        double dist = diffX * diffX + diffZ * diffZ;
        if (dist >= 0.0001) {
            double sqrtMax = Math.sqrt(dist);
            diffX /= sqrtMax;
            diffZ /= sqrtMax;
            double v = 1 / sqrtMax;
            double col = v > 1 ? 1 : v;
            diffX *= col;
            diffZ *= col;
            diffX *= 0.1;
            diffZ *= 0.1;
            diffX *= 0.5;
            diffZ *= 0.5;
            addVelocity(-diffX, 0, -diffZ);
            collided.addVelocity(diffX / 4, 0, diffZ / 4);
        }
    }

    public boolean update(double now) {
        if (closed) {
            return false;
        }
        updateLast();
        this.speedY -= 0.04;

        int blockX = (int) Math.floor(x);
        int blockY = (int) Math.floor(y);
        int blockZ = (int) Math.floor(z);

        if (isRailBlock(level, blockX, blockY - 1, blockZ)) {
            --blockY;
        }

        int[] idm = level.getBlock(blockX, blockY, blockZ);
        if (isRailID(idm[0])) {
            moveAlongTrack(blockX, blockY, blockZ, 0.4, 0.0078125, idm[0], idm[1]);
        } else {
            comeOffTrack(0.4);
        }

        doBlocksCollision();

        this.pitch = 0;
        double diffX = lastX - x;
        double diffZ = lastZ - z;

        if (diffX * diffX + diffZ * diffZ > 0.001) {
            this.yaw = (float) (Math.atan2(diffZ, diffX) * 180 / Math.PI);
            if (isInReverse) {
                this.yaw += 180;
            }
        }

        double yw = (yaw - lastYaw) % 360;
        if (yw >= 180) yw -= 360;
        if (yw < 180) yw += 360;

        if (yw < -170 || yw >= 170) {
            this.isInReverse = !isInReverse;
            this.yaw = yaw + 180;
        }

        io.nostalgiacore.util.Aabb bb = boundingBox.expand(0.2, 0, 0.2);
        int minChunkX = ((int) (bb.minX - 2)) >> 4;
        int minChunkZ = ((int) (bb.minZ - 2)) >> 4;
        int maxChunkX = ((int) (bb.minX + 2)) >> 4;
        int maxChunkZ = ((int) (bb.minZ + 2)) >> 4;

        for (int chunkX = minChunkX; chunkX <= maxChunkX; ++chunkX) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; ++chunkZ) {
                for (Entity e : level.getEntitiesInChunk(chunkX, chunkZ)) {
                    if (e.eid != eid && e.eid != linkedEntity) {
                        if (e.isPushable() && e.boundingBox.intersectsWith(bb)) {
                            if (e.isPlayer()) {
                                this.applyCollision(e);
                            } else {
                                e.applyCollision(this);
                            }
                        }
                    }
                }
            }
        }
        return true;
    }

    public void close() {
        super.close();
        if (linkedEntity != 0) {
            Entity ent = level.getEntity(linkedEntity);
            if (ent != null) {
                ent.stopRiding();
            } else {
                io.nostalgiacore.util.Console.warn(this + " is being ridden by invalid entity " + linkedEntity);
            }
        }
    }

    public boolean isPushable() {
        return false;
    }

    public void spawn(io.nostalgiacore.game.Player player) {
        Packets.AddEntityPacket pk = new Packets.AddEntityPacket();
        pk.eid = eid;
        pk.type = type;
        pk.x = (float) x;
        pk.y = (float) y;
        pk.z = (float) z;
        player.dataPacket(pk);

        Packets.SetEntityMotionPacket motion = new Packets.SetEntityMotionPacket();
        motion.eid = eid;
        motion.speedX = (float) speedX;
        motion.speedY = (float) speedY;
        motion.speedZ = (float) speedZ;
        player.dataPacket(motion);
    }

    public boolean interactWith(Entity e, int action) {
        if (action == 1 && e.isPlayer() && canRide(e)) {
            e.setRiding(this, 0);
            return true;
        }
        if (action == 2 && e.eid == linkedEntity) {
            return false;
        }
        return super.interactWith(e, action);
    }

    public boolean canRide(Entity e) {
        return linkedEntity == 0 && e.linkedEntity == 0;
    }
}
