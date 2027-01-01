package io.nostalgiacore.world.generator.noise;

import io.nostalgiacore.util.MtRandom;

/** Port of src/world/generator/noise/NoiseGeneratorPerlin.php. */
public class PerlinNoise {

    public final double xCoord;
    public final double yCoord;
    public final double zCoord;

    private final int[] permutations = new int[512];

    public PerlinNoise(MtRandom random) {
        this.xCoord = random.nextFloat() * 256;
        this.yCoord = random.nextFloat() * 256;
        this.zCoord = random.nextFloat() * 256;

        for (int i = 0; i < 512; i++) {
            permutations[i] = i < 256 ? i : 0;
        }

        for (int i = 0; i < 256; i++) {
            int j = random.nextInt(256 - i) + i;
            int k = permutations[i];
            permutations[i] = permutations[j];
            permutations[j] = k;
            permutations[i + 256] = permutations[i];
        }
    }

    public double getValue(double d, double d1) {
        return getValue(d, d1, 0);
    }

    public double getValue(double d, double d1, double d2) {
        double d3 = d + xCoord;
        double d4 = d1 + yCoord;
        double d5 = d2 + zCoord;
        double i = Math.floor(d3);
        double j = Math.floor(d4);
        double k = Math.floor(d5);
        int l = ((int) i) & 0xFF;
        int i1 = ((int) j) & 0xFF;
        int j1 = ((int) k) & 0xFF;
        d3 -= i;
        d4 -= j;
        d5 -= k;
        double d6 = d3 * d3 * d3 * (d3 * (d3 * 6 - 15) + 10);
        double d7 = d4 * d4 * d4 * (d4 * (d4 * 6 - 15) + 10);
        double d8 = d5 * d5 * d5 * (d5 * (d5 * 6 - 15) + 10);

        int k1 = permutations[l] + i1;
        int l1 = permutations[k1] + j1;
        int i2 = permutations[k1 + 1] + j1;
        int j2 = permutations[l + 1] + i1;
        int k2 = permutations[j2] + j1;
        int l2 = permutations[j2 + 1] + j1;

        return curve(d8,
                curve(d7,
                        curve(d6, grad3D(permutations[l1], d3, d4, d5), grad3D(permutations[k2], d3 - 1, d4, d5)),
                        curve(d6, grad3D(permutations[i2], d3, d4 - 1, d5), grad3D(permutations[l2], d3 - 1, d4 - 1, d5))),
                curve(d7,
                        curve(d6, grad3D(permutations[l1 + 1], d3, d4, d5 - 1), grad3D(permutations[k2 + 1], d3 - 1, d4, d5 - 1)),
                        curve(d6, grad3D(permutations[i2 + 1], d3, d4 - 1, d5 - 1), grad3D(permutations[l2 + 1], d3 - 1, d4 - 1, d5 - 1))));
    }

