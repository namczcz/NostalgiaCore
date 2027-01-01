package io.nostalgiacore.world.generator;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.generator.object.OreType;
import io.nostalgiacore.world.generator.object.grass.TallGrassObject;
import io.nostalgiacore.world.generator.object.tree.TreeObject;
import io.nostalgiacore.world.generator.populator.OrePopulator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Port of src/world/generator/SuperflatGenerator.php. */
public class SuperflatGenerator implements LevelGenerator {

    private static final int EMPTY_MINI_CHUNK_SIZE = 8192;

    private final Map<String, Object> options = new HashMap<>();
    private final Map<String, Map<String, String>> parsedOptions = new HashMap<>();
    private final List<Populator> populators = new ArrayList<>();

    private Level level;
    private PhpRandom random;

    private final byte[][] chunks = new byte[8][EMPTY_MINI_CHUNK_SIZE];
    private int[] structure;
    private int[] structureMeta;
    private int floorLevel;

    public SuperflatGenerator(Map<String, Object> options) {
        if (options != null) {
            this.options.putAll(options);
        }
        String preset = options != null && options.containsKey("preset")
                ? String.valueOf(options.get("preset"))
                : "2;7,59x1,3x3,2;1;spawn(radius=10 block=89),decoration(treecount=80 grasscount=45)";
        parsePreset(preset);

        if (parsedOptions.containsKey("decoration")) {
            OrePopulator ores = new OrePopulator();
            List<OreType> types = new ArrayList<>();
            types.add(new OreType(Material.COAL_ORE, 20, 16, 0, 128));
            types.add(new OreType(Material.IRON_ORE, 20, 8, 0, 64));
            types.add(new OreType(Material.REDSTONE_ORE, 8, 7, 0, 16));
            types.add(new OreType(Material.LAPIS_ORE, 1, 6, 0, 32));
            types.add(new OreType(Material.GOLD_ORE, 2, 8, 0, 32));
            types.add(new OreType(Material.DIAMOND_ORE, 1, 7, 0, 16));
            types.add(new OreType(Material.DIRT, 20, 32, 0, 128));
            types.add(new OreType(Material.GRAVEL, 10, 16, 0, 128));
            ores.setOreTypes(types);
            populators.add(ores);
        }
    }

    public void parsePreset(String preset) {
        String[] parts = preset.split(";", -1);
        String blocks = parts.length > 1 ? parts[1] : "";
        String optionsPart = parts.length > 3 ? parts[3] : "";

        structure = new int[0xFF];
        structureMeta = new int[0xFF];
        int y = 0;
        Matcher m = Pattern.compile("(([0-9]{0,})x?([0-9]{1,3}:?[0-9]{0,2})),?").matcher(blocks);
        while (m.find()) {
            String spec = m.group(3);
            String countText = m.group(2);
            int count = countText.isEmpty() ? 1 : Integer.parseInt(countText);
            int[] idMeta = parseBlock(spec);
            int cY = y;
            y += count;
            for (; cY < y; ++cY) {
                if (cY < structure.length) {
                    structure[cY] = idMeta[0];
                    structureMeta[cY] = idMeta[1];
                }
            }
        }
        floorLevel = y;

        for (int Y = 0; Y < 8; ++Y) {
            chunks[Y] = new byte[EMPTY_MINI_CHUNK_SIZE];
            int startY = Y << 4;
            for (int z = 0; z < 16; ++z) {
                for (int x = 0; x < 16; ++x) {
                    int base = (x << 5) + (z << 9);
                    for (int by = 0; by < 16; ++by) {
                        int worldY = startY + by;
                        chunks[Y][base + by] = (byte) structure[worldY];
                    }
                    for (int p = 0; p < 8; ++p) {
                        int lo = structureMeta[startY + (p << 1)];
                        int hi = structureMeta[startY + (p << 1) + 1];
                        chunks[Y][base + 16 + p] = (byte) (((lo << 4) & 0xF0) | (hi & 0xF));
                    }
                }
            }
        }

        Matcher o = Pattern.compile("(([0-9a-z_]{1,})\\(?([0-9a-z_ =:]{0,})\\)?),?").matcher(optionsPart);
        while (o.find()) {
            String option = o.group(2);
            Map<String, String> params = new LinkedHashMap<>();
            String raw = o.group(3);
            if (!raw.isEmpty()) {
                for (String pair : raw.split(" ")) {
                    String[] kv = pair.split("=", -1);
                    if (kv.length > 1) {
                        params.put(kv[0], kv[1]);
                    }
                }
            }
            parsedOptions.put(option, params);
        }
    }

