package io.nostalgiacore.world;

import io.nostalgiacore.game.Player;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.Nbt;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/world/Tile.php (chest, furnace and sign tile entities). */
public class Tile {
    public static final String CLASS_SIGN = "Sign";
    public static final String CLASS_CHEST = "Chest";
    public static final String CLASS_FURNACE = "Furnace";

    public static final int CHEST_SLOTS = 27;
    public static final int FURNACE_SLOTS = 3;

    public static final int WINDOW_CHEST = 0;
    public static final int WINDOW_FURNACE = 2;

    public final Level level;
    public final int id;
    public final String tileClass;
    public int x;
    public int y;
    public int z;
    public final Map<String, Object> data = new LinkedHashMap<>();

    private final Map<Integer, Item> slots = new LinkedHashMap<>();

    public boolean closed;
    public boolean scheduledUpdate;
    public double lastUpdate = now();

    public Tile(Level level, int id, String tileClass, int x, int y, int z) {
        this(level, id, tileClass, x, y, z, new LinkedHashMap<>());
    }

    /** Port of Tile::__construct(), including the saved data restore path. */
    public Tile(Level level, int id, String tileClass, int x, int y, int z, Map<String, Object> saved) {
        this.level = level;
        this.id = id;
        this.tileClass = tileClass;
        this.x = x;
        this.y = y;
        this.z = z;
        for (Map.Entry<String, Object> entry : saved.entrySet()) {
            switch (entry.getKey()) {
                case "Items", "id", "x", "y", "z" -> {
                }
                default -> data.put(entry.getKey(), entry.getValue());
            }
        }
        if (saved.get("Items") instanceof List<?> items) {
            for (Object element : items) {
                if (!(element instanceof Map<?, ?> map)) {
                    continue;
                }
                int slot = intValue(map.get("Slot"));
                int itemId = intValue(map.get("id"));
                int damage = intValue(map.get("Damage"));
                int count = intValue(map.get("Count"));
                if (itemId != Material.AIR && count > 0) {
                    slots.put(slot, BlockRegistry.getItem(itemId, damage, count));
                }
            }
        }
        if (isFurnace()) {
            if (!data.containsKey("BurnTime") || burnTime() < 0) {
                data.put("BurnTime", 0.0);
            }
            if (!data.containsKey("CookTime") || cookTime() < 0 || (burnTime() == 0 && cookTime() > 0)) {
                data.put("CookTime", 0.0);
            }
            if (!data.containsKey("MaxTime")) {
                data.put("MaxTime", burnTime());
                data.put("BurnTicks", 0);
            }
            if (burnTime() > 0) {
                update();
            }
        }
    }

