package io.nostalgiacore;

import io.nostalgiacore.config.PropertiesConfig;
import io.nostalgiacore.event.BaseEvent;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.game.PlayerManager;
import io.nostalgiacore.network.MinecraftInterface;
import io.nostalgiacore.network.protocol.ProtocolInfo;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.network.raknet.RakNetInfo;
import io.nostalgiacore.network.raknet.RakNetPacket;
import io.nostalgiacore.plugin.PluginManager;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.LevelManager;
import io.nostalgiacore.world.Position;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * Port of src/PocketMinecraftServer.php + the server-side parts of
 * src/API/ServerAPI.php. Owns configuration, the UDP interface, the main loop,
 * the tick scheduler and unauthenticated RakNet packet handling.
 */
public class Server {
    public static boolean KEEP_CHUNKS_LOADED = true;

    /** Port of the version constants from src/config.php. */
    public static final String MAJOR_VERSION = "1.2.0";
    public static final String CODENAME = "懐かしさ (Nostalgia)";
    public static final String CURRENT_MINECRAFT_VERSION = "v0.8.1 alpha";

    private static final byte[] BOOTUP_RANDOM = new byte[16];

    static {
        new SecureRandom().nextBytes(BOOTUP_RANDOM);
    }

    private static final Map<String, String> SERVER_DEFAULTS = new LinkedHashMap<>();
    private static final Map<String, String> EXTRA_DEFAULTS = new LinkedHashMap<>();

    static {
        SERVER_DEFAULTS.put("server-name", "Minecraft: PE Server");
        SERVER_DEFAULTS.put("description", "Server made using NostalgiaCore");
        SERVER_DEFAULTS.put("motd", "Welcome @player to this server!");
        SERVER_DEFAULTS.put("server-ip", "");
        SERVER_DEFAULTS.put("server-port", "19132");
        SERVER_DEFAULTS.put("server-type", "normal");
        SERVER_DEFAULTS.put("memory-limit", "128M");
        SERVER_DEFAULTS.put("white-list", "off");
        SERVER_DEFAULTS.put("announce-player-achievements", "on");
        SERVER_DEFAULTS.put("spawn-protection", "16");
        SERVER_DEFAULTS.put("view-distance", "10");
        SERVER_DEFAULTS.put("max-players", "20");
        SERVER_DEFAULTS.put("allow-flight", "on");
        SERVER_DEFAULTS.put("spawn-animals", "on");
        SERVER_DEFAULTS.put("spawn-mobs", "on");
        SERVER_DEFAULTS.put("mobs-amount", "50");
        SERVER_DEFAULTS.put("gamemode", "0");
        SERVER_DEFAULTS.put("hardcore", "off");
        SERVER_DEFAULTS.put("pvp", "on");
        SERVER_DEFAULTS.put("difficulty", "2");
        SERVER_DEFAULTS.put("generator-settings", "");
        SERVER_DEFAULTS.put("level-name", "world");
        SERVER_DEFAULTS.put("level-seed", "");
        SERVER_DEFAULTS.put("level-type", "DEFAULT");
        SERVER_DEFAULTS.put("enable-query", "on");
        SERVER_DEFAULTS.put("enable-rcon", "off");
        SERVER_DEFAULTS.put("auto-save", "on");
        SERVER_DEFAULTS.put("enable-mob-ai", "on");
        SERVER_DEFAULTS.put("abort-reading-after-N-packets", "100");
        SERVER_DEFAULTS.put("infinite-world", "off");
        SERVER_DEFAULTS.put("infinite-world-radius", "4");

        EXTRA_DEFAULTS.put("version", "5");
        EXTRA_DEFAULTS.put("enable-nether-reactor", "on");
        EXTRA_DEFAULTS.put("enable-explosions", "on");
        EXTRA_DEFAULTS.put("save-player-data", "on");
        EXTRA_DEFAULTS.put("save-console-data", "on");
        EXTRA_DEFAULTS.put("query-plugins", "off");
        EXTRA_DEFAULTS.put("discord-msg", "off");
        EXTRA_DEFAULTS.put("discord-ru-smiles", "off");
        EXTRA_DEFAULTS.put("discord-webhook-url", "none");
        EXTRA_DEFAULTS.put("discord-bot-name", "NostalgiaCore Logger");
        EXTRA_DEFAULTS.put("despawn-mobs", "on");
        EXTRA_DEFAULTS.put("mob-despawn-ticks", "18000");
        EXTRA_DEFAULTS.put("16x16x16_chunk_sending", "off");
        EXTRA_DEFAULTS.put("experimental-mob-ai", "off");
        EXTRA_DEFAULTS.put("force-20-tps", "off");
        EXTRA_DEFAULTS.put("enable-mob-pushing", "off");
        EXTRA_DEFAULTS.put("keep-chunks-loaded", "on");
        EXTRA_DEFAULTS.put("use-experimental-hotbar", "off");
        EXTRA_DEFAULTS.put("keep-items-on-death", "off");
    }

