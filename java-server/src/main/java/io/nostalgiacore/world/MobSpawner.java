package io.nostalgiacore.world;

import io.nostalgiacore.Server;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.entity.Living;
import io.nostalgiacore.util.MtRandom;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Port of src/world/MobSpawner.php. */
public class MobSpawner {
    public static boolean spawnAnimals = false;
    public static boolean spawnMobs = false;
    public static int maxMobsNearPlayerAtOnce = 10;
    public static int MOB_LIMIT = 50;

    public Level level;
    public int totalMobsPerPlayer;
    public final Map<Integer, Set<Integer>> playerAffectedEIDS = new LinkedHashMap<>();
    public final Map<Integer, Integer> entityAffectedPlayers = new LinkedHashMap<>();

    public MobSpawner(Level level) {
        this.level = level;
    }

    private Server server() {
        return level.server != null ? level.server : Server.current;
    }

    public int countEntities() {
        return level.totalMobsAmount;
    }

    public boolean checkDespawn(Living living) {
        Integer playerID = entityAffectedPlayers.get(living.eid);
        if (playerID == null) {
            return false;
        }
        Entity player = level.getEntity(playerID);
        if (player == null) {
            return true;
        }
        double diffX = living.x - player.x;
        double diffZ = living.z - player.z;
        double dist = diffX * diffX + diffZ * diffZ;
        if (dist <= 512) {
            return false;
        }
        return dist > 4096 || MtRandom.mtRand((int) dist, 4096) == (int) dist;
    }

    public boolean handle() {
        if (countEntities() > MOB_LIMIT || level.getPlayers().isEmpty()) {
            return false;
        }
        int svd = totalMobsPerPlayer;
        this.totalMobsPerPlayer = (int) Math.min(Math.ceil((double) MOB_LIMIT / level.getPlayers().size()), maxMobsNearPlayerAtOnce);
        if (svd != totalMobsPerPlayer) {
            io.nostalgiacore.util.Console.debug("Changed total mobs per player from " + svd + " to " + totalMobsPerPlayer + ".");
        }
        return spawnMobs();
    }

    public boolean spawnMobs() {
        String phase = getPhase(level);
        int type;
        int baby;
        boolean grassOnly;
        if (spawnAnimals && (phase.equals("day") || phase.equals("sunrise"))) {
            type = MtRandom.mtRand(10, 13);
            baby = 0;
            grassOnly = true;
        } else if (spawnMobs && (phase.equals("night") || phase.equals("sunset")) && server().getDifficulty() > 0) {
            type = MtRandom.mtRand(32, 35);
            baby = 2;
            grassOnly = false;
        } else {
            return false;
        }

        for (io.nostalgiacore.game.Player player : level.getPlayers()) {
            Entity pentity = player.getEntity();
            if (pentity == null) {
                continue;
            }
            Set<Integer> affected = playerAffectedEIDS.get(pentity.eid);
            if (affected != null && affected.size() > totalMobsPerPlayer) {
                continue;
            }

            int x = MtRandom.mtRand((int) (pentity.x - 32), (int) (pentity.x + 32));
            int z = MtRandom.mtRand((int) (pentity.z - 32), (int) (pentity.z + 32));
            double diffX = x - pentity.x;
            double diffZ = z - pentity.z;
            double dist = diffX * diffX + diffZ * diffZ;
            if (dist < 768) {
                continue;
            }

            int cnt = MtRandom.mtRand(1, 3);

            for (int i = 0; i < cnt; ++i) {
                int xMob = x + MtRandom.mtRand(-3, 3);
                int zMob = z + MtRandom.mtRand(-3, 3);

                int y = getSafeY(xMob, zMob, grassOnly, type >= 32 && type <= 36 && type != 35);
                if (y < 0) {
                    continue;
                }

                Map<String, Object> data = genPosData(xMob, y + 0.5, zMob);
                if (baby != 2) {
                    data.put("IsBaby", baby != 0);
                }

                Entity e = server().getEntityManager().add(level, Entity.ENTITY_MOB, type, data);

                if (e instanceof Entity) {
                    server().getEntityManager().spawnToAll(e);
                    io.nostalgiacore.util.Console.debug(type + " spawned at " + xMob + ", " + y + ", " + zMob);
                }
                playerAffectedEIDS.computeIfAbsent(pentity.eid, k -> new LinkedHashSet<>()).add(e.eid);
                entityAffectedPlayers.put(e.eid, pentity.eid);
            }
        }
        return true;
    }

    private Map<String, Object> genPosData(int x, double y, int z) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("x", x + 0.5);
        data.put("y", y);
        data.put("z", z + 0.5);
        return data;
    }

    protected int getSafeY(int x, int z, boolean grassOnly, boolean highMob) {
        List<Integer> allowed = new ArrayList<>();
        for (int y = 0; y < 128; ++y) {
            int b = level.getBlockId(x, y, z);
            int b2 = level.getBlockId(x, y + 1, z);
            int b1 = level.getBlockId(x, y - 1, z);
            if (!level.isSolidBlock(b) && !level.isLiquid(b)
                    && (level.isSolidBlock(b1) && (!grassOnly || b1 == io.nostalgiacore.material.Material.GRASS)
                    && (!highMob || !level.isSolidBlock(b2) && !level.isLiquid(b2)))) {
                allowed.add(y);
            }
        }
        return allowed.isEmpty() ? -1 : allowed.get(MtRandom.mtRand(0, allowed.size() - 1));
    }

    /** Port of TimeAPI::getPhase(). */
    public static String getPhase(Level level) {
        int time = level.getTime() % 19200;
        if (time < 9500) {
            return "day";
        } else if (time < 10900) {
            return "sunset";
        } else if (time < 17800) {
            return "night";
        }
        return "sunrise";
    }
}
