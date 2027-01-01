package io.nostalgiacore.game;

import io.nostalgiacore.Server;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.util.Yaml;
import io.nostalgiacore.world.Position;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Port of PlayerAPI::getOffline() / saveOffline(). Player profiles live in
 * players/&lt;name&gt;.yml and keep the same YAML layout as the original server.
 */
public final class PlayerData {
    public static final int PLAYER_SURVIVAL_SLOTS = 36;
    public static final int PLAYER_CREATIVE_SLOTS = 112;

    private PlayerData() {
    }

    private static Path file(Server server, String iusername) {
        return server.getDataPath().resolve("players").resolve(iusername + ".yml");
    }

    public static boolean saveEnabled(Server server) {
        return server.getExtraProperties().getBoolean("save-player-data", true);
    }

    /** Port of PlayerAPI::getOffline(). */
    public static Map<String, Object> load(Server server, String iusername, String username) {
        Map<String, Object> defaults = defaults(server, username);
        Path path = file(server, iusername);
        if (Files.exists(path)) {
            try {
                Object parsed = Yaml.parse(Files.readString(path, StandardCharsets.UTF_8));
                if (parsed instanceof Map<?, ?> map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> loaded = new LinkedHashMap<>((Map<String, Object>) map);
                    fillDefaults(defaults, loaded);
                    if ((integer(loaded, "gamemode", 0) & 0x01) == 1) {
                        loaded.put("health", 20);
                    }
                    return loaded;
                }
            } catch (IOException e) {
                Console.warn("Could not read player data for " + iusername + ": " + e.getMessage());
            }
        } else if (saveEnabled(server)) {
            Console.info("[NOTICE] Player data not found for \"" + iusername + "\", creating new profile");
            save(server, iusername, defaults);
        }
        if ((integer(defaults, "gamemode", 0) & 0x01) == 1) {
            defaults.put("health", 20);
        }
        return defaults;
    }

    /** Port of PlayerAPI::saveOffline(). */
    public static void save(Server server, String iusername, Map<String, Object> data) {
        if (!saveEnabled(server)) {
            return;
        }
        Path path = file(server, iusername);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, Yaml.dump(data), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Console.warn("Could not save player data for " + iusername + ": " + e.getMessage());
        }
    }

    private static Map<String, Object> defaults(Server server, String username) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("caseusername", username);

        Position spawn = server.getSpawn();
        String levelName = spawn.level() != null ? spawn.level().getName() : "";
        Map<String, Object> position = new LinkedHashMap<>();
        position.put("level", levelName);
        position.put("x", spawn.x());
        position.put("y", spawn.y());
        position.put("z", spawn.z());
        data.put("position", position);

        Map<String, Object> spawnData = new LinkedHashMap<>();
        spawnData.put("level", levelName);
        spawnData.put("x", spawn.x());
        spawnData.put("y", spawn.y());
        spawnData.put("z", spawn.z());
        data.put("spawn", spawnData);

        List<Object> inventory = new ArrayList<>();
        for (int i = 0; i < PLAYER_SURVIVAL_SLOTS; i++) {
            inventory.add(slot(0, 0, 0));
        }
        data.put("inventory", inventory);

        List<Object> hotbar = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            hotbar.add(i);
        }
        data.put("hotbar", hotbar);

        List<Object> armor = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            armor.add(slot(0, 0));
        }
        data.put("armor", armor);

        data.put("gamemode", server.getGamemode());
        data.put("health", 20);
        data.put("lastIP", "");
        data.put("lastID", 0);
        data.put("achievements", new ArrayList<>());
        data.put("slot-count", 7);
        return data;
    }

    private static List<Object> slot(int... values) {
        List<Object> list = new ArrayList<>(values.length);
        for (int value : values) {
            list.add(value);
        }
        return list;
    }

    /** Port of Config::fillDefaults(). */
    @SuppressWarnings("unchecked")
    private static void fillDefaults(Map<String, Object> defaults, Map<String, Object> data) {
        for (Map.Entry<String, Object> entry : defaults.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> nested) {
                Object current = data.get(key);
                if (!(current instanceof Map<?, ?>)) {
                    data.put(key, new LinkedHashMap<String, Object>());
                }
                fillDefaults((Map<String, Object>) nested, (Map<String, Object>) data.get(key));
            } else if (!data.containsKey(key)) {
                data.put(key, value);
            }
        }
    }

    // ------------------------------------------------------------- accessors

    public static Object get(Map<String, Object> data, String key) {
        return data == null ? null : data.get(key);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Map<String, Object> data, String key) {
        Object value = get(data, key);
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public static List<Object> list(Map<String, Object> data, String key) {
        Object value = get(data, key);
        return value instanceof List<?> list ? (List<Object>) list : new ArrayList<>();
    }

    public static String string(Map<String, Object> data, String key) {
        Object value = get(data, key);
        return value == null ? "" : String.valueOf(value);
    }

    public static int integer(Map<String, Object> data, String key, int fallback) {
        Object value = get(data, key);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    public static double number(Map<String, Object> data, String key, double fallback) {
        Object value = get(data, key);
        return value instanceof Number number ? number.doubleValue() : fallback;
    }

    public static long longValue(Map<String, Object> data, String key, long fallback) {
        Object value = get(data, key);
        return value instanceof Number number ? number.longValue() : fallback;
    }
}
