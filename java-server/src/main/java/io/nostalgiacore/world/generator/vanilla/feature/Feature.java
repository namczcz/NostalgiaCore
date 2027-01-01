package io.nostalgiacore.world.generator.vanilla.feature;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.pmf.PmfLevel;

/** Port of src/world/generator/vanilla/feature/Feature.php. */
public abstract class Feature {

    public static Feature TREE;
    public static Feature BIRCH_TREE;
    public static Feature PINE_TREE;
    public static Feature SPRUCE_TREE;
    public static Feature FLOWER_RED;
    public static Feature FLOWER_YELLOW;
    public static Feature MUSHROOM_BROWN;
    public static Feature MUSHROOM_RED;

    static {
        init();
    }

    public static void init() {
        TREE = new TreeFeature();
        BIRCH_TREE = new BirchFeature();
        PINE_TREE = new PineFeature();
        SPRUCE_TREE = new SpruceFeature();
        FLOWER_RED = new FlowerFeature(Material.CYAN_FLOWER);
        FLOWER_YELLOW = new FlowerFeature(Material.DANDELION);
        MUSHROOM_BROWN = new FlowerFeature(Material.BROWN_MUSHROOM);
        MUSHROOM_RED = new FlowerFeature(Material.RED_MUSHROOM);
    }

    public void place(PmfLevel level, MtRandom rand, int x, int y, int z) {
    }
}
