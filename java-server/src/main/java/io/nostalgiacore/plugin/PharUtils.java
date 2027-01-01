package io.nostalgiacore.plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/plugin/phar/PharUtils.php (used for the jar equivalent of PHAR plugins). */
public final class PharUtils {

    private PharUtils() {
    }

    public static Map<String, Object> readMainConfig(String content) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String line : content.split("\n", -1)) {
            int pos = line.indexOf('=');
            if (pos < 0) {
                continue;
            }
            values.put(line.substring(0, pos), line.substring(pos + 1));
        }
        Map<String, Object> pluginData = new LinkedHashMap<>();
        pluginData.put("name", values.getOrDefault("name", "").trim());
        pluginData.put("description", values.getOrDefault("description", "").trim());
        pluginData.put("version", values.getOrDefault("version", "").trim());
        pluginData.put("author", values.getOrDefault("author", "").trim());
        pluginData.put("mainFile", values.getOrDefault("mainFile", "").trim());
        List<String> api = new ArrayList<>();
        for (String part : values.getOrDefault("api", "").trim().split(",", -1)) {
            api.add(part.trim());
        }
        pluginData.put("api", api);
        pluginData.put("classLoader", values.getOrDefault("classLoader", "").trim());
        pluginData.put("CLClass", getNameSpaceClass((String) pluginData.get("classLoader")));
        return pluginData;
    }

    /** PHP strips the last four characters (".php"); the jar/Java equivalent strips ".java". */
    public static String getNameSpaceClass(String content) {
        String replaced = content.replace("/", "\\");
        return replaced.isEmpty() ? "" : replaced.substring(0, Math.max(0, replaced.length() - 4)).trim();
    }
}
