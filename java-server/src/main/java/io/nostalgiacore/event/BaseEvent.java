package io.nostalgiacore.event;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Port of src/BaseEvent.php.
 *
 * PHP declares {@code static $handlers} and {@code static $handlerPriority} on every event class,
 * so each event type has its own handler lists. Java cannot inherit static state, therefore the
 * lists are stored here keyed by the concrete event class; the register/unregister helpers of
 * every event class delegate with their own class. Registering a listener for a parent class
 * therefore does not affect subclasses (same as PHP).
 */
public abstract class BaseEvent {

    public static final int ALLOW = 0;
    public static final int DENY = 1;
    public static final int NORMAL = 2;
    public static final long FORCE = 0x80000000L;

    private static final Map<Class<?>, LinkedHashMap<String, EventCallable>> HANDLERS = new HashMap<>();
    private static final Map<Class<?>, TreeMap<Integer, LinkedHashMap<String, EventCallable>>> PRIORITIES = new HashMap<>();

    private String eventName = null;
    private long status = BaseEvent.NORMAL;
    private int prioritySlot;

    private static LinkedHashMap<String, EventCallable> handlers(Class<?> type) {
        return HANDLERS.computeIfAbsent(type, t -> new LinkedHashMap<>());
    }

    /** Priority key => handler list, ordered from LOWEST (5) to MONITOR (0); PHP uses krsort(). */
    public static TreeMap<Integer, LinkedHashMap<String, EventCallable>> getPriorityList(Class<?> type) {
        return PRIORITIES.computeIfAbsent(type, t -> new TreeMap<>(java.util.Collections.reverseOrder()));
    }

    /** Same as {@link #getPriorityList} but returns null instead of registering an empty event class. */
    static TreeMap<Integer, LinkedHashMap<String, EventCallable>> priorityListOrNull(Class<?> type) {
        return PRIORITIES.get(type);
    }

