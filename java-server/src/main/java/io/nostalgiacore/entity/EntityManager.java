package io.nostalgiacore.entity;

import io.nostalgiacore.Server;
import io.nostalgiacore.entity.registry.EntityList;
import io.nostalgiacore.entity.registry.EntityRegistry;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.Position;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/API/EntityAPI.php. */
public class EntityManager {
    private final Server server;
    private final Map<Integer, Entity> entityList = new LinkedHashMap<>();

    public EntityManager(Server server) {
        this.server = server;
    }

    public Map<Integer, Entity> getEntityList() {
        return entityList;
    }

    public Entity add(Level level, int classType, int type, Map<String, Object> data) {
        Map<String, Object> entityData = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        EntityList.EntityInfo info = EntityRegistry.getEntityInfo(type);
        int eid = server.nextEid();
        try {
            Entity entity;
            if (info != null && info.classType == classType) {
                Constructor<?> constructor = info.clazz.getConstructor(Level.class, int.class, int.class, int.class, Map.class);
                entity = (Entity) constructor.newInstance(level, eid, classType, type, entityData);
            } else {
                entity = new Entity(level, eid, classType, type, entityData);
            }
            return addRaw(entity);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Console.warn("Failed to create entity " + type + ": " + e);
            return null;
        }
    }

    public Entity addRaw(Entity entity) {
        entityList.put(entity.eid, entity);
        if (entity.level != null) {
            entity.level.addEntity(entity);
        }
        return entity;
    }

    public void spawnToAll(Entity entity) {
        if (entity == null || entity.level == null) {
            return;
        }
        for (Player player : entity.level.getPlayers()) {
            if (player.isSpawned()) {
                entity.spawn(player);
            }
        }
    }

    public void spawnAll(Player player) {
        for (Entity entity : List.copyOf(entityList.values())) {
            if (!entity.isPlayer() && !entity.closed && entity.level == player.getLevel()) {
                entity.spawn(player);
            }
        }
    }

    public Entity get(int eid) {
        return entityList.get(eid);
    }

    public void remove(int eid) {
        Entity entity = entityList.get(eid);
        if (entity == null) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("entity", entity);
        data.put("eid", eid);
        server.dhandle("entity.remove", data);
        entityList.remove(eid);
        if (entity.level != null) {
            entity.level.removeEntity(entity);
        }
    }

    public List<Entity> getRadius(Entity source, double radius) {
        return getRadius(source, radius, true);
    }

    public List<Entity> getRadius(Position pos, double radius) {
        List<Entity> result = new ArrayList<>();
        for (Entity entity : List.copyOf(entityList.values())) {
            if (entity.level == pos.level() && entity.distance(pos) <= radius) {
                result.add(entity);
            }
        }
        return result;
    }

