package io.nostalgiacore.plugin;

import io.nostalgiacore.Server;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.util.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port of src/API/PluginAPI.php.
 *
 * PHP loads plugins by including their source; the Java port cannot evaluate PHP, so the same
 * metadata (the leading comment block with {@code key=value} lines) is parsed and the declared
 * {@code class} is resolved from the plugin class loader (the plugins directory plus every jar
 * in it). {@code .pmf} plugins are reported as unsupported instead of being evaluated.
 */
public class PluginManager {

    public static final String CURRENT_API_VERSION = "12.1";

    private static final Pattern INFO_LINE = Pattern.compile("([a-zA-Z0-9\\-_]*)=([^\\r\\n]*)");

    private final Server server;
    private final Map<String, PluginEntry> plugins = new LinkedHashMap<>();
    private final java.util.Set<String> loadedClasses = new java.util.HashSet<>();
    private final byte[] randomNonce = new byte[20]; // sha1 length, PHP hashes 20 raw bytes
    private URLClassLoader loader;

    public static final class PluginEntry {
        public final Plugin plugin;
        public final Map<String, Object> info;

        PluginEntry(Plugin plugin, Map<String, Object> info) {
            this.plugin = plugin;
            this.info = info;
        }
    }

    public PluginManager(Server server) {
        this.server = server;
        new SecureRandom().nextBytes(randomNonce);
    }

    /** Port of PluginAPI::init(). */
    public void init() {
        io.nostalgiacore.command.CommandManager console = server.getConsole();
        console.register("plugins", "", this::commandHandler);
        console.register("version", "", this::commandHandler);
        console.cmdWhitelist("version");
        if (server.getExtraProperties().getBoolean("query-plugins", false)) {
            console.cmdWhitelist("plugins");
        }
        console.alias("pl", "plugins");
        console.alias("ver", "version");
        console.alias("about", "version");

        server.event("server.start", (data, event) -> {
            initAll();
            return null;
        });
        loadAll();
    }

    /** Port of PluginAPI::commandHandler(). */
    public String commandHandler(String cmd, List<String> params, Object issuer, Object alias) {
        String output = "";
        switch (cmd) {
            case "plugins": {
                output = "Plugins (" + plugins.size() + "): ";
                for (Map<String, Object> plugin : getList()) {
                    output += plugin.get("name") + " v" + plugin.get("version") + ", ";
                }
                output = "Plugins (0): ".equals(output) ? "No plugins installed.\n"
                        : output.substring(0, output.length() - 2) + "\n";
                break;
            }
            case "version":
                output = "This server is running NostalgiaCore version " + Server.MAJOR_VERSION
                        + "\nCODENAME: 「 " + Server.CODENAME + " 」\n(Implementing API version #"
                        + CURRENT_API_VERSION + " for Minecraft: PE " + Server.CURRENT_MINECRAFT_VERSION + ")\n";
                break;
            default:
                break;
        }
        return output;
    }

    public Path pluginsPath() {
        Path path = server.getDataPath().resolve("plugins");
        try {
            Files.createDirectories(path);
        } catch (IOException e) {
            Console.error("Could not create plugins directory: " + e.getMessage());
        }
        return path;
    }

    public Map<String, PluginEntry> getAll() {
        return plugins;
    }

