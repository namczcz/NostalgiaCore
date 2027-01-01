package io.nostalgiacore.util;

/** Port of src/utils/MTRandom.php ("faster Mersenne Twister", 32-bit). */
public final class MtRandom {
    private static final long[] MAG = {0L, 0x9908b0dfL};

    private final long[] mt = new long[624];
    private int index;

    public MtRandom(long seed) {
        setSeed(seed);
    }

    public void setSeed(long seed) {
        mt[0] = seed & 0xFFFFFFFFL;
        for (int k = 1; k < 624; k++) {
            mt[k] = (0x6c078965L * ((mt[k - 1] >>> 30) ^ mt[k - 1]) + k) & 0xFFFFFFFFL;
        }
        index = 624;
    }

    public long genRandInt() {
        if (index >= 624 || index < 0) {
            if (index >= 625 || index < 0) {
                setSeed(4357);
            }
            int kk = 0;
            for (; kk < 227; kk++) {
                long y = (mt[kk] & 0x80000000L) | (mt[kk + 1] & 0x7fffffffL);
                mt[kk] = (mt[kk + 397] ^ (y >>> 1) ^ MAG[(int) (y & 0x1L)]) & 0xFFFFFFFFL;
            }
            for (; kk < 623; kk++) {
                long y = (mt[kk] & 0x80000000L) | (mt[kk + 1] & 0x7fffffffL);
                mt[kk] = (mt[kk - 227] ^ (y >>> 1) ^ MAG[(int) (y & 0x1L)]) & 0xFFFFFFFFL;
            }
            long y = (mt[623] & 0x80000000L) | (mt[0] & 0x7fffffffL);
            mt[623] = (mt[396] ^ (y >>> 1) ^ MAG[(int) (y & 0x1L)]) & 0xFFFFFFFFL;
            index = 0;
        }
        long y = mt[index++];
        y ^= (y >>> 11);
        y ^= (y << 7) & 0x9d2c5680L;
        y ^= (y << 15) & 0xefc60000L;
        y ^= (y >>> 18);
        return y & 0xFFFFFFFFL;
    }

    public int nextInt() {
        return (int) (genRandInt() >>> 1);
    }

    public int nextInt(int bound) {
        return (int) (genRandInt() % bound);
    }

    public double nextFloat() {
        return genRandInt() / (double) 0xFFFFFFFFL;
    }

    /** Port of PHP's mt_rand($start, $end) using the 31 bit generator output. */
    public int nextRange(int start, int end) {
        return start + (nextInt() % (end + 1 - start));
    }

    /** Global generator used where the original code calls the mt_rand() function. */
    private static MtRandom global = new MtRandom(System.nanoTime());

    public static MtRandom global() {
        return global;
    }

    public static void setGlobalSeed(long seed) {
        global = new MtRandom(seed);
    }

    public static int mtRand(int start, int end) {
        return global.nextRange(start, end);
    }
}
