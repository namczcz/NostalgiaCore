package io.nostalgiacore.world;

import io.nostalgiacore.Server;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.world.generator.LevelGenerator;
import io.nostalgiacore.world.generator.SuperflatGenerator;
import io.nostalgiacore.world.generator.TemporalGenerator;
import io.nostalgiacore.world.generator.VanillaGenerator;
import io.nostalgiacore.world.generator.VoidGenerator;
import io.nostalgiacore.world.generator.WorldGenerator;
import io.nostalgiacore.world.pmf.PmfLevel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Port of the load/generate/save parts of src/API/LevelAPI.php. */
public class LevelManager {
    private final Server server;
    public final Map<String, Level> levels = new LinkedHashMap<>();
    private Level defaultLevel;
    private String defaultName;

    public LevelManager(Server server) {
        this.server = server;
    }

    public void init() {
        io.nostalgiacore.command.CommandManager console = server.getConsole();
        console.register("seed", "[world]", this::commandHandler);
        console.register("save-all", "", this::commandHandler);
        console.register("save-on", "", this::commandHandler);
        console.register("save-off", "", this::commandHandler);
        console.register("setwspawn", "Set the spawn position for your current world. ", this::commandHandler);
        defaultName = server.getProperties().get("level-name", "world");
        Path worldsDir = server.getDataPath().resolve("worlds");
        Path path = worldsDir.resolve(defaultName).resolve("level.pmf");
        boolean infinite = server.getProperties().getBoolean("infinite-world", false);
        try {
            Files.createDirectories(path.getParent());
            boolean created = !Files.exists(path);
            LevelGenerator infiniteGenerator = infinite ? createInfiniteGenerator() : null;
            if (created) {
                if (infinite) {
                    double[] spawn = infiniteGenerator.getSpawn();
                    PmfLevel.create(path, defaultName, server.getSeed(),
                            (float) spawn[0], (float) spawn[1], (float) spawn[2]);
                } else {
                    new WorldGenerator(createGenerator(), defaultName, server.getSeed(), worldsDir, 16).generate();
                }
            }
            PmfLevel pmf = PmfLevel.openOrCreate(path, defaultName, server.getSeed());
            defaultLevel = new Level(pmf);
            defaultLevel.server = server;
            defaultLevel.setWorldDir(path.getParent());
            if (infinite) {
                defaultLevel.setInfinite(true);
                defaultLevel.setGenerator(infiniteGenerator);
                int spawnChunkX = ((int) Math.floor(pmf.spawnX)) >> 4;
                int spawnChunkZ = ((int) Math.floor(pmf.spawnZ)) >> 4;
                defaultLevel.ensureChunkPopulated(spawnChunkX, spawnChunkZ);
                Console.info("Infinite world enabled: chunks are generated on demand around players.");
            }
            levels.put(defaultName, defaultLevel);
            if (Server.KEEP_CHUNKS_LOADED && !infinite) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        pmf.loadChunk(x, z);
                    }
                }
            }
            defaultLevel.loadPersistence();
            server.setSpawn(defaultLevel.getSafeSpawn());
        } catch (IOException e) {
            Console.error("Could not load level \"" + defaultName + "\": " + e.getMessage());
        }
    }

    /**
     * Generator used for infinite worlds. The default Temporal map is a fixed 16x16
     * set of embedded chunks, so infinite mode falls back to the noise-based vanilla
     * generator for anything outside the legacy region.
     */
    private LevelGenerator createInfiniteGenerator() {
        String type = server.getProperties().get("level-type", "DEFAULT").trim().toUpperCase(Locale.ROOT);
        Map<String, Object> options = new HashMap<>();
        String settings = server.getProperties().get("generator-settings", "").trim();
        if (!settings.isEmpty()) {
            options.put("preset", settings);
        }
        switch (type) {
            case "FLAT":
            case "SUPERFLAT":
                return new SuperflatGenerator(options);
            case "VOID":
                return new VoidGenerator();
            default:
                return new VanillaGenerator();
        }
    }

    /** Port of LevelAPI::generateLevel()'s generator selection. */
    private LevelGenerator createGenerator() {
        String type = server.getProperties().get("level-type", "DEFAULT").trim().toUpperCase(Locale.ROOT);
        Map<String, Object> options = new HashMap<>();
        String settings = server.getProperties().get("generator-settings", "").trim();
        if (!settings.isEmpty()) {
            options.put("preset", settings);
        }
        switch (type) {
            case "FLAT":
                return new SuperflatGenerator(options);
            case "VANILLA":
                return new VanillaGenerator();
            default:
                return new TemporalGenerator();
        }
    }

    public Level get(String name) {
        return levels.get(name);
    }

    public Level getDefault() {
        return defaultLevel;
    }

    public void saveAll() {
        for (Level level : levels.values()) {
            level.save();
        }
    }

    /** Port of LevelAPI::commandHandler(). */
    public String commandHandler(String cmd, java.util.List<String> params, Object issuer, Object alias) {
        String output = "";
        switch (cmd) {
            case "setwspawn": {
                if (!(issuer instanceof io.nostalgiacore.game.Player player)) {
                    return "Please run this command in-game. ";
                }
                player.getEntity().level.setSpawn(player.getEntity().x, player.getEntity().y, player.getEntity().z);
                return "Spawn set!";
            }
            case "save-all": {
                output += "Saving...\n";
                for (io.nostalgiacore.game.Player player : server.getClients().values()) {
                    player.sendChat("Saving world, server might lag a bit...");
                }
                boolean save = server.isSaveEnabled();
                server.setSaveEnabled(true);
                saveAll();
                server.setSaveEnabled(save);
                output += "Saved the world";
                break;
            }
            case "save-on":
                server.setSaveEnabled(true);
                break;
            case "save-off":
                server.setSaveEnabled(false);
                break;
            case "seed": {
                if (params.isEmpty() && issuer instanceof io.nostalgiacore.game.Player player) {
                    output += "Seed: " + player.getLevel().getSeed() + "\n";
                } else if (!params.isEmpty()) {
                    Level level = get(String.join(" ", params).trim());
                    if (level != null) {
                        output += "Seed: " + level.getSeed() + "\n";
                    }
                } else {
                    output += "Seed: " + getDefault().getSeed() + "\n";
                }
                break;
            }
            default:
                break;
        }
        return output;
    }
}