    private static int intValue(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    /** Port of the tile entry written into worlds/&lt;level&gt;/tiles.yml. */
    public Map<String, Object> createSaveData() {
        Map<String, Object> map = new LinkedHashMap<>();
        List<Object> items = new ArrayList<>();
        for (Map.Entry<Integer, Item> entry : slots.entrySet()) {
            Item item = entry.getValue();
            Map<String, Object> slot = new LinkedHashMap<>();
            slot.put("Count", item.getCount());
            slot.put("Slot", entry.getKey());
            slot.put("id", item.getId());
            slot.put("Damage", item.getMetadata());
            items.add(slot);
        }
        map.put("Items", items);
        map.put("id", tileClass);
        map.put("x", x);
        map.put("y", y);
        map.put("z", z);
        map.putAll(data);
        return map;
    }

    public boolean isChest() {
        return CLASS_CHEST.equals(tileClass);
    }

    public boolean isFurnace() {
        return CLASS_FURNACE.equals(tileClass);
    }

    public boolean isSign() {
        return CLASS_SIGN.equals(tileClass);
    }

    private double burnTime() {
        return data.get("BurnTime") instanceof Number number ? number.doubleValue() : 0;
    }

    private double cookTime() {
        return data.get("CookTime") instanceof Number number ? number.doubleValue() : 0;
    }

    private double maxTime() {
        return data.get("MaxTime") instanceof Number number ? number.doubleValue() : 0;
    }

    public double getCookTime() {
        return cookTime();
    }

    public int getBurnTicks() {
        return data.get("BurnTicks") instanceof Number number ? number.intValue() : 0;
    }

    /** Port of Tile::update(). */
    public void update() {
        if (closed) {
            return;
        }
        if (isFurnace()) {
            Item fuel = getSlot(1);
            Item raw = getSlot(0);
            Item product = getSlot(2);
            Item smelt = raw.getSmeltItem();
            boolean canSmelt = smelt != null && raw.getCount() > 0
                    && ((product.getId() == smelt.getId() && product.getMetadata() == smelt.getMetadata()
                    && product.getCount() < product.getMaxStackSize()) || product.getId() == Material.AIR);
            if (burnTime() <= 0 && canSmelt && fuel.getFuelTime() != -1 && fuel.getCount() > 0) {
                double time = Math.floor(fuel.getFuelTime() * 20);
                data.put("MaxTime", time);
                data.put("BurnTime", time);
                data.put("BurnTicks", 0);
                fuel.setCount(fuel.getCount() - 1);
                if (fuel.getCount() == 0) {
                    fuel = BlockRegistry.getItem(Material.AIR, 0, 0);
                }
                setSlot(1, fuel, false);
                int current = level.getBlockId(x, y, z);
                if (current == Material.FURNACE) {
                    level.setBlock(x, y, z, Material.BURNING_FURNACE, level.getBlock(x, y, z)[1]);
                }
            }
            if (burnTime() > 0) {
                double ticks = (now() - lastUpdate) * 20;
                data.put("BurnTime", burnTime() - ticks);
                data.put("BurnTicks", (int) Math.ceil((burnTime() / maxTime()) * 200));
                if (smelt != null && canSmelt) {
                    data.put("CookTime", cookTime() + ticks);
                    if (cookTime() >= 200) {
                        product = BlockRegistry.getItem(smelt.getId(), smelt.getMetadata(), product.getCount() + 1);
                        setSlot(2, product, false);
                        raw.setCount(raw.getCount() - 1);
                        if (raw.getCount() == 0) {
                            raw = BlockRegistry.getItem(Material.AIR, 0, 0);
                        }
                        setSlot(0, raw, false);
                        data.put("CookTime", cookTime() - 200);
                    }
                } else if (burnTime() <= 0) {
                    data.put("BurnTime", 0.0);
                    data.put("CookTime", 0.0);
                    data.put("BurnTicks", 0);
                } else {
                    data.put("CookTime", 0.0);
                }
                if (level.server != null) {
                    level.server.schedule(2, this::update, false);
                }
                scheduledUpdate = true;
            } else {
                if (level.getBlockId(x, y, z) == Material.BURNING_FURNACE) {
                    level.setBlock(x, y, z, Material.FURNACE, level.getBlock(x, y, z)[1]);
                }
                data.put("CookTime", 0.0);
                data.put("BurnTime", 0.0);
                data.put("BurnTicks", 0);
                scheduledUpdate = false;
            }
        }
        for (Player player : List.copyOf(level.getPlayers())) {
            player.onTileUpdate(this);
        }
        lastUpdate = now();
    }

    private static double now() {
        return System.currentTimeMillis() / 1000.0;
    }

    /** Port of Tile::getSlot(). Returns the live slot item (AIR when empty). */
    public Item getSlot(int s) {
        Item item = slots.get(s);
        if (item != null) {
            return item;
        }
        return BlockRegistry.getItem(Material.AIR, 0, 0);
    }

    /** Port of Tile::setSlot(). */
    public boolean setSlot(int s, Item item, boolean update, int offset) {
        if (!isChest() && !isFurnace()) {
            return false;
        }
        if (item.getId() == Material.AIR || item.getCount() <= 0) {
            slots.remove(s);
        } else {
            slots.put(s, item);
        }
        for (Player player : List.copyOf(level.getPlayers())) {
            player.onTileSlot(this, s, offset, item);
        }
        if (update && !scheduledUpdate) {
            update();
        }
        return true;
    }

    public boolean setSlot(int s, Item item, boolean update) {
        return setSlot(s, item, update, 0);
    }

    public boolean setSlot(int s, Item item) {
        return setSlot(s, item, true, 0);
    }

    public int pairX() {
        return data.get("pairx") instanceof Number number ? number.intValue() : 0;
    }

    public int pairZ() {
        return data.get("pairz") instanceof Number number ? number.intValue() : 0;
    }

    /** Port of Tile::pairWith(). */
    public boolean pairWith(Tile tile) {
        if (isPaired() || tile.isPaired()) {
            return false;
        }
        data.put("pairx", tile.x);
        data.put("pairz", tile.z);
        tile.data.put("pairx", x);
        tile.data.put("pairz", z);
        level.spawnTileToAll(this);
        level.spawnTileToAll(tile);
        for (Player player : List.copyOf(level.getPlayers())) {
            player.onTileUpdate(this);
            player.onTileUpdate(tile);
        }
        if (level.server != null) {
            level.server.handle("tile.update", this);
            level.server.handle("tile.update", tile);
        }
        return true;
    }

    /** Port of Tile::isPaired(). */
    public boolean isPaired() {
        return isChest() && data.containsKey("pairx") && data.containsKey("pairz");
    }

    /** Port of Tile::getPair(). */
    public Tile getPair() {
        if (!isPaired()) {
            return null;
        }
        return level.getTile(pairX(), y, pairZ());
    }

    /** Port of Tile::unpair(). */
    public void unpair() {
        if (!isPaired()) {
            return;
        }
        Tile tile = getPair();
        data.remove("pairx");
        data.remove("pairz");
        if (tile != null) {
            tile.data.remove("pairx");
            tile.data.remove("pairz");
        }
        level.spawnTileToAll(this);
        for (Player player : List.copyOf(level.getPlayers())) {
            player.onTileUpdate(this);
        }
        if (level.server != null) {
            level.server.handle("tile.update", this);
        }
        if (tile != null) {
            level.spawnTileToAll(tile);
            for (Player player : List.copyOf(level.getPlayers())) {
                player.onTileUpdate(tile);
            }
            if (level.server != null) {
                level.server.handle("tile.update", tile);
            }
        }
    }

    /** Port of Tile::openInventory(). */
    public boolean openInventory(Player player) {
        if (isChest()) {
            int windowId = player.allocateWindowId();
            Tile pair = getPair();
            if (pair != null) {
                if ((pair.x + (pair.z << 13)) > (x + (z << 13))) {
                    player.setWindow(windowId, new Tile[]{pair, this});
                } else {
                    player.setWindow(windowId, new Tile[]{this, pair});
                }
            } else {
                player.setWindow(windowId, this);
            }

            Object window = player.getWindow(windowId);
            Packets.ContainerOpenPacket open = new Packets.ContainerOpenPacket();
            open.windowid = windowId;
            open.type = WINDOW_CHEST;
            open.slots = window instanceof Tile[] tiles ? CHEST_SLOTS << 1 : CHEST_SLOTS;
            open.x = x;
            open.y = y;
            open.z = z;
            player.dataPacket(open);

            List<int[]> slotData = new ArrayList<>();
            if (window instanceof Tile[] tiles) {
                for (Tile chest : tiles) {
                    Packets.TileEventPacket event = new Packets.TileEventPacket();
                    event.x = chest.x;
                    event.y = chest.y;
                    event.z = chest.z;
                    event.case1 = 1;
                    event.case2 = 2;
                    level.broadcastToPlayers(event);
                    for (int s = 0; s < CHEST_SLOTS; s++) {
                        Item slot = chest.getSlot(s);
                        if (slot.getId() > Material.AIR && slot.getCount() > 0) {
                            slotData.add(new int[]{slot.getId(), slot.getMetadata(), slot.getCount()});
                        } else {
                            slotData.add(new int[]{Material.AIR, 0, 0});
                        }
                    }
                }
            } else {
                Packets.TileEventPacket event = new Packets.TileEventPacket();
                event.x = x;
                event.y = y;
                event.z = z;
                event.case1 = 1;
                event.case2 = 2;
                level.broadcastToPlayers(event);
                for (int s = 0; s < CHEST_SLOTS; s++) {
                    Item slot = getSlot(s);
                    if (slot.getId() > Material.AIR && slot.getCount() > 0) {
                        slotData.add(new int[]{slot.getId(), slot.getMetadata(), slot.getCount()});
                    } else {
                        slotData.add(new int[]{Material.AIR, 0, 0});
                    }
                }
            }

            Packets.ContainerSetContentPacket content = new Packets.ContainerSetContentPacket();
            content.windowid = windowId;
            content.slots = slotData;
            player.dataPacket(content);
            return true;
        } else if (isFurnace()) {
            int windowId = player.allocateWindowId();
            player.setWindow(windowId, this);

            Packets.ContainerOpenPacket open = new Packets.ContainerOpenPacket();
            open.windowid = windowId;
            open.type = WINDOW_FURNACE;
            open.slots = FURNACE_SLOTS;
            open.x = x;
            open.y = y;
            open.z = z;
            player.dataPacket(open);

            List<int[]> slotData = new ArrayList<>();
            for (int s = 0; s < FURNACE_SLOTS; s++) {
                Item slot = getSlot(s);
                if (slot.getId() > Material.AIR && slot.getCount() > 0) {
                    slotData.add(new int[]{slot.getId(), slot.getMetadata(), slot.getCount()});
                } else {
                    slotData.add(new int[]{Material.AIR, 0, 0});
                }
            }
            Packets.ContainerSetContentPacket content = new Packets.ContainerSetContentPacket();
            content.windowid = windowId;
            content.slots = slotData;
            player.dataPacket(content);
            return true;
        }
        return false;
    }

    /** Port of Tile::spawn(). */
    public void spawn(Player player) {
        if (closed) {
            return;
        }
        Map<String, Object> nbt = new LinkedHashMap<>();
        if (isChest()) {
            nbt.put("id", tileClass);
            nbt.put("x", x);
            nbt.put("y", y);
            nbt.put("z", z);
            if (isPaired()) {
                nbt.put("pairx", pairX());
                nbt.put("pairz", pairZ());
            }
        } else if (isSign()) {
            nbt.put("Text1", text(1));
            nbt.put("Text2", text(2));
            nbt.put("Text3", text(3));
            nbt.put("Text4", text(4));
            nbt.put("id", tileClass);
            nbt.put("x", x);
            nbt.put("y", y);
            nbt.put("z", z);
        } else {
            return;
        }
        byte[] namedtag;
        try {
            namedtag = Nbt.write(nbt, "");
        } catch (IOException e) {
            return;
        }
        Packets.EntityDataPacket pk = new Packets.EntityDataPacket();
        pk.x = x;
        pk.y = y;
        pk.z = z;
        pk.namedtag = namedtag;
        player.dataPacket(pk);
    }

    private String text(int line) {
        Object value = data.get("Text" + line);
        return value == null ? "" : String.valueOf(value);
    }

    /** Port of Tile::setText(). */
    public boolean setText(String line1, String line2, String line3, String line4) {
        if (!isSign()) {
            return false;
        }
        data.put("Text1", line1);
        data.put("Text2", line2);
        data.put("Text3", line3);
        data.put("Text4", line4);
        level.spawnTileToAll(this);
        for (Player player : List.copyOf(level.getPlayers())) {
            player.onTileUpdate(this);
        }
        return true;
    }

    public String[] getText() {
        return new String[]{text(1), text(2), text(3), text(4)};
    }

    /** Port of Tile::close(). */
    public void close() {
        if (!closed) {
            closed = true;
            level.removeTile(id);
        }
    }
}