    public void populateNoiseArray(double[] floats, double par1, double par2, double par3,
                                   int int1, int int2, int int3,
                                   double par4, double par5, double par6, double par7) {
        if (int2 == 1) {
            int n = 0;
            double d3 = 1 / par7;
            for (int i1 = 0; i1 < int1; ++i1) {
                double d4 = par1 + i1 * par4 + xCoord;
                double i2 = Math.floor(d4);
                int i3 = ((int) i2) & 0xFF;
                d4 -= i2;
                double d5 = d4 * d4 * d4 * (d4 * (d4 * 6 - 15) + 10);

                for (int i4 = 0; i4 < int3; ++i4) {
                    double d6 = par3 + i4 * par6 + zCoord;
                    double i5 = Math.floor(d6);
                    int i6 = ((int) i5) & 0xFF;
                    d6 -= i5;
                    double d7 = d6 * d6 * d6 * (d6 * (d6 * 6 - 15) + 10);

                    int i = permutations[i3];
                    int j = permutations[i] + i6;
                    int k = permutations[i3 + 1];
                    int m = permutations[k] + i6;
                    double d1 = curve(d5, grad2D(permutations[j], d4, d6), grad3D(permutations[m], d4 - 1, 0, d6));
                    double d2 = curve(d5, grad3D(permutations[j + 1], d4, 0, d6 - 1), grad3D(permutations[m + 1], d4 - 1, 0, d6 - 1));

                    double d8 = curve(d7, d1, d2);
                    floats[n++] += d8 * d3;
                }
            }
            return;
        }

        double d9 = 1 / par7;
        int m = -1;
        int n = 0;
        int i = 0;
        double d10 = 0;
        double d11 = 0;
        double d4 = 0;
        double d5 = 0;

        for (int i4 = 0; i4 < int1; ++i4) {
            double d6 = par1 + i4 * par4 + xCoord;
            double i5 = Math.floor(d6);
            int i6 = ((int) i5) & 0xFF;
            d6 -= i5;
            double d7 = d6 * d6 * d6 * (d6 * (d6 * 6 - 15) + 10);

            for (int i12 = 0; i12 < int3; ++i12) {
                double d12 = par3 + i12 * par6 + zCoord;
                double i13 = Math.floor(d12);
                int i14 = ((int) i13) & 0xFF;
                d12 -= i13;
                double d13 = d12 * d12 * d12 * (d12 * (d12 * 6 - 15) + 10);

                for (int i15 = 0; i15 < int2; ++i15) {
                    double d14 = par2 + i15 * par5 + yCoord;
                    double i16 = Math.floor(d14);
                    int i17 = ((int) i16) & 0xFF;
                    d14 -= i16;
                    double d15 = d14 * d14 * d14 * (d14 * (d14 * 6 - 15) + 10);

                    if (i15 == 0 || i17 != m) {
                        m = i17;
                        int i7 = permutations[i6] + i17;
                        int i8 = permutations[i7] + i14;
                        int i9 = permutations[i7 + 1] + i14;
                        int i10 = permutations[i6 + 1] + i17;
                        n = permutations[i10] + i14;
                        int i11 = permutations[i10 + 1] + i14;
                        d10 = curve(d7, grad3D(permutations[i8], d6, d14, d12), grad3D(permutations[n], d6 - 1, d14, d12));
                        d4 = curve(d7, grad3D(permutations[i9], d6, d14 - 1, d12), grad3D(permutations[i11], d6 - 1, d14 - 1, d12));
                        d11 = curve(d7, grad3D(permutations[i8 + 1], d6, d14, d12 - 1), grad3D(permutations[n + 1], d6 - 1, d14, d12 - 1));
                        d5 = curve(d7, grad3D(permutations[i9 + 1], d6, d14 - 1, d12 - 1), grad3D(permutations[i11 + 1], d6 - 1, d14 - 1, d12 - 1));
                    }

                    double d16 = d10 + d15 * (d4 - d10);
                    double d17 = d11 + d15 * (d5 - d11);
                    double d18 = d16 + d13 * (d17 - d16);
                    floats[i++] += d18 * d9;
                }
            }
        }
    }

    public static double curve(double par1, double par2, double par3) {
        return par2 + par1 * (par3 - par2);
    }

    public static double grad2D(int value, double par1, double par2) {
        int i = value & 0x0F;
        double d1 = (1 - ((i & 0x08) >> 3)) * par1;
        double d2 = (i == 12 || i == 14) ? par1 : (i >= 4 ? par2 : 0);
        return ((i & 0x01) != 0 ? -d1 : d1) + ((i & 0x02) != 0 ? -d2 : d2);
    }

    public static double grad3D(int value, double par1, double par2, double par3) {
        int i = value & 0x0F;
        double d1 = i < 8 ? par1 : par2;
        double d2 = (i == 12 || i == 14) ? par1 : (i < 4 ? par2 : par3);

        return ((i & 0x01) != 0 ? -d1 : d1) + ((i & 0x02) != 0 ? -d2 : d2);
    }
}
