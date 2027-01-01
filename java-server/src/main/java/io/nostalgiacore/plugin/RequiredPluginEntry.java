package io.nostalgiacore.plugin;

/** Port of RequiredPluginEntry from src/API/PluginAPI.php. A null version means "any". */
public class RequiredPluginEntry {

    public final String pluginName;
    public final String version;

    public RequiredPluginEntry(String name) {
        this(name, null);
    }

    public RequiredPluginEntry(String name, String version) {
        this.pluginName = name;
        this.version = version;
    }
}
