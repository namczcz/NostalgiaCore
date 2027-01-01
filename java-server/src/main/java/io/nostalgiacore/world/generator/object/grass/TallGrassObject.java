package io.nostalgiacore.world.generator.object.grass;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/object/grass/TallGrassObject.php. */
public final class TallGrassObject {

    private TallGrassObject() {
    }

    public static void growGrass(Level level, int x, int y, int z, PhpRandom random, int count) {
        growGrass(level, x, y, z, random, count, 10);
    }

    public static void growGrass(Level level, int x, int y, int z, PhpRandom random, int count, int radius) {
        int[][] arr = {
                {Material.DANDELION, 0},
                {Material.CYAN_FLOWER, 0},
                {Material.TALL_GRASS, 1},
                {Material.TALL_GRASS, 1},
                {Material.TALL_GRASS, 2},
                {Material.TALL_GRASS, 1}
        };
        int arrC = arr.length - 1;
        for (int c = 0; c < count; ++c) {
            int bx = random.nextRange(x - radius, x + radius);
            int bz = random.nextRange(z - radius, z + radius);
            for (int by = y - 2; by <= y + 2; ++by) {
                if (level.getBlockId(bx, by + 1, bz) == Material.AIR && level.getBlockId(bx, by, bz) == Material.GRASS) {
                    int[] t = arr[random.nextRange(0, arrC)];
                    level.setBlockRaw(bx, by + 1, bz, t[0], t[1]);
                    break;
                }
            }
        }
    }
}