    private final Path dataPath;
    private final PropertiesConfig properties;
    private final PropertiesConfig extraProperties;

    private final String name;
    private final int port;
    private final String serverIp;
    private final int seed;
    private int gamemode;
    private int maxClients;
    private boolean whitelist;
    private boolean allowFlight;
    private volatile boolean saveEnabled = true;
    private String motd;
    private String description;
    private final long serverID;
    private final String serverType;

    private final MinecraftInterface networkInterface;
    private final LevelManager levelManager;
    private final PlayerManager playerManager;
    private final PluginManager pluginManager;
    private final io.nostalgiacore.entity.EntityManager entityManager;
    private final io.nostalgiacore.command.CommandManager console;
    private final io.nostalgiacore.command.BanManager banManager;
    private final io.nostalgiacore.command.ChatManager chat;
    private final io.nostalgiacore.command.TimeManager timeManager;
    private final io.nostalgiacore.command.AchievementManager achievementManager;
    private final io.nostalgiacore.command.PlayerCommands playerCommands;
    private final io.nostalgiacore.command.BlockCommands blockCommands;
    private final boolean consoleThreads;

    /** Port of ServerAPI::$rcon / ServerAPI::$query. */
    private io.nostalgiacore.network.RconServer rcon;
    private io.nostalgiacore.network.query.QueryHandler query;

    /** The most recently created server instance (ServerAPI::request() equivalent). */
    public static Server current;

    /** Listener signature of the legacy string based event system (PocketMinecraftServer::event()). */
    @FunctionalInterface
    public interface EventListener {
        Object call(Object data, String event);
    }

    /** Port of Deprecation::$events: event name => suggested replacement (null when none). */
    private static final Map<String, String> DEPRECATED_EVENTS = new LinkedHashMap<>();

    static {
        DEPRECATED_EVENTS.put("server.tick", "ServerAPI::schedule()");
        DEPRECATED_EVENTS.put("server.time", "time.change");
        DEPRECATED_EVENTS.put("world.block.change", "block.change");
        DEPRECATED_EVENTS.put("block.drop", "item.drop");
        DEPRECATED_EVENTS.put("api.op.check", "op.check");
        DEPRECATED_EVENTS.put("api.player.offline.get", "player.offline.get");
        DEPRECATED_EVENTS.put("api.player.offline.save", "player.offline.save");
    }

    private long eventCounter;
    private final Map<String, LinkedHashMap<Long, EventListener>> events = new LinkedHashMap<>();
    private final Map<Long, String> eventsID = new LinkedHashMap<>();
    private long handlerCounter;
    private final Map<Long, EventListener> handlers = new LinkedHashMap<>();
    private final Map<Long, Integer> handlerPriorities = new LinkedHashMap<>();
    private final Map<String, List<Long>> handlerNames = new LinkedHashMap<>();
    /** Sorted snapshot of {@link #handlerNames}; rebuilt lazily after addHandler(). */
    private final Map<String, List<Long>> handlerOrderCache = new LinkedHashMap<>();

    private final Map<Long, Player> clients = new LinkedHashMap<>();
    private final Map<Long, Integer> pingOffsets = new LinkedHashMap<>();

    private Position spawn;
    private int eidCnt = 1;
    private long tickCounter;
    private long ticks;
    private volatile boolean stop;
    private final java.util.concurrent.atomic.AtomicBoolean shutdown = new java.util.concurrent.atomic.AtomicBoolean();

    private double lastTick;
    private final double[] tickMeasure = new double[40];
    private int tickMeasureIndex;
    private final List<ScheduledTask> tasks = new ArrayList<>();

    private static final class ScheduledTask {
        long nextTick;
        final int interval;
        final Runnable runnable;
        final boolean repeat;
        boolean cancelled;
        boolean finished;

