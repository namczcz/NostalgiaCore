package io.nostalgiacore.plugin;

/** Port of src/plugin/phar/IClassLoader.php; used by jar (phar equivalent) plugins. */
public interface IClassLoader {

    void loadAll(String jarPath);
}
