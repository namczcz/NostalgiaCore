package io.nostalgiacore.world.generator.vanilla;

import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.generator.noise.OctaveNoise;

/** Port of src/world/generator/vanilla/BiomeSource.php. */
public class BiomeSource {
    public final OctaveNoise temperatureNoise;
    public final OctaveNoise rainfallNoise;
    public final OctaveNoise detailNoise;

    public double[] temperatureNoises;
    public double[] rainfallNoises;
    public double[] detailNoises;

    public BiomeSource(int seed) {
        temperatureNoise = new OctaveNoise(new MtRandom((long) seed * 9871L), 4);
        rainfallNoise = new OctaveNoise(new MtRandom((long) seed * 39811L), 4);
        detailNoise = new OctaveNoise(new MtRandom((long) seed * 543321L), 2);
    }

    public Biome getBiome(double x, double z) {
        return getBiomeBlock(x, z, 1, 1)[0];
    }

    public double[] getTemperatureBlock(double x, double z, int xSize, int zSize) {
        // PHP short form: generateNoiseOctaves($x, $z, $xSize, $zSize, 0.025, 0.025, 0.25)
        temperatureNoises = temperatureNoise.generateNoise2D(x, z, xSize, zSize, 0.025, 0.025);
        detailNoises = detailNoise.generateNoise2D(x, z, xSize, zSize, 0.25, 0.25);

        int index = 0;
        for (int blockX = 0; blockX < xSize; ++blockX) {
            for (int blockZ = 0; blockZ < zSize; ++blockZ) {
                double f = 1 - (((detailNoises[index] * 1.1) + 0.5) * 0.01 + ((temperatureNoises[index] * 0.15) + 0.7) * 0.99);
                double f1 = 1 - (f * f);
                if (f1 < 0) {
                    f1 = 0;
                } else if (f1 > 1) {
                    f1 = 1;
                }
                temperatureNoises[index++] = f1;
            }
        }
        return temperatureNoises;
    }

    public Biome[] getBiomeBlock(double x, double z, int xSize, int zSize) {
        // PHP short form: generateNoiseOctaves($x, $z, $xSize, $zSize, 0.025, 0.025, 0.25)
        temperatureNoises = temperatureNoise.generateNoise2D(x, z, xSize, zSize, 0.025, 0.025);
        rainfallNoises = rainfallNoise.generateNoise2D(x, z, xSize, zSize, 0.05, 0.05);
        detailNoises = detailNoise.generateNoise2D(x, z, xSize, zSize, 0.25, 0.25);

        Biome[] localBiomeArray = new Biome[xSize * zSize];
        int index = 0;

        for (int blockX = 0; blockX < xSize; ++blockX) {
            for (int blockZ = 0; blockZ < zSize; ++blockZ) {
                double rain = ((((detailNoises[index] * 1.1) + 0.5) * 0.002) + (((rainfallNoises[index] * 0.15) + 0.5) * 0.998));
                double f1 = 1 - (((detailNoises[index] * 1.1) + 0.5) * 0.01 + ((temperatureNoises[index] * 0.15) + 0.7) * 0.99);
                double blockTemp = 1 - (f1 * f1);

                if (blockTemp < 0) {
                    blockTemp = 0;
                } else if (blockTemp > 1) {
                    blockTemp = 1;
                }

                if (rain < 0) {
                    rain = 0;
                } else if (rain > 1) {
                    rain = 1;
                }

                temperatureNoises[index] = blockTemp;
                rainfallNoises[index] = rain;
                localBiomeArray[index++] = Biome.getBiome(blockTemp, rain);
            }
        }

        return localBiomeArray;
    }
}