        ScheduledTask(long nextTick, int interval, Runnable runnable, boolean repeat) {
            this.nextTick = nextTick;
            this.interval = Math.max(1, interval);
            this.runnable = runnable;
            this.repeat = repeat;
        }
    }

    public Server(Path dataPath) throws IOException {
        this(dataPath, false, null);
    }

    public Server(Path dataPath, boolean noConsole) throws IOException {
        this(dataPath, noConsole, null);
    }

    /**
     * @param propertiesFile optional server.properties to prefer (java-server/server.properties).
     *                       When it does not exist the data directory file is used as before.
     */
    public Server(Path dataPath, boolean noConsole, Path propertiesFile) throws IOException {
        this.consoleThreads = !noConsole;
        this.dataPath = dataPath;
        Files.createDirectories(dataPath.resolve("worlds"));
        Files.createDirectories(dataPath.resolve("players"));
        Files.createDirectories(dataPath.resolve("plugins"));

        Console.info("Starting Minecraft PE server version 0.8.1 (protocol " + ProtocolInfo.CURRENT_PROTOCOL + ")");
        Console.info("Loading properties...");
        Path serverProperties = dataPath.resolve("server.properties");
        if (propertiesFile != null && Files.exists(propertiesFile)) {
            serverProperties = propertiesFile;
            Console.info("Using properties file " + serverProperties);
        }
        this.properties = new PropertiesConfig(serverProperties, SERVER_DEFAULTS);
        this.extraProperties = new PropertiesConfig(dataPath.resolve("extra.properties"), EXTRA_DEFAULTS);
        KEEP_CHUNKS_LOADED = extraProperties.getBoolean("keep-chunks-loaded", true);
        if (!properties.getAll().containsKey("rcon.password")) {
            // ServerAPI's default config generates a random rcon.password on first start.
            byte[] random = new byte[20];
            new SecureRandom().nextBytes(random);
            properties.set("rcon.password",
                    java.util.Base64.getEncoder().withoutPadding().encodeToString(random).substring(0, 10));
            properties.save();
        }

        this.name = properties.get("server-name", "Minecraft: PE Server");
        this.port = properties.getInt("server-port", 19132);
        String ip = properties.get("server-ip", "");
        this.serverIp = ip.isEmpty() ? "0.0.0.0" : ip;
        this.seed = resolveSeed();
        this.gamemode = properties.getInt("gamemode", 0);
        this.maxClients = properties.getInt("max-players", 20);
        this.whitelist = properties.getBoolean("white-list", false);
        this.allowFlight = properties.getBoolean("allow-flight", true);
        this.motd = properties.get("motd", "Welcome @player to this server!");
        this.description = properties.get("description", "Server made using NostalgiaCore");
        this.serverID = resolveServerId();
        this.serverType = "MCCPP;Demo;";

        // ServerAPI::init() + PocketMinecraftServer::loadExtraProperties() statics.
        io.nostalgiacore.entity.Entity.allowFly = properties.getBoolean("allow-flight", true);
        io.nostalgiacore.entity.Entity.allowedAI = properties.getBoolean("enable-mob-ai", true);
        io.nostalgiacore.world.MobSpawner.MOB_LIMIT = properties.getInt("mobs-amount", 50);
        io.nostalgiacore.world.MobSpawner.spawnAnimals = properties.getBoolean("spawn-animals", false);
        io.nostalgiacore.world.MobSpawner.spawnMobs = properties.getBoolean("spawn-mobs", false);
        io.nostalgiacore.entity.Entity.keepInventory = extraProperties.getBoolean("keep-items-on-death", false);
        io.nostalgiacore.entity.Living.despawnMobs = extraProperties.getBoolean("despawn-mobs", false);
        io.nostalgiacore.entity.Living.despawnTimer = extraProperties.getInt("mob-despawn-ticks", 18000);
        io.nostalgiacore.entity.Living.entityPushing = extraProperties.getBoolean("enable-mob-pushing", false);
        io.nostalgiacore.entity.ai.MobController.ADVANCED = extraProperties.getBoolean("experimental-mob-ai", false);
        io.nostalgiacore.world.Explosion.enableExplosions = extraProperties.getBoolean("enable-explosions", true);

        this.levelManager = new LevelManager(this);
        this.playerManager = new PlayerManager(this);
        this.entityManager = new io.nostalgiacore.entity.EntityManager(this);
        this.banManager = new io.nostalgiacore.command.BanManager(this);
        this.console = new io.nostalgiacore.command.CommandManager(this);
        this.chat = new io.nostalgiacore.command.ChatManager(this);
        this.timeManager = new io.nostalgiacore.command.TimeManager(this);
        this.achievementManager = new io.nostalgiacore.command.AchievementManager(this);
        this.playerCommands = new io.nostalgiacore.command.PlayerCommands(this);
        this.blockCommands = new io.nostalgiacore.command.BlockCommands(this);
        this.networkInterface = new MinecraftInterface("255.255.255.255", port, serverIp);
        this.networkInterface.setServer(this);
        current = this;

        Console.info("Default game mode: " + (gamemode == 1 ? "Creative" : "Survival"));
        Console.info("This server is running the NostalgiaCore Java port (MCPE 0.8.1, protocol " + ProtocolInfo.CURRENT_PROTOCOL + ")");
        // ServerAPI::load() unregisters every event handler before any plugin is loaded.
        BaseEvent.resetAllRegisteredEvents();
        // ServerAPI::loadAPI() order: console, level, block, chat, ban, entity, tile, player,
        // time, queryAPI, achievement; then every API's init().
        levelManager.init();
        banManager.init();
        console.init();
        chat.init();
        entityManager.init();
        playerCommands.init();
        timeManager.init();
        blockCommands.init();
        achievementManager.init();
        this.pluginManager = new PluginManager(this);
        this.pluginManager.init();
    }

