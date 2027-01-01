package io.nostalgiacore.event.server;

import io.nostalgiacore.event.BaseEvent;
import io.nostalgiacore.event.CancellableEvent;
import io.nostalgiacore.event.EventCallable;
import io.nostalgiacore.event.ServerEvent;
import io.nostalgiacore.network.raknet.RakNetPacket;

import java.util.LinkedHashMap;
import java.util.TreeMap;

/** Port of src/event/server/PacketReceiveEvent.php. */
public class PacketReceiveEvent extends ServerEvent implements CancellableEvent {

    private final RakNetPacket packet;

    public PacketReceiveEvent(RakNetPacket packet) {
        this.packet = packet;
    }

    public RakNetPacket getPacket() {
        return packet;
    }

    public static boolean register(Object handler, String method, int priority) {
        return BaseEvent.register(PacketReceiveEvent.class, handler, method, priority);
    }

    public static boolean register(String identifier, EventCallable handler, int priority) {
        return BaseEvent.register(PacketReceiveEvent.class, identifier, handler, priority);
    }

    public static boolean unregister(Object handler, String method, int priority) {
        return BaseEvent.unregister(PacketReceiveEvent.class, handler, method, priority);
    }

    public static boolean unregister(String identifier, int priority) {
        return BaseEvent.unregister(PacketReceiveEvent.class, identifier, priority);
    }

    public static LinkedHashMap<String, EventCallable> getHandlerList() {
        return BaseEvent.getHandlerList(PacketReceiveEvent.class);
    }

    public static TreeMap<Integer, LinkedHashMap<String, EventCallable>> getPriorityList() {
        return BaseEvent.getPriorityList(PacketReceiveEvent.class);
    }

    public static void unregisterAll() {
        BaseEvent.unregisterAll(PacketReceiveEvent.class);
    }
}