    /** True when at least one handler is registered for this event class (fast path for hot events). */
    public static boolean hasHandlers(Class<?> type) {
        TreeMap<Integer, LinkedHashMap<String, EventCallable>> priorities = PRIORITIES.get(type);
        if (priorities == null) {
            return false;
        }
        for (LinkedHashMap<String, EventCallable> list : priorities.values()) {
            if (!list.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static LinkedHashMap<String, EventCallable> getHandlerList(Class<?> type) {
        return handlers(type);
    }

    public static void unregisterAll(Class<?> type) {
        handlers(type).clear();
        getPriorityList(type).clear();
    }

    /** Port of Utils::getCallableIdentifier() for [$object, "method"] callables. */
    public static String getCallableIdentifier(Object target, String method) {
        return sha1(target.getClass().getName().toLowerCase() + "::" + method.toLowerCase());
    }

    /** Port of Utils::getCallableIdentifier() for plain function name callables. */
    public static String getCallableIdentifier(String callableName) {
        return sha1(callableName.toLowerCase());
    }

    private static String sha1(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 not available", e);
        }
    }

    /** Port of BaseEvent::register() for an already built callable and identifier. */
    public static boolean register(Class<?> type, String identifier, EventCallable handler, int priority) {
        if (priority < EventPriority.MONITOR || priority > EventPriority.LOWEST) {
            return false;
        }
        LinkedHashMap<String, EventCallable> handlers = handlers(type);
        if (handlers.containsKey(identifier)) { // already registered
            return false;
        }
        handlers.put(identifier, handler);
        getPriorityList(type).computeIfAbsent(priority, p -> new LinkedHashMap<>()).put(identifier, handler);
        return true;
    }

    /** Port of BaseEvent::register() for [$object, "method"] handlers. */
    public static boolean register(Class<?> type, Object target, String method, int priority) {
        return register(type, getCallableIdentifier(target, method), reflective(target, method), priority);
    }

    /** Port of BaseEvent::unregister(): priority 0..5 for handler arrays. */
    public static boolean unregister(Class<?> type, String identifier, int priority) {
        LinkedHashMap<String, EventCallable> handlers = handlers(type);
        if (!handlers.containsKey(identifier)) {
            return false;
        }
        TreeMap<Integer, LinkedHashMap<String, EventCallable>> priorities = getPriorityList(type);
        LinkedHashMap<String, EventCallable> slot = priorities.get(priority);
        if (slot != null && slot.containsKey(identifier)) {
            slot.remove(identifier);
        } else {
            for (int p = EventPriority.MONITOR; p <= EventPriority.LOWEST; ++p) {
                LinkedHashMap<String, EventCallable> list = priorities.get(p);
                if (list != null) {
                    list.remove(identifier);
                    if (list.isEmpty()) {
                        priorities.remove(p);
                    }
                }
            }
        }
        handlers.remove(identifier);
        return true;
    }

    public static boolean unregister(Class<?> type, Object target, String method, int priority) {
        return unregister(type, getCallableIdentifier(target, method), priority);
    }

    /** Builds a callable invoking {@code target.method(event)} by reflection, like PHP callables. */
    public static EventCallable reflective(Object target, String method) {
        return new MethodCallable(target, method);
    }

    private static final class MethodCallable implements EventCallable {
        private final Object target;
        private final String methodName;
        private final Map<Class<?>, Method> cache = new HashMap<>();

        MethodCallable(Object target, String methodName) {
            this.target = target;
            this.methodName = methodName;
        }

        @Override
        public void call(BaseEvent event) {
            Method method = cache.computeIfAbsent(event.getClass(), type -> {
                for (Method candidate : target.getClass().getMethods()) {
                    if (candidate.getName().equals(methodName) && candidate.getParameterCount() == 1
                            && candidate.getParameterTypes()[0].isAssignableFrom(type)) {
                        return candidate;
                    }
                }
                throw new IllegalStateException("Handler " + target.getClass().getName() + "::" + methodName
                        + " is not callable for " + type.getName());
            });
            try {
                method.invoke(target, event);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new RuntimeException(cause);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /**
     * Port of BaseEvent::getEventName(). The PHP ternary is inverted (it returns the class name
     * only when $eventName is set); kept as-is so translated plugins observe the same value.
     */
    public final String getEventName() {
        return eventName != null ? getClass().getName() : eventName;
    }

    public final int getPrioritySlot() {
        return prioritySlot;
    }

    public final void setPrioritySlot(int slot) {
        this.prioritySlot = slot;
    }

    public boolean isAllowed() {
        return (status & 0x7FFFFFFFL) == BaseEvent.ALLOW;
    }

    public void setAllowed(boolean forceAllow) {
        this.status = BaseEvent.ALLOW | (forceAllow ? BaseEvent.FORCE : 0);
    }

    public boolean isCancelled() {
        return (status & 0x7FFFFFFFL) == BaseEvent.DENY;
    }

    public boolean setCancelled(boolean forceCancel) {
        if (this instanceof CancellableEvent) {
            this.status = BaseEvent.DENY | (forceCancel ? BaseEvent.FORCE : 0);
        }
        return false;
    }

    public boolean isNormal() {
        return status == BaseEvent.NORMAL;
    }

    public void setNormal() {
        this.status = BaseEvent.NORMAL;
    }

    public boolean isForced() {
        return (status & BaseEvent.FORCE) > 0;
    }

    /** Convenience for internal callers; PHP has no equivalent getter. */
    public long getStatus() {
        return status;
    }

    /** Registers all event classes used so far; used by tests and by ServerAPI::load() emulation. */
    public static void resetAllRegisteredEvents() {
        for (Class<?> type : new ArrayList<>(HANDLERS.keySet())) {
            unregisterAll(type);
        }
        for (Class<?> type : new ArrayList<>(PRIORITIES.keySet())) {
            unregisterAll(type);
        }
    }
}
