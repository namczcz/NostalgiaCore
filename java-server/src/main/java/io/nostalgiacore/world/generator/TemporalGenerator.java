package io.nostalgiacore.world.generator;

import io.nostalgiacore.util.Console;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.Inflater;

/**
 * Port of src/world/generator/TemporalGenerator.php.
 *
 * The original embeds five pre-generated PocketMine maps as double-deflated base64 blobs.
 * They are shipped as a resource here (world/temporal_levels.txt, extracted from the PHP
 * source by the same order: seed|spawnX|spawnY|spawnZ|base64).
 */
public class TemporalGenerator implements LevelGenerator {

    private static final int EMPTY_MINI_CHUNK_SIZE = 8192;
    private static final String RESOURCE = "/world/temporal_levels.txt";

    private static List<LevelData> levels;

    private Level level;
    private PhpRandom random;
    private int index;
    private PocketChunkParser world;

    public TemporalGenerator() {
    }

    private static final class LevelData {
        int seed;
        float spawnX;
        float spawnY;
        float spawnZ;
        String payload;
    }

    private static synchronized List<LevelData> levels() {
        if (levels != null) {
            return levels;
        }
        List<LevelData> list = new ArrayList<>();
        try (InputStream in = TemporalGenerator.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException("missing resource " + RESOURCE);
            }
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            for (String line : text.split("\n")) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\|", 5);
                LevelData data = new LevelData();
                data.seed = (int) Double.parseDouble(parts[0]);
                data.spawnX = (float) Double.parseDouble(parts[1]);
                data.spawnY = (float) Double.parseDouble(parts[2]);
                data.spawnZ = (float) Double.parseDouble(parts[3]);
                data.payload = parts[4].trim();
                list.add(data);
            }
        } catch (IOException e) {
            Console.error("Could not load the embedded temporal levels: " + e.getMessage());
        }
        levels = list;
        return levels;
    }

    private static byte[] inflate(byte[] data) throws IOException {
        Inflater inflater = new Inflater(true);
        inflater.setInput(data);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[65536];
        while (!inflater.finished()) {
            int n;
            try {
                n = inflater.inflate(buffer);
            } catch (java.util.zip.DataFormatException e) {
                throw new IOException("bad deflate stream", e);
            }
            if (n == 0) {
                if (inflater.needsInput() || inflater.needsDictionary()) {
                    break;
                }
            }
            out.write(buffer, 0, n);
        }
        inflater.end();
        return out.toByteArray();
    }

    @Override
    public void init(Level level, PhpRandom random) {
        this.level = level;
        this.random = random;
        List<LevelData> data = levels();
        load(random.nextRange(0, data.size() - 1));
    }

    private void load(int index) {
        List<LevelData> data = levels();
        this.index = index;
        this.world = new PocketChunkParser();
        try {
            byte[] packed = Base64.getDecoder().decode(data.get(index).payload);
            this.world.loadRaw(inflate(inflate(packed)));
            this.world.loadMap();
        } catch (IOException | IllegalArgumentException e) {
            Console.error("Could not read the embedded temporal level: " + e.getMessage());
        }
        level.pmf.seed = data.get(index).seed;
    }

    @Override
    public void generateChunk(int chunkX, int chunkZ) {
    }

    @Override
    public void populateChunk(int chunkX, int chunkZ) {
    }

    @Override
    public void populateLevel() {
        for (int Z = 0; Z < 16; ++Z) {
            for (int X = 0; X < 16; ++X) {
                byte[][] chunk = new byte[8][EMPTY_MINI_CHUNK_SIZE];
                for (int z = 0; z < 16; ++z) {
                    for (int x = 0; x < 16; ++x) {
                        byte[] block = world.getChunkColumn(X, Z, x, z, 0);
                        byte[] meta = world.getChunkColumn(X, Z, x, z, 1);
                        int base = (x << 5) + (z << 9);
                        for (int Y = 0; Y < 8; ++Y) {
                            System.arraycopy(block, Y << 4, chunk[Y], base, 16);
                            System.arraycopy(meta, Y << 3, chunk[Y], base + 16, 8);
                        }
                    }
                }
                for (int Y = 0; Y < 8; ++Y) {
                    level.setMiniChunk(X, Z, Y, chunk[Y]);
                }
            }
            Console.info("Importing level " + (int) Math.ceil((Z + 1) / 0.16) + "%");
        }
    }

    @Override
    public double[] getSpawn() {
        LevelData data = levels().get(index);
        return new double[]{data.spawnX, data.spawnY, data.spawnZ};
    }
}
