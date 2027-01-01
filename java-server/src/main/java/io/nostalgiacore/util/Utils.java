package io.nostalgiacore.util;

import io.nostalgiacore.entity.Entity;

import java.util.concurrent.ThreadLocalRandom;

/** Port of the entity related helpers of src/utils/Utils.php. */
public final class Utils {
    private Utils() {
    }

    /** Port of Utils::wrapAngleTo360(). */
    public static double wrapAngleTo360(double angle) {
        double a = angle % 360;
        return a < 0 ? a + 360 : a;
    }

    /** Port of Utils::wrapAngleTo180(). */
    public static double wrapAngleTo180(double angle) {
        double a = angle % 360;
        if (a >= 180) {
            a -= 360;
        }
        if (a < -180) {
            a += 360;
        }
        return a;
    }

    public static int getSign(double v) {
        return Double.compare(v, 0);
    }

    /** Port of Utils::clampDegrees() (the PHP "%" operator truncates to integer). */
    public static double clampDegrees(double v) {
        return ((int) v % 360 + 360) % 360;
    }

    /** Port of Utils::distance(). */
    public static double distance(Entity a, Entity b) {
        return Math.sqrt(squaredDistance(a, b));
    }

    /** Port of Utils::distance_noroot(). */
    public static double distanceNoRoot(Entity a, Entity b) {
        return squaredDistance(a, b);
    }

    public static double squaredDistance(Entity a, Entity b) {
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * Port of Utils::chance(). The original uses lcg_value(), which PHP seeds
     * from the process id and time, so the exact values are not reproducible.
     */
    public static boolean chance(double i) {
        return lcgValue() <= i / 100;
    }

    /** Port of PHP's lcg_value() (non reproducible seed, same value range). */
    public static double lcgValue() {
        return ThreadLocalRandom.current().nextDouble();
    }

    /** Port of Utils::getRandomUpdateTicks() (Poisson distribution). */
    public static double randomUpdateTicks() {
        return -Math.log(lcgValue()) * 1365.4;
    }
}
