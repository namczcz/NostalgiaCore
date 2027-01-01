package io.nostalgiacore.world;

import io.nostalgiacore.Server;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.ItemEntity;
import io.nostalgiacore.entity.Projectile;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.Aabb;
import io.nostalgiacore.util.Console;
import io.nostalgiacore.util.Vec3;
import io.nostalgiacore.util.Yaml;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.generator.LevelGenerator;
import io.nostalgiacore.world.pmf.PmfLevel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Port of the main-chain parts of src/world/Level.php. */
public class Level {
    public final PmfLevel pmf;
    public final String name;
    public Server server;

    private final Map<Integer, Entity> entities = new LinkedHashMap<>();
    private final Map<Integer, Tile> tiles = new LinkedHashMap<>();
    private int tileCounter = 1;

    private double time;
    private double startTime;
    private double startCheck;
    private boolean stopTime = false;

    private final List<Player> players = new ArrayList<>();

    public MobSpawner mobSpawner;
    public int totalMobsAmount = 0;
    public final Map<Integer, Boolean> entitiesInLove = new LinkedHashMap<>();
    private final Map<Long, java.util.Set<Integer>> entityListPositioned = new LinkedHashMap<>();
    private int tickCounter = 0;

    private Path worldDir;
    private double nextSave;

    /** On-demand chunk generator; non-null only when the level runs in infinite mode. */
    private LevelGenerator generator;
    private boolean infinite;

    /** Radius (in chunks) around players that receives random block ticks in infinite mode. */
    private static final int RANDOM_TICK_RADIUS = 7;

    /**
     * Port of Level::$queuedBlockUpdates: block changes are collected by coordinate
     * (so repeated writes to the same block collapse into one entry) and flushed to
     * every player of the level at the end of the tick, exactly like the original.
     */
    public final Map<String, int[]> queuedBlockUpdates = new LinkedHashMap<>();

    public static final int BLOCK_UPDATE_NORMAL = 1;
    public static final int BLOCK_UPDATE_RANDOM = 2;
    public static final int BLOCK_UPDATE_SCHEDULED = 3;
    public static final int BLOCK_UPDATE_WEAK = 4;
    public static final int BLOCK_UPDATE_TOUCH = 5;

    private static final class ScheduledUpdate {
        final int x;
        final int y;
        final int z;
        final int type;
        double delay;

