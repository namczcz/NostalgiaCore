package io.nostalgiacore.world.generator;

import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/VoidGenerator.php. */
public class VoidGenerator implements LevelGenerator {

    private Level level;
    private PhpRandom random;

    public VoidGenerator() {
    }

    @Override
    public void init(Level level, PhpRandom random) {
        this.level = level;
        this.random = random;
    }

    @Override
    public void generateChunk(int chunkX, int chunkZ) {
        // PHP passes an uninitialised $this->chunks[$Y] to setMiniChunk(), which PMFLevel
        // rejects, so the chunk stays empty.
    }

    @Override
    public void populateChunk(int chunkX, int chunkZ) {
    }

    @Override
    public void populateLevel() {
        random.setSeed(level.getSeed());
    }

    @Override
    public double[] getSpawn() {
        return new double[]{128, 0, 128};
    }
}
