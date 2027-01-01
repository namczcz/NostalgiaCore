package io.nostalgiacore.entity;

import io.nostalgiacore.entity.ai.EntityAI;
import io.nostalgiacore.entity.ai.path.PathFollower;
import io.nostalgiacore.entity.path.TileNavigator;
import io.nostalgiacore.util.Aabb;
import io.nostalgiacore.world.Level;

import java.util.List;
import java.util.Map;

/** Port of src/entity/Living.php. */
public abstract class Living extends Entity implements Pathfindable {

    public static boolean despawnMobs = false;
    public static int despawnTimer = 18000;
    public static boolean entityPushing = false;

    public static boolean pathfinderTest = false;

    public Entity target = null;
    public EntityAI ai;
    public TileNavigator pathFinder;
    public List<Integer> path = null;
    public int currentIndex = 0;
    public Integer currentNode = null;
    public PathFollower pathFollower;
    public int ticksExisted = 0;

    public double landMovementFactor = 0.1;
    public double jumpMovementFactor = 0.02;
    public Double aiMoveSpeed = null;

    public double renderYawOffset = 0.0;
    public boolean jumping;
    public int jumpTicks;

    public static boolean pathfind = true;

    protected Living(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        this.ai = new EntityAI(this);
        this.pathFinder = new TileNavigator(this);
        this.pathFollower = new PathFollower(this);
        this.canBeAttacked = true;
        this.hasGravity = true;
        this.hasKnockback = true;
    }

    public boolean isPickable() {
        return !dead;
    }

    public void fall() {
        int dmg = (int) Math.ceil(fallDistance - 3);
        if (dmg > 0) {
            harm(dmg, "fall");
        }
    }

    public void handlePlayerSearcher(io.nostalgiacore.game.Player player, double dist) {
    }

    public Double getAIMoveSpeed() {
        return aiMoveSpeed;
    }

    public int getVerticalFaceSpeed() {
        return 40;
    }

    public void setAIMoveSpeed(double speed) {
        this.aiMoveSpeed = speed;
        this.moveForward = speed;
    }

    public boolean hasPath() {
        return path != null;
    }

    public void eatGrass() {
    }

    public void close() {
        super.close();
        if (pathFollower != null) {
            pathFollower.entity = null;
        }
        if (ai != null) {
            ai.entity = null;
            if (ai.mobController != null) {
                ai.mobController.entity = null;
            }
            this.ai = null;
        }
        if (pathFinder != null) {
            pathFinder.entity = null;
        }
    }

    public boolean canBeShot() {
        return true;
    }

    public boolean isPushable() {
        return !dead;
    }

