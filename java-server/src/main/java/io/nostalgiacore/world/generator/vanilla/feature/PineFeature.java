package io.nostalgiacore.world.generator.vanilla.feature;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.pmf.PmfLevel;

/** Port of src/world/generator/vanilla/feature/PineFeature.php. */
public class PineFeature extends Feature {

    @Override
    public void place(PmfLevel level, MtRandom rand, int x, int y, int z) {
        int l = rand.nextInt(5) + 7;
        int i1 = l - rand.nextInt(2) - 3;
        int j1 = l - i1;
        int k1 = 1 + rand.nextInt(j1 + 1);
        if (y < 1 || y + l + 1 > 128) {
            return;
        }
        for (int l1 = y; l1 <= y + 1 + l; ++l1) {
            int j2;
            if (l1 - y < i1) {
                j2 = 0;
            } else {
                j2 = k1;
            }
            for (int l2 = x - j2; l2 <= x + j2; ++l2) {
                for (int k3 = z - j2; k3 <= z + j2; ++k3) {
                    if (l1 >= 0 && l1 < 128) {
                        int j4 = level.getBlockId(l2, l1, k3);
                        if (j4 != 0 && j4 != Material.LEAVES) {
                            return;
                        }
                    } else {
                        return;
                    }
                }
            }
        }

        int i2 = level.getBlockId(x, y - 1, z);
        if ((i2 != Material.GRASS && i2 != Material.DIRT) || y >= 128 - l - 1) {
            return;
        }
        level.setBlockId(x, y - 1, z, Material.DIRT);
        int k2 = 0;
        for (int i3 = y + l; i3 >= y + i1; --i3) {
            for (int l3 = x - k2; l3 <= x + k2; ++l3) {
                int k4 = l3 - x;
                for (int l4 = z - k2; l4 <= z + k2; ++l4) {
                    int i5 = l4 - z;
                    if (Math.abs(k4) != k2 || Math.abs(i5) != k2 || k2 <= 0) {
                        level.setBlock(l3, i3, l4, Material.LEAVES, 1);
                    }
                }
            }

            if (k2 >= 1 && i3 == y + i1 + 1) {
                --k2;
                continue;
            }
            if (k2 < k1) {
                ++k2;
            }
        }

        for (int j3 = 0; j3 < l - 1; ++j3) {
            int i4 = level.getBlockId(x, y + j3, z);
            if (i4 == 0 || i4 == Material.LEAVES) {
                level.setBlock(x, y + j3, z, Material.WOOD, 1);
            }
        }
    }
}
