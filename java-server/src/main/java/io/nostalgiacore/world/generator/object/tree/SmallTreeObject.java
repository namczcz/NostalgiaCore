package io.nostalgiacore.world.generator.object.tree;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/**
 * Port of src/world/generator/object/tree/SmallTreeObject.php.
 * PHP uses mt_rand() for the trunk height and leaf corners; that generator is seeded
 * randomly per process, so this port uses the tree {@link PhpRandom} instead (deterministic).
 */
public class SmallTreeObject extends TreeObject {

    private static final int LEAVES_HEIGHT = 4;

    public int treeHeight = 7;
    private final int trunkHeight = 5;

    @Override
    public boolean canPlaceObject(Level level, int x, int y, int z, PhpRandom random) {
        int radiusToCheck = 0;
        for (int yy = 0; yy < trunkHeight + 3; ++yy) {
            if (yy == 1 || yy == trunkHeight) {
                ++radiusToCheck;
            }
            for (int xx = -radiusToCheck; xx < (radiusToCheck + 1); ++xx) {
                for (int zz = -radiusToCheck; zz < (radiusToCheck + 1); ++zz) {
                    if (!isOverridable(level.getBlockId(x + xx, y + yy, z + zz))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    @Override
    public void placeObject(Level level, int x, int y, int z, PhpRandom random) {
        treeHeight = random.nextRange(0, 3) + 4;

        for (int yy = y - 3 + treeHeight; yy <= y + treeHeight; ++yy) {
            int yOff = yy - (y + treeHeight);
            int mid = (int) (1 - yOff / 2.0);
            for (int xx = x - mid; xx <= x + mid; ++xx) {
                int xOff = Math.abs(xx - x);
                for (int zz = z - mid; zz <= z + mid; ++zz) {
                    int zOff = Math.abs(zz - z);
                    if (xOff == mid && zOff == mid && (yOff == 0 || random.nextRange(0, 2) == 0)) {
                        continue;
                    }
                    if (!level.isSolidBlock(level.getBlockId(xx, yy, zz))) {
                        level.setBlockRaw(xx, yy, zz, Material.LEAVES, type);
                    }
                }
            }
        }
        placeTrunk(level, x, y, z, random);
    }

    private void placeTrunk(Level level, int x, int y, int z, PhpRandom random) {
        level.setBlockRaw(x, y - 1, z, Material.DIRT, 0);

        for (int yy = 0; yy < treeHeight; ++yy) {
            int blockId = level.getBlockId(x, y + yy, z);
            if (isOverridable(blockId)) {
                level.setBlockRaw(x, y + yy, z, Material.WOOD, type);
            }
        }
    }
}
