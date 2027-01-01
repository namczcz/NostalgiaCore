package io.nostalgiacore.event.server;

import io.nostalgiacore.event.BaseEvent;
import io.nostalgiacore.event.CancellableEvent;
import io.nostalgiacore.event.EventCallable;
import io.nostalgiacore.event.ServerEvent;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.network.raknet.RakNetDataPacket;

import java.util.LinkedHashMap;
import java.util.TreeMap;

/** Port of src/event/server/DataPacketSendEvent.php. */
public class DataPacketSendEvent extends ServerEvent implements CancellableEvent {

    private final RakNetDataPacket packet;
    private final Player player;

    public DataPacketSendEvent(Player player, RakNetDataPacket packet) {
        this.packet = packet;
        this.player = player;
    }

    public RakNetDataPacket getPacket() {
        return packet;
    }

    public Player getPlayer() {
        return player;
    }

    public static boolean register(Object handler, String method, int priority) {
        return BaseEvent.register(DataPacketSendEvent.class, handler, method, priority);
    }

    public static boolean register(String identifier, EventCallable handler, int priority) {
        return BaseEvent.register(DataPacketSendEvent.class, identifier, handler, priority);
    }

    public static boolean unregister(Object handler, String method, int priority) {
        return BaseEvent.unregister(DataPacketSendEvent.class, handler, method, priority);
    }

    public static boolean unregister(String identifier, int priority) {
        return BaseEvent.unregister(DataPacketSendEvent.class, identifier, priority);
    }

    public static LinkedHashMap<String, EventCallable> getHandlerList() {
        return BaseEvent.getHandlerList(DataPacketSendEvent.class);
    }

    public static TreeMap<Integer, LinkedHashMap<String, EventCallable>> getPriorityList() {
        return BaseEvent.getPriorityList(DataPacketSendEvent.class);
    }

    public static void unregisterAll() {
        BaseEvent.unregisterAll(DataPacketSendEvent.class);
    }
}
