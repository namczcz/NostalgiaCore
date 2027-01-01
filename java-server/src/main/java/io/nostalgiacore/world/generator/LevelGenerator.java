package io.nostalgiacore.world.generator;

import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/LevelGenerator.php. */
public interface LevelGenerator {

    void init(Level level, PhpRandom random);

    void generateChunk(int chunkX, int chunkZ);

    void populateChunk(int chunkX, int chunkZ);

    void populateLevel();

    /** @return {x, y, z} spawn position. */
    double[] getSpawn();
}
