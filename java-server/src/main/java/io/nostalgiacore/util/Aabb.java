package io.nostalgiacore.util;

import io.nostalgiacore.world.MovingObjectPosition;

/** Port of src/math/AxisAlignedBB.php. */
public class Aabb {
    public double minX;
    public double minY;
    public double minZ;
    public double maxX;
    public double maxY;
    public double maxZ;

    public Aabb(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public Aabb set(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        return this;
    }

    public Aabb copy() {
        return new Aabb(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public Aabb expand(double x, double y, double z) {
        double nx = minX;
        double ny = minY;
        double nz = minZ;
        double xx = maxX;
        double yy = maxY;
        double zz = maxZ;
        if (x < 0) nx += x;
        if (x > 0) xx += x;
        if (y < 0) ny += y;
        if (y > 0) yy += y;
        if (z < 0) nz += z;
        if (z > 0) zz += z;
        return new Aabb(nx, ny, nz, xx, yy, zz);
    }

    public Aabb grow(double x, double y, double z) {
        return new Aabb(minX - x, minY - y, minZ - z, maxX + x, maxY + y, maxZ + z);
    }

    public Aabb contract(double x, double y, double z) {
        return new Aabb(minX + x, minY + y, minZ + z, maxX - x, maxY - y, maxZ - z);
    }

    public Aabb offset(double x, double y, double z) {
        minX += x;
        minY += y;
        minZ += z;
        maxX += x;
        maxY += y;
        maxZ += z;
        return this;
    }

    public Aabb addCoord(double x, double y, double z) {
        double nx = minX;
        double ny = minY;
        double nz = minZ;
        double xx = maxX;
        double yy = maxY;
        double zz = maxZ;
        if (x < 0) nx += x;
        if (x > 0) xx += x;
        if (y < 0) ny += y;
        if (y > 0) yy += y;
        if (z < 0) nz += z;
        if (z > 0) zz += z;
        return new Aabb(nx, ny, nz, xx, yy, zz);
    }

    public Aabb setBB(Aabb bb) {
        return set(bb.minX, bb.minY, bb.minZ, bb.maxX, bb.maxY, bb.maxZ);
    }

    public void setBounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        set(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public Aabb getOffsetBoundingBox(double x, double y, double z) {
        return new Aabb(minX + x, minY + y, minZ + z, maxX + x, maxY + y, maxZ + z);
    }

    /** Port of AxisAlignedBB::intersectsWith() (inclusive bounds). */
    public boolean intersectsWith(Aabb bb) {
        return bb.maxX >= minX && bb.minX <= maxX && bb.maxZ >= minZ && bb.minZ <= maxZ
                && bb.maxY >= minY && bb.minY <= maxY;
    }

    public boolean isXYZInsideNS(double x, double y, double z) {
        if (x < minX || x > maxX) {
            return false;
        }
        if (y < minY || y > maxY) {
            return false;
        }
        return z > minZ && z < maxZ;
    }

    public boolean isVectorInYZ(Vec3 v) {
        return v.y >= minY && v.y <= maxY && v.z >= minZ && v.z <= maxZ;
    }

    public boolean isVectorInXZ(Vec3 v) {
        return v.x >= minX && v.x <= maxX && v.z >= minZ && v.z <= maxZ;
    }

    public boolean isVectorInXY(Vec3 v) {
        return v.x >= minX && v.x <= maxX && v.y >= minY && v.y <= maxY;
    }

    public double getAverageEdgeLength() {
        return (maxX - minX + maxY - minY + maxZ - minZ) / 3;
    }

    /** Port of AxisAlignedBB::calculateIntercept(). */
    public MovingObjectPosition calculateIntercept(Vec3 pos1, Vec3 pos2) {
        Vec3 v1 = pos1.clipX(pos2, minX);
        Vec3 v2 = pos1.clipX(pos2, maxX);
        Vec3 v3 = pos1.clipY(pos2, minY);
        Vec3 v4 = pos1.clipY(pos2, maxY);
        Vec3 v5 = pos1.clipZ(pos2, minZ);
        Vec3 v6 = pos1.clipZ(pos2, maxZ);

        if (v1 != null && !isVectorInYZ(v1)) v1 = null;
        if (v2 != null && !isVectorInYZ(v2)) v2 = null;
        if (v3 != null && !isVectorInXZ(v3)) v3 = null;
        if (v4 != null && !isVectorInXZ(v4)) v4 = null;
        if (v5 != null && !isVectorInXY(v5)) v5 = null;
        if (v6 != null && !isVectorInXY(v6)) v6 = null;

        Vec3 vector = v1;
        if (v2 != null && (vector == null || pos1.distanceSquared(v2) < pos1.distanceSquared(vector))) vector = v2;
        if (v3 != null && (vector == null || pos1.distanceSquared(v3) < pos1.distanceSquared(vector))) vector = v3;
        if (v4 != null && (vector == null || pos1.distanceSquared(v4) < pos1.distanceSquared(vector))) vector = v4;
        if (v5 != null && (vector == null || pos1.distanceSquared(v5) < pos1.distanceSquared(vector))) vector = v5;
        if (v6 != null && (vector == null || pos1.distanceSquared(v6) < pos1.distanceSquared(vector))) vector = v6;

        if (vector == null) {
            return null;
        }

        int f = -1;
        if (vector == v1) {
            f = 4;
        } else if (vector == v2) {
            f = 5;
        } else if (vector == v3) {
            f = 0;
        } else if (vector == v4) {
            f = 1;
        } else if (vector == v5) {
            f = 2;
        } else if (vector == v6) {
            f = 3;
        }
        return MovingObjectPosition.fromBlock(0, 0, 0, f, vector);
    }

    public boolean intersects(Aabb other) {
        return maxX > other.minX && minX < other.maxX
                && maxY > other.minY && minY < other.maxY
                && maxZ > other.minZ && minZ < other.maxZ;
    }

    public double calculateXOffset(Aabb other, double offset) {
        if (other.maxY <= minY || other.minY >= maxY) {
            return offset;
        }
        if (other.maxZ <= minZ || other.minZ >= maxZ) {
            return offset;
        }
        if (offset > 0 && other.maxX <= minX) {
            double d = minX - other.maxX;
            if (d < offset) offset = d;
        }
        if (offset < 0 && other.minX >= maxX) {
            double d = maxX - other.minX;
            if (d > offset) offset = d;
        }
        return offset;
    }

    public double calculateYOffset(Aabb other, double offset) {
        if (other.maxX <= minX || other.minX >= maxX) {
            return offset;
        }
        if (other.maxZ <= minZ || other.minZ >= maxZ) {
            return offset;
        }
        if (offset > 0 && other.maxY <= minY) {
            double d = minY - other.maxY;
            if (d < offset) offset = d;
        }
        if (offset < 0 && other.minY >= maxY) {
            double d = maxY - other.minY;
            if (d > offset) offset = d;
        }
        return offset;
    }

    public double calculateZOffset(Aabb other, double offset) {
        if (other.maxX <= minX || other.minX >= maxX) {
            return offset;
        }
        if (other.maxY <= minY || other.minY >= maxY) {
            return offset;
        }
        if (offset > 0 && other.maxZ <= minZ) {
            double d = minZ - other.maxZ;
            if (d < offset) offset = d;
        }
        if (offset < 0 && other.minZ >= maxZ) {
            double d = maxZ - other.minZ;
            if (d > offset) offset = d;
        }
        return offset;
    }
}
