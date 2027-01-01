package io.nostalgiacore.entity.ai;

import io.nostalgiacore.entity.Living;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.Utils;

/** Port of src/entity/ai/MobController.php. */
public class MobController {
    public static boolean ADVANCED = false;
    public static boolean AUTOJUMP = false;
    public static boolean landed = false;

    public Living entity;

    public Float finalYaw;
    public Float finalPitch;
    public double finalHeadYaw;

    public double headYaw;
    public int someTicker = 0;

    protected boolean jumping;

    public double moveToX;
    public double moveToY;
    public double moveToZ;
    public double speedMultiplier;
    public boolean updateMove = false;

    public double lookX;
    public double lookY;
    public double lookZ;
    public double deltaLookYaw;
    public double deltaLookPitch;
    public boolean isLooking = false;

    public boolean headYawIsYaw = false;

    public MobController(Living e) {
        this.entity = e;
    }

    public boolean isDangerous(int id) {
        return id == Material.LAVA || id == Material.STILL_LAVA || id == Material.FIRE;
    }

    public boolean isJumping() {
        return jumping;
    }

    public void setJumping(boolean b) {
        this.jumping = b;
    }

    public boolean isRotationCompleted() {
        return finalHeadYaw == entity.headYaw;
    }

    public void setMovingTarget(double x, double y, double z, double speed) {
        this.moveToX = x;
        this.moveToY = y;
        this.moveToZ = z;
        this.speedMultiplier = speed;
        this.updateMove = true;
    }

    public void setMovingOffset(double x, double y, double z, double speed) {
        this.moveToX = entity.x + x;
        this.moveToY = entity.y + y;
        this.moveToZ = entity.z + z;
        this.speedMultiplier = speed;
        this.updateMove = true;
    }

    public static double limitAngle2(double old, double newA, double limit) {
        double v4 = Utils.wrapAngleTo180(old - newA);
        if (v4 < -limit) {
            v4 = -limit;
        }
        if (v4 >= limit) {
            v4 = limit;
        }
        return old - v4;
    }

    public static double limitAngle(double old, double newA, double limit) {
        double v4 = Utils.wrapAngleTo180(newA - old);
        if (v4 > limit) {
            v4 = limit;
        }
        if (v4 < -limit) {
            v4 = -limit;
        }
        return old + v4;
    }

    public void jumpTick() {
        this.entity.jumping = jumping;
        this.jumping = false;
    }

    public void movementTick() {
        this.entity.moveForward = 0;
        if (updateMove) {
            this.updateMove = false;
            double v1 = Math.floor(entity.boundingBox.minY + 0.5);

            double diffX = moveToX - entity.x;
            double diffZ = moveToZ - entity.z;
            double diffY = moveToY - v1;

            double v8 = diffX * diffX + diffY * diffY + diffZ * diffZ;

            if (v8 >= 0.00000025) {
                double v10 = Math.atan2(diffZ, diffX) * 180 / Math.PI - 90;
                entity.yaw = limitAngle(entity.yaw, v10, 30);
                entity.setAIMoveSpeed(speedMultiplier * entity.getSpeed() * entity.getSpeedModifier());
                if (diffY > 0 && diffX * diffX + diffZ * diffZ < 1) {
                    setJumping(true);
                }
            }
        }
    }

    public void updateHeadYaw() {
        double diffX = entity.x - entity.lastX;
        double diffZ = entity.z - entity.lastZ;
        if ((diffX * diffX + diffZ * diffZ) > 0.00000025) {
            entity.renderYawOffset = entity.yaw;
            entity.headYaw = limitAngle2(entity.renderYawOffset, entity.headYaw, 75);
            this.headYaw = entity.headYaw;
            this.someTicker = 0;
        } else {
            double v5 = 75;
            if (Math.abs(entity.headYaw - headYaw) > 15) {
                this.someTicker = 0;
                this.headYaw = entity.headYaw;
            } else {
                ++someTicker;
                if (someTicker > 10) {
                    v5 = Math.max(1 - (someTicker - 10) / 10.0, 0) * 75;
                }
            }
            entity.renderYawOffset = limitAngle2(entity.headYaw, entity.renderYawOffset, v5);
        }
    }

    public void rotateTick() {
        this.entity.pitch = 0;
        if (isLooking) {
            this.isLooking = false;

            double diffX = lookX - entity.x;
            double diffY = lookY - (entity.y + entity.getEyeHeight());
            double diffZ = lookZ - entity.z;
            double distance = Math.sqrt(diffX * diffX + diffZ * diffZ);

            double v9 = (Math.atan2(diffZ, diffX) * 180 / Math.PI) - 90;
            double v10 = -(Math.atan2(diffY, distance) * 180 / Math.PI);

            this.entity.pitch = limitAngle(entity.pitch, v10, deltaLookPitch);
            this.entity.headYaw = limitAngle(entity.headYaw, v9, deltaLookYaw);
        } else {
            this.entity.headYaw = limitAngle(entity.headYaw, entity.renderYawOffset, 10);
        }

        if (headYawIsYaw) {
            this.entity.yaw = entity.headYaw;
        }
        this.headYawIsYaw = false;
    }

    public void setLookPosition(double posX, double posY, double posZ, double lookYaw, double lookPitch) {
        this.lookX = posX;
        this.lookY = posY;
        this.lookZ = posZ;
        this.deltaLookYaw = lookYaw;
        this.deltaLookPitch = lookPitch;
        this.isLooking = true;
    }

    public void faceEntity(double x, double y, double z) {
        double len = Math.sqrt(x * x + z * z + y * y);
        double dx;
        double dz;
        if (len == 0) {
            dx = 0;
            dz = 0;
        } else {
            dx = x / len;
            dz = z / len;
        }
        double tan = dz == 0 ? (dx < 0 ? 180 : 0) : (90 - Math.toDegrees(Math.atan(dx / dz)));
        double thetaOffset = dz < 0 ? 90 : 270;
        double calcYaw = thetaOffset + tan;
        this.finalHeadYaw = this.entity.yaw = Utils.wrapAngleTo360(calcYaw);
    }

    public boolean lookOffset(double x, double y, double z, boolean pitch) {
        double tan = z == 0 ? (x < 0 ? 180 : 0) : (90 - Math.toDegrees(Math.atan(x / z)));
        double thetaOffset = z < 0 ? 90 : 270;
        double calcYaw = tan + thetaOffset;
        this.entity.yaw = this.finalHeadYaw = Utils.wrapAngleTo360(calcYaw);

        if (pitch) {
            double diff = Math.sqrt(x * x + z * z);
            double calcPitch = diff == 0 ? (y < 0 ? -90 : 90) : Math.toDegrees(Math.atan(y / diff));
            this.entity.pitch = calcPitch;
        }
        return true;
    }

    public boolean lookOn(double x, double y, double z, boolean pitch) {
        return lookOffset(x - entity.x, (entity.y + entity.height) - y, z - entity.z, pitch);
    }
}
