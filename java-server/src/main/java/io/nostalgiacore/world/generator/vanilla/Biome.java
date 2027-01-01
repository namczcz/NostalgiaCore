package io.nostalgiacore.world.generator.vanilla;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.generator.vanilla.feature.Feature;

/** Port of src/world/generator/vanilla/biome/Biome.php (+ FlatBiome/ForestBiome/TaigaBiome). */
public class Biome {
    private static final Biome[] BIOMES = new Biome[64 * 64];

    public static Biome rainForest;
    public static Biome swampLand;
    public static Biome seasonalForest;
    public static Biome forest;
    public static Biome savanna;
    public static Biome shrubland;
    public static Biome taiga;
    public static Biome desert;
    public static Biome plains;
    public static Biome iceDesert;
    public static Biome tundra;

    public String name;
    public int topBlock = Material.GRASS;
    public int fillerBlock = Material.DIRT;

    static {
        init();
    }

    public static void init() {
        rainForest = new Biome("Rainforest");
        swampLand = new Biome("Swampland");
        seasonalForest = new Biome("Seasonal Forest");
        forest = new ForestBiome("Forest");
        savanna = new Biome("Savanna");
        shrubland = new Biome("Shrubland");
        taiga = new TaigaBiome("Taiga");
        desert = new FlatBiome("Desert");
        plains = new FlatBiome("Plains");
        iceDesert = new FlatBiome("Ice Desert");
        tundra = new Biome("Tundra");
        recalc();
    }

    public static void recalc() {
        for (int i = 0; i < 64; ++i) {
            for (int j = 0; j < 64; ++j) {
                BIOMES[i + (j * 64)] = getBiomeRaw(((float) i / 63), ((float) j / 63));
            }
        }
        desert.topBlock = desert.fillerBlock = Material.SAND;
        iceDesert.topBlock = iceDesert.fillerBlock = Material.SAND;
    }

    public static Biome getBiome(double temp, double rain) {
        int i = (int) (temp * 63);
        int j = (int) (rain * 63);
        return BIOMES[i + j * 64];
    }

    /** Port of Biome::__getBiome(). */
    public static Biome getBiomeRaw(double temp, double rain) {
        rain *= temp;
        if (temp < 0.1) {
            return tundra;
        }
        if (rain < 0.2) {
            if (temp < 0.5) {
                return tundra;
            }
            if (temp < 0.95) {
                return savanna;
            }
            return desert;
        }
        if (rain > 0.5 && temp < 0.7) {
            return swampLand;
        }
        if (temp < 0.5) {
            return taiga;
        }
        if (temp < 0.97) {
            if (rain < 0.45) {
                return shrubland;
            }
            return forest;
        }
        if (rain < 0.45) {
            return plains;
        }
        if (rain < 0.9) {
            return seasonalForest;
        }
        return rainForest;
    }

    public Biome(String name) {
        this.name = name;
    }

    public Feature getTreeFeature(MtRandom rand) {
        rand.nextInt(); // it is necessary
        return Feature.TREE;
    }

    /** src/world/generator/vanilla/biome/FlatBiome.php is an empty subclass. */
    public static class FlatBiome extends Biome {
        public FlatBiome(String name) {
            super(name);
        }
    }

    /** src/world/generator/vanilla/biome/ForestBiome.php */
    public static class ForestBiome extends Biome {
        public ForestBiome(String name) {
            super(name);
        }

        @Override
        public Feature getTreeFeature(MtRandom rand) {
            if (rand.nextInt(5) == 0) {
                return Feature.BIRCH_TREE;
            }
            rand.nextInt(); // it is necessary
            return Feature.TREE;
        }
    }

    /** src/world/generator/vanilla/biome/TaigaBiome.php */
    public static class TaigaBiome extends Biome {
        public TaigaBiome(String name) {
            super(name);
        }

        @Override
        public Feature getTreeFeature(MtRandom rand) {
            if (rand.nextInt(3) == 0) {
                return Feature.PINE_TREE;
            }
            return Feature.SPRUCE_TREE;
        }
    }
}
