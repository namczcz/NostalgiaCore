package io.nostalgiacore.world.generator.object;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/object/OreObject.php. */
public class OreObject {

    public final OreType type;
    private final PhpRandom random;

    public OreObject(PhpRandom random, OreType type) {
        this.type = type;
        this.random = random;
    }

    public boolean canPlaceObject(Level level, int x, int y, int z) {
        return level.getBlockId(x, y, z) != Material.AIR;
    }

    public void placeObject(Level level, int x, int y, int z) {
        int clusterSize = type.clusterSize;
        double angle = random.nextFloat() * Math.PI;
        double offsetX = (Math.cos(angle) * clusterSize) / 8;
        double offsetY = (Math.sin(angle) * clusterSize) / 8;
        double x1 = x + 8 + offsetX;
        double x2 = x + 8 - offsetX;
        double z1 = z + 8 + offsetY;
        double z2 = z + 8 - offsetY;
        int y1 = y + random.nextRange(0, 3) + 2;
        int y2 = y + random.nextRange(0, 3) + 2;
        for (int count = 0; count <= clusterSize; ++count) {
            double seedX = x1 + (x2 - x1) * count / clusterSize;
            double seedY = y1 + (y2 - y1) * (double) count / clusterSize;
            double seedZ = z1 + (z2 - z1) * count / clusterSize;
            double size = ((Math.sin(count * (Math.PI / clusterSize)) + 1) * random.nextFloat() * clusterSize / 16 + 1) / 2;

            int startX = (int) (seedX - size);
            int startY = (int) (seedY - size);
            int startZ = (int) (seedZ - size);
            int endX = (int) (seedX + size);
            int endY = (int) (seedY + size);
            int endZ = (int) (seedZ + size);

            for (int bx = startX; bx <= endX; ++bx) {
                double sizeX = (bx + 0.5 - seedX) / size;
                sizeX *= sizeX;
                if (sizeX < 1) {
                    for (int by = startY; by <= endY; ++by) {
                        double sizeY = (by + 0.5 - seedY) / size;
                        sizeY *= sizeY;
                        if (by > 0 && (sizeX + sizeY) < 1) {
                            for (int bz = startZ; bz <= endZ; ++bz) {
                                double sizeZ = (bz + 0.5 - seedZ) / size;
                                sizeZ *= sizeZ;
                                if ((sizeX + sizeY + sizeZ) < 1 && level.getBlockId(bx, by, bz) == Material.STONE) {
                                    level.setBlockRaw(bx, by, bz, type.block, 0);
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
