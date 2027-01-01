package io.nostalgiacore.event;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of src/event/EventHandler.php. */
public final class EventHandler {

    private EventHandler() {
    }

    /**
     * Calls every registered handler of the event's own class, from LOWEST to MONITOR priority.
     * A forced status stops the remaining priorities, exactly like the PHP original.
     */
    public static int callEvent(BaseEvent event) {
        java.util.TreeMap<Integer, LinkedHashMap<String, EventCallable>> priorities =
                BaseEvent.priorityListOrNull(event.getClass());
        if (priorities != null) {
            for (Map.Entry<Integer, LinkedHashMap<String, EventCallable>> entry : priorities.entrySet()) {
                LinkedHashMap<String, EventCallable> handlerList = entry.getValue();
                if (handlerList.isEmpty()) {
                    continue;
                }
                event.setPrioritySlot(entry.getKey());
                for (EventCallable handler : handlerList.values()) {
                    handler.call(event);
                }
                if (event.isForced()) {
                    if (event instanceof CancellableEvent && event.isCancelled()) {
                        return BaseEvent.DENY;
                    }
                    return BaseEvent.ALLOW;
                }
            }
        }

        if (event instanceof CancellableEvent && event.isCancelled()) {
            return BaseEvent.DENY;
        } else if (event.isAllowed()) {
            return BaseEvent.ALLOW;
        }
        return BaseEvent.NORMAL;
    }
}
