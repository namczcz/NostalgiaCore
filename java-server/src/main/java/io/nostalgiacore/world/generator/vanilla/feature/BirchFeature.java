package io.nostalgiacore.world.generator.vanilla.feature;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.pmf.PmfLevel;

/** Port of src/world/generator/vanilla/feature/BirchFeature.php. */
public class BirchFeature extends Feature {

    @Override
    public void place(PmfLevel level, MtRandom rand, int x, int y, int z) {
        int nextInt = rand.nextInt(3) + 5;
        if (y < 1 || y + nextInt + 1 > 128) {
            return;
        }
        for (int i = y; i <= y + 1 + nextInt; ++i) {
            int i2 = i != y ? 1 : 0;
            if (i >= ((y + 1) + nextInt) - 2) {
                i2 = 2;
            }
            for (int i3 = x - i2; i3 <= x + i2; ++i3) {
                for (int i4 = z - i2; i4 <= z + i2; ++i4) {
                    if (i >= 0 && i < 128) {
                        int blockID = level.getBlockId(i3, i, i4);
                        if (blockID != 0 && blockID != Material.LEAVES) {
                            return;
                        }
                    } else {
                        return;
                    }
                }
            }
        }
        int blockID = level.getBlockId(x, y - 1, z);
        if ((blockID == Material.GRASS || blockID == Material.DIRT) && y < (128 - nextInt) - 1) {
            level.setBlockId(x, y - 1, z, Material.DIRT);
            for (int i5 = (y - 3) + nextInt; i5 <= y + nextInt; ++i5) {
                int i6 = i5 - (y + nextInt);
                int i7 = (int) (1 - (i6 / 2.0));
                for (int i8 = x - i7; i8 <= x + i7; ++i8) {
                    int i9 = i8 - x;
                    for (int i10 = z - i7; i10 <= z + i7; ++i10) {
                        int i11 = i10 - z;
                        if (Math.abs(i9) != i7 || Math.abs(i11) != i7 || (rand.nextInt(2) != 0 && i6 != 0)) {
                            level.setBlock(i8, i5, i10, Material.LEAVES, 2);
                        }
                    }
                }
            }
            for (int i12 = 0; i12 < nextInt; ++i12) {
                blockID = level.getBlockId(x, y + i12, z);
                if (blockID == 0 || blockID == Material.LEAVES) {
                    level.setBlock(x, y + i12, z, Material.WOOD, 2);
                }
            }
        }
    }
}
