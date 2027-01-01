package io.nostalgiacore.world.generator.vanilla.feature;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.pmf.PmfLevel;

/** Port of src/world/generator/vanilla/feature/ClayFeature.php. */
public final class ClayFeature {

    private ClayFeature() {
    }

    public static boolean place(PmfLevel level, MtRandom rand, int x, int y, int z) {
        int size = 32;
        int clayid = Material.CLAY_BLOCK;
        int id = level.getBlockId(x, y, z);
        if (id != Material.WATER && id != Material.STILL_WATER) {
            return false;
        }

        double nextFloat = rand.nextFloat() * 3.1416;
        double sin = (x + 8 + ((Math.sin(nextFloat) * size) / 8));
        double sin2 = ((x + 8) - ((Math.sin(nextFloat) * size) / 8));
        double cos = (z + 8 + ((Math.cos(nextFloat) * size) / 8));
        double cos2 = ((z + 8) - ((Math.cos(nextFloat) * size) / 8));

        int nextInt = y + rand.nextInt(3) + 2;
        int nextInt2 = y + rand.nextInt(3) + 2;

        for (int i = 0; i <= size; ++i) {
            double d = sin + (((sin2 - sin) * i) / size);
            double d2 = nextInt + (((nextInt2 - nextInt) * (double) i) / size);
            double d3 = cos + (((cos2 - cos) * i) / size);

            double nextFloat2 = (rand.nextFloat() * size) / 16;
            double sin3 = (((Math.sin((i * 3.1416) / size) + 1) * nextFloat2) + 1);
            double sin4 = (((Math.sin((i * 3.1416) / size) + 1) * nextFloat2) + 1);
            double floor = Math.floor(d - (sin3 / 2));
            double floor2 = Math.floor(d + (sin3 / 2));
            double floor3 = Math.floor(d2 - (sin4 / 2.0));
            double floor4 = Math.floor(d2 + (sin4 / 2.0));
            double floor5 = Math.floor(d3 - (sin3 / 2.0));
            double floor6 = Math.floor(d3 + (sin3 / 2.0));

            for (int i2 = (int) floor; i2 <= (int) floor2; ++i2) {
                for (int i3 = (int) floor3; i3 <= (int) floor4; ++i3) {
                    for (int i4 = (int) floor5; i4 <= (int) floor6; ++i4) {
                        double d4 = ((i2 + 0.5) - d) / (sin3 / 2);
                        double d5 = ((i3 + 0.5) - d2) / (sin4 / 2);
                        double d6 = ((i4 + 0.5) - d3) / (sin3 / 2);
                        if ((d4 * d4) + (d5 * d5) + (d6 * d6) < 1 && level.getBlockId(i2, i3, i4) == Material.SAND) {
                            level.setBlockId(i2, i3, i4, clayid);
                        }
                    }
                }
            }
        }
        return true;
    }
}
