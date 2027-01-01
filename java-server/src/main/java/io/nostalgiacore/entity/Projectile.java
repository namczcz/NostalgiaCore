package io.nostalgiacore.entity;

import io.nostalgiacore.util.Vec3;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.MovingObjectPosition;

import java.util.Map;

/** Port of src/entity/Projectile.php. */
public abstract class Projectile extends Entity {
    public static final int CLASS_TYPE = ENTITY_OBJECT;

    public int shooterEID = 0;
    public int shake = 0;
    public boolean inGround = false;
    public int ticksInAir = 0;
    public int ticksInGround = 0;
    public int xTile = 0;
    public int yTile = 0;
    public int zTile = 0;
    public int inTile = 0;

    protected Projectile(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        this.gravity = 0.03;
        setSize(0.25, 0.25);

        this.x -= Math.cos(this.yaw / 180 * Math.PI) * 0.16;
        this.y -= 0.1;
        this.z -= Math.cos(this.yaw / 180 * Math.PI) * 0.16;
        boundingBox.setBounds(x - radius, y - yOffset, z - radius, x + radius, y - yOffset + height, z + radius);

        Object shooterData = data == null ? null : data.get("shooter");
        Entity shooter = null;
        if (shooterData instanceof Number n) {
            shooter = level.getEntity(n.intValue());
        } else if (shooterData instanceof Entity e) {
            shooter = e;
        }
        this.inTile = intData("inTile", this.inTile);
        this.inGround = boolData("inGround", this.inGround);
        this.xTile = intData("xTile", this.xTile);
        this.yTile = intData("yTile", this.yTile);
        this.zTile = intData("zTile", this.zTile);

        if (shooter != null) {
            this.shooterEID = shooter.eid;
            if (shooter.isPlayer()) {
                double shootX = doubleData("shootX", 0);
                double shootY = doubleData("shootY", 0);
                double shootZ = doubleData("shootZ", 0);
                double throwPower = 1.5;
                shoot(shootX, shootY, shootZ, throwPower, 1.0);
            }
        }
    }

    /** Port of Projectile::shoot(). */
    public void shoot(double d, double d1, double d2, double f, double f1) {
        double f2 = Math.sqrt(d * d + d1 * d1 + d2 * d2);
        d /= f2;
        d1 /= f2;
        d2 /= f2;
        d += random.nextGaussian() * 0.0075 * f1;
        d1 += random.nextGaussian() * 0.0075 * f1;
        d2 += random.nextGaussian() * 0.0075 * f1;
        d *= f;
        d1 *= f;
        d2 *= f;
        this.speedX = d;
        this.speedY = d1;
        this.speedZ = d2;
        double f3 = Math.sqrt(d * d + d2 * d2);
        this.yaw = (float) ((Math.atan2(d, d2) * 180) / Math.PI);
        this.pitch = (float) ((Math.atan2(d1, f3) * 180) / Math.PI);
        updatePosition();
    }

