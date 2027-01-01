package io.nostalgiacore.world.generator;

import io.nostalgiacore.util.Console;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.pmf.PmfLevel;

import java.io.IOException;
import java.nio.file.Path;

/** Port of src/world/generator/WorldGenerator.php. */
public class WorldGenerator {

    private final LevelGenerator generator;
    private final String name;
    private final int seed;
    private final int width;
    private final Level level;

    public WorldGenerator(LevelGenerator generator, String name, int seed, Path worldsDir, int width) throws IOException {
        this.generator = generator;
        this.name = name;
        this.seed = seed;
        this.width = width;
        Path file = worldsDir.resolve(name).resolve("level.pmf");
        PmfLevel.create(file, name, seed, 128, 128, 128);
        PmfLevel pmf = PmfLevel.open(file);
        this.level = new Level(pmf);
    }

    public void generate() {
        generator.init(level, new PhpRandom(seed));
        for (int Z = 0; Z < width; ++Z) {
            for (int X = 0; X < width; ++X) {
                generator.generateChunk(X, Z);
            }
            Console.info("Generating level " + (int) Math.ceil(((Z + 1) / (double) width) * 100) + "%");
        }
        Console.info("Populating level");
        generator.populateLevel();
        for (int Z = 0; Z < width; ++Z) {
            for (int X = 0; X < width; ++X) {
                generator.populateChunk(X, Z);
            }
            Console.info("Populating level " + (int) Math.ceil(((Z + 1) / (double) width) * 100) + "%");
        }

        double[] spawn = generator.getSpawn();
        level.setSpawn(spawn[0], spawn[1], spawn[2]);
        level.save(true);
    }

    public Level getLevel() {
        return level;
    }

    public String getName() {
        return name;
    }
}
