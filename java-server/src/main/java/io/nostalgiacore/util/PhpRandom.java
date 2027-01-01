package io.nostalgiacore.util;

/** Port of src/utils/Random.php (ISAAC-like generator used by world populators). */
public class PhpRandom {
    private final int[] state = new int[256];
    private int i;
    private int j;

    public PhpRandom(int seed) {
        setSeed(seed);
    }

    public void setSeed(int seed) {
        int[] seedBytes = new int[]{
                (seed >>> 24) & 0xFF,
                (seed >>> 16) & 0xFF,
                (seed >>> 8) & 0xFF,
                seed & 0xFF
        };
        for (int k = 0; k < 256; k++) {
            state[k] = k;
        }
        i = 0;
        j = 0;
        for (int k = 0; k < 256; k++) {
            j = (j + seedBytes[k & 0x03] + state[k]) & 0xFF;
            // PHP swaps with XOR; this zeroes the entry when the indexes are equal.
            state[k] ^= state[j];
            state[j] ^= state[k];
            state[k] ^= state[j];
        }
        i = 0;
        j = 0;
    }

    private int nextByte() {
        i = (i + 1) & 0xFF;
        j = (j + state[i]) & 0xFF;
        state[i] ^= state[j];
        state[j] ^= state[i];
        state[i] ^= state[j];
        return state[(state[i] + state[j]) & 0xFF] & 0xFF;
    }

    public int nextInt() {
        int v = 0;
        for (int k = 0; k < 4; k++) {
            v = (v << 8) | nextByte();
        }
        return v & 0x7FFFFFFF;
    }

    public double nextFloat() {
        return nextInt() / (double) 0x7FFFFFFF;
    }

    private boolean haveNextNextGaussian;
    private double nextNextGaussian;

    /** Port of Random::nextGaussian(). */
    public double nextGaussian() {
        if (haveNextNextGaussian) {
            haveNextNextGaussian = false;
            return nextNextGaussian;
        }
        double v1;
        double v2;
        double s;
        do {
            v1 = 2 * nextFloat() - 1;
            v2 = 2 * nextFloat() - 1;
            s = v1 * v1 + v2 * v2;
        } while (s >= 1 || s == 0);
        double multiplier = Math.sqrt(-2 * Math.log(s) / s);
        nextNextGaussian = v2 * multiplier;
        haveNextNextGaussian = true;
        return v1 * multiplier;
    }

    public int nextRange(int start, int end) {
        return start + (nextInt() % (end + 1 - start));
    }
}
