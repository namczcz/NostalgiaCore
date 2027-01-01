package io.nostalgiacore.entity;

import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.Vec3;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.MovingObjectPosition;

import java.util.List;
import java.util.Map;

/** Port of src/entity/object/Arrow.php. */
public class Arrow extends Entity {
    public static final int TYPE = OBJECT_ARROW;
    public static final int CLASS_TYPE = ENTITY_OBJECT;

    public int shooterEID = 0;
    public int xTile;
    public int yTile;
    public int zTile;
    public int inTile;
    public int inData;
    public int shake;
    public boolean inGround;
    public int airTicks = 0;
    public boolean criticial = false;
    public int groundTicks = 0;
    public boolean shotByPlayer = false;
    /** Set by TaskRangedAttack (the original stores it as a dynamic property). */
    public boolean shotByEntity = false;

    public Arrow(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        this.gravity = 0.05;
        setSize(0.5, 0.5);
        setName("Arrow");
        Object shooterData = data == null ? null : data.get("shooter");
        if (shooterData instanceof Number n) {
            this.shooterEID = n.intValue();
            Entity shooter = level.getEntity(shooterEID);
            this.shotByPlayer = shooter != null && shooter.isPlayer();
        } else if (shooterData instanceof Entity e) {
            this.shooterEID = e.eid;
            this.shotByPlayer = e.isPlayer();
        }
        this.airTicks = this.groundTicks = 0;
        this.inTile = intData("inTile", this.inTile);
        this.inData = intData("inData", this.inData);
        this.inGround = boolData("inGround", this.inGround);
        this.xTile = intData("xTile", this.xTile);
        this.yTile = intData("yTile", this.yTile);
        this.zTile = intData("zTile", this.zTile);
        this.shotByPlayer = boolData("shotByPlayer", this.shotByPlayer);
    }

    public Map<String, Object> createSaveData() {
        Map<String, Object> data = super.createSaveData();
        data.put("inTile", inTile);
        data.put("inData", inData);
        data.put("inGround", inGround);
        data.put("xTile", xTile);
        data.put("yTile", yTile);
        data.put("zTile", zTile);
        data.put("shotByPlayer", shotByPlayer);
        return data;
    }

    public void handleUpdate() {
        Packets.MoveEntityPacketPosRot pk = new Packets.MoveEntityPacketPosRot();
        pk.eid = eid;
        pk.x = (float) x;
        pk.y = (float) y;
        pk.z = (float) z;
        pk.yaw = (float) yaw;
        pk.pitch = (float) pitch;
        server.getPlayerManager().broadcastPacket(level.getPlayers(), pk);
    }

    /** Port of Arrow::shoot(). */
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
        this.groundTicks = 0;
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

        if (lastPitch == lastYaw && lastYaw == 0) {
            double v1 = Math.sqrt(speedX * speedX + speedZ * speedZ);
            this.lastYaw = this.yaw = (float) (Math.atan2(speedX, speedZ) * 180 / Math.PI);
            this.lastPitch = this.pitch = (float) (Math.atan2(speedY, v1) * 180 / Math.PI);
        }

        if (shake > 0) {
            --shake;
        }

        if (inGround) {
            int[] bm = level.getBlock(xTile, yTile, zTile);
            int blockID = bm[0];
            int blockMeta = bm[1];
            this.speedZ = this.speedX = this.speedY = 0;
            if (blockID == inTile && blockMeta == inData) {
                ++groundTicks;
                if (groundTicks >= 1200) {
                    close();
                }
            } else {
                this.inGround = false;
                this.speedX *= io.nostalgiacore.util.Utils.lcgValue() * 0.2;
                this.speedY *= io.nostalgiacore.util.Utils.lcgValue() * 0.2;
                this.speedZ *= io.nostalgiacore.util.Utils.lcgValue() * 0.2;
                this.groundTicks = this.airTicks = 0;
            }
        } else {
            ++airTicks;
            Vec3 start = new Vec3(x, y, z);
            Vec3 end = new Vec3(x + speedX, y + speedY, z + speedZ);
            MovingObjectPosition v4 = level.rayTraceBlocks(start, end);
            start = new Vec3(x, y, z);
            if (v4 != null) {
                end = new Vec3(v4.hitVector.x, v4.hitVector.y, v4.hitVector.z);
            } else {
                end = new Vec3(x + speedX, y + speedY, z + speedZ);
            }

            List<Entity> entities = level.getEntitiesInAABB(
                    boundingBox.addCoord(speedX, speedY, speedZ).expand(1, 1, 1));
            double bestDist = 0;
            Entity bestEnt = null;

            for (Entity ent : entities) {
                if (ent.eid != eid && ent.isPickable() && (ent.eid != shooterEID || airTicks >= 5)) {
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
                if (v4.entityHit != null) {
                    double v49 = Math.sqrt(speedY * speedY + speedX * speedX + speedZ * speedZ);
                    int damage = (int) Math.ceil(v49 + v49);
                    if (criticial) {
                        damage += io.nostalgiacore.util.MtRandom.mtRand(0, damage / 2 + 1);
                    }
                    if (v4.entityHit.harm(damage, eid)) {
                        close();
                    } else {
                        this.speedX *= -0.1;
                        this.speedY *= -0.1;
                        this.speedZ *= -0.1;
                        this.yaw += 180;
                        this.lastYaw += 180;
                        this.airTicks = 0;
                    }
                } else {
                    this.xTile = v4.blockX;
                    this.yTile = v4.blockY;
                    this.zTile = v4.blockZ;
                    int[] bm = level.getBlock(xTile, yTile, zTile);
                    this.inTile = bm[0];
                    this.inData = bm[1];

                    this.speedX = v4.hitVector.x - x;
                    this.speedY = v4.hitVector.y - y;
                    this.speedZ = v4.hitVector.z - z;

                    double v21 = Math.sqrt(speedX * speedX + speedY * speedY + speedZ * speedZ);
                    if (v21 != 0) {
                        this.x -= speedX / v21 * 0.05;
                        this.y -= speedY / v21 * 0.05;
                        this.z -= speedZ / v21 * 0.05;
                    }

                    this.inGround = true;
                    this.shake = 7;
                    this.criticial = false;
                }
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
            this.speedY -= 0.05;
            double v7 = width / 2;
            double v8 = height;
            boundingBox.setBounds(x - v7, y - yOffset, z - v7, x + v7, y - yOffset + v8, z + v7);

            doBlocksCollision();
        }
        return true;
    }

    public void spawn(io.nostalgiacore.game.Player player) {
        if (this.type == OBJECT_ARROW) {
            Packets.AddEntityPacket pk = new Packets.AddEntityPacket();
            pk.eid = eid;
            pk.type = type;
            pk.x = (float) x;
            pk.y = (float) y;
            pk.z = (float) z;
            pk.did = 1;
            pk.speedX = speedX;
            pk.speedY = speedY;
            pk.speedZ = speedZ;
            player.dataPacket(pk);
        }
    }
}