    private int resolveSeed() {
        String raw = properties.get("level-seed", "").trim();
        if (!raw.isEmpty()) {
            try {
                return (int) Long.parseLong(raw);
            } catch (NumberFormatException ignored) {
                int hash = raw.hashCode();
                properties.set("level-seed", Integer.toString(hash));
                properties.save();
                return hash;
            }
        }
        int value = new SecureRandom().nextInt(Integer.MAX_VALUE);
        properties.set("level-seed", Integer.toString(value));
        properties.save();
        return value;
    }

    private long resolveServerId() {
        String raw = properties.get("server-id", "").trim();
        if (!raw.isEmpty()) {
            try {
                return Long.parseLong(raw);
            } catch (NumberFormatException ignored) {
            }
        }
        long value = new SecureRandom().nextLong() & Long.MAX_VALUE;
        if (value == 0) {
            value = 1;
        }
        properties.set("server-id", Long.toString(value));
        properties.save();
        return value;
    }

    public static long clientId(String ip, int port) {
        CRC32 first = new CRC32();
        first.update((ip + port).getBytes(StandardCharsets.ISO_8859_1));
        CRC32 second = new CRC32();
        second.update((port + ip).getBytes(StandardCharsets.ISO_8859_1));
        second.update(BOOTUP_RANDOM);
        return first.getValue() ^ second.getValue();
    }

    // ------------------------------------------------------------- accessors

    public Path getDataPath() {
        return dataPath;
    }

    public PropertiesConfig getProperties() {
        return properties;
    }

    public PropertiesConfig getExtraProperties() {
        return extraProperties;
    }

    public String getName() {
        return name;
    }

    public int getPort() {
        return port;
    }

    public int getSeed() {
        return seed;
    }

    public int getGamemode() {
        return gamemode;
    }

    public int getMaxClients() {
        return maxClients;
    }

    public boolean isWhitelist() {
        return whitelist;
    }

    public boolean isAllowFlight() {
        return allowFlight;
    }

    /** Port of PocketMinecraftServer::$saveEnabled. */
    public boolean isSaveEnabled() {
        return saveEnabled;
    }

    public void setSaveEnabled(boolean enabled) {
        this.saveEnabled = enabled;
    }

    public String getMotd() {
        return motd;
    }

    public String getDescription() {
        return description;
    }

    public long getServerId() {
        return serverID;
    }

    public MinecraftInterface getInterface() {
        return networkInterface;
    }

    public LevelManager getLevelManager() {
        return levelManager;
    }

    public PlayerManager getPlayerManager() {
        return playerManager;
    }

    public PluginManager getPluginManager() {
        return pluginManager;
    }

    // --------------------------------------------------------------- events

    /** Port of PocketMinecraftServer::event(). Returns the event id, or -1 when not callable. */
    public long event(String event, EventListener func) {
        if (func == null) {
            return -1;
        }
        warnDeprecated(event, "Attach to " + func);
        long evid = eventCounter++;
        events.computeIfAbsent(event, e -> new LinkedHashMap<>()).put(evid, func);
        eventsID.put(evid, event);
        Console.internal("Attached " + func + " to event " + event + " (ID " + evid + ")");
        return evid;
    }