    public List<Map<String, Object>> getList() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (PluginEntry entry : plugins.values()) {
            list.add(entry.info);
        }
        return list;
    }

    public PluginEntry get(Plugin plugin) {
        for (PluginEntry entry : plugins.values()) {
            if (entry.plugin == plugin) {
                return entry;
            }
        }
        return null;
    }

    public PluginEntry get(String identifier) {
        return plugins.get(identifier);
    }

    // ------------------------------------------------------------- class loader

    private URLClassLoader buildLoader() {
        List<URL> urls = new ArrayList<>();
        Path dir = pluginsPath();
        try {
            urls.add(dir.toUri().toURL());
        } catch (IOException ignored) {
        }
        try (var stream = Files.list(dir)) {
            stream.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .sorted()
                    .forEach(p -> {
                        try {
                            urls.add(p.toUri().toURL());
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
        return new URLClassLoader(urls.toArray(new URL[0]), PluginManager.class.getClassLoader());
    }

    private Class<?> classForName(String name) {
        if (loader == null) {
            loader = buildLoader();
        }
        try {
            return Class.forName(name, true, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    // --------------------------------------------------------------- loading

    /** Port of PluginAPI::loadAll(). */
    private void loadAll() {
        Path dir = pluginsPath();
        List<Path> files = new ArrayList<>();
        try (var stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile).forEach(files::add);
        } catch (IOException e) {
            Console.error("Could not read plugins directory: " + e.getMessage());
            return;
        }
        files.sort(Comparator.comparing(p -> p.getFileName().toString()));
        loader = buildLoader();
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (name.startsWith(".")) {
                continue;
            }
            String ext = name.length() > 3 ? name.substring(name.length() - 3).toLowerCase(Locale.ROOT) : "";
            String ext2 = name.length() > 4 ? name.substring(name.length() - 4).toLowerCase(Locale.ROOT) : "";
            if (ext.equals("php") || ext.equals("pmf")) {
                load(file);
            }
            if (ext2.equals("jar")) {
                loadJar(file);
            }
        }
    }

    /** Port of PluginAPI::load() for the header-metadata plugins. */
    public boolean load(Path file) {
        String baseName = file.getFileName().toString();
        if (!Files.isRegularFile(file)) {
            Console.error(baseName + " is not a file");
            return false;
        }
        if (baseName.toLowerCase(Locale.ROOT).endsWith("pmf")) {
            Console.error("PMF plugins are not supported by the Java port (" + baseName + ")");
            return false;
        }

        String content;
        try {
            content = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            Console.error("Failed parsing of " + baseName);
            return false;
        }
        int end = content.indexOf("*/");
        if (end < 0) {
            Console.error("Failed parsing of " + baseName);
            return false;
        }
        String header = content.substring(0, end);
        Matcher matcher = INFO_LINE.matcher(header);
        Map<String, Object> info = new LinkedHashMap<>();
        boolean found = false;
        while (matcher.find()) {
            found = true;
            String key = matcher.group(1);
            String value = matcher.group(2);
            switch (value.toLowerCase(Locale.ROOT)) {
                case "on", "true", "yes" -> info.put(key, Boolean.TRUE);
                case "off", "false", "no" -> info.put(key, Boolean.FALSE);
                default -> info.put(key, value);
            }
        }
        if (!found) { // false or 0 matches
            Console.error("Failed parsing of " + baseName);
            return false;
        }
        info.put("code", content.substring(end + 2));
        String rawClass = String.valueOf(info.getOrDefault("class", "")).trim();
        // PHP lowercases the class name because class names are case-insensitive; Java class
        // lookup is case-sensitive, so the original spelling is kept for Class.forName().
        info.put("class", rawClass.toLowerCase(Locale.ROOT));

        if (!info.containsKey("name") || !info.containsKey("version") || !info.containsKey("class")
                || !info.containsKey("author")) {
            Console.error("Failed parsing of " + baseName);
            return false;
        }
        Console.info("Loading plugin \"" + info.get("name") + "\" " + info.get("version") + " by " + info.get("author"));

        PluginEntry loaded;
        if (!rawClass.equalsIgnoreCase("none")) {
            if (!loadedClasses.add(rawClass)) { // PHP: class_exists() before including the source
                Console.error("Failed loading plugin: class already exists");
                return false;
            }
            loaded = instantiate(rawClass, info);
            if (loaded == null) {
                Console.error("Failed loading " + info.get("name") + ": evaluation error");
                return false;
            }
        } else {
            loaded = new PluginEntry(new DummyPlugin(server, false), info);
        }

        String apiVersion = String.valueOf(info.getOrDefault("apiversion", ""));
        List<String> accepted = new ArrayList<>();
        for (String part : apiVersion.split(",", -1)) {
            accepted.add(String.valueOf(parseFloat(part)));
        }
        if (!accepted.contains(CURRENT_API_VERSION)) {
            Console.warn("Plugin \"" + info.get("name") + "\" may not be compatible with the API ("
                    + apiVersion + " != " + CURRENT_API_VERSION + ")! It can crash or corrupt the server!");
        }
        plugins.put(getIdentifier(String.valueOf(info.get("name")), String.valueOf(info.get("author"))), loaded);
        return true;
    }

    private static float parseFloat(String value) {
        try {
            return Float.parseFloat(value.trim());
        } catch (NumberFormatException e) {
            return 0f;
        }
    }

    private PluginEntry instantiate(String className, Map<String, Object> info) {
        Class<?> type = classForName(className);
        if (type == null) {
            return null;
        }
        try {
            Object object = construct(type);
            if (!(object instanceof Plugin plugin)) {
                Console.error("Plugin \"" + info.get("name") + "\" doesn't use the Plugin Interface");
                if (object instanceof AutoCloseable closeable) {
                    try {
                        closeable.close();
                    } catch (Exception ignored) {
                    }
                }
                return null;
            }
            return new PluginEntry(plugin, info);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Console.error("Failed loading " + info.get("name") + ": " + e.getMessage());
            return null;
        }
    }

    /** Mirrors {@code new $class($api, false)}; Java plugins may also take (Server) or (). */
    private Object construct(Class<?> type) throws ReflectiveOperationException {
        try {
            return type.getConstructor(Server.class, boolean.class).newInstance(server, false);
        } catch (NoSuchMethodException ignored) {
        }
        try {
            return type.getConstructor(Server.class).newInstance(server);
        } catch (NoSuchMethodException ignored) {
        }
        return type.getConstructor().newInstance();
    }

    /** Port of the PHAR branch of PluginAPI::loadAll(), applied to jars. */
    private void loadJar(Path file) {
        String jarPath = file.toString();
        Map<String, Object> pluginInfo = null;
        try (JarFile jar = new JarFile(file.toFile())) {
            Enumeration<java.util.jar.JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                java.util.jar.JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.substring(name.lastIndexOf('/') + 1).equals("plugin.cfg")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        pluginInfo = PharUtils.readMainConfig(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                    }
                    break;
                }
            }
        } catch (IOException e) {
            Console.error("Could not read plugin jar " + file.getFileName() + ": " + e.getMessage());
            return;
        }
        if (pluginInfo == null) {
            return;
        }
        Console.info("Loading PHAR plugin \"" + pluginInfo.get("name") + "\" " + pluginInfo.get("version")
                + " by " + pluginInfo.get("author"));

        Object api = pluginInfo.get("api");
        List<?> apiList = api instanceof List<?> list ? list : List.of();
        if (!apiList.contains(CURRENT_API_VERSION)) {
            Console.warn("API is not the same as Core, might cause bugs(" + String.join(",", stringify(apiList))
                    + " != " + CURRENT_API_VERSION + ")");
        }

        String classLoaderClass = String.valueOf(pluginInfo.get("CLClass"));
        if (!classLoaderClass.isEmpty()) {
            Class<?> loaderType = classForName(classLoaderClass);
            if (loaderType != null) {
                try {
                    Object classLoader = loaderType.getConstructor().newInstance();
                    if (classLoader instanceof IClassLoader custom) {
                        custom.loadAll(jarPath);
                    }
                } catch (ReflectiveOperationException e) {
                    Console.error("Could not initialise class loader " + classLoaderClass + ": " + e.getMessage());
                }
            }
        }

        String mainClass = PharUtils.getNameSpaceClass(String.valueOf(pluginInfo.get("mainFile")));
        if (!loadedClasses.add(mainClass)) {
            Console.error("Failed loading plugin: class already exists");
            return;
        }
        PluginEntry entry = instantiate(mainClass, pluginInfo);
        if (entry == null) {
            return;
        }
        plugins.put(getIdentifier(String.valueOf(pluginInfo.get("name")), String.valueOf(pluginInfo.get("author"))), entry);
    }

    private static List<String> stringify(List<?> list) {
        List<String> out = new ArrayList<>();
        for (Object o : list) {
            out.add(String.valueOf(o));
        }
        return out;
    }

    /** Port of PluginAPI::getIdentifier(): sha1(name) ^ sha1(author) ^ sha1(nonce), as hex. */
    public String getIdentifier(String name, String author) {
        byte[] a = sha1(name.trim().toLowerCase(Locale.ROOT));
        byte[] b = sha1(author.trim().toLowerCase(Locale.ROOT));
        StringBuilder sb = new StringBuilder(40);
        for (int i = 0; i < a.length; i++) {
            int value = (a[i] ^ b[i] ^ randomNonce[i]) & 0xFF;
            sb.append(Character.forDigit((value >> 4) & 0xF, 16)).append(Character.forDigit(value & 0xF, 16));
        }
        return sb.toString();
    }

    private static byte[] sha1(String value) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // -------------------------------------------------------------- lifecycle

    /** Port of PluginAPI::initAll(). */
    public void initAll() {
        Console.info("Starting plugins...");
        List<String> names = new ArrayList<>();
        List<String> versions = new ArrayList<>();
        for (PluginEntry entry : plugins.values()) {
            names.add(String.valueOf(entry.info.get("name")));
            versions.add(String.valueOf(entry.info.get("version")));
        }
        for (PluginEntry entry : plugins.values()) {
            if (entry.plugin instanceof OtherPluginRequirement requirement) {
                for (RequiredPluginEntry required : requirement.getRequiredPlugins()) {
                    if (names.contains(required.pluginName)) {
                        if (required.version != null && !versions.contains(required.version)) {
                            Console.warn("Plugin \"" + required.pluginName + "\" needed by \""
                                    + entry.info.get("name") + "\" is incorrect version.");
                        }
                    } else {
                        Console.error("Plugin \"" + required.pluginName + "\" needed by \""
                                + entry.info.get("name") + "\" is not found.");
                        server.stop();
                    }
                }
            }
            entry.plugin.init();
        }
    }

    /** Port of PluginAPI::__destruct(). */
    public void close() {
        for (PluginEntry entry : plugins.values()) {
            try {
                entry.plugin.close();
            } catch (Throwable t) {
                Console.warn("Could not close plugin \"" + entry.info.get("name") + "\": " + t.getMessage());
            }
        }
        plugins.clear();
    }

    /** Port of PluginAPI::configPath(). */
    public Path configPath(Plugin plugin) {
        PluginEntry entry = get(plugin);
        if (entry == null) {
            return null;
        }
        Path path = pluginsPath().resolve(String.valueOf(entry.info.get("name")));
        entry.info.put("path", path.toString());
        try {
            Files.createDirectories(path);
        } catch (IOException e) {
            Console.error("Could not create plugin config directory: " + e.getMessage());
        }
        return path;
    }

    /** Port of PluginAPI::createConfig(). */
    public Path createConfig(Plugin plugin, Map<String, Object> defaults) {
        PluginEntry entry = get(plugin);
        if (entry == null) {
            return null;
        }
        Path path = configPath(plugin);
        Path file = path.resolve("config.yml");
        Map<String, Object> data = new LinkedHashMap<>();
        if (Files.exists(file)) {
            try {
                Object parsed = Yaml.parse(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed instanceof Map<?, ?> map) {
                    for (Map.Entry<?, ?> e : map.entrySet()) {
                        data.put(String.valueOf(e.getKey()), e.getValue());
                    }
                }
            } catch (IOException ignored) {
            }
        }
        fillDefaults(defaults, data);
        try {
            Files.writeString(file, Yaml.dump(data), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Console.error("Could not save plugin config: " + e.getMessage());
        }
        return path;
    }

    /** Port of PluginAPI::fillDefaults(). */
    @SuppressWarnings("unchecked")
    private void fillDefaults(Map<String, Object> defaults, Map<String, Object> yaml) {
        for (Map.Entry<String, Object> entry : defaults.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> map) {
                Object current = yaml.get(entry.getKey());
                if (!(current instanceof Map<?, ?>)) {
                    current = new LinkedHashMap<String, Object>();
                    yaml.put(entry.getKey(), current);
                }
                fillDefaults((Map<String, Object>) map, (Map<String, Object>) current);
            } else if (!yaml.containsKey(entry.getKey())) {
                yaml.put(entry.getKey(), value);
            }
        }
    }
}
