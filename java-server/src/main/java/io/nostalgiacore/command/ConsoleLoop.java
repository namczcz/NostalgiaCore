package io.nostalgiacore.command;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Port of {@code ConsoleLoop} from src/API/ConsoleAPI.php.
 *
 * <p>The original reads a line on its own thread, publishes it through {@code $line}
 * and then blocks until the server tick consumes it ({@code ConsoleAPI::handle()}
 * sets {@code $line = false} and notifies the thread). The same handshake is kept
 * here: {@code line} is null when there is no pending input.</p>
 */
public final class ConsoleLoop extends Thread {
    private String line;
    private volatile boolean stop;

    public ConsoleLoop() {
        super("console");
        setDaemon(true);
    }

    public void stopLoop() {
        stop = true;
        synchronized (this) {
            notifyAll();
        }
    }

    public boolean isStopped() {
        return stop;
    }

    /** Equivalent of reading {@code ConsoleLoop::$line} and resetting it to false. */
    public synchronized String take() {
        String pending = line;
        line = null;
        notifyAll();
        return pending;
    }

    @Override
    public void run() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            while (!stop) {
                String raw = reader.readLine();
                if (stop || raw == null) {
                    break;
                }
                synchronized (this) {
                    line = raw.trim();
                    notifyAll();
                    while (line != null && !stop) {
                        wait();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }
}