    /** Port of PocketMinecraftServer::trigger(): calls every listener, no return value. */
    public void trigger(String event, Object data) {
        LinkedHashMap<Long, EventListener> list = events.get(event);
        if (list != null) {
            // Snapshot so a listener may detach itself without a ConcurrentModificationException.
            for (EventListener listener : list.values().toArray(new EventListener[0])) {
                listener.call(data, event);
            }
        } else {
            warnDeprecated(event, "Trigger");
        }
    }

    /** Port of PocketMinecraftServer::deleteEvent(). */
    public void deleteEvent(long id) {
        String event = eventsID.remove(id);
        if (event == null) {
            return;
        }
        LinkedHashMap<Long, EventListener> list = events.get(event);
        if (list != null) {
            list.remove(id);
            if (list.isEmpty()) {
                events.remove(event);
            }
        }
    }

    /** Port of PocketMinecraftServer::addHandler(). Returns the handler id, or -1 when not callable. */
    public long addHandler(String event, EventListener callable, int priority) {
        if (callable == null) {
            return -1;
        }
        warnDeprecated(event, "Adding handle to " + callable);
        long hnid = handlerCounter++;
        handlers.put(hnid, callable);
        handlerPriorities.put(hnid, priority);
        handlerNames.computeIfAbsent(event, e -> new ArrayList<>()).add(hnid);
        handlerOrderCache.remove(event);
        return hnid;
    }

    /** Port of PocketMinecraftServer::dhandle(): passes the data by value. */
    public Object dhandle(String event, Object data) {
        return handle(event, data);
    }

    /** Port of PocketMinecraftServer::handle(): handlers run by priority DESC and may stop the chain. */
    public Object handle(String event, Object data) {
        List<Long> ids = handlerNames.get(event);
        Object result = null;
        if (ids != null) {
            List<Long> ordered = handlerOrderCache.get(event);
            if (ordered == null) {
                ordered = new ArrayList<>(ids);
                ordered.sort((a, b) -> Integer.compare(
                        handlerPriorities.getOrDefault(b, 5), handlerPriorities.getOrDefault(a, 5)));
                handlerOrderCache.put(event, ordered);
            }
            for (long hnid : ordered) {
                if (result instanceof Boolean) { // PHP: $result !== false and $result !== true
                    break;
                }
                EventListener handler = handlers.get(hnid);
                if (handler != null) {
                    result = handler.call(data, event);
                }
            }
        } else {
            warnDeprecated(event, "Handler");
        }
        if (!Boolean.FALSE.equals(result)) {
            trigger(event, data);
        }
        return result;
    }

    /** True when a legacy handler or listener is attached to the event (used to skip event-data allocation). */
    public boolean hasListeners(String event) {
        return handlerNames.containsKey(event) || events.containsKey(event);
    }

    private void warnDeprecated(String event, String context) {
        String substitute = DEPRECATED_EVENTS.get(event);
        if (substitute == null && !DEPRECATED_EVENTS.containsKey(event)) {
            return;
        }
        String sub = substitute == null ? "" : " Substitute \"" + substitute + "\" found.";
        Console.error("Event \"" + event + "\" has been deprecated." + sub + " [" + context + "]");
    }

    public Map<Long, Player> getClients() {
        return clients;
    }

    public Position getSpawn() {
        return spawn;
    }

    public void setSpawn(Position spawn) {
        this.spawn = spawn;
    }

    public int nextEid() {
        return eidCnt++;
    }

    public io.nostalgiacore.entity.EntityManager getEntityManager() {
        return entityManager;
    }

    public io.nostalgiacore.command.CommandManager getConsole() {
        return console;
    }

    public io.nostalgiacore.command.BanManager getBanManager() {
        return banManager;
    }

    public io.nostalgiacore.command.ChatManager getChat() {
        return chat;
    }

    public io.nostalgiacore.command.TimeManager getTimeManager() {
        return timeManager;
    }

    public io.nostalgiacore.command.AchievementManager getAchievementManager() {
        return achievementManager;
    }

    /** Port of ServerAPI::$query; null when enable-query is off. */
    public io.nostalgiacore.network.query.QueryHandler getQueryHandler() {
        return query;
    }

    public void setQueryHandler(io.nostalgiacore.network.query.QueryHandler query) {
        this.query = query;
    }

