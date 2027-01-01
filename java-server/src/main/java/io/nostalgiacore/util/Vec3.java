package io.nostalgiacore.util;

/** Port of src/math/Vector3.php (only the methods used by entity ray tracing). */
public class Vec3 {
    public double x;
    public double y;
    public double z;

    public Vec3() {
    }

    public Vec3(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void setXYZ(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vec3 copy() {
        return new Vec3(x, y, z);
    }

    public int getFloorX() {
        return (int) x;
    }

    public int getFloorY() {
        return (int) y;
    }

    public int getFloorZ() {
        return (int) z;
    }

    public Vec3 subtract(Vec3 v) {
        return new Vec3(x - v.x, y - v.y, z - v.z);
    }

    public Vec3 subtract(double dx, double dy, double dz) {
        return new Vec3(x - dx, y - dy, z - dz);
    }

    public Vec3 add(Vec3 v) {
        return new Vec3(x + v.x, y + v.y, z + v.z);
    }

    public Vec3 add(double dx, double dy, double dz) {
        return new Vec3(x + dx, y + dy, z + dz);
    }

    public Vec3 multiply(double n) {
        return new Vec3(x * n, y * n, z * n);
    }

    public Vec3 divide(double n) {
        return new Vec3(x / n, y / n, z / n);
    }

    public double distance(Vec3 v) {
        return Math.sqrt(distanceSquared(v));
    }

    public double distanceSquared(Vec3 v) {
        return (x - v.x) * (x - v.x) + (y - v.y) * (y - v.y) + (z - v.z) * (z - v.z);
    }

    public double maxPlainDistance(Vec3 v) {
        return Math.max(Math.abs(x - v.x), Math.abs(z - v.z));
    }

    public Vec3 normalize() {
        double len = length();
        if (len != 0) {
            return divide(len);
        }
        return new Vec3(0, 0, 0);
    }

    public double length() {
        return Math.sqrt(lengthSquared());
    }

    public double lengthSquared() {
        return x * x + y * y + z * z;
    }

    /** Port of Vector3::clipX(). */
    public Vec3 clipX(Vec3 v, double clipX) {
        double xDiff = v.x - x;
        double yDiff = v.y - y;
        double zDiff = v.z - z;
        if ((xDiff * xDiff) < 0.0000001) {
            return null;
        }
        double f = (clipX - x) / xDiff;
        if (f < 0 || f > 1) {
            return null;
        }
        return new Vec3(x + xDiff * f, y + yDiff * f, z + zDiff * f);
    }

    public Vec3 clipY(Vec3 v, double clipY) {
        double xDiff = v.x - x;
        double yDiff = v.y - y;
        double zDiff = v.z - z;
        if ((yDiff * yDiff) < 0.0000001) {
            return null;
        }
        double f = (clipY - y) / yDiff;
        if (f < 0 || f > 1) {
            return null;
        }
        return new Vec3(x + xDiff * f, y + yDiff * f, z + zDiff * f);
    }

    public Vec3 clipZ(Vec3 v, double clipZ) {
        double xDiff = v.x - x;
        double yDiff = v.y - y;
        double zDiff = v.z - z;
        if ((zDiff * zDiff) < 0.0000001) {
            return null;
        }
        double f = (clipZ - z) / zDiff;
        if (f < 0 || f > 1) {
            return null;
        }
        return new Vec3(x + xDiff * f, y + yDiff * f, z + zDiff * f);
    }

    @Override
    public String toString() {
        return "Vector3(x=" + x + ",y=" + y + ",z=" + z + ")";
    }
}
