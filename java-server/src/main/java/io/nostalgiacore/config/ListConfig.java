package io.nostalgiacore.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/utils/Config.php with CONFIG_LIST (one key per line). */
public class ListConfig {
    private final Path path;
    private final Map<String, Boolean> config = new LinkedHashMap<>();

    public ListConfig(Path path) {
        this.path = path;
        load();
    }

    private void load() {
        if (!Files.exists(path)) {
            save();
            return;
        }
        try {
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String value = line.trim();
                if (value.isEmpty()) {
                    continue;
                }
                config.put(value, true);
            }
        } catch (IOException ignored) {
        }
    }

    public boolean exists(String key) {
        return config.containsKey(key);
    }

    /** Port of Config::exists($k, true): case insensitive lookup. */
    public boolean exists(String key, boolean lowercase) {
        if (!lowercase) {
            return exists(key);
        }
        String target = key.toLowerCase();
        for (String candidate : config.keySet()) {
            if (candidate.toLowerCase().equals(target)) {
                return true;
            }
        }
        return false;
    }

    public void set(String key) {
        config.put(key, true);
    }

    public void remove(String key) {
        config.remove(key);
    }

    public List<String> getAll(boolean keys) {
        return new ArrayList<>(config.keySet());
    }

    public void save() {
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, String.join("\r\n", config.keySet()), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