    public boolean isConsoleThreads() {
        return consoleThreads;
    }

    /** Port of ServerAPI::setProperty(). */
    public void setProperty(String name, Object value) {
        setProperty(name, value, true);
    }

    /** Port of ServerAPI::setProperty($name, $value, $save). */
    public void setProperty(String name, Object value, boolean save) {
        if (value instanceof Boolean bool) {
            properties.set(name, bool);
        } else if (value instanceof Number number) {
            properties.set(name, number.intValue());
        } else {
            properties.set(name, String.valueOf(value));
        }
        if (save) {
            properties.save();
        }
        loadProperties();
    }

    /** Port of ServerAPI::loadProperties(): refreshes the cached server fields. */
    private void loadProperties() {
        this.maxClients = properties.getInt("max-players", 20);
        this.gamemode = properties.getInt("gamemode", 0);
        this.whitelist = properties.getBoolean("white-list", false);
        this.allowFlight = properties.getBoolean("allow-flight", true);
        this.description = properties.get("description", "Server made using NostalgiaCore");
        this.motd = properties.get("motd", "Welcome @player to this server!");
    }

    /** Port of PocketMinecraftServer::debugInfo(). */
    public Map<String, Object> debugInfo() {
        return debugInfo(false);
    }

    /** Port of PocketMinecraftServer::debugInfo($console). */
    public Map<String, Object> debugInfo(boolean toConsole) {
        Map<String, Object> info = new LinkedHashMap<>();
        double tps = Math.round(getTps() * 10000) / 10000.0;
        info.put("tps", tps);
        info.put("memory_usage", memoryUsage(false));
        info.put("memory_peak_usage", memoryUsage(true));
        info.put("entities", entityManager.getEntityList().size());
        info.put("players", clients.size());
        info.put("events", eventsID.size());
        info.put("handlers", handlers.size());
        info.put("actions", 0);
        info.put("garbage", 0);
        handle("server.debug", info);
        if (toConsole) {
            Console.info("TPS: " + info.get("tps") + ", Memory usage: " + info.get("memory_usage")
                    + " (Peak " + info.get("memory_peak_usage") + "), Entities: " + info.get("entities")
                    + ", Events: " + info.get("events") + ", Handlers: " + info.get("handlers")
                    + ", Actions: " + info.get("actions") + ", Garbage: " + info.get("garbage"));
        }
        return info;
    }

    private static String memoryUsage(boolean peak) {
        Runtime runtime = Runtime.getRuntime();
        long bytes = peak ? runtime.totalMemory() : runtime.totalMemory() - runtime.freeMemory();
        return Math.round(bytes / 1024.0 / 1024.0 * 100) / 100.0 + "MB";
    }

    /** Port of PocketMinecraftServer::close(). */
    public void close() {
        stop();
    }

    /** Port of the "difficulty" server property used by Entity::harm(). */
    public int getDifficulty() {
        return properties.getInt("difficulty", 1);
    }

    public long getTicks() {
        return ticks;
    }

    public double getTps() {
        double oldest = 0;
        double newest = 0;
        for (double t : tickMeasure) {
            if (t > 0 && (oldest == 0 || t < oldest)) {
                oldest = t;
            }
            if (t > newest) {
                newest = t;
            }
        }
        if (oldest == 0 || newest <= oldest) {
            return 20;
        }
        return (tickMeasure.length - 1) / (newest - oldest);
    }

    // -------------------------------------------------------------- main loop