    public boolean update(double now) {
        this.lastX = x;
        this.lastY = y;
        this.lastZ = z;
        this.lastPitch = pitch;
        this.lastYaw = yaw;
        this.lastSpeedX = speedX;
        this.lastSpeedY = speedY;
        this.lastSpeedZ = speedZ;
        this.needsUpdate = true;
        handleWaterMovement();
        if (fire > 0) {
            if (!isImmuneToFire) {
                if ((fire % 20) == 0) {
                    harm(1, "burning");
                }
                --fire;
            } else {
                fire -= 4;
                if (fire <= 0) {
                    fire = 0;
                }
            }
            if (fire <= 0) {
                updateMetadata();
            }
        }

        if (handleLavaMovement()) {
            if (!isImmuneToFire) {
                harm(4, "fire");
                if (fire < 20 * 30) {
                    fire = 20 * 30;
                }
            }
        }

        if (isInVoid()) {
            outOfWorld();
        }

        if (shake > 0) {
            --shake;
        }

        boolean doCollision = false;
        if (!inGround) {
            ++ticksInAir;
            doCollision = true;
        } else {
            int blockID = level.getBlockId(xTile, yTile, zTile);
            if (inTile != blockID) {
                this.speedX += io.nostalgiacore.util.Utils.lcgValue() * 0.2;
                this.speedY += io.nostalgiacore.util.Utils.lcgValue() * 0.2;
                this.speedZ += io.nostalgiacore.util.Utils.lcgValue() * 0.2;
                this.inGround = false;
                this.ticksInAir = this.ticksInGround = 0;
                doCollision = true;
            }
        }

        if (doCollision) {
            Vec3 start = new Vec3(x, y, z);
            Vec3 end = new Vec3(x + speedX, y + speedY, z + speedZ);
            MovingObjectPosition v4 = level.rayTraceBlocks(start, end);
            start = new Vec3(x, y, z);
            if (v4 != null) {
                end = new Vec3(v4.hitVector.x, v4.hitVector.y, v4.hitVector.z);
            } else {
                end = new Vec3(x + speedX, y + speedY, z + speedZ);
            }

            java.util.List<Entity> entities = level.getEntitiesInAABB(
                    boundingBox.addCoord(speedX, speedY, speedZ).expand(1, 1, 1));
            double bestDist = 0;
            Entity bestEnt = null;

            for (Entity ent : entities) {
                if (ent.eid != eid && ent.isPickable() && (ent.eid != shooterEID || ticksInAir >= 5)) {
                    io.nostalgiacore.util.Aabb v12 = ent.boundingBox.expand(0.3, 0.3, 0.3);
                    MovingObjectPosition v13 = v12.calculateIntercept(start, end);
                    if (v13 != null) {
                        double dist = start.distance(v13.hitVector);
                        if (dist < bestDist || bestDist == 0) {
                            bestEnt = ent;
                        }
                    }
                }
            }

            if (bestEnt != null) {
                v4 = MovingObjectPosition.fromEntity(bestEnt);
            }

            if (v4 != null) {
                onHit(v4);
            }
            this.x += speedX;
            this.y += speedY;
            this.z += speedZ;
            double v21 = Math.sqrt(speedX * speedX + speedZ * speedZ);
            this.yaw = (float) (Math.atan2(speedX, speedZ) * 180 / Math.PI);
            this.pitch = (float) (Math.atan2(speedY, v21) * 180 / Math.PI);

            this.pitch = (float) (lastPitch + (pitch - lastPitch) * 0.2);
            this.yaw = (float) (lastYaw + (yaw - lastYaw) * 0.2);

            double v24 = inWater ? 0.8 : 0.99;
            this.speedX *= v24;
            this.speedY *= v24;
            this.speedZ *= v24;
            this.speedY -= gravity;
            double v7 = width / 2;
            double v8 = height;
            boundingBox.setBounds(x - v7, y - yOffset, z - v7, x + v7, y - yOffset + v8, z + v7);
        }
        return true;
    }

    public void onHit(MovingObjectPosition hitResult) {
    }

    public Map<String, Object> createSaveData() {
        Map<String, Object> data = super.createSaveData();
        data.put("inTile", inTile);
        data.put("inGround", inGround);
        data.put("xTile", xTile);
        data.put("yTile", yTile);
        data.put("zTile", zTile);
        return data;
    }

    public void spawn(io.nostalgiacore.game.Player player) {
        io.nostalgiacore.network.protocol.packet.Packets.AddEntityPacket pk =
                new io.nostalgiacore.network.protocol.packet.Packets.AddEntityPacket();
        pk.eid = eid;
        pk.type = type;
        pk.x = (float) x;
        pk.y = (float) y;
        pk.z = (float) z;
        pk.speedX = speedX;
        pk.speedY = speedY;
        pk.speedZ = speedZ;
        pk.did = 0;
        player.dataPacket(pk);
    }
}
