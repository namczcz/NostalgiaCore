package io.nostalgiacore.world.generator.vanilla.feature;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.pmf.PmfLevel;

/** Port of src/world/generator/vanilla/feature/SpruceFeature.php. */
public class SpruceFeature extends Feature {

    @Override
    public void place(PmfLevel level, MtRandom rand, int x, int y, int z) {
        int nextInt = rand.nextInt(4) + 6;
        int nextInt2 = 1 + rand.nextInt(2);
        int i2 = nextInt - nextInt2;
        int nextInt3 = 2 + rand.nextInt(2);
        if (y < 1 || y + nextInt + 1 > 128) {
            return;
        }

        for (int i3 = y; i3 <= y + 1 + nextInt; ++i3) {
            int i;
            if (i3 - y < nextInt2) {
                i = 0;
            } else {
                i = nextInt3;
            }
            for (int i4 = x - i; i4 <= x + i; ++i4) {
                for (int i5 = z - i; i5 <= z + i; ++i5) {
                    if (i3 >= 0 && i3 < 128) {
                        int blockID = level.getBlockId(i4, i3, i5);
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
        if ((blockID != Material.GRASS && blockID != Material.DIRT) || y >= (128 - nextInt) - 1) {
            return;
        }
        level.setBlock(x, y - 1, z, Material.DIRT, 0);
        int nextInt4 = rand.nextInt(2);
        int i6 = 1;
        int i7 = 0;
        for (int i8 = 0; i8 <= i2; ++i8) {
            int i9 = (y + nextInt) - i8;
            for (int i10 = x - nextInt4; i10 <= x + nextInt4; ++i10) {
                int i11 = i10 - x;
                for (int i12 = z - nextInt4; i12 <= z + nextInt4; ++i12) {
                    int i13 = i12 - z;
                    if (Math.abs(i11) != nextInt4 || Math.abs(i13) != nextInt4 || nextInt4 <= 0) {
                        level.setBlock(i10, i9, i12, Material.LEAVES, 1);
                    }
                }
            }

            if (nextInt4 >= i6) {
                nextInt4 = i7;
                i7 = 1;
                if (++i6 > nextInt3) {
                    i6 = nextInt3;
                }
            } else {
                ++nextInt4;
            }
        }
        int nextInt5 = rand.nextInt(3);
        for (int i14 = 0; i14 < nextInt - nextInt5; ++i14) {
            blockID = level.getBlockId(x, y + i14, z);
            if (blockID == 0 || blockID == Material.LEAVES) {
                level.setBlock(x, y + i14, z, Material.WOOD, 1);
            }
        }
    }
}
