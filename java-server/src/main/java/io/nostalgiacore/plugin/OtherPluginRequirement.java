package io.nostalgiacore.plugin;

import java.util.List;

/** Port of src/plugin/OtherPluginRequirement.php. */
public interface OtherPluginRequirement {

    List<RequiredPluginEntry> getRequiredPlugins();
}
