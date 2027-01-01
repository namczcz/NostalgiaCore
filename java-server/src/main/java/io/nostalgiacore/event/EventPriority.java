package io.nostalgiacore.event;

/** Port of src/event/EventPriority.php. Lower values run last (LOWEST runs first). */
public final class EventPriority {
    public static final int LOWEST = 5;
    public static final int LOW = 4;
    public static final int NORMAL = 3;
    public static final int HIGH = 2;
    public static final int HIGHEST = 1;
    public static final int MONITOR = 0;

    private EventPriority() {
    }
}
