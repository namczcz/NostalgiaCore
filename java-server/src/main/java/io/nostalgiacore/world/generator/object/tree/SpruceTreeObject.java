package io.nostalgiacore.world.generator.object.tree;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/object/tree/SpruceTreeObject.php. */
public class SpruceTreeObject extends TreeObject {

    private int totalHeight = 8;
    private int leavesBottomY = -1;
    private int leavesMaxRadius = -1;

    public SpruceTreeObject() {
        type = 1;
    }

    @Override
    public boolean canPlaceObject(Level level, int x, int y, int z, PhpRandom random) {
        findRandomLeavesSize(random);
        int checkRadius = 0;
        for (int yy = 0; yy < totalHeight + 2; ++yy) {
            if (yy == leavesBottomY) {
                checkRadius = leavesMaxRadius;
            }
            for (int xx = -checkRadius; xx < (checkRadius + 1); ++xx) {
                for (int zz = -checkRadius; zz < (checkRadius + 1); ++zz) {
                    if (!isOverridable(level.getBlockId(x + xx, y + yy, z + zz))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void findRandomLeavesSize(PhpRandom random) {
        totalHeight += random.nextRange(-1, 2);
        leavesBottomY = totalHeight - random.nextRange(1, 2) - 3;
        leavesMaxRadius = 1 + random.nextRange(0, 1);
    }

    @Override
    public void placeObject(Level level, int x, int y, int z, PhpRandom random) {
        if (leavesBottomY == -1 || leavesMaxRadius == -1) {
            findRandomLeavesSize(random);
        }
        level.setBlockRaw(x, y - 1, z, Material.DIRT, 0);
        int leavesRadius = 0;
        for (int yy = totalHeight; yy >= leavesBottomY; --yy) {
            for (int xx = -leavesRadius; xx <= leavesRadius; ++xx) {
                for (int zz = -leavesRadius; zz <= leavesRadius; ++zz) {
                    if (Math.abs(xx) != leavesRadius || Math.abs(zz) != leavesRadius || leavesRadius <= 0) {
                        level.setBlockRaw(x + xx, y + yy, z + zz, Material.LEAVES, type);
                    }
                }
            }
            if (leavesRadius > 0 && yy == (y + leavesBottomY + 1)) {
                --leavesRadius;
            } else if (leavesRadius < leavesMaxRadius) {
                ++leavesRadius;
            }
        }
        for (int yy = 0; yy < (totalHeight - 1); ++yy) {
            level.setBlockRaw(x, y + yy, z, Material.WOOD, type);
        }
    }
}
