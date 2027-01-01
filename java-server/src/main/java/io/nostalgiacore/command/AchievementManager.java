package io.nostalgiacore.command;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.game.PlayerData;
import io.nostalgiacore.util.Yaml;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/API/AchievementAPI.php. */
public class AchievementManager {
    /** Port of AchievementAPI::$achievements. */
    public static final Map<String, Entry> ACHIEVEMENTS = new LinkedHashMap<>();

    public static final class Entry {
        public final String name;
        public final List<String> requires;

        Entry(String name, String... requires) {
            this.name = name;
            this.requires = List.of(requires);
        }
    }

    static {
        ACHIEVEMENTS.put("mineWood", new Entry("Getting Wood"));
        ACHIEVEMENTS.put("buildWorkBench", new Entry("Benchmarking", "mineWood"));
        ACHIEVEMENTS.put("buildPickaxe", new Entry("Time to Mine!", "buildWorkBench"));
        ACHIEVEMENTS.put("buildFurnace", new Entry("Hot Topic", "buildPickaxe"));
        ACHIEVEMENTS.put("acquireIron", new Entry("Acquire hardware", "buildFurnace"));
        ACHIEVEMENTS.put("buildHoe", new Entry("Time to Farm!", "buildWorkBench"));
        ACHIEVEMENTS.put("makeBread", new Entry("Bake Bread", "buildHoe"));
        ACHIEVEMENTS.put("bakeCake", new Entry("The Lie", "buildHoe"));
        ACHIEVEMENTS.put("buildBetterPickaxe", new Entry("Getting an Upgrade", "buildPickaxe"));
        ACHIEVEMENTS.put("buildSword", new Entry("Time to Strike!", "buildWorkBench"));
        ACHIEVEMENTS.put("diamond", new Entry("DIAMONDS!", "acquireIron"));
        ACHIEVEMENTS.put("leather", new Entry("Cow Tipper", "buildSword"));
    }

    private final Server server;

    public AchievementManager(Server server) {
        this.server = server;
    }

    /** Port of AchievementAPI::init(). */
    public void init() {
        CommandManager console = server.getConsole();
        console.register("ach", "<player>", this::viewAchievements);
        console.alias("getplayerachievements", "ach");
        console.cmdWhitelist("ach");
    }

    /** Port of AchievementAPI::addAchievement(). */
    public static boolean addAchievement(String id, String name, List<String> requires) {
        if (ACHIEVEMENTS.containsKey(id)) {
            return false;
        }
        ACHIEVEMENTS.put(id, new Entry(name, requires.toArray(new String[0])));
        return true;
    }

    /** Port of AchievementAPI::grantAchievement(). */
    public static boolean grantAchievement(Server server, Player player, String achievementId) {
        Entry entry = ACHIEVEMENTS.get(achievementId);
        if (entry == null || hasAchievement(player, achievementId)) {
            return false;
        }
        for (String requirement : entry.requires) {
            if (!hasAchievement(player, requirement)) {
                return false;
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("player", player);
        data.put("achievementId", achievementId);
        if (server.dhandle("achievement.grant", data) != Boolean.FALSE) {
            player.achievements.put(achievementId, true);
            broadcastAchievement(server, player, achievementId);
            return true;
        }
        return false;
    }

    /** Port of AchievementAPI::hasAchievement(). */
    public static boolean hasAchievement(Player player, String achievementId) {
        if (!ACHIEVEMENTS.containsKey(achievementId)) {
            return false;
        }
        return Boolean.TRUE.equals(player.achievements.get(achievementId));
    }

    /** Port of AchievementAPI::broadcastAchievement(). */
    public static boolean broadcastAchievement(Server server, Player player, String achievementId) {
        Entry entry = ACHIEVEMENTS.get(achievementId);
        if (entry == null) {
            return false;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("player", player);
        data.put("achievementId", achievementId);
        Object result = server.dhandle("achievement.broadcast", data);
        if (result != Boolean.FALSE && result != Boolean.TRUE) {
            if (server.getProperties().getBoolean("announce-player-achievements", true)) {
                server.getChat().broadcast(player.getUsername() + " has just earned the achievement [" + entry.name + "]");
            } else {
                player.sendChat("You have just earned the achievement [" + entry.name + "]");
            }
        }
        return true;
    }

    /** Port of AchievementAPI::removeAchievement(). */
    public static void removeAchievement(Player player, String achievementId) {
        if (hasAchievement(player, achievementId)) {
            player.achievements.put(achievementId, false);
        }
    }

    /** Port of AchievementAPI::viewAchievements(). */
    public String viewAchievements(String cmd, List<String> params, Object issuer, Object alias) {
        Object data;
        if (params.isEmpty()) {
            if (!(issuer instanceof Player player)) {
                return "Please enter a nickname.";
            }
            data = player.achievements;
        } else if (!(issuer instanceof Player) || server.getBanManager().isOp(((Player) issuer).getIusername())) {
            Player player = server.getPlayerManager().get(params.get(0));
            data = player != null ? player.achievements : offlineAchievements(params.get(0).trim().toLowerCase());
        } else {
            return null;
        }

        if (data == null) {
            return "Player is not found.";
        }

        Map<String, Boolean> achievements = new LinkedHashMap<>();
        if (data instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                achievements.put(String.valueOf(entry.getKey()), Boolean.TRUE.equals(entry.getValue()));
            }
        }

        if (achievements.isEmpty()) {
            return "Player " + (params.isEmpty() ? "" : params.get(0)) + " unlocked 0 achievements";
        }
        StringBuilder output = new StringBuilder("Unlocked Achievements(" + achievements.size() + "/"
                + ACHIEVEMENTS.size() + "): ");
        for (Map.Entry<String, Boolean> entry : achievements.entrySet()) {
            if (entry.getValue() && ACHIEVEMENTS.containsKey(entry.getKey())) {
                output.append(ACHIEVEMENTS.get(entry.getKey()).name).append(", ");
            }
        }
        return output.substring(0, output.length() - 2);
    }

    /** Port of PlayerAPI::getOffline($name, false) for the achievements only. */
    private Map<String, Boolean> offlineAchievements(String name) {
        Path path = server.getDataPath().resolve("players").resolve(name + ".yml");
        if (!Files.exists(path)) {
            Map<String, Object> defaults = PlayerData.load(server, name, name);
            @SuppressWarnings("unchecked")
            Map<String, Boolean> empty = new LinkedHashMap<>();
            Object value = defaults.get("achievements");
            if (value instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    empty.put(String.valueOf(entry.getKey()), Boolean.TRUE.equals(entry.getValue()));
                }
            }
            return empty;
        }
        try {
            Object parsed = Yaml.parse(Files.readString(path, StandardCharsets.UTF_8));
            if (parsed instanceof Map<?, ?> map) {
                Object value = map.get("achievements");
                Map<String, Boolean> result = new LinkedHashMap<>();
                if (value instanceof Map<?, ?> achs) {
                    for (Map.Entry<?, ?> entry : achs.entrySet()) {
                        result.put(String.valueOf(entry.getKey()), Boolean.TRUE.equals(entry.getValue()));
                    }
                } else if (value instanceof List<?> list) {
                    for (Object id : new ArrayList<>(list)) {
                        result.put(String.valueOf(id), true);
                    }
                }
                return result;
            }
        } catch (Exception ignored) {
        }
        return new LinkedHashMap<>();
    }
}
