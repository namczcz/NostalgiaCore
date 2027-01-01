package io.nostalgiacore.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port of src/utils/Config.php with CONFIG_PROPERTIES. Keys keep their file
 * order and comment lines survive save(), so the commented server.properties
 * shipped in java-server/ stays readable after the server writes values back.
 */
public class PropertiesConfig {
    private static final Pattern KEY_LINE = Pattern.compile("^([A-Za-z0-9._\\-]+)\\s*[=:]\\s*(.*)$");

    private final Path path;
    private final Map<String, String> values = new LinkedHashMap<>();
    /** Original file lines; key lines are rewritten in place on save. */
    private final List<String> layout = new ArrayList<>();

    public PropertiesConfig(Path path, Map<String, String> defaults) {
        this.path = path;
        boolean created = false;
        try {
            if (Files.exists(path)) {
                load(Files.readAllLines(path, StandardCharsets.UTF_8));
            } else {
                created = true;
            }
        } catch (IOException ignored) {
        }

        for (Map.Entry<String, String> e : defaults.entrySet()) {
            values.putIfAbsent(e.getKey(), e.getValue());
        }
        if (created) {
            save();
        }
    }

    private void load(List<String> lines) {
        for (String line : lines) {
            layout.add(line);
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
                continue;
            }
            Matcher m = KEY_LINE.matcher(trimmed);
            if (m.matches()) {
                values.put(m.group(1), m.group(2).trim());
            }
        }
    }

    public String get(String key, String def) {
        String v = values.get(key);
        return v == null ? def : v;
    }

    public String get(String key) {
        return get(key, "");
    }

    public boolean getBoolean(String key, boolean def) {
        String raw = values.get(key);
        if (raw == null) {
            return def;
        }
        return switch (raw.trim().toLowerCase()) {
            case "on", "true", "yes", "1" -> true;
            case "off", "false", "no", "0" -> false;
            default -> def;
        };
    }

    public int getInt(String key, int def) {
        try {
            return Integer.parseInt(get(key, Integer.toString(def)).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public void set(String key, String value) {
        values.put(key, value);
    }

    public void set(String key, int value) {
        set(key, Integer.toString(value));
    }

    public void set(String key, boolean value) {
        set(key, value ? "on" : "off");
    }

    public Map<String, String> getAll() {
        return new LinkedHashMap<>(values);
    }

    public void save() {
        try {
            List<String> out = new ArrayList<>();
            java.util.Set<String> written = new java.util.HashSet<>();
            if (layout.isEmpty()) {
                out.add("#Properties Config file");
                out.add("#" + DateTimeFormatter.ofPattern("EEE MMM d HH:mm:ss z yyyy", Locale.ROOT)
                        .format(ZonedDateTime.now()));
            }
            for (String line : layout) {
                Matcher m = KEY_LINE.matcher(line.trim());
                if (!m.matches()) {
                    out.add(line);
                    continue;
                }
                String key = m.group(1);
                if (!values.containsKey(key) || !written.add(key)) {
                    continue;
                }
                out.add(key + "=" + values.get(key));
            }
            for (Map.Entry<String, String> e : values.entrySet()) {
                if (written.add(e.getKey())) {
                    out.add(e.getKey() + "=" + e.getValue());
                }
            }

            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(path, out, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public Path getPath() {
        return path;
    }
}
