package io.nostalgiacore.world.generator;

import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/Populator.php. */
public interface Populator {

    void populate(Level level, int chunkX, int chunkZ, PhpRandom random);
}
