package io.nostalgiacore.world.generator.vanilla.feature;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.pmf.PmfLevel;

/** Port of src/world/generator/vanilla/feature/OreFeature.php. */
public final class OreFeature {

    private OreFeature() {
    }

    public static void place(PmfLevel level, MtRandom rand, int x, int y, int z, int id, int amount) {
        double nextFloat = rand.nextFloat() * 3.1415927;

        double sin = (x + 8 + ((Math.sin(nextFloat) * amount) / 8));
        double sin2 = ((x + 8) - ((Math.sin(nextFloat) * amount) / 8));

        double cos = (z + 8 + ((Math.cos(nextFloat) * amount) / 8));
        double cos2 = ((z + 8) - ((Math.cos(nextFloat) * amount) / 8));

        int nextInt = y + rand.nextInt(3) + 2;
        int nextInt2 = y + rand.nextInt(3) + 2;
        for (int i = 0; i <= amount; ++i) {
            double d = sin + (((sin2 - sin) * i) / amount);
            double d2 = nextInt + (((nextInt2 - nextInt) * (double) i) / amount);
            double d3 = cos + (((cos2 - cos) * i) / amount);

            double nextFloat2 = (rand.nextFloat() * amount) / 16;
            double sin3 = (((Math.sin((i * 3.1415927) / amount) + 1) * nextFloat2) + 1.0);
            double sin4 = (((Math.sin((i * 3.1415927) / amount) + 1) * nextFloat2) + 1.0);

            double floor = Math.floor(d - (sin3 / 2));
            double floor2 = Math.floor(d2 - (sin4 / 2));
            double floor3 = Math.floor(d3 - (sin3 / 2.0));
            double floor4 = Math.floor(d + (sin3 / 2.0));
            double floor5 = Math.floor(d2 + (sin4 / 2.0));
            double floor6 = Math.floor(d3 + (sin3 / 2.0));

            for (int i2 = (int) floor; i2 <= (int) floor4; ++i2) {
                double d4 = ((i2 + 0.5) - d) / (sin3 / 2);
                double d4sqrd = d4 * d4;
                if (d4sqrd < 1) {
                    for (int i3 = (int) floor2; i3 <= (int) floor5; ++i3) {
                        double d5 = ((i3 + 0.5) - d2) / (sin4 / 2);
                        double d5sqrd = d5 * d5;
                        if (d4sqrd + d5sqrd < 1) {
                            for (int i4 = (int) floor3; i4 <= (int) floor6; ++i4) {
                                double d6 = ((i4 + 0.5) - d3) / (sin3 / 2);
                                if (d4sqrd + d5sqrd + (d6 * d6) < 1 && level.getBlockId(i2, i3, i4) == Material.STONE) {
                                    level.setBlockId(i2, i3, i4, id);
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