    private static int[] parseBlock(String spec) {
        int id = 0;
        int meta = 0;
        int colon = spec.indexOf(':');
        try {
            if (colon >= 0) {
                id = Integer.parseInt(spec.substring(0, colon));
                String m = spec.substring(colon + 1);
                meta = m.isEmpty() ? 0 : Integer.parseInt(m) & 0xF;
            } else {
                id = Integer.parseInt(spec);
            }
        } catch (NumberFormatException ignored) {
            id = 0;
        }
        return new int[]{id, meta};
    }

    @Override
    public void init(Level level, PhpRandom random) {
        this.level = level;
        this.random = random;
    }

    @Override
    public void generateChunk(int chunkX, int chunkZ) {
        for (int Y = 0; Y < 8; ++Y) {
            level.setMiniChunk(chunkX, chunkZ, Y, chunks[Y].clone());
        }
    }

    @Override
    public void populateChunk(int chunkX, int chunkZ) {
        for (Populator populator : populators) {
            random.setSeed(((int) (chunkX * 0xdead + chunkZ * 0xbeef)) ^ level.getSeed());
            populator.populate(level, chunkX, chunkZ, random);
        }
    }

    @Override
    public void populateLevel() {
        random.setSeed(level.getSeed());
        Map<String, String> spawn = parsedOptions.get("spawn");
        if (spawn != null) {
            int radius = 10;
            int block = Material.SANDSTONE;
            if (spawn.containsKey("radius")) {
                radius = Integer.parseInt(spawn.get("radius"));
            }
            if (spawn.containsKey("block")) {
                block = parseBlock(spawn.get("block"))[0];
            }

            int start = 128 - radius;
            int end = 128 + radius;
            for (int x = start; x <= end; ++x) {
                for (int z = start; z <= end; ++z) {
                    if (Math.floor(Math.sqrt((x - 128) * (x - 128) + (z - 128) * (z - 128))) <= radius) {
                        level.setBlockRaw(x, floorLevel - 1, z, block, 0);
                    }
                }
            }
        }

        if (parsedOptions.containsKey("decoration")) {
            int treecount = 80;
            int grasscount = 120;
            // PHP reads these from the "spawn" option section, so the presets never override them.
            if (spawn != null && spawn.containsKey("treecount")) {
                treecount = Integer.parseInt(spawn.get("treecount"));
            }
            if (spawn != null && spawn.containsKey("grasscount")) {
                grasscount = Integer.parseInt(spawn.get("grasscount"));
            }
            for (int t = 0; t < treecount; ++t) {
                int centerX = random.nextRange(0, 255);
                int centerZ = random.nextRange(0, 255);
                int down = level.pmf.getBlockId(centerX, floorLevel - 1, centerZ);
                if (down == Material.DIRT || down == Material.GRASS || down == Material.FARMLAND) {
                    TreeObject.growTree(level, centerX, floorLevel, centerZ, random, random.nextRange(0, 3));
                }
            }
            for (int t = 0; t < grasscount; ++t) {
                int centerX = random.nextRange(0, 255);
                int centerZ = random.nextRange(0, 255);
                int down = level.pmf.getBlockId(centerX, floorLevel - 1, centerZ);
                if (down == Material.GRASS) {
                    TallGrassObject.growGrass(level, centerX, floorLevel - 1, centerZ, random, random.nextRange(8, 40));
                }
            }
        }
    }

    @Override
    public double[] getSpawn() {
        return new double[]{128, floorLevel, 128};
    }
}
