package io.nostalgiacore.world;

import io.nostalgiacore.Server;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.material.Block;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Item;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.MtRandom;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/world/Explosion.php. */
public class Explosion {
    public static boolean enableExplosions = true;

    public Level level;
    public Entity source;
    public double size;
    public final Map<Integer, Integer> affectedBlocks = new LinkedHashMap<>();
    public double stepLen = 0.3;
    private final int rays = 16;

    public Explosion(Entity center, double size) {
        this.level = center.level;
        this.source = center;
        this.size = Math.max(size, 0);
    }

    public void subExpl(int i, int mRays, int j, int k) {
        double vx = (double) i / mRays * 2 - 1;
        double vy = (double) j / mRays * 2 - 1;
        double vz = (double) k / mRays * 2 - 1;
        double vlen = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vlen != 0) {
            vx = vx / vlen * stepLen;
            vy = vy / vlen * stepLen;
            vz = vz / vlen * stepLen;
        } else {
            vx = vy = vz = 0;
        }

        double px = source.x;
        double py = source.y;
        double pz = source.z;
        for (double blastForce = size * (MtRandom.mtRand(700, 1300) / 1000.0); blastForce > 0; blastForce -= stepLen * 0.75) {
            int bx = (int) Math.floor(px);
            int by = (int) Math.floor(py);
            int bz = (int) Math.floor(pz);
            int[] BIDM = level.getBlock(bx, by, bz);
            int blockID = BIDM[0];
            int blockMeta = BIDM[1];
            if (blockID > 0) {
                int index = (bx << 16) + (bz << 8) + by;
                BlockRegistry.Def def = BlockRegistry.getDef(blockID);
                double hardness = def == null ? 0 : def.hardness;
                blastForce -= (hardness / 5 + 0.3) * stepLen;
                if (blastForce > 0) {
                    if (!affectedBlocks.containsKey(index)) {
                        affectedBlocks.put(index, blockID << 8 | blockMeta);
                    }
                }
            }
            px += vx;
            py += vy;
            pz += vz;
        }
    }

    public boolean explode() {
        double radius = 2 * size;
        Server server = level.server != null ? level.server : Server.current;
        if (!enableExplosions) {
            for (Entity entity : server.getEntityManager().getRadius(source, radius + 1)) {
                double distance = distance(entity);
                double distByRad = distance / size;
                if (distByRad <= 1 && distance != 0) {
                    double diffX = (entity.x - source.x) / distance;
                    double diffY = (entity.y + entity.getEyeHeight() - source.y) / distance;
                    double diffZ = (entity.z - source.z) / distance;
                    double impact = (1 - distByRad) * 0.5;
                    int damage = (int) ((impact * impact + impact) * 8 * size + 1);
                    if (damage > 0) {
                        entity.harm(damage, "explosion");
                        entity.speedX = diffX * impact;
                        entity.speedY = diffY * impact;
                        entity.speedZ = diffZ * impact;
                        if (entity.isPlayer()) {
                            Packets.SetEntityMotionPacket pk = new Packets.SetEntityMotionPacket();
                            pk.eid = 0;
                            pk.speedX = (float) entity.speedX;
                            pk.speedY = (float) entity.speedY;
                            pk.speedZ = (float) entity.speedZ;
                            entity.player.dataPacket(pk);
                        }
                    }
                }
            }
            Packets.ExplodePacket pk = new Packets.ExplodePacket();
            pk.x = (float) source.x;
            pk.y = (float) source.y;
            pk.z = (float) source.z;
            pk.radius = (float) size;
            pk.records = new ArrayList<>();
            server.getPlayerManager().broadcastPacket(level.getPlayers(), pk);
            return false;
        }

        Map<String, Object> explosionData = new LinkedHashMap<>();
        explosionData.put("level", level);
        explosionData.put("source", source);
        explosionData.put("size", size);
        if (size < 0.1 || server.dhandle("entity.explosion", explosionData) == Boolean.FALSE) {
            return false;
        }

        int mRays = rays - 1;
        int i = 0;
        for (int j = 0; j <= mRays; ++j) {
            for (int k = 0; k <= mRays; ++k) {
                subExpl(i, mRays, j, k);
            }
        }
        i = mRays;
        for (int j = 0; j <= mRays; ++j) {
            for (int k = 0; k <= mRays; ++k) {
                subExpl(i, mRays, j, k);
            }
        }

        int j2 = 0;
        for (int i2 = 1; i2 < mRays; ++i2) {
            for (int k = 0; k <= mRays; ++k) {
                subExpl(i2, mRays, j2, k);
            }
        }

        j2 = mRays;
        for (int i2 = 1; i2 < mRays; ++i2) {
            for (int k = 0; k <= mRays; ++k) {
                subExpl(i2, mRays, j2, k);
            }
        }

        int k2 = 0;
        for (int i2 = 1; i2 < mRays; ++i2) {
            for (int j3 = 1; j3 < mRays; ++j3) {
                subExpl(i2, mRays, j3, k2);
            }
        }
        k2 = mRays;
        for (int i2 = 1; i2 < mRays; ++i2) {
            for (int j3 = 1; j3 < mRays; ++j3) {
                subExpl(i2, mRays, j3, k2);
            }
        }

        List<Integer> send = new ArrayList<>();
        for (Entity entity : server.getEntityManager().getRadius(source, radius)) {
            double distance = distance(entity);
            double distByRad = distance / size;
            if (distByRad <= 1 && distance != 0) {
                double diffX = (entity.x - source.x) / distance;
                double diffY = (entity.y + entity.getEyeHeight() - source.y) / distance;
                double diffZ = (entity.z - source.z) / distance;
                double impact = (1 - distByRad) * 0.5;
                int damage = (int) ((impact * impact + impact) * 8 * size + 1);
                if (damage > 0) {
                    entity.harm(damage, "explosion");
                    entity.speedX = diffX * impact;
                    entity.speedY = diffY * impact;
                    entity.speedZ = diffZ * impact;
                    if (entity.isPlayer()) {
                        Packets.SetEntityMotionPacket pk = new Packets.SetEntityMotionPacket();
                        pk.eid = 0;
                        pk.speedX = (float) entity.speedX;
                        pk.speedY = (float) entity.speedY;
                        pk.speedZ = (float) entity.speedZ;
                        entity.player.dataPacket(pk);
                    }
                }
            }
        }

        Item air = BlockRegistry.getItem(Material.AIR, 0, 1);
        for (Map.Entry<Integer, Integer> entry : affectedBlocks.entrySet()) {
            int xyz = entry.getKey();
            int idm = entry.getValue();
            int id = idm >> 8 & 0xff;
            int meta = idm & 0x0f;
            int x = xyz >> 16;
            int z = xyz >> 8 & 0xff;
            int y = xyz & 0xff;

            Map<String, Object> blockData = new LinkedHashMap<>();
            blockData.put("x", x);
            blockData.put("y", y);
            blockData.put("z", z);
            blockData.put("id", id);
            blockData.put("meta", meta);
            blockData.put("level", level);
            if (server.dhandle("block.explosion", blockData) == Boolean.FALSE) {
                continue;
            }

            if (id == Material.TNT) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("x", x + 0.5);
                data.put("y", y + 0.5);
                data.put("z", z + 0.5);
                data.put("power", 4);
                data.put("fuse", MtRandom.mtRand(10, 30));
                Entity e = server.getEntityManager().add(level, Entity.ENTITY_OBJECT, Entity.OBJECT_PRIMEDTNT, data);
                server.getEntityManager().spawnToAll(e);
            } else if (MtRandom.mtRand(0, 10000) < ((1 / size) * 10000)) {
                Block block = BlockRegistry.get(id, meta);
                block.position(level, x, y, z);
                List<int[]> dropz = block.getDrops(air, null);
                if (dropz != null) {
                    for (int[] drop : dropz) {
                        server.getEntityManager().drop(new Position(x + 0.5, y, z + 0.5, level),
                                BlockRegistry.getItem(drop[0], drop[1], drop[2]));
                    }
                }
            }
            level.fastSetBlockUpdate(x, y, z, 0, 0, true);
            send.add(xyz);
        }

        Packets.ExplodePacket pk = new Packets.ExplodePacket();
        pk.x = (float) source.x;
        pk.y = (float) source.y;
        pk.z = (float) source.z;
        pk.radius = (float) size;
        pk.records = send;
        server.getPlayerManager().broadcastPacket(level.getPlayers(), pk);
        return true;
    }

    private double distance(Entity entity) {
        double dx = entity.x - source.x;
        double dy = entity.y - source.y;
        double dz = entity.z - source.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