        ScheduledUpdate(int x, int y, int z, int type, double delay) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.type = type;
            this.delay = delay;
        }
    }

    private final Map<String, ScheduledUpdate> scheduledUpdates = new LinkedHashMap<>();

    public Level(PmfLevel pmf) {
        this.pmf = pmf;
        this.name = pmf.name;
        this.time = pmf.time;
        this.startTime = pmf.time;
        this.startCheck = System.currentTimeMillis() / 1000.0;
        this.nextSave = this.startCheck + 90;
        this.mobSpawner = new MobSpawner(this);
    }

    public String getName() {
        return name;
    }

    public int getSeed() {
        return pmf.seed;
    }

    public int getTime() {
        return (int) time;
    }

    public boolean isTimeStopped() {
        return stopTime;
    }

    public void setTime(int time) {
        this.startTime = time;
        this.time = time;
        this.startCheck = System.currentTimeMillis() / 1000.0;
    }

    public void onTick(Server server, double currentTime) {
        if (!stopTime) {
            time++;
        }
        randomTickBlocks();
        tickEntities(server, currentTime);
        blockUpdateTick();
        checkSleep();
        if (++tickCounter % 100 == 0 && mobSpawner != null) {
            mobSpawner.handle();
        }
        flushBlockUpdates();
        if (nextSave < System.currentTimeMillis() / 1000.0) {
            save();
        }
    }

    /** Port of the random block tick loop at the top of Level::onTick(). */
    private void randomTickBlocks() {
        io.nostalgiacore.util.MtRandom random = io.nostalgiacore.util.MtRandom.global();
        if (!infinite) {
            for (int cX = 0; cX < 16; ++cX) {
                for (int cZ = 0; cZ < 16; ++cZ) {
                    randomTickChunk(random, cX, cZ);
                }
            }
            return;
        }
        if (players.isEmpty()) {
            return;
        }
        // Infinite world: only tick chunks in a radius around players instead of a fixed grid.
        java.util.Set<Long> columns = new java.util.HashSet<>();
        for (Player player : players) {
            Entity e = player.getEntity();
            if (e == null) {
                continue;
            }
            int pcx = ((int) Math.floor(e.x)) >> 4;
            int pcz = ((int) Math.floor(e.z)) >> 4;
            for (int dx = -RANDOM_TICK_RADIUS; dx <= RANDOM_TICK_RADIUS; dx++) {
                for (int dz = -RANDOM_TICK_RADIUS; dz <= RANDOM_TICK_RADIUS; dz++) {
                    columns.add(chunkKey(pcx + dx, pcz + dz));
                }
            }
        }
        for (long key : columns) {
            randomTickChunk(random, (int) (key >> 32), (int) key);
        }
    }

    private void randomTickChunk(io.nostalgiacore.util.MtRandom random, int cX, int cZ) {
        for (int c = 0; c <= 20; ++c) {
            // mt_rand(0, 0xffffffff) >> 2
            long xyz = random.genRandInt() >> 2;
            int x = (int) (xyz & 0xf);
            int z = (int) ((xyz >> 8) & 0xf);
            int y = (int) ((xyz >> 16) & 0x7f);
            int blockX = (cX << 4) + x;
            int blockZ = (cZ << 4) + z;
            int packed = getBlockPacked(blockX, y, blockZ);
            int id = packed >> 8;
            if (io.nostalgiacore.material.BlockUpdate.isRandomUpdateBlock(id)) {
                io.nostalgiacore.material.BlockUpdate.onRandomTick(this, blockX, y, blockZ, id, packed & 0xFF);
            }
        }
    }

    public boolean isDay() {
        int t = getTime() % 19200;
        return t < 10900 && t >= 0;
    }

    /** Port of BlockAPI::scheduleBlockUpdate(). */
    public boolean scheduleBlockUpdate(int x, int y, int z, int type, double delay) {
        if (delay < 0) {
            return false;
        }
        String index = x + "." + y + "." + z + "." + getName() + "." + type;
        double when = System.currentTimeMillis() / 1000.0 + delay * 0.05;
        if (!scheduledUpdates.containsKey(index)) {
            scheduledUpdates.put(index, new ScheduledUpdate(x, y, z, type, when));
            return true;
        }
        return false;
    }

    public boolean scheduleBlockUpdate(Position pos, double delay, int type) {
        return scheduleBlockUpdate((int) pos.x(), (int) pos.y(), (int) pos.z(), type, delay);
    }

    /** Port of BlockAPI::blockUpdateTick(). */
    public void blockUpdateTick() {
        if (scheduledUpdates.isEmpty()) {
            return;
        }
        double now = System.currentTimeMillis() / 1000.0;
        List<ScheduledUpdate> due = new ArrayList<>();
        for (java.util.Iterator<ScheduledUpdate> it = scheduledUpdates.values().iterator(); it.hasNext(); ) {
            ScheduledUpdate up = it.next();
            if (up.delay <= now) {
                due.add(up);
                it.remove();
            }
        }
        for (ScheduledUpdate up : due) {
            blockUpdate(up.x, up.y, up.z, up.type);
        }
    }

    /** Port of BlockAPI::blockUpdate(). */
    public void blockUpdate(int x, int y, int z, int type) {
        int[] idm = getBlock(x, y, z);
        io.nostalgiacore.material.Block block = io.nostalgiacore.material.BlockRegistry.get(idm[0], idm[1])
                .position(this, x, y, z);
        block.onUpdate(this, x, y, z, type);
    }

    /** Port of Level::checkSleep(): skips the night once every player slept long enough. */
    public void checkSleep() {
        if (players.isEmpty()) {
            return;
        }
        if ("night".equals(MobSpawner.getPhase(this))) {
            for (Player p : players) {
                if (!p.isSleeping() || p.getSleepingTime() < 100) {
                    return;
                }
            }
            setTime(0);
        }
        for (Player p : players) {
            p.stopSleep();
        }
    }

    /** Port of Level::checkTime(), scheduled every 13 seconds. */
    public void checkTime(Server server) {
        double now = System.currentTimeMillis() / 1000.0;
        if (!stopTime) {
            time = startTime + (now - startCheck) * 20;
        } else {
            time = startTime;
        }
        java.util.Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("level", this);
        data.put("time", time);
        if (server.dhandle("time.change", data) != Boolean.FALSE) {
            if (data.get("time") instanceof Number edited) {
                time = edited.doubleValue();
            }
            Packets.SetTimePacket pk = new Packets.SetTimePacket();
            pk.time = (int) time;
            pk.started = !stopTime;
            server.getPlayerManager().broadcastPacket(players, pk);
        } else {
            time -= 20 * 13;
        }
    }

    public List<Player> getPlayers() {
        return players;
    }

    public byte[] getOrderedChunk(int x, int z, int yndex) {
        return pmf.getOrderedChunk(x, z, yndex);
    }

    public byte[] getMiniChunk(int x, int z, int y) {
        return pmf.getMiniChunk(x, z, y);
    }

    public boolean setMiniChunk(int x, int z, int y, byte[] data) {
        return pmf.setMiniChunk(x, z, y, data);
    }

    public int[] getBlock(int x, int y, int z) {
        return pmf.getBlock(x, y, z);
    }

    /** Allocation-free block query: {@code (id << 8) | meta}. */
    public int getBlockPacked(int x, int y, int z) {
        return pmf.getBlockPacked(x, y, z);
    }

    public int getBlockId(int x, int y, int z) {
        return pmf.getBlockId(x, y, z);
    }

    public boolean setBlock(int x, int y, int z, int id, int meta) {
        return setBlock(x, y, z, id, meta, false);
    }

    public boolean setBlock(int x, int y, int z, int id, int meta, boolean invalidateTiles) {
        boolean ret = pmf.setBlock(x, y, z, id, meta);
        if (ret) {
            // Level::setBlock($pos, $block, $update, $tiles, $direct = true) queues the
            // update; the client only sees it when the tick ends.
            addBlockToSendQueue(x, y, z, id, meta);
            if (invalidateTiles) {
                invalidateTiles(x, y, z);
            }
        }
        return ret;
    }

    /** Port of Level::addBlockToSendQueue(). */
    public void addBlockToSendQueue(int x, int y, int z, int id, int meta) {
        queuedBlockUpdates.put(x + " " + y + " " + z, new int[]{x, y, z, id, meta});
    }

    /**
     * Port of the queue flush at the end of Level::onTick(): for every player the
     * current block state is read back from the world and sent with
     * Player::addBlockUpdateIntoQueue()/sendBlockUpdateQueue() (Java batches those
     * through Player.dataPacket(), which splits on the MTU the same way).
     */
    private void flushBlockUpdates() {
        if (!queuedBlockUpdates.isEmpty()) {
            List<int[]> updates = new ArrayList<>(queuedBlockUpdates.values());
            for (Player player : List.copyOf(players)) {
                for (int[] update : updates) {
                    int packed = getBlockPacked(update[0], update[1], update[2]);
                    Packets.UpdateBlockPacket pk = new Packets.UpdateBlockPacket();
                    pk.x = update[0];
                    pk.y = update[1];
                    pk.z = update[2];
                    pk.block = packed >> 8;
                    pk.meta = packed & 0xFF;
                    player.dataPacket(pk);
                }
            }
        }
        queuedBlockUpdates.clear();
    }

    /** Port of Level::setBlockRaw(): writes the block without notifying players or tiles. */
    public boolean setBlockRaw(int x, int y, int z, int id, int meta) {
        return pmf.setBlock(x, y, z, id, meta);
    }

    // ------------------------------------------------------------------ tiles

    public Tile addTile(String tileClass, int x, int y, int z) {
        int id = tileCounter++;
        Tile tile = new Tile(this, id, tileClass, x, y, z);
        tiles.put(id, tile);
        // TileAPI::add() only registers the tile; the block that creates it is the one
        // that calls spawnToAll() (ChestBlock::place()). Spawning here would send two
        // EntityData packets for the same position.
        return tile;
    }

    public Tile getTile(int x, int y, int z) {
        for (Tile tile : tiles.values()) {
            if (tile.x == x && tile.y == y && tile.z == z) {
                return tile;
            }
        }
        return null;
    }

    public Tile getTileById(int id) {
        return tiles.get(id);
    }

    public Collection<Tile> getTiles() {
        return tiles.values();
    }

    public void removeTile(int id) {
        tiles.remove(id);
    }

    public void spawnTileToAll(Tile tile) {
        for (Player player : players) {
            tile.spawn(player);
        }
    }

    public void spawnTilesTo(Player player) {
        for (Tile tile : List.copyOf(tiles.values())) {
            tile.spawn(player);
        }
    }

    public void spawnTilesInChunk(Player player, int chunkX, int chunkZ) {
        for (Tile tile : List.copyOf(tiles.values())) {
            if ((tile.x >> 4) == chunkX && (tile.z >> 4) == chunkZ) {
                tile.spawn(player);
            }
        }
    }

    /** Port of TileAPI::invalidateAll(). */
    public void invalidateTiles(int x, int y, int z) {
        List<Tile> matches = new ArrayList<>();
        for (Tile tile : tiles.values()) {
            if (tile.x == x && tile.y == y && tile.z == z) {
                matches.add(tile);
            }
        }
        for (Tile tile : matches) {
            tile.close();
        }
    }

    public void broadcastToPlayers(io.nostalgiacore.network.raknet.RakNetDataPacket packet) {
        for (Player player : players) {
            player.dataPacket(packet);
        }
    }

    // -------------------------------------------------------------- entities

    public Entity getEntity(int eid) {
        return entities.get(eid);
    }

    public Collection<Entity> getEntities() {
        return entities.values();
    }

    public void addEntity(Entity entity) {
        entity.level = this;
        entities.put(entity.eid, entity);
        indexEntity(entity);
    }

    public void removeEntity(Entity entity) {
        // Unindex while the entity is still in the map, otherwise unindexEntity() has to
        // fall back to scanning every chunk's set.
        unindexEntity(entity.eid);
        entities.remove(entity.eid);
        if (!entity.isPlayer()) {
            Packets.RemoveEntityPacket pk = new Packets.RemoveEntityPacket();
            pk.eid = entity.eid;
            for (Player player : players) {
                player.dataPacket(pk);
            }
        }
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL);
    }

    private void indexEntity(Entity entity) {
        int chunkX = ((int) Math.floor(entity.x)) >> 4;
        int chunkZ = ((int) Math.floor(entity.z)) >> 4;
        entity.chunkX = chunkX;
        entity.chunkZ = chunkZ;
        entityListPositioned.computeIfAbsent(chunkKey(chunkX, chunkZ), k -> new java.util.LinkedHashSet<>()).add(entity.eid);
    }

    private void unindexEntity(int eid) {
        Entity entity = entities.get(eid);
        if (entity == null) {
            for (java.util.Set<Integer> set : entityListPositioned.values()) {
                set.remove(eid);
            }
            return;
        }
        java.util.Set<Integer> set = entityListPositioned.get(chunkKey(entity.chunkX, entity.chunkZ));
        if (set != null) {
            set.remove(eid);
        }
    }

    private void updateEntityPositioning(Entity entity) {
        int chunkX = ((int) Math.floor(entity.x)) >> 4;
        int chunkZ = ((int) Math.floor(entity.z)) >> 4;
        if (chunkX == entity.chunkX && chunkZ == entity.chunkZ) {
            return;
        }
        java.util.Set<Integer> old = entityListPositioned.get(chunkKey(entity.chunkX, entity.chunkZ));
        if (old != null) {
            old.remove(entity.eid);
        }
        entity.chunkX = chunkX;
        entity.chunkZ = chunkZ;
        entityListPositioned.computeIfAbsent(chunkKey(chunkX, chunkZ), k -> new java.util.LinkedHashSet<>()).add(entity.eid);
    }

    public List<Entity> getEntitiesInChunk(int chunkX, int chunkZ) {
        java.util.Set<Integer> set = entityListPositioned.get(chunkKey(chunkX, chunkZ));
        List<Entity> result = new ArrayList<>();
        if (set != null) {
            for (int eid : set) {
                Entity e = entities.get(eid);
                if (e != null) {
                    result.add(e);
                }
            }
        }
        return result;
    }

    /** Port of Level::getEntitiesInAABB(). */
    public List<Entity> getEntitiesInAABB(Aabb bb) {
        List<Entity> result = new ArrayList<>();
        for (Entity entity : entities.values()) {
            if (entity.boundingBox.intersectsWith(bb)) {
                result.add(entity);
            }
        }
        return result;
    }

    /** Port of Level::getEntitiesInAABBOfType(). */
    public List<Entity> getEntitiesInAABBOfType(Aabb bb, int classType) {
        List<Entity> result = new ArrayList<>();
        for (Entity entity : entities.values()) {
            if (entity.classType == classType && entity.boundingBox.intersectsWith(bb)) {
                result.add(entity);
            }
        }
        return result;
    }

    /** Port of Level::rayTraceBlocks(). */
    public MovingObjectPosition rayTraceBlocks(Vec3 start, Vec3 end) {
        if (Double.isNaN(start.x) || Double.isNaN(start.y) || Double.isNaN(start.z)) {
            return null;
        }
        if (Double.isNaN(end.x) || Double.isNaN(end.y) || Double.isNaN(end.z)) {
            return null;
        }

        int endX = (int) Math.floor(end.x);
        int endY = (int) Math.floor(end.y);
        int endZ = (int) Math.floor(end.z);
        int startX = (int) Math.floor(start.x);
        int startY = (int) Math.floor(start.y);
        int startZ = (int) Math.floor(start.z);

        int blockId = getBlockId(startX, startY, startZ);
        int blockMeta = getBlock(startX, startY, startZ)[1];
        if (blockId > 0 && isSolidBlock(blockId)) {
            MovingObjectPosition mop = new Aabb(startX, startY, startZ, startX + 1, startY + 1, startZ + 1)
                    .calculateIntercept(start, end);
            if (mop != null) {
                return MovingObjectPosition.fromBlock(startX, startY, startZ, mop.sideHit, mop.hitVector);
            }
        }

        for (int i = 0; i < 200; ++i) {
            if (startX == endX && startY == endY && startZ == endZ) {
                break;
            }

            boolean changedX = false;
            boolean changedY = false;
            boolean changedZ = false;
            double dx = 999.0;
            double dy = 999.0;
            double dz = 999.0;

            if (endX > startX) {
                dx = startX + 1.0;
            } else if (endX < startX) {
                dx = startX;
            } else {
                changedX = true;
            }
            if (endY > startY) {
                dy = startY + 1.0;
            } else if (endY < startY) {
                dy = startY;
            } else {
                changedY = true;
            }
            if (endZ > startZ) {
                dz = startZ + 1.0;
            } else if (endZ < startZ) {
                dz = startZ;
            } else {
                changedZ = true;
            }

            Vec3 vecX = null;
            Vec3 vecY = null;
            Vec3 vecZ = null;
            if (!changedX) {
                vecX = start.clipX(end, dx);
            }
            if (!changedY) {
                vecY = start.clipY(end, dy);
            }
            if (!changedZ) {
                vecZ = start.clipZ(end, dz);
            }

            byte dir = -1;
            if (vecX != null && (vecY == null || start.distanceSquared(vecX) < start.distanceSquared(vecY))
                    && (vecZ == null || start.distanceSquared(vecX) < start.distanceSquared(vecZ))) {
                dir = 4;
            } else if (vecY != null && (vecZ == null || start.distanceSquared(vecY) < start.distanceSquared(vecZ))) {
                dir = 0;
            } else if (vecZ != null) {
                dir = 2;
            }

            if (dir == 4) {
                startX = endX > startX ? startX + 1 : startX - 1;
                start = vecX;
            } else if (dir == 0) {
                startY = endY > startY ? startY + 1 : startY - 1;
                start = vecY;
            } else if (dir == 2) {
                startZ = endZ > startZ ? startZ + 1 : startZ - 1;
                start = vecZ;
            }

            blockId = getBlockId(startX, startY, startZ);
            blockMeta = getBlock(startX, startY, startZ)[1];
            if (blockId > 0 && isSolidBlock(blockId)) {
                MovingObjectPosition mop = new Aabb(startX, startY, startZ, startX + 1, startY + 1, startZ + 1)
                        .calculateIntercept(start, end);
                if (mop != null) {
                    int side = mop.sideHit;
                    if (dir == 4 && startX < endX) side = 5;
                    if (dir == 4 && startX > endX) side = 4;
                    if (dir == 0 && startY > endY) side = 1;
                    if (dir == 2 && startZ > endZ) side = 3;
                    if (dir == 2 && startZ < endZ) side = 2;
                    return MovingObjectPosition.fromBlock(startX, startY, startZ, side, mop.hitVector);
                }
            }
        }
        return null;
    }

    /** Port of Level::isLavaInBB(). */
    public boolean isLavaInBb(Aabb bb) {
        int minX = (int) Math.floor(bb.minX);
        int minY = (int) Math.floor(bb.minY);
        int minZ = (int) Math.floor(bb.minZ);
        int maxX = (int) Math.floor(bb.maxX + 1);
        int maxY = (int) Math.floor(bb.maxY + 1);
        int maxZ = (int) Math.floor(bb.maxZ + 1);

        for (int x = minX; x < maxX; ++x) {
            for (int y = minY; y < maxY; ++y) {
                for (int z = minZ; z < maxZ; ++z) {
                    int id = getBlockId(x, y, z);
                    if (id == Material.LAVA || id == Material.STILL_LAVA) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Port of Level::isBoundingBoxOnFire(). */
    public boolean isBoundingBoxOnFire(Aabb bb) {
        return isLavaInBb(bb) || isFireInBb(bb);
    }

    private boolean isFireInBb(Aabb bb) {
        int minX = (int) Math.floor(bb.minX);
        int minY = (int) Math.floor(bb.minY);
        int minZ = (int) Math.floor(bb.minZ);
        int maxX = (int) Math.floor(bb.maxX + 1);
        int maxY = (int) Math.floor(bb.maxY + 1);
        int maxZ = (int) Math.floor(bb.maxZ + 1);
        for (int x = minX; x < maxX; ++x) {
            for (int y = minY; y < maxY; ++y) {
                for (int z = minZ; z < maxZ; ++z) {
                    int id = getBlockId(x, y, z);
                    if (id == Material.FIRE) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Port of Level::handleMaterialAcceleration() (LiquidBlock::getFlow() included). */
    public boolean handleMaterialAcceleration(Aabb bb, int materialType, Entity entity) {
        int minX = (int) Math.floor(bb.minX);
        int minY = (int) Math.floor(bb.minY);
        int minZ = (int) Math.floor(bb.minZ);
        int maxX = (int) Math.floor(bb.maxX + 1);
        int maxY = (int) Math.floor(bb.maxY + 1);
        int maxZ = (int) Math.floor(bb.maxZ + 1);
        boolean appliedVelocity = false;
        double[] velocityVec = new double[]{0, 0, 0};
        for (int x = minX; x < maxX; ++x) {
            for (int y = minY; y < maxY; ++y) {
                for (int z = minZ; z < maxZ; ++z) {
                    int[] idm = getBlock(x, y, z);
                    int block = idm[0];
                    boolean water = materialType == 0 && (block == Material.WATER || block == Material.STILL_WATER);
                    boolean lava = materialType == 1 && (block == Material.LAVA || block == Material.STILL_LAVA);
                    if (!water && !lava) {
                        continue;
                    }
                    double v16 = (y + 1) - percentAir(idm[1]);
                    if (bb.maxY >= v16) {
                        appliedVelocity = true;
                        addVelocityToEntity(water, x, y, z, velocityVec);
                    }
                }
            }
        }
        double length = Math.sqrt(velocityVec[0] * velocityVec[0] + velocityVec[1] * velocityVec[1] + velocityVec[2] * velocityVec[2]);
        if (length > 0) {
            double v18 = 0.014;
            entity.speedX += velocityVec[0] / length * v18;
            entity.speedY += velocityVec[1] / length * v18;
            entity.speedZ += velocityVec[2] / length * v18;
        }
        return appliedVelocity;
    }

    /** Port of LiquidBlock::addVelocityToEntity(). */
    private void addVelocityToEntity(boolean water, int x, int y, int z, double[] velocity) {
        double[] flow = getFlow(water, x, y, z);
        velocity[0] += flow[0] * 0.5;
        velocity[1] += flow[1] * 0.5;
        velocity[2] += flow[2] * 0.5;
    }

    /** Port of LiquidBlock::getRenderedDepth(). */
    private int getRenderedDepth(boolean water, int x, int y, int z) {
        int[] idm = getBlock(x, y, z);
        int id = idm[0];
        int meta = idm[1];
        boolean cond;
        if (id == Material.WATER || id == Material.STILL_WATER) {
            cond = water;
        } else if (id == Material.LAVA || id == Material.STILL_LAVA) {
            cond = !water;
        } else {
            cond = water ? id == Material.WATER : id == Material.LAVA;
        }
        if (!cond) {
            return -1;
        }
        return meta >= 8 ? 0 : meta;
    }

    /** Port of LiquidBlock::shouldRenderFace(). */
    private boolean shouldRenderFace(boolean water, int x, int y, int z, int face) {
        int id = getBlockId(x, y, z);
        if (id == Material.ICE) {
            return false;
        }
        if (water && (id == Material.WATER || id == Material.STILL_WATER)) {
            return false;
        }
        if (!water && (id == Material.LAVA || id == Material.STILL_LAVA)) {
            return false;
        }
        if (face == 1) {
            return true;
        }
        return isSolidBlock(id);
    }

    /** Port of LiquidBlock::getFlow(). */
    private double[] getFlow(boolean water, int x, int y, int z) {
        double[] flowVector = new double[]{0, 0, 0};
        int v6 = getRenderedDepth(water, x, y, z);
        for (int v7 = 0; v7 < 4; ++v7) {
            int v8 = x;
            int v10 = z;
            switch (v7) {
                case 0 -> --v8;
                case 1 -> --v10;
                case 2 -> ++v8;
                default -> ++v10;
            }
            int v11 = getRenderedDepth(water, v8, y, v10);
            if (v11 < 0) {
                if (!isSolidBlock(getBlockId(v8, y, v10))) {
                    v11 = getRenderedDepth(water, v8, y - 1, v10);
                    if (v11 >= 0) {
                        int v12 = v11 - (v6 - 8);
                        flowVector[0] += (v8 - x) * v12;
                        flowVector[1] += (y - y) * v12;
                        flowVector[2] += (v10 - z) * v12;
                    }
                }
            } else {
                int v12 = v11 - v6;
                flowVector[0] += (v8 - x) * v12;
                flowVector[1] += (y - y) * v12;
                flowVector[2] += (v10 - z) * v12;
            }
        }
        int meta = getBlock(x, y, z)[1];
        if (meta >= 8) {
            boolean v13 = shouldRenderFace(water, x, y, z - 1, 2)
                    || shouldRenderFace(water, x, y, z + 1, 3)
                    || shouldRenderFace(water, x - 1, y, z, 4)
                    || shouldRenderFace(water, x + 1, y, z, 5)
                    || shouldRenderFace(water, x, y + 1, z - 1, 2)
                    || shouldRenderFace(water, x, y + 1, z + 1, 3)
                    || shouldRenderFace(water, x - 1, y + 1, z, 4)
                    || shouldRenderFace(water, x + 1, y + 1, z, 5);
            if (v13) {
                double ln = Math.sqrt(flowVector[0] * flowVector[0] + flowVector[1] * flowVector[1] + flowVector[2] * flowVector[2]);
                if (ln != 0) {
                    flowVector[0] /= ln;
                    flowVector[1] = (flowVector[1] / ln) - 6;
                    flowVector[2] /= ln;
                } else {
                    flowVector[0] = flowVector[1] = flowVector[2] = 0;
                }
            }
        }
        double ln = Math.sqrt(flowVector[0] * flowVector[0] + flowVector[1] * flowVector[1] + flowVector[2] * flowVector[2]);
        if (ln != 0) {
            flowVector[0] /= ln;
            flowVector[1] /= ln;
            flowVector[2] /= ln;
        } else {
            flowVector[0] = flowVector[1] = flowVector[2] = 0;
        }
        return flowVector;
    }

    private static double percentAir(int meta) {
        if (meta >= 8) {
            meta = 0;
        }
        return (meta + 1) / 9.0;
    }

    /** Port of Level::fastSetBlockUpdate(). */
    public void fastSetBlockUpdate(int x, int y, int z, int id, int meta) {
        fastSetBlockUpdate(x, y, z, id, meta, false);
    }

    public void fastSetBlockUpdate(int x, int y, int z, int id, int meta, boolean updateTiles) {
        fastSetBlockUpdate(x, y, z, id, meta, updateTiles, false);
    }

    /** Port of Level::fastSetBlockUpdate() with the $updateBlocksAround flag. */
    public void fastSetBlockUpdate(int x, int y, int z, int id, int meta, boolean updateTiles,
                                   boolean updateBlocksAround) {
        int oldID = getBlockId(x, y, z);
        setBlock(x, y, z, id, meta, updateTiles);
        if (updateBlocksAround) {
            updateNeighborsAt(x, y, z, oldID);
        }
    }

    /** Port of Level::fastSetBlockUpdateMeta(). */
    public void fastSetBlockUpdateMeta(int x, int y, int z, int meta, boolean updateBlocksAround) {
        int id = getBlockId(x, y, z);
        setBlock(x, y, z, id, meta, false);
        if (updateBlocksAround) {
            updateNeighborsAt(x, y, z, id);
        }
    }

    /** Port of Level::updateNeighborsAt(). */
    public void updateNeighborsAt(int x, int y, int z, int oldID) {
        int[][] offsets = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
        for (int[] off : offsets) {
            int nx = x + off[0];
            int ny = y + off[1];
            int nz = z + off[2];
            int[] idm = getBlock(nx, ny, nz);
            if (idm[0] == 0) {
                continue;
            }
            io.nostalgiacore.material.BlockRegistry.get(idm[0], idm[1])
                    .position(this, nx, ny, nz)
                    .neighborChanged(this, nx, ny, nz, x, y, z, oldID);
        }
    }

    /** Port of BlockAPI::nextRandomUpdate(). */
    public void nextRandomUpdate(int x, int y, int z) {
        String index = x + "." + y + "." + z + "." + getName() + "." + BLOCK_UPDATE_RANDOM;
        if (scheduledUpdates.containsKey(index)) {
            return;
        }
        double time = System.currentTimeMillis() / 1000.0;
        double offset = 0;
        double t;
        while (true) {
            t = offset + io.nostalgiacore.util.Utils.randomUpdateTicks() * 0.05;
            int count = 0;
            for (ScheduledUpdate up : scheduledUpdates.values()) {
                if (up.type == BLOCK_UPDATE_RANDOM && up.delay >= time + t - 1 && up.delay <= time + t + 1) {
                    ++count;
                }
            }
            if (count < 3) {
                break;
            }
            offset += 25 + io.nostalgiacore.util.MtRandom.mtRand(0, 50);
        }
        scheduleBlockUpdate(x, y, z, BLOCK_UPDATE_RANDOM, t / 0.05);
    }

    public boolean isLiquid(int id) {
        BlockRegistry.Def def = BlockRegistry.getDef(id);
        return def != null && def.is(BlockRegistry.LIQUID);
    }


    public void spawnToAll(Entity entity) {
        for (Player player : players) {
            entity.spawn(player);
        }
    }

    public void spawnEntitiesTo(Player player) {
        for (Entity entity : List.copyOf(entities.values())) {
            if (!entity.isPlayer() && !entity.closed) {
                entity.spawn(player);
            }
        }
    }

    public ItemEntity dropItem(Position pos, Item item, int pickupDelay) {
        if (item.getId() == Material.AIR || item.getCount() <= 0) {
            return null;
        }
        ItemEntity last = null;
        int remaining = item.getCount();
        while (remaining > 0) {
            int count = Math.min(item.getMaxStackSize(), remaining);
            remaining -= count;
            ItemEntity e = new ItemEntity(this, server.nextEid(), item.getId(), item.getMetadata(), count);
            e.setPosition(pos.x() + ThreadLocalRandom.current().nextInt(-10, 11) / 50.0,
                    pos.y() + 0.19,
                    pos.z() + ThreadLocalRandom.current().nextInt(-10, 11) / 50.0);
            e.speedX = ThreadLocalRandom.current().nextDouble() * 0.2 - 0.1;
            e.speedY = 0.2;
            e.speedZ = ThreadLocalRandom.current().nextDouble() * 0.2 - 0.1;
            e.delayBeforePickup = pickupDelay;
            e.spawntime = System.currentTimeMillis() / 1000.0;
            addEntity(e);
            if (server != null) {
                server.getEntityManager().addRaw(e);
            }
            spawnToAll(e);
            last = e;
        }
        return last;
    }

    public ItemEntity dropItemRawPos(double x, double y, double z, Item item, double speedX, double speedY, double speedZ) {
        if (item.getId() == Material.AIR || item.getCount() <= 0) {
            return null;
        }
        ItemEntity last = null;
        int remaining = item.getCount();
        while (remaining > 0) {
            int count = Math.min(item.getMaxStackSize(), remaining);
            remaining -= count;
            ItemEntity e = new ItemEntity(this, server.nextEid(), item.getId(), item.getMetadata(), count);
            e.setPosition(x, y, z);
            e.speedX = speedX;
            e.speedY = speedY;
            e.speedZ = speedZ;
            e.spawntime = System.currentTimeMillis() / 1000.0;
            addEntity(e);
            if (server != null) {
                server.getEntityManager().addRaw(e);
            }
            spawnToAll(e);
            last = e;
        }
        return last;
    }

    /** Port of Level::getCubes(). */
    public List<Aabb> getCubes(Entity entity, Aabb area) {
        List<Aabb> cubes = new ArrayList<>();
        int minX = (int) Math.floor(area.minX);
        int maxX = (int) Math.floor(area.maxX + 1);
        int minY = (int) Math.floor(area.minY);
        int maxY = (int) Math.floor(area.maxY + 1);
        int minZ = (int) Math.floor(area.minZ);
        int maxZ = (int) Math.floor(area.maxZ + 1);
        for (int x = minX; x < maxX; x++) {
            for (int y = minY - 1; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    int id = getBlockPacked(x, y, z) >> 8;
                    if (id <= 0 || !isSolidBlock(id)) {
                        continue;
                    }
                    cubes.add(new Aabb(x, y, z, x + 1, y + 1, z + 1));
                }
            }
        }
        return cubes;
    }

    public boolean isSolidBlock(int id) {
        BlockRegistry.Def def = BlockRegistry.getDef(id);
        return def != null && def.is(BlockRegistry.SOLID);
    }

    public double getBlockSlipperiness(int id) {
        BlockRegistry.Def def = BlockRegistry.getDef(id);
        return def == null ? 0.6 : def.slipperiness;
    }

    public <T extends Entity> List<T> getEntitiesInAabbOfClass(Aabb area, Class<T> clazz) {
        List<T> result = new ArrayList<>();
        for (Entity entity : entities.values()) {
            if (clazz.isInstance(entity) && entity.getBoundingBox().intersects(area)) {
                result.add(clazz.cast(entity));
            }
        }
        return result;
    }

    public void tickEntities(Server server, double time) {
        this.totalMobsAmount = 0;
        for (Entity entity : List.copyOf(entities.values())) {
            if (entity.classType == Entity.ENTITY_MOB) {
                ++totalMobsAmount;
            }
            if (entity.isPlayer() || entity.closed) {
                continue;
            }
            boolean update = entity.update(time);
            if (entity.closed) {
                continue;
            }
            updateEntityPositioning(entity);
            if (update || entity.needsUpdate) {
                Packets.MoveEntityPacketPosRot move = new Packets.MoveEntityPacketPosRot();
                move.eid = entity.eid;
                move.x = (float) entity.x;
                move.y = (float) entity.y;
                move.z = (float) entity.z;
                move.yaw = (float) entity.yaw;
                move.pitch = (float) entity.pitch;
                Packets.SetEntityMotionPacket motion = new Packets.SetEntityMotionPacket();
                motion.eid = entity.eid;
                motion.speedX = (float) entity.speedX;
                motion.speedY = (float) entity.speedY;
                motion.speedZ = (float) entity.speedZ;
                for (Player player : players) {
                    player.dataPacket(move);
                    player.dataPacket(motion);
                }
            }
        }
        // Player environment update (Entity::environmentUpdate), item pickup included.
        for (Player player : List.copyOf(players)) {
            Entity entity = player.getEntity();
            player.entityTick();
            if (entity != null && !entity.closed) {
                entity.updateAABB();
                entity.environmentUpdate(time);
            }
        }
    }

    public Position getSpawn() {
        return new Position(pmf.spawnX, pmf.spawnY, pmf.spawnZ, this);
    }

    public Position getSafeSpawn() {
        int x = (int) Math.round(pmf.spawnX);
        int z = (int) Math.round(pmf.spawnZ);
        int y = (int) Math.round(pmf.spawnY);
        int startY = y;
        for (; y > 0; y--) {
            int below = getBlockId(x, y - 1, z);
            if (below != 0) {
                break;
            }
        }
        if (y == 0) {
            return new Position(x, startY, z, this);
        }
        for (; y < 128; y++) {
            if (getBlockId(x, y + 1, z) == 0 && getBlockId(x, y, z) == 0) {
                return new Position(x, y, z, this);
            }
        }
        return new Position(x, y, z, this);
    }

    public void setSpawn(double x, double y, double z) {
        pmf.spawnX = (float) x;
        pmf.spawnY = (float) y;
        pmf.spawnZ = (float) z;
    }

    public void save() {
        save(false);
    }

    /** Port of Level::save(). */
    public void save(boolean force) {
        if (server != null && !server.isSaveEnabled() && !force) {
            return;
        }
        if (worldDir != null) {
            List<Object> entityData = new ArrayList<>();
            for (Entity entity : entities.values()) {
                if (!entity.closed) {
                    entityData.add(entity.createSaveData());
                }
            }
            writeYaml(worldDir.resolve("entities.yml"), entityData);

            List<Object> tileData = new ArrayList<>();
            for (Tile tile : tiles.values()) {
                if (!tile.closed) {
                    tileData.add(tile.createSaveData());
                }
            }
            writeYaml(worldDir.resolve("tiles.yml"), tileData);

            double timeu = System.currentTimeMillis() / 1000.0;
            List<Object> updateData = new ArrayList<>();
            for (ScheduledUpdate up : scheduledUpdates.values()) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("x", up.x);
                entry.put("y", up.y);
                entry.put("z", up.z);
                entry.put("type", up.type);
                entry.put("delay", Math.max(1, (up.delay - timeu) * 20));
                updateData.add(entry);
            }
            writeYaml(worldDir.resolve("bupdates.yml"), updateData);
        }
        pmf.time = (int) time;
        pmf.saveAll();
        if (infinite) {
            // Reclaim clean chunks that nobody is near; entities and tiles keep their chunk.
            java.util.Set<Long> keep = new java.util.HashSet<>();
            int radius = 8;
            for (Player player : players) {
                Entity e = player.getEntity();
                if (e == null) {
                    continue;
                }
                int pcx = ((int) Math.floor(e.x)) >> 4;
                int pcz = ((int) Math.floor(e.z)) >> 4;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        keep.add(chunkKey(pcx + dx, pcz + dz));
                    }
                }
            }
            for (Entity e : entities.values()) {
                keep.add(chunkKey(((int) Math.floor(e.x)) >> 4, ((int) Math.floor(e.z)) >> 4));
            }
            for (Tile tile : tiles.values()) {
                keep.add(chunkKey(tile.x >> 4, tile.z >> 4));
            }
            pmf.unloadCleanChunks(keep);
        }
        nextSave = System.currentTimeMillis() / 1000.0 + 45;
    }

    public void setWorldDir(Path dir) {
        this.worldDir = dir;
    }

    public boolean isInfinite() {
        return infinite;
    }

    public void setInfinite(boolean infinite) {
        this.infinite = infinite;
    }

    /**
     * Attaches the on-demand generator used for chunks that are not on disk yet.
     * Passing null keeps the legacy finite-world behaviour (missing chunks stay empty).
     */
    public void setGenerator(LevelGenerator generator) {
        this.generator = generator;
        if (generator != null) {
            generator.init(this, new PhpRandom(pmf.seed));
        }
    }

    private void ensureChunkTerrain(int chunkX, int chunkZ) {
        if (pmf.chunkExists(chunkX, chunkZ)) {
            return;
        }
        pmf.beginChunkGeneration(chunkX, chunkZ);
        generator.generateChunk(chunkX, chunkZ);
        pmf.markGeneratedDirty(chunkX, chunkZ);
    }

    /**
     * Makes sure a chunk (and everything its features can spill into) is generated and
     * populated. Generation is deterministic per chunk, and features may write across
     * chunk borders, so first the 3x3 terrain exists, then the 3x3 feature passes run.
     * Before populating a chunk the terrain of its own 3x3 neighbours is ensured as well,
     * otherwise a tree near the border would create a partial neighbour chunk that would
     * later be mistaken for finished terrain.
     */
    public void ensureChunkPopulated(int chunkX, int chunkZ) {
        if (generator == null) {
            pmf.loadChunk(chunkX, chunkZ);
            return;
        }
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                ensureChunkTerrain(chunkX + dx, chunkZ + dz);
            }
        }
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int x = chunkX + dx;
                int z = chunkZ + dz;
                if (pmf.isChunkPopulated(x, z)) {
                    continue;
                }
                pmf.markPopulated(x, z);
                for (int nz = -1; nz <= 1; nz++) {
                    for (int nx = -1; nx <= 1; nx++) {
                        ensureChunkTerrain(x + nx, z + nz);
                    }
                }
                generator.populateChunk(x, z);
                pmf.markGeneratedDirty(x, z);
            }
        }
    }

    /** Port of the entity/tile restore part of LevelAPI::loadLevel(). */
    public void loadPersistence() {
        if (worldDir == null || server == null) {
            return;
        }
        loadEntities(worldDir.resolve("entities.yml"));
        loadTiles(worldDir.resolve("tiles.yml"));
        loadBlockUpdates(worldDir.resolve("bupdates.yml"));
    }

    /** Port of the bupdates.yml restore part of LevelAPI::loadLevel(). */
    private void loadBlockUpdates(Path file) {
        for (Map<String, Object> entry : readYamlList(file)) {
            if (!entry.containsKey("x")) {
                continue;
            }
            int type = intOf(entry.get("type"));
            if (type == BLOCK_UPDATE_RANDOM) {
                continue;
            }
            scheduleBlockUpdate(intOf(entry.get("x")), intOf(entry.get("y")), intOf(entry.get("z")),
                    type, doubleOf(entry.get("delay")));
        }
    }

    private void loadEntities(Path file) {
        for (Map<String, Object> entry : readYamlList(file)) {
            if (!entry.containsKey("id")) {
                break;
            }
            int id = intOf(entry.get("id"));
            double x = listDouble(entry.get("Pos"), 0);
            double y = listDouble(entry.get("Pos"), 1);
            double z = listDouble(entry.get("Pos"), 2);
            float yaw = (float) listDouble(entry.get("Rotation"), 0);
            float pitch = (float) listDouble(entry.get("Rotation"), 1);
            double speedX = doubleOf(entry.get("speedX"));
            double speedY = doubleOf(entry.get("speedY"));
            double speedZ = doubleOf(entry.get("speedZ"));

            io.nostalgiacore.entity.registry.EntityList.EntityInfo info =
                    io.nostalgiacore.entity.registry.EntityRegistry.getEntityInfo(id);
            if (info == null) {
                continue;
            }

            Map<String, Object> data;
            if (id == Entity.ENTITY_ITEM_TYPE) {
                // Item drops are rebuilt from the Pos/Rotation/Item fields only.
                data = new LinkedHashMap<>();
                data.put("x", x);
                data.put("y", y);
                data.put("z", z);
                data.put("yaw", (double) yaw);
                data.put("pitch", (double) pitch);
                if (entry.get("Item") instanceof Map<?, ?> itemMap) {
                    data.put("itemID", intOf(itemMap.get("id")));
                    data.put("meta", intOf(itemMap.get("Damage")));
                    data.put("stack", intOf(itemMap.get("Count")));
                }
            } else {
                data = new LinkedHashMap<>(entry);
                data.put("x", x);
                data.put("y", y);
                data.put("z", z);
                data.put("yaw", (double) yaw);
                data.put("pitch", (double) pitch);
                data.put("speedX", speedX);
                data.put("speedY", speedY);
                data.put("speedZ", speedZ);
            }
            try {
                Entity entity = server.getEntityManager().add(this, info.classType, id, data);
                if (entity == null) {
                    continue;
                }
                if (id == Entity.FALLING_SAND) {
                    entity.setHealth(intOf(entry.get("Health")), "generic");
                } else if (info.classType == Entity.ENTITY_OBJECT) {
                    entity.setHealth(1, "generic");
                } else if (id != Entity.ENTITY_ITEM_TYPE) {
                    entity.setHealth(intOf(entry.get("Health")), "generic");
                }
            } catch (RuntimeException e) {
                Console.warn("Could not load entity " + id + ": " + e.getMessage());
            }
        }
    }

    private void loadTiles(Path file) {
        for (Map<String, Object> entry : readYamlList(file)) {
            if (!entry.containsKey("id")) {
                break;
            }
            int id = tileCounter++;
            Tile tile = new Tile(this, id, String.valueOf(entry.get("id")),
                    intOf(entry.get("x")), intOf(entry.get("y")), intOf(entry.get("z")), entry);
            tiles.put(id, tile);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readYamlList(Path file) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (!Files.exists(file)) {
            return result;
        }
        try {
            Object parsed = Yaml.parse(Files.readString(file, StandardCharsets.UTF_8));
            if (parsed instanceof List<?> list) {
                for (Object element : list) {
                    if (element instanceof Map<?, ?> map) {
                        result.add((Map<String, Object>) map);
                    }
                }
            }
        } catch (IOException e) {
            Console.warn("Could not read " + file.getFileName() + " in \"" + name + "\": " + e.getMessage());
        }
        return result;
    }

    private void writeYaml(Path file, List<Object> data) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, Yaml.dump(data), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Console.warn("Could not save " + file.getFileName() + " in \"" + name + "\": " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : new LinkedHashMap<>();
    }

    private static int intOf(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static double doubleOf(Object value) {
        return value instanceof Number number ? number.doubleValue() : 0;
    }

    private static double listDouble(Object value, int index) {
        if (value instanceof List<?> list && index < list.size() && list.get(index) instanceof Number number) {
            return number.doubleValue();
        }
        return 0;
    }
}
