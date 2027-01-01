package io.nostalgiacore;

import io.nostalgiacore.util.Console;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Entry point of the Java port. Equivalent to start.php -> ServerAPI::run()
 * -> PocketMinecraftServer::start().
 */
public final class Bootstrap {

    private Bootstrap() {
    }

    public static void main(String[] args) {
        Path dataPath = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        Path propertiesFile = null;
        boolean console = true;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--data-path" -> {
                    if (i + 1 < args.length) {
                        dataPath = Paths.get(args[++i]).toAbsolutePath();
                    }
                }
                case "--properties" -> {
                    if (i + 1 < args.length) {
                        propertiesFile = Paths.get(args[++i]).toAbsolutePath();
                    }
                }
                case "--no-console" -> console = false;
                default -> {
                }
            }
        }

        try {
            // The console reader thread is ConsoleAPI's ConsoleLoop (see CommandManager::init()).
            Server server = new Server(dataPath, !console, propertiesFile);
            server.start();
        } catch (Throwable t) {
            Console.error("Could not start the server: " + t.getMessage());
            t.printStackTrace();
            System.exit(1);
        }
    }
}
