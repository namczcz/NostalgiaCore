package io.nostalgiacore.event.server;

import io.nostalgiacore.event.BaseEvent;
import io.nostalgiacore.event.CancellableEvent;
import io.nostalgiacore.event.EventCallable;
import io.nostalgiacore.event.ServerEvent;
import io.nostalgiacore.network.raknet.RakNetPacket;

import java.util.LinkedHashMap;
import java.util.TreeMap;

/** Port of src/event/server/PacketSendEvent.php. */
public class PacketSendEvent extends ServerEvent implements CancellableEvent {

    private final RakNetPacket packet;

    public PacketSendEvent(RakNetPacket packet) {
        this.packet = packet;
    }

    public RakNetPacket getPacket() {
        return packet;
    }

    public static boolean register(Object handler, String method, int priority) {
        return BaseEvent.register(PacketSendEvent.class, handler, method, priority);
    }

    public static boolean register(String identifier, EventCallable handler, int priority) {
        return BaseEvent.register(PacketSendEvent.class, identifier, handler, priority);
    }

    public static boolean unregister(Object handler, String method, int priority) {
        return BaseEvent.unregister(PacketSendEvent.class, handler, method, priority);
    }

    public static boolean unregister(String identifier, int priority) {
        return BaseEvent.unregister(PacketSendEvent.class, identifier, priority);
    }

    public static LinkedHashMap<String, EventCallable> getHandlerList() {
        return BaseEvent.getHandlerList(PacketSendEvent.class);
    }

    public static TreeMap<Integer, LinkedHashMap<String, EventCallable>> getPriorityList() {
        return BaseEvent.getPriorityList(PacketSendEvent.class);
    }

    public static void unregisterAll() {
        BaseEvent.unregisterAll(PacketSendEvent.class);
    }
}