    public void collideHandler() {
        Aabb bb = boundingBox.expand(0.2, 0, 0.2);
        int minChunkX = ((int) (bb.minX)) >> 4;
        int minChunkZ = ((int) (bb.minZ)) >> 4;
        int maxChunkX = ((int) (bb.minX)) >> 4;
        int maxChunkZ = ((int) (bb.minZ)) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; ++chunkX) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; ++chunkZ) {
                for (Entity other : level.getEntitiesInChunk(chunkX, chunkZ)) {
                    if (other.isPushable() && bb.intersectsWith(other.boundingBox)) {
                        other.applyCollision(this);
                    }
                }
            }
        }
    }

    public boolean update(double now) {
        if (despawnMobs && ++ticksExisted > despawnTimer) {
            close();
            return false;
        }
        if (closed) {
            return false;
        }
        if (level != null && level.mobSpawner != null && level.mobSpawner.checkDespawn(this)) {
            close();
            return false;
        }
        return super.update(now);
    }

    public void updateEntityMovement() {
        if (!dead && Entity.allowedAI && idleTime <= 0 && !pathfinderTest) {
            ai.updateTasks();
        }
        if (pathfinderTest) {
            if (!hasPath()) {
                if (pathfind) {
                    this.path = pathFinder.navigate(level,
                            (int) x, (int) y, (int) z,
                            (int) x + io.nostalgiacore.util.MtRandom.mtRand(-16, 16), (int) y,
                            (int) z + io.nostalgiacore.util.MtRandom.mtRand(-16, 16),
                            16);
                }
            }
            pathFollower.followPath();
        }

        if (jumping) {
            if (!inWater && !inLava) {
                if (onGround && jumpTicks <= 0) {
                    jump();
                    jumpTicks = 10;
                }
            } else {
                speedY += 0.04;
            }
        } else {
            jumpTicks = 0;
        }

        ai.mobController.movementTick();
        ai.mobController.rotateTick();
        ai.mobController.jumpTick();

        if (Math.abs(speedX) < MIN_POSSIBLE_SPEED) speedX = 0;
        if (Math.abs(speedZ) < MIN_POSSIBLE_SPEED) speedZ = 0;
        if (Math.abs(speedY) < MIN_POSSIBLE_SPEED) speedY = 0;
        this.moveStrafing *= 0.98;
        this.moveForward *= 0.98;
        double savedLandFactor = landMovementFactor;
        this.landMovementFactor *= getSpeedModifier();
        moveEntityWithHeading(moveStrafing, moveForward);
        this.landMovementFactor = savedLandFactor;
        ai.mobController.updateHeadYaw();

        if (entityPushing) {
            collideHandler();
        }
    }

    public void jump() {
        this.speedY = 0.42;
    }

    public void counterUpdate() {
        super.counterUpdate();
        if (jumpTicks > 0) --jumpTicks;
    }

    /** Port of Living::moveEntityWithHeading(). */
    public void moveEntityWithHeading(double strafe, double forward) {
        if (inWater) {
            double prevPosY = y;
            moveFlying(strafe, forward, 0.02);
            move(speedX, speedY, speedZ);
            this.speedX *= 0.8;
            this.speedY *= 0.8;
            this.speedZ *= 0.8;
            this.speedY -= 0.02;
            if (isCollidedHorizontally && isFree(speedX, speedY + 0.6 - y + prevPosY, speedZ)) {
                this.speedY = 0.3;
            }
        } else if (inLava) {
            double prevPosY = y;
            moveFlying(strafe, forward, 0.02);
            move(speedX, speedY, speedZ);
            this.speedX *= 0.5;
            this.speedY *= 0.5;
            this.speedZ *= 0.5;
            this.speedY -= 0.02;
            if (isCollidedHorizontally && isFree(speedX, speedY + 0.6 - y + prevPosY, speedZ)) {
                this.speedY = 0.3;
            }
        } else {
            double friction = 0.91;
            if (onGround) {
                friction = 0.546;
                int blockAt = level.getBlockId((int) Math.floor(x), (int) Math.floor(boundingBox.minY) - 1, (int) Math.floor(z));
                if (blockAt > 0) {
                    friction = level.getBlockSlipperiness(blockAt) * 0.91;
                }
            }

            double var8 = 0.16277 / (friction * friction * friction);

            double var5;
            if (onGround) {
                var5 = getAIMoveSpeed() == null ? 0 : getAIMoveSpeed();
                var5 *= var8;
            } else {
                var5 = jumpMovementFactor;
            }

            moveFlying(strafe, forward, var5);

            friction = 0.91;
            if (onGround) {
                friction = 0.546;
                int blockAt = level.getBlockId((int) Math.floor(x), (int) Math.floor(boundingBox.minY) - 1, (int) Math.floor(z));
                if (blockAt > 0) {
                    friction = level.getBlockSlipperiness(blockAt) * 0.91;
                }
            }

            if (isOnLadder()) {
                double speedY = this.speedY;
                this.fallDistance = 0;
                if (speedY < -0.15) {
                    this.speedY = -0.15;
                }
            }

            move(speedX, speedY, speedZ);

            if (isOnLadder() && isCollidedHorizontally) {
                this.speedY = 0.2;
            }

            this.speedY -= 0.08;
            this.speedY *= 0.98;
            this.speedX *= friction;
            this.speedZ *= friction;

            if (isCollidedHorizontally && enableAutojump) {
                ai.mobController.setJumping(true);
            }
        }
    }

    public void sendMoveUpdate() {
        if (counter % 3 != 0) {
            return;
        }
        super.sendMoveUpdate();
    }
}
