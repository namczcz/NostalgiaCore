package io.nostalgiacore.world.generator;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.generator.noise.OctaveNoise;
import io.nostalgiacore.world.generator.vanilla.Biome;
import io.nostalgiacore.world.generator.vanilla.BiomeSource;
import io.nostalgiacore.world.generator.vanilla.feature.ClayFeature;
import io.nostalgiacore.world.generator.vanilla.feature.Feature;
import io.nostalgiacore.world.generator.vanilla.feature.OreFeature;
import io.nostalgiacore.world.pmf.PmfLevel;

import java.util.HashMap;
import java.util.Map;

/** Port of src/world/generator/vanilla/VanillaGenerator.php. */
public class VanillaGenerator implements LevelGenerator {

    private static final int EMPTY_MINI_CHUNK_SIZE = 8192;

    private Level level;
    private MtRandom rand;

    private OctaveNoise upperInterpolationNoise;
    private OctaveNoise lowerInterpolationNoise;
    private OctaveNoise interpolationNoise;
    private OctaveNoise beachNoise;
    private OctaveNoise surfaceDepthNoise;
    private OctaveNoise biomeNoise;
    private OctaveNoise depthNoise;
    private OctaveNoise treeNoise;

    private double[] biomeNoises;
    private double[] depthNoises;
    private double[] interpolationNoises;
    private double[] upperInterpolationNoises;
    private double[] lowerInterpolationNoises;
    private Biome[] biomes;
    private double[] heights;
    private double[] sandNoises;
    private double[] gravelNoises;
    private double[] surfaceDepthNoises;

    private BiomeSource biomeSource;

    private final Map<Long, int[]> heightMap = new HashMap<>();

    public VanillaGenerator() {
    }

    @Override
    public void init(Level level, PhpRandom random) {
        this.level = level;
        this.biomeSource = new BiomeSource(level.getSeed());
        this.rand = new MtRandom(level.getSeed() & 0xFFFFFFFFL);
        this.upperInterpolationNoise = new OctaveNoise(this.rand, 16);
        this.lowerInterpolationNoise = new OctaveNoise(this.rand, 16);
        this.interpolationNoise = new OctaveNoise(this.rand, 8);
        this.beachNoise = new OctaveNoise(this.rand, 4);
        this.surfaceDepthNoise = new OctaveNoise(this.rand, 4);
        this.biomeNoise = new OctaveNoise(this.rand, 10);
        this.depthNoise = new OctaveNoise(this.rand, 16);
        this.treeNoise = new OctaveNoise(this.rand, 8);
    }

    @Override
    public double[] getSpawn() {
        return new double[]{128, 64, 128};
    }

