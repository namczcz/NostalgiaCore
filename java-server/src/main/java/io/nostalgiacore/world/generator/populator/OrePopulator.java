package io.nostalgiacore.world.generator.populator;

import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.generator.Populator;
import io.nostalgiacore.world.generator.object.OreObject;
import io.nostalgiacore.world.generator.object.OreType;

import java.util.ArrayList;
import java.util.List;

/** Port of src/world/generator/populator/OrePopulator.php. */
public class OrePopulator implements Populator {

    private List<OreType> oreTypes = new ArrayList<>();

    @Override
    public void populate(Level level, int chunkX, int chunkZ, PhpRandom random) {
        for (OreType type : oreTypes) {
            OreObject ore = new OreObject(random, type);
            for (int i = 0; i < ore.type.clusterCount; ++i) {
                int x = random.nextRange(chunkX << 4, (chunkX << 4) + 16);
                int y = random.nextRange(ore.type.minHeight, ore.type.maxHeight);
                int z = random.nextRange(chunkZ << 4, (chunkZ << 4) + 16);
                if (ore.canPlaceObject(level, x, y, z)) {
                    ore.placeObject(level, x, y, z);
                }
            }
        }
    }

    public void setOreTypes(List<OreType> types) {
        this.oreTypes = types;
    }
}
