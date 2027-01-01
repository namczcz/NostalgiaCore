package io.nostalgiacore.event.server;

import io.nostalgiacore.event.BaseEvent;
import io.nostalgiacore.event.CancellableEvent;
import io.nostalgiacore.event.EventCallable;
import io.nostalgiacore.event.ServerEvent;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.network.raknet.RakNetDataPacket;

import java.util.LinkedHashMap;
import java.util.TreeMap;

/** Port of src/event/server/DataPacketReceiveEvent.php. */
public class DataPacketReceiveEvent extends ServerEvent implements CancellableEvent {

    private final RakNetDataPacket packet;
    private final Player player;

    public DataPacketReceiveEvent(Player player, RakNetDataPacket packet) {
        this.packet = packet;
        this.player = player;
    }

    public RakNetDataPacket getPacket() {
        return packet;
    }

    public Player getPlayer() {
        return player;
    }

    // PHP: public static $handlers; public static $handlerPriority;
    public static boolean register(Object handler, String method, int priority) {
        return BaseEvent.register(DataPacketReceiveEvent.class, handler, method, priority);
    }

    public static boolean register(String identifier, EventCallable handler, int priority) {
        return BaseEvent.register(DataPacketReceiveEvent.class, identifier, handler, priority);
    }

    public static boolean unregister(Object handler, String method, int priority) {
        return BaseEvent.unregister(DataPacketReceiveEvent.class, handler, method, priority);
    }

    public static boolean unregister(String identifier, int priority) {
        return BaseEvent.unregister(DataPacketReceiveEvent.class, identifier, priority);
    }

    public static LinkedHashMap<String, EventCallable> getHandlerList() {
        return BaseEvent.getHandlerList(DataPacketReceiveEvent.class);
    }

    public static TreeMap<Integer, LinkedHashMap<String, EventCallable>> getPriorityList() {
        return BaseEvent.getPriorityList(DataPacketReceiveEvent.class);
    }

    public static void unregisterAll() {
        BaseEvent.unregisterAll(DataPacketReceiveEvent.class);
    }
}
