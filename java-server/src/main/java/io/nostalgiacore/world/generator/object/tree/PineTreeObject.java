package io.nostalgiacore.world.generator.object.tree;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/object/tree/PineTreeObject.php. */
public class PineTreeObject extends TreeObject {

    private int totalHeight = 8;
    private int leavesSizeY = -1;
    private int leavesAbsoluteMaxRadius = -1;

    public PineTreeObject() {
        type = 1;
    }

    @Override
    public boolean canPlaceObject(Level level, int x, int y, int z, PhpRandom random) {
        findRandomLeavesSize(random);
        int checkRadius = 0;
        for (int yy = 0; yy < totalHeight; ++yy) {
            if (yy == leavesSizeY) {
                checkRadius = leavesAbsoluteMaxRadius;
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
        leavesSizeY = 1 + random.nextRange(0, 2);
        leavesAbsoluteMaxRadius = 2 + random.nextRange(0, 1);
    }

    @Override
    public void placeObject(Level level, int x, int y, int z, PhpRandom random) {
        if (leavesSizeY == -1 || leavesAbsoluteMaxRadius == -1) {
            findRandomLeavesSize(random);
        }
        level.setBlockRaw(x, y - 1, z, Material.DIRT, 0);
        int leavesRadius = 0;
        int leavesMaxRadius = 1;
        int leavesBottomY = totalHeight - leavesSizeY;
        boolean firstMaxedRadius = false;
        for (int leavesY = 0; leavesY <= leavesBottomY; ++leavesY) {
            int yy = totalHeight - leavesY;
            for (int xx = -leavesRadius; xx <= leavesRadius; ++xx) {
                for (int zz = -leavesRadius; zz <= leavesRadius; ++zz) {
                    if (Math.abs(xx) != leavesRadius || Math.abs(zz) != leavesRadius || leavesRadius <= 0) {
                        level.setBlockRaw(x + xx, y + yy, z + zz, Material.LEAVES, type);
                    }
                }
            }
            if (leavesRadius >= leavesMaxRadius) {
                leavesRadius = firstMaxedRadius ? 1 : 0;
                firstMaxedRadius = true;
                if (++leavesMaxRadius > leavesAbsoluteMaxRadius) {
                    leavesMaxRadius = leavesAbsoluteMaxRadius;
                }
            } else {
                ++leavesRadius;
            }
        }
        int trunkHeightReducer = random.nextRange(0, 3);
        for (int yy = 0; yy < (totalHeight - trunkHeightReducer); ++yy) {
            level.setBlockRaw(x, y + yy, z, Material.WOOD, type);
        }
    }
}
