package io.nostalgiacore.util;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Minimal replacement for console()/logg() from src/functions.php. */
public final class Console {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final boolean ANSI = false;

    private Console() {
    }

    public static synchronized void log(String message) {
        System.out.println(TextFormat.disableAnsi(TextFormat.clean("[" + LocalTime.now().format(TIME) + "] " + message)));
    }

    public static void info(String message) {
        log("[INFO] " + message);
    }

    public static void warn(String message) {
        log("[WARNING] " + message);
    }

    public static void error(String message) {
        log("[ERROR] " + message);
    }

    public static void debug(String message) {
        log("[DEBUG] " + message);
    }

    public static void internal(String message) {
        log("[INTERNAL] " + message);
    }
}