    public void start() {
        Console.info("Starting server on " + serverIp + ":" + port);
        // Port of ServerAPI::init(): the RCON listener is created before the query listener.
        if (properties.getBoolean("enable-rcon", false)) {
            rcon = new io.nostalgiacore.network.RconServer(this,
                    properties.get("rcon.password", ""),
                    properties.getInt("rcon.port", port),
                    serverIp,
                    properties.getInt("rcon.threads", 1),
                    properties.getInt("rcon.clients-per-thread", 50));
        }
        if (properties.getBoolean("enable-query", true)) {
            query = new io.nostalgiacore.network.query.QueryHandler(this);
        }
        trigger("server.start", System.currentTimeMillis() / 1000.0);
        Console.info("Done! Type \"help\" for a list of commands.");
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "shutdown-hook"));

        // Repeating tasks mirroring the original server setup.
        schedule(300, () -> {
            if (getTps() < 12) {
                Console.warn("Can't keep up! Is the server overloaded? Running " + String.format("%.2f", getTps()) + " TPS");
            }
        }, true);
        schedule(260, () -> {
            for (Level level : levelManager.levels.values()) {
                level.checkTime(this);
            }
        }, true);
        schedule(50, this::measureLag, true);
        if (properties.getBoolean("auto-save", true)) {
            schedule(18000, () -> levelManager.saveAll(), true);
        }

        long start = System.nanoTime();
        while (!stop) {
            boolean idle = true;
            try {
                int count = 0;
                int limit = properties.getInt("abort-reading-after-N-packets", 100);
                RakNetPacket packet = networkInterface.readPacket();
                while (packet != null && !stop) {
                    idle = false;
                    try {
                        packetHandler(packet);
                    } catch (Throwable t) {
                        // A single malformed or hostile packet must never bring the server down.
                        Console.error("Error handling packet: " + t);
                    }
                    if (++count > limit) {
                        break;
                    }
                    packet = networkInterface.readPacket();
                }
                tick();
            } catch (Throwable t) {
                Console.error("Unhandled error in server loop: " + t);
            }
            if (idle) {
                try {
                    Thread.sleep(1);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        shutdown();
        Console.info("Server stopped after " + String.format("%.1f", (System.nanoTime() - start) / 1e9) + "s");
    }

    public void stop() {
        stop = true;
    }

    private void shutdown() {
        if (!shutdown.compareAndSet(false, true)) {
            return;
        }
        Console.info("Saving...");
        for (Player player : List.copyOf(clients.values())) {
            try {
                player.close("server stop");
            } catch (Throwable t) {
                Console.warn("Could not close player " + player.getUsername() + ": " + t.getMessage());
            }
        }
        try {
            boolean save = saveEnabled;
            saveEnabled = true;
            levelManager.saveAll();
            saveEnabled = save;
        } catch (Throwable t) {
            Console.warn("Save failed: " + t.getMessage());
        }
        pluginManager.close();
        console.close();
        if (rcon != null) {
            rcon.stop();
        }
        networkInterface.close();
    }

    private void measureLag() {
        if (clients.isEmpty()) {
            return;
        }
        for (Player player : clients.values()) {
            if (player.isSpawned()) {
                // Reserved for the Player::measureLag port (movement/rollback statistics).
            }
        }
    }

    public long schedule(int delayTicks, Runnable runnable, boolean repeat) {
        ScheduledTask task = new ScheduledTask(tickCounter + Math.max(1, delayTicks), delayTicks, runnable, repeat);
        synchronized (tasks) {
            tasks.add(task);
            return tasks.size();
        }
    }

    /**
     * Port of PocketMinecraftServer::tickerFunction(): the due actions are read into a
     * snapshot first (the original selects them from SQLite), so callbacks are free to
     * call schedule() without touching the list being iterated.
     */
    private int runTasks() {
        int ran = 0;
        List<ScheduledTask> snapshot;
        synchronized (tasks) {
            snapshot = new ArrayList<>(tasks);
        }
        for (ScheduledTask task : snapshot) {
            if (task.cancelled || task.finished || task.nextTick > tickCounter) {
                continue;
            }
            boolean ok = true;
            try {
                task.runnable.run();
                ran++;
            } catch (Throwable t) {
                Console.error("Scheduled task failed: " + t);
                // The original sets $return = false on a callback error, which deletes the action.
                ok = false;
            }
            if (ok && task.repeat) {
                task.nextTick = tickCounter + task.interval;
            } else {
                task.finished = true;
            }
        }
        synchronized (tasks) {
            tasks.removeIf(task -> task.cancelled || task.finished);
        }
        return ran;
    }

    public void tick() {
        double time = System.currentTimeMillis() / 1000.0;
        if (lastTick <= time - 0.05) {
            lastTick = time;
            tickMeasure[tickMeasureIndex] = time;
            tickMeasureIndex = (tickMeasureIndex + 1) % tickMeasure.length;
            ticks++;
            tickCounter++;

            for (Player client : List.copyOf(clients.values())) {
                try {
                    client.handlePacketQueues();
                } catch (Throwable t) {
                    Console.error("Player tick failed for " + client.getUsername() + ": " + t);
                }
            }
            for (Level level : List.copyOf(levelManager.levels.values())) {
                try {
                    level.onTick(this, time);
                } catch (Throwable t) {
                    Console.error("Level tick failed for " + level.getName() + ": " + t);
                }
            }
            runTasks();
        }
    }

    // ------------------------------------------------------------- networking

    public void send(RakNetPacket packet) {
        networkInterface.writePacket(packet);
    }

    public void packetHandler(RakNetPacket packet) {
        // Match the source address against connected clients first: spares two CRC32
        // computations and string allocations for every incoming datagram.
        Player player = null;
        String ip = packet.ip;
        int port = packet.port;
        for (Player candidate : clients.values()) {
            if (candidate.getPort() == port && candidate.getIp().equals(ip)) {
                player = candidate;
                break;
            }
        }
        if (player != null) {
            player.handleRakNetPacket(packet);
            return;
        }
        long cid = clientId(ip, port);
        switch (packet.pid()) {
            case RakNetInfo.UNCONNECTED_PING, RakNetInfo.UNCONNECTED_PING_OPEN_CONNECTIONS -> handlePing(packet, cid);
            case RakNetInfo.OPEN_CONNECTION_REQUEST_1 -> handleRequest1(packet);
            case RakNetInfo.OPEN_CONNECTION_REQUEST_2 -> handleRequest2(packet, cid);
            default -> {
            }
        }
    }

    private void handlePing(RakNetPacket packet, long cid) {
        String desc = description;
        if (!desc.endsWith(" ")) {
            desc += " ";
        }
        int offset = pingOffsets.getOrDefault(cid, 0) % desc.length();
        String txt = desc.substring(offset, Math.min(desc.length(), offset + 15));
        if (txt.length() < 15) {
            txt += desc.substring(0, 15 - txt.length());
        }
        RakNetPacket pong = new RakNetPacket(RakNetInfo.UNCONNECTED_PONG);
        pong.pingId = packet.pingId;
        pong.serverId = serverID;
        pong.serverType = serverType + name + " [" + clients.size() + "/" + maxClients + "] " + txt;
        pong.ip = packet.ip;
        pong.port = packet.port;
        send(pong);
        pingOffsets.put(cid, (offset + 1) % desc.length());
    }

    private void handleRequest1(RakNetPacket packet) {
        if (packet.structure != RakNetInfo.STRUCTURE) {
            Console.debug("Incorrect structure #" + packet.structure + " from " + packet.ip + ":" + packet.port);
            RakNetPacket reply = new RakNetPacket(RakNetInfo.INCOMPATIBLE_PROTOCOL_VERSION);
            reply.serverId = serverID;
            reply.ip = packet.ip;
            reply.port = packet.port;
            send(reply);
        } else {
            RakNetPacket reply = new RakNetPacket(RakNetInfo.OPEN_CONNECTION_REPLY_1);
            reply.serverId = serverID;
            reply.mtuSize = packet.buffer == null ? 0 : packet.buffer.length;
            reply.ip = packet.ip;
            reply.port = packet.port;
            send(reply);
        }
    }

    private void handleRequest2(RakNetPacket packet, long cid) {
        clients.put(cid, new Player(this, packet.clientId, packet.ip, packet.port, packet.mtuSize));
        RakNetPacket reply = new RakNetPacket(RakNetInfo.OPEN_CONNECTION_REPLY_2);
        reply.serverId = serverID;
        reply.mtuSize = packet.mtuSize;
        reply.ip = packet.ip;
        reply.port = packet.port;
        send(reply);
    }

    // --------------------------------------------------------------- commands

    public void broadcastChat(String message) {
        Packets.ChatPacket pk = new Packets.ChatPacket();
        pk.message = message;
        playerManager.broadcastPacketAll(pk);
        Console.info(message);
    }

    /** Port of the "/command" path of Player::handleDataPacket() -> ConsoleAPI::run(). */
    public void runCommand(Player player, String line) {
        console.run(line, player, null);
    }

    /** Port of the console input path (ConsoleAPI::run($line, "console")). */
    public void handleConsoleCommand(String line) {
        String output = console.run(line, "console", null);
        if (output != null && !output.isEmpty()) {
            for (String message : output.trim().split("\n", -1)) {
                Console.log("[CMD] " + message);
            }
        }
    }

    // ---------------------------------------------------------------- lists

    public boolean isOp(String name) {
        return banManager.isOp(name);
    }

    public boolean isWhitelisted(String name) {
        return banManager.inWhitelist(name);
    }

    public boolean isBanned(String name) {
        return banManager.isBanned(name);
    }

    public boolean isIPBanned(String ip) {
        return banManager.isIPBanned(ip);
    }
}