    @Override
    public void populateChunk(int chunkX, int chunkZ) {
        int chunkXWorld = chunkX * 16;
        int chunkZWorld = chunkZ * 16;
        // HeavyTile::instaFall = 1;
        Biome biome = biomeSource.getBiome(chunkXWorld + 16, chunkZWorld + 16);
        rand.setSeed(level.getSeed() & 0xFFFFFFFFL);
        int i1 = ((rand.nextInt() / 2)) * 2 + 1;
        int j1 = ((rand.nextInt() / 2)) * 2 + 1;
        rand.setSeed((((long) (chunkX * i1 + chunkZ * j1) & 0xFFFFFFFFL) ^ (level.getSeed() & 0xFFFFFFFFL)) & 0xFFFFFFFFL);
        for (int i2 = 0; i2 < 10; ++i2) {
            ClayFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(128), chunkZWorld + rand.nextInt(16));
        }
        for (int i3 = 0; i3 < 20; ++i3) {
            OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(128), chunkZWorld + rand.nextInt(16), Material.DIRT, 32);
        }
        for (int i4 = 0; i4 < 10; ++i4) {
            OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(128), chunkZWorld + rand.nextInt(16), Material.GRAVEL, 32);
        }
        for (int i5 = 0; i5 < 20; ++i5) {
            OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(128), chunkZWorld + rand.nextInt(16), Material.COAL_ORE, 16);
        }
        for (int i6 = 0; i6 < 20; ++i6) {
            OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(64), chunkZWorld + rand.nextInt(16), Material.IRON_ORE, 8);
        }
        for (int i7 = 0; i7 < 2; ++i7) {
            OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(32), chunkZWorld + rand.nextInt(16), Material.GOLD_ORE, 8);
        }
        for (int i8 = 0; i8 < 8; ++i8) {
            OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(16), chunkZWorld + rand.nextInt(16), Material.REDSTONE_ORE, 7);
        }

        OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(16), chunkZWorld + rand.nextInt(16), Material.DIAMOND_ORE, 7);
        OreFeature.place(level.pmf, rand, chunkXWorld + rand.nextInt(16), rand.nextInt(16) + rand.nextInt(16), chunkZWorld + rand.nextInt(16), Material.LAPIS_ORE, 6);

        int sample = (int) ((((treeNoise.getValue(chunkXWorld * 0.5, chunkZWorld * 0.5) / 8) + (rand.nextFloat() * 4)) + 4) / 3);
        int treesAmount = rand.nextInt(10) == 0 ? 1 : 0;
        if (biome == Biome.forest) {
            treesAmount += sample + 2;
        } else if (biome == Biome.rainForest) {
            treesAmount += sample + 2;
        } else if (biome == Biome.seasonalForest) {
            treesAmount += sample + 1;
        } else if (biome == Biome.taiga) {
            treesAmount += sample + 1;
        } else if (biome == Biome.desert) {
            treesAmount -= 20;
        } else if (biome == Biome.tundra) {
            treesAmount -= 20;
        } else if (biome == Biome.plains) {
            treesAmount -= 20;
        }
        for (int l8 = 0; l8 < treesAmount; ++l8) {
            int l12 = chunkXWorld + rand.nextInt(16) + 8;
            int j15 = chunkZWorld + rand.nextInt(16) + 8;
            Feature tree = biome.getTreeFeature(rand);
            tree.place(level.pmf, rand, l12, getHeightValue(l12, j15), j15);
        }
        for (int i9 = 0; i9 < 2; ++i9) {
            int i13 = chunkXWorld + rand.nextInt(16) + 8;
            int k15 = rand.nextInt(128);
            int l17 = chunkZWorld + rand.nextInt(16) + 8;
            Feature.FLOWER_YELLOW.place(level.pmf, rand, i13, k15, l17);
        }
        if (rand.nextInt(2) == 0) {
            int j9 = chunkXWorld + rand.nextInt(16) + 8;
            int j13 = rand.nextInt(128);
            int l15 = chunkZWorld + rand.nextInt(16) + 8;
            Feature.FLOWER_RED.place(level.pmf, rand, j9, j13, l15);
        }
        if (rand.nextInt(4) == 0) {
            int j9 = chunkXWorld + rand.nextInt(16) + 8;
            int j13 = rand.nextInt(128);
            int l15 = chunkZWorld + rand.nextInt(16) + 8;
            Feature.MUSHROOM_BROWN.place(level.pmf, rand, j9, j13, l15);
        }
        if (rand.nextInt(8) == 0) {
            int j9 = chunkXWorld + rand.nextInt(16) + 8;
            int j13 = rand.nextInt(128);
            int l15 = chunkZWorld + rand.nextInt(16) + 8;
            Feature.MUSHROOM_RED.place(level.pmf, rand, j9, j13, l15);
        }
    }

    @Override
    public void populateLevel() {
    }

    @Override
    public void generateChunk(int chunkX, int chunkZ) {
        rand.setSeed((((long) 341872712 * chunkX + (long) 132899541 * chunkZ)) & 0xFFFFFFFFL);
        biomes = biomeSource.getBiomeBlock(chunkX * 16, chunkZ * 16, 16, 16);
        byte[][] chunkz = new byte[8][EMPTY_MINI_CHUNK_SIZE];
        for (int y = 0; y < 8; y++) {
            chunkz[y] = new byte[EMPTY_MINI_CHUNK_SIZE];
        }
        prepareHeights(chunkX, chunkZ, chunkz, biomes, biomeSource.temperatureNoises);        buildSurfaces(chunkX, chunkZ, chunkz, biomes);
        generateHeightmap(chunkX, chunkZ, chunkz);

        for (int y = 0; y < 8; ++y) {
            level.setMiniChunk(chunkX, chunkZ, y, chunkz[y]);
        }
    }

    public void setHeightValue(int x, int z, int hv) {
        int cX = x >> 4;
        int cZ = z >> 4;
        int bX = x & 0xF;
        int bZ = z & 0xF;
        int[] map = heightMap.computeIfAbsent(PmfLevel.chunkKey(cX, cZ), k -> new int[256]);
        map[bX + (bZ << 4)] = hv;
    }

    public int getHeightValue(int x, int z) {
        int cX = x >> 4;
        int cZ = z >> 4;
        int bX = x & 0xF;
        int bZ = z & 0xF;
        int[] map = heightMap.get(PmfLevel.chunkKey(cX, cZ));
        if (map == null) {
            // Chunk was generated earlier (or loaded from disk) and its heightmap is not in
            // memory anymore: rebuild it from the world so features in neighbouring chunks
            // still place trees at the right height.
            map = new int[256];
            for (int bx = 0; bx < 16; bx++) {
                for (int bz = 0; bz < 16; bz++) {
                    int h = 0;
                    for (int y = 127; y >= 0; y--) {
                        if (level != null && level.getBlockId((cX << 4) + bx, y, (cZ << 4) + bz) != 0) {
                            h = y + 1;
                            break;
                        }
                    }
                    map[bx + (bz << 4)] = h;
                }
            }
            heightMap.put(PmfLevel.chunkKey(cX, cZ), map);
        }
        return map[bX + (bZ << 4)];
    }

    public void generateHeightmap(int x, int z, byte[][] chunkz) {
        int[] heightmapCPtr = new int[256];
        for (int blockX = 0; blockX < 16; ++blockX) {
            for (int blockZ = 0; blockZ < 16; ++blockZ) {
                done:
                {
                    for (int y = 7; y >= 0; --y) {
                        for (int cY = 15; cY >= 0; --cY) {
                            int blockY = y * 16 + cY;
                            int blockID = chunkz[y][cY + (blockX << 5) + (blockZ << 9)] & 0xFF;
                            if (blockID > 0) {
                                heightmapCPtr[blockX + (blockZ * 16)] = blockY + 1;
                                break done;
                            }
                        }
                    }
                }
            }
        }
        heightMap.put(PmfLevel.chunkKey(x, z), heightmapCPtr);
    }

    /** Decorate terrain with grass, water & other stuff. Uses ZXY placement format (as in PHP). */
    public void buildSurfaces(int chunkX, int chunkZ, byte[][] chunks, Biome[] biomes) {
        sandNoises = beachNoise.generateNoiseOctaves(chunkX * 16, chunkZ * 16, 0, 16, 16, 1, 0.03125, 0.03125, 1);
        gravelNoises = beachNoise.generateNoiseOctaves(chunkX * 16, 109.01, chunkZ * 16, 16, 1, 16, 0.03125, 1, 0.03125);
        surfaceDepthNoises = surfaceDepthNoise.generateNoiseOctaves(chunkX * 16, chunkZ * 16, 0, 16, 16, 1, 0.0625, 0.0625, 0.0625);
        for (int blockX = 0; blockX < 16; ++blockX) {
            for (int blockZ = 0; blockZ < 16; ++blockZ) {
                Biome biome = biomes[blockX + (blockZ * 16)];
                boolean sand = (sandNoises[blockX + (blockZ * 16)] + (rand.nextFloat() * 0.2)) > 0;
                boolean gravel = (gravelNoises[blockX + (blockZ * 16)] + (rand.nextFloat() * 0.2)) > 3;
                int nextFloat = (int) ((surfaceDepthNoises[blockX + (blockZ * 16)] / 3) + 3 + (rand.nextFloat() * 0.25));
                int i = -1;
                int b = biome.topBlock;
                int b2 = biome.fillerBlock;
                for (int blockY = 127; blockY >= 0; --blockY) {
                    if (blockY <= rand.nextInt(5)) {
                        chunks[blockY >> 4][(blockY & 0xF) + (blockZ << 5) + (blockX << 9)] = 0x07;
                    } else {
                        int b3 = chunks[blockY >> 4][(blockY & 0xF) + (blockZ << 5) + (blockX << 9)] & 0xFF;
                        if (b3 == 0) {
                            i = -1;
                        } else if (b3 == Material.STONE) {
                            if (i == -1) {
                                if (nextFloat > 0) {
                                    if (blockY >= 60 && blockY <= 65) {
                                        if (sand) {
                                            b2 = b = Material.SAND;
                                        } else if (gravel) {
                                            b = 0;
                                            b2 = Material.GRAVEL;
                                        } else {
                                            b = biome.topBlock;
                                            b2 = biome.fillerBlock;
                                        }
                                    }
                                } else {
                                    b = 0;
                                    b2 = Material.STONE;
                                }

                                b = blockY < 64 && b == 0 ? Material.STILL_WATER : b;
                                i = nextFloat;
                                chunks[blockY >> 4][(blockY & 0xF) + (blockZ << 5) + (blockX << 9)] = (byte) (blockY >= 63 ? b : b2);
                            } else if (i > 0) {
                                --i;
                                chunks[blockY >> 4][(blockY & 0xF) + (blockZ << 5) + (blockX << 9)] = (byte) b2;
                                if (i == 0 && b2 == Material.SAND) {
                                    i = rand.nextInt(4);
                                    b2 = Material.SANDSTONE;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    public void prepareHeights(int chunkX, int chunkZ, byte[][] chunks, Biome[] biomes, double[] temperatures) {
        heights = getHeights(chunkX * 4, 0, chunkZ * 4, 5, 17, 5);
        for (int unkX = 0; unkX < 4; ++unkX) {
            for (int unkZ = 0; unkZ < 4; ++unkZ) {
                for (int unkY = 0; unkY < 16; ++unkY) {
                    double f = heights[(((unkX * 5) + unkZ) * 17) + unkY];
                    double f2 = heights[(((unkX * 5) + unkZ + 1) * 17) + unkY];
                    double f3 = heights[(((unkX + 1) * 5) + unkZ) * 17 + unkY];
                    double f4 = heights[(((unkX + 1) * 5) + unkZ + 1) * 17 + unkY];

                    double f5 = (heights[(((unkX * 5) + unkZ) * 17) + (unkY + 1)] - f) * 0.125;
                    double f6 = (heights[(((unkX * 5) + (unkZ + 1)) * 17) + (unkY + 1)] - f2) * 0.125;
                    double f7 = (heights[(((unkX + 1) * 5) + unkZ) * 17 + (unkY + 1)] - f3) * 0.125;
                    double f8 = (heights[(((unkX + 1) * 5) + (unkZ + 1)) * 17 + (unkY + 1)] - f4) * 0.125;

                    for (int unkYY = 0; unkYY < 8; ++unkYY) {
                        double f9 = f;
                        double f10 = f2;
                        double f11 = (f3 - f) * 0.25;
                        double f12 = (f4 - f2) * 0.25;
                        for (int unkXX = 0; unkXX < 4; ++unkXX) {
                            double f13 = f9;
                            double f14 = (f10 - f9) * 0.25;
                            for (int unkZZ = 0; unkZZ < 4; ++unkZZ) {
                                double d15 = temperatures[((unkX * 4) + unkXX) * 16 + (unkZ * 4) + unkZZ];
                                boolean i3 = f13 > 0;

                                int block = i3 ? 1 : 0;
                                if (!i3 && (unkY * 8) + unkYY < 64) {
                                    block = d15 < 0.5 && ((unkY * 8) + unkYY) >= 63 ? Material.ICE : Material.STILL_WATER;
                                }

                                int fx = unkXX + (unkX * 4);
                                int fy = (unkY * 8) + unkYY;
                                int fz = unkZZ + (unkZ * 4);
                                chunks[fy >> 4][(fy & 0xF) + (fx << 5) + (fz << 9)] = (byte) block;
                                f13 += f14;
                            }
                            f9 += f11;
                            f10 += f12;
                        }
                        f += f5;
                        f2 += f6;
                        f3 += f7;
                        f4 += f8;
                    }
                }
            }
        }
    }

    public double[] getHeights(double chunkX, double chunkY, double chunkZ, int scaleX, int scaleY, int scaleZ) {
        double[] heights = new double[scaleX * scaleY * scaleZ];
        double[] rainNoises = biomeSource.rainfallNoises;
        double[] tempNoises = biomeSource.temperatureNoises;
        // PHP short form: generateNoiseOctaves($chunkX, $chunkZ, $scaleX, $scaleZ, 1.121, 1.121, 0.5)
        biomeNoises = biomeNoise.generateNoise2D(chunkX, chunkZ, scaleX, scaleZ, 1.121, 1.121);
        depthNoises = depthNoise.generateNoise2D(chunkX, chunkZ, scaleX, scaleZ, 200, 200);
        interpolationNoises = interpolationNoise.generateNoiseOctaves(chunkX, chunkY, chunkZ, scaleX, scaleY, scaleZ, 8.5552, 4.2776, 8.5552);
        upperInterpolationNoises = upperInterpolationNoise.generateNoiseOctaves(chunkX, chunkY, chunkZ, scaleX, scaleY, scaleZ, 684.41, 684.41, 684.41);
        lowerInterpolationNoises = lowerInterpolationNoise.generateNoiseOctaves(chunkX, chunkY, chunkZ, scaleX, scaleY, scaleZ, 684.41, 684.41, 684.41);
        int k1 = 0;
        int l1 = 0;
        int i2 = (int) (16 / (double) scaleX);
        for (int j2 = 0; j2 < scaleX; ++j2) {
            int k2 = (int) (j2 * i2 + i2 / 2.0);
            for (int l2 = 0; l2 < scaleZ; ++l2) {
                int i3 = (int) (l2 * i2 + i2 / 2.0);
                double d2 = tempNoises[k2 * 16 + i3];
                double d3 = rainNoises[k2 * 16 + i3] * d2;
                double d4 = 1 - d3;
                d4 *= d4;
                d4 *= d4;
                d4 = 1 - d4;

                double d5 = ((biomeNoises[l1] + 256) / 512);
                d5 *= d4;
                if (d5 > 1) {
                    d5 = 1;
                }
                double d6 = depthNoises[l1] / 8000;
                if (d6 < 0) {
                    d6 = -d6 * 0.3;
                }

                d6 = d6 * 3 - 2;
                if (d6 < 0) {
                    d6 /= 2;
                    if (d6 < -1) {
                        d6 = -1;
                    }
                    d6 /= 1.4;
                    d6 /= 2;
                    d5 = 0;
                } else {
                    if (d6 > 1) {
                        d6 = 1;
                    }
                    d6 /= 8;
                }

                if (d5 < 0) {
                    d5 = 0;
                }

                d5 += 0.5;
                d6 = (d6 * scaleY) / 16;
                double d7 = (scaleY / 2.0 + d6 * 4);
                ++l1;
                for (int j3 = 0; j3 < scaleY; ++j3) {
                    double d8 = 0;
                    double d9 = ((((float) j3) - d7) * 12) / d5;
                    if (d9 < 0) {
                        d9 *= 4;
                    }
                    double d10 = upperInterpolationNoises[k1] / 512;
                    double d11 = lowerInterpolationNoises[k1] / 512;
                    double d12 = (interpolationNoises[k1] / 10 + 1) / 2;

                    if (d12 < 0) {
                        d8 = d10;
                    } else if (d12 > 1) {
                        d8 = d11;
                    } else {
                        d8 = d10 + (d11 - d10) * d12;
                    }

                    d8 -= d9;
                    if (j3 > scaleY - 4) {
                        double d13 = (j3 - (scaleY - 4)) / 3.0;
                        d8 = d8 * (1 - d13) + -10 * d13;
                    }
                    heights[k1] = d8;
                    ++k1;
                }
            }
        }

        return heights;
    }
}
