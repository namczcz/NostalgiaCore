package io.nostalgiacore.plugin;

import io.nostalgiacore.Server;

/** Port of src/plugin/DummyPlugin.php: used when a plugin declares {@code class=none}. */
public class DummyPlugin implements Plugin {

    public DummyPlugin(Server server, boolean standalone) {
    }

    @Override
    public void init() {
    }

    @Override
    public void close() {
    }
}
