package io.nostalgiacore.plugin;

import io.nostalgiacore.Server;

/**
 * Port of src/plugin/Plugin.php. PHP plugins receive the API object in their constructor;
 * this port passes the {@link Server}. A plugin class must provide either (Server, boolean),
 * (Server) or a no-argument constructor.
 */
public interface Plugin {

    void init();

    default void close() {
    }
}