    /** Port of EntityAPI::getRadius(Entity $pos, $radius, $ignoreSource = false). */
    public List<Entity> getRadius(Entity source, double radius, boolean ignoreSource) {
        List<Entity> result = new ArrayList<>();
        for (Entity entity : List.copyOf(entityList.values())) {
            if (entity == source && ignoreSource) {
                continue;
            }
            if (entity.level != source.level) {
                continue;
            }
            double dx = entity.x - source.x;
            double dy = entity.y - source.y;
            double dz = entity.z - source.z;
            if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                result.add(entity);
            }
        }
        return result;
    }

    public ItemEntity drop(Entity entity, Item item) {
        return drop(entity.getPosition(), item);
    }

    public ItemEntity drop(Position pos, Item item) {
        if (pos.level() == null) {
            return null;
        }
        return pos.level().dropItem(pos, item, 10);
    }

    public ItemEntity dropRawPos(Level level, double x, double y, double z, Item item,
                                 double speedX, double speedY, double speedZ) {
        return level.dropItemRawPos(x, y, z, item, speedX, speedY, speedZ);
    }

    public boolean harm(int eid, double dmg, Object cause) {
        Entity entity = entityList.get(eid);
        return entity != null && entity.harm(dmg, cause);
    }

    public boolean heal(int eid, int health, Object cause) {
        Entity entity = entityList.get(eid);
        return entity != null && entity.heal(health, cause);
    }

    /** Port of EntityAPI::despawnAll(). */
    public void despawnAll(Level level) {
        for (Entity entity : List.copyOf(entityList.values())) {
            if (entity.level == level && !entity.isPlayer() && !entity.closed) {
                entity.close();
            }
        }
    }

    /** Port of EntityAPI::init(). */
    public void init() {
        io.nostalgiacore.command.CommandManager console = server.getConsole();
        console.register("summon", "<mob>", this::commandHandler);
        console.register("spawnmob", "<mob>", this::commandHandler);
        console.register("despawn", "", this::commandHandler);
        console.register("entcnt", "", this::commandHandler);
    }

    /** Port of EntityAPI::commandHandler(). */
    public String commandHandler(String cmd, List<String> args, Object issuer, Object alias) {
        Map<String, Integer> mob = new LinkedHashMap<>();
        mob.put("chicken", 10);
        mob.put("cow", 11);
        mob.put("pig", 12);
        mob.put("sheep", 13);
        mob.put("zombie", 32);
        mob.put("creeper", 33);
        mob.put("skeleton", 34);
        mob.put("spider", 35);
        mob.put("pigman", 36);

        String output = "";
        switch (cmd) {
            case "entcnt":
                return "Total amount of entities: " + entityList.size();
            case "summon":
            case "spawnmob": {
                if (!(issuer instanceof Player issuerPlayer)) {
                    return "Please run this command in-game.";
                }
                if (args.size() < 1 || args.size() > 3) {
                    return "Usage: /" + cmd + " <mob> [amount] [baby]";
                }

                String mobKey = args.get(0).toLowerCase();
                Integer known = mob.get(mobKey);
                int type = known == null ? 0 : known;
                if (type < 10 || type > 36) {
                    return "Unknown mob.";
                }
                String mobName = null;
                for (Map.Entry<String, Integer> entry : mob.entrySet()) {
                    if (entry.getValue() == type) {
                        mobName = entry.getKey();
                        break;
                    }
                }
                mobName = mobName == null ? "" : Character.toUpperCase(mobName.charAt(0)) + mobName.substring(1);

                boolean babyRequested = (args.size() > 1 && "baby".equals(args.get(1).toLowerCase()))
                        || (args.size() > 2 && "baby".equals(args.get(2).toLowerCase()));
                if (babyRequested && (type < 10 || type > 13)) {
                    return mobName + " cannot be a baby!";
                }

                double x = roundHalfUp(issuerPlayer.getEntity().x, 2);
                double y = roundHalfUp(issuerPlayer.getEntity().y, 2);
                double z = roundHalfUp(issuerPlayer.getEntity().z, 2);
                Level level = issuerPlayer.getEntity().level;
                Position pos = new Position(x, y, z, level);

                if (args.size() == 1) { // summon <mob>
                    summon(pos, Entity.ENTITY_MOB, type, new LinkedHashMap<>());
                    return mobName + " spawned in " + x + ", " + y + ", " + z + ".";
                } else if (isNumeric(args.get(1))) { // summon <mob> [amount]
                    int amount = (int) Double.parseDouble(args.get(1));
                    if (amount > 1000) {
                        return "Cannot spawn > 1000 mobs";
                    }
                    boolean isBaby = args.size() > 2 && "baby".equals(args.get(2).toLowerCase());
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("IsBaby", isBaby);
                    for (int count = amount; count > 0; --count) {
                        summon(pos, Entity.ENTITY_MOB, type, data);
                    }
                    return amount + " " + (isBaby ? "Baby " : "") + mobName + "(s) spawned in " + x + ", " + y + ", " + z + ".";
                } else if ("baby".equals(args.get(1).toLowerCase())) { // summon <mob> [baby]
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("IsBaby", 1);
                    summon(pos, Entity.ENTITY_MOB, type, data);
                    return "Baby " + mobName + " spawned in " + x + ", " + y + ", " + z + ".";
                }
                break;
            }
            case "despawn": {
                int count = 0;
                if (args.isEmpty()) {
                    return "/despawn <all|mobs|objects|items|fallings|minecarts>";
                }
                int despawnClass = 0;
                int despawnType = 0;
                switch (args.get(0)) {
                    case "all":
                        for (Entity entity : List.copyOf(entityList.values())) {
                            if (!entity.isPlayer()) {
                                entity.close();
                                ++count;
                            }
                        }
                        break;
                    case "minecarts":
                        despawnType = Entity.OBJECT_MINECART;
                        break;
                    case "mobs":
                        despawnClass = Entity.ENTITY_MOB;
                        break;
                    case "objects":
                        despawnClass = Entity.ENTITY_OBJECT;
                        break;
                    case "items":
                        despawnClass = Entity.ENTITY_ITEM;
                        break;
                    case "fallings":
                        despawnClass = Entity.ENTITY_FALLING;
                        break;
                    default:
                        break;
                }
                if (despawnClass != 0) {
                    for (Entity entity : List.copyOf(entityList.values())) {
                        if (!entity.isPlayer() && entity.classType == despawnClass) {
                            entity.close();
                            ++count;
                        }
                    }
                }
                if (despawnType != 0) {
                    for (Entity entity : List.copyOf(entityList.values())) {
                        if (!entity.isPlayer() && entity.type == despawnType) {
                            entity.close();
                            ++count;
                        }
                    }
                }
                return count + " entities have been despawned!";
            }
            default:
                break;
        }
        return output;
    }

    /** Port of EntityAPI::summon(). */
    public void summon(Position pos, int classType, int type, Map<String, Object> data) {
        Map<String, Object> entityData = new LinkedHashMap<>();
        entityData.put("x", pos.x());
        entityData.put("y", pos.y());
        entityData.put("z", pos.z());
        entityData.putAll(data);
        spawnToAll(add(pos.level(), classType, type, entityData));
    }

    private static boolean isNumeric(String raw) {
        try {
            Double.parseDouble(raw);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static double roundHalfUp(double value, int precision) {
        double factor = Math.pow(10, precision);
        return Math.floor(Math.abs(value) * factor + 0.5) / factor * Math.signum(value);
    }
}
