package io.nostalgiacore.world.generator.vanilla.feature;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.pmf.PmfLevel;

/** Port of src/world/generator/vanilla/feature/FlowerFeature.php. */
public class FlowerFeature extends Feature {

    private final int id;

    public FlowerFeature(int id) {
        this.id = id;
    }

    @Override
    public void place(PmfLevel level, MtRandom rand, int x, int y, int z) {
        for (int i = 0; i < 64; ++i) {
            int xPos = (x + rand.nextInt(8)) - rand.nextInt(8);
            int yPos = (y + rand.nextInt(4)) - rand.nextInt(4);
            int zPos = (z + rand.nextInt(8)) - rand.nextInt(8);
            if (level.getBlockId(xPos, yPos, zPos) == 0) {
                int idDown = level.getBlockId(xPos, yPos - 1, zPos);
                if (idDown == Material.GRASS || idDown == Material.DIRT || idDown == Material.FARMLAND) {
                    level.setBlockId(xPos, yPos, zPos, id);
                }
            }
        }
    }
}
