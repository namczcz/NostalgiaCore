package io.nostalgiacore.world.generator.noise;

import io.nostalgiacore.util.MtRandom;

/** Port of src/world/generator/noise/NoiseGeneratorOctaves.php. */
public class OctaveNoise {
    public final int octaves;
    private final PerlinNoise[] generatorCollection;

    public OctaveNoise(MtRandom random, int octaves) {
        this.octaves = octaves;
        this.generatorCollection = new PerlinNoise[octaves];
        for (int o = 0; o < octaves; ++o) {
            generatorCollection[o] = new PerlinNoise(random);
        }
    }

    public double getValue(double x, double y) {
        double noise = 0;
        double scale = 1;
        for (int i = 0; i < octaves; ++i) {
            noise += generatorCollection[i].getValue(x * scale, y * scale) / scale;
            scale /= 2;
        }
        return noise;
    }

    /**
     * Port of NoiseGeneratorOctaves::generateNoiseOctaves() with all nine arguments given.
     * The PHP method also accepts a short form that reorders the arguments; callers of that
     * form pass the already reordered values (see {@link #generateNoise2D}).
     */
    public double[] generateNoiseOctaves(double int1, double int2, double int3, int int4, int int5, int int6,
                                         double par1, double par2, double par3) {
        double[] floats = new double[int4 * int5 * int6];
        double d1 = 1;

        for (int j = 0; j < octaves; ++j) {
            double d2 = int1 * d1 * par1;
            double d3 = int2 * d1 * par2;
            double d4 = int3 * d1 * par3;
            double l1 = Math.floor(d2);
            double l2 = Math.floor(d4);
            d2 -= l1;
            d4 -= l2;
            l1 = ((long) l1) % 16777216;
            l2 = ((long) l2) % 16777216;

            d2 += l1;
            d4 += l2;
            generatorCollection[j].populateNoiseArray(floats, d2, d3, d4, int4, int5, int6,
                    par1 * d1, par2 * d1, par3 * d1, d1);
            d1 /= 2;
        }
        return floats;
    }

    /**
     * Short form of generateNoiseOctaves($int1, $int2, $int4, $int6, $par1, $par3) that PHP
     * rewrites to generateNoiseOctaves($int1, 10, $int2, $int4, 1, $int6, $par1, 1, $par3).
     */
    public double[] generateNoise2D(double int1, double int2, int int4, int int6, double par1, double par3) {
        return generateNoiseOctaves(int1, 10, int2, int4, 1, int6, par1, 1, par3);
    }
}
