package io.nostalgiacore.material;

import io.nostalgiacore.Server;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;

/**
 * Port of src/material/block/LiquidBlock.php, LiquidBlockDynamic.php and
 * LiquidBlockStatic.php. The PHP classes keep the liquid id in a static
 * `$blockID`, here it is passed explicitly to every helper.
 */
public final class LiquidBlock {
    private LiquidBlock() {
    }

    /** Port of LiquidBlockDynamic::$sourcesAround. */
    private static int sourcesAround;
    /** Port of LiquidBlockDynamic::$spread. */
    private static final int[] spread = new int[4];
    /** Port of LiquidBlockDynamic::$blockID (id of the liquid being simulated). */
    private static int blockID;

    public static boolean isWater(int id) {
        return id == Material.WATER || id == Material.STILL_WATER;
    }

    public static boolean isLava(int id) {
        return id == Material.LAVA || id == Material.STILL_LAVA;
    }

    public static boolean isLiquid(int id) {
        return isWater(id) || isLava(id);
    }

    /** Port of WaterBlock/LavaBlock/StillWaterBlock/StillLavaBlock::getTickDelay(). */
    public static int getTickDelay(int id) {
        return isWater(id) ? 5 : 30;
    }

    /** Port of LiquidBlock::getDepth(). */
    public static int getDepth(Level level, int x, int y, int z, int liquidId) {
        int[] idm = level.getBlock(x, y, z);
        int id = idm[0];
        if (isWater(liquidId) && isWater(id) || isLava(liquidId) && isLava(id)) {
            return idm[1];
        }
        return -1;
    }

    /** Port of LiquidBlock::updateLiquid(): lava touching water turns into stone. */
    public static void updateLiquid(Level level, int x, int y, int z) {
        int[] idm = level.getBlock(x, y, z);
        if (!isLava(idm[0])) {
            return;
        }
        int meta = idm[1];
        int zNeg = level.getBlockId(x, y, z - 1);
        int zPos = level.getBlockId(x, y, z + 1);
        int xNeg = level.getBlockId(x - 1, y, z);
        int xPos = level.getBlockId(x + 1, y, z);
        int yPos = level.getBlockId(x, y + 1, z);
        if (isWater(zNeg) || isWater(zPos) || isWater(xNeg) || isWater(xPos) || isWater(yPos)) {
            int replacement = meta != 0 ? Material.COBBLESTONE : Material.OBSIDIAN;
            level.fastSetBlockUpdate(x, y, z, replacement, 0, false, true);
        }
    }

    /** Port of LiquidBlockDynamic::setStatic(). */
    public static void setStatic(Level level, int x, int y, int z, int liquidId) {
        int meta = level.getBlock(x, y, z)[1];
        level.fastSetBlockUpdate(x, y, z, liquidId + 1, meta, false, false);
    }

    /** Port of LiquidBlockStatic::setDynamic(). */
    public static void setDynamic(Level level, int x, int y, int z) {
        int[] idm = level.getBlock(x, y, z);
        level.fastSetBlockUpdate(x, y, z, idm[0] - 1, idm[1], false, false);
    }

    /** Port of LiquidBlockDynamic::isWaterBlocking(). */
    public static boolean isWaterBlocking(Level level, int x, int y, int z) {
        int id = level.getBlockId(x, y, z);
        if (id == Material.AIR) {
            return false;
        }
        if (id == Material.WOOD_DOOR_BLOCK || id == Material.SIGN_POST || id == Material.WALL_SIGN
                || id == Material.LADDER || id == Material.SUGARCANE_BLOCK) {
            return true;
        }
        if (id == Material.CARPET || id == Material.SNOW_LAYER || id == Material.RAIL
                || id == Material.POWERED_RAIL) {
            return false;
        }
        return level.isSolidBlock(id);
    }

    /** Port of LiquidBlockDynamic::canSpreadTo(). */
    public static boolean canSpreadTo(Level level, int x, int y, int z, int liquidId) {
        int id = level.getBlockId(x, y, z);
        if (isLava(id)) {
            return false;
        }
        if (liquidId == Material.WATER && isWater(id)) {
            return false;
        }
        return !isWaterBlocking(level, x, y, z);
    }

    /** Port of LiquidBlockDynamic::getHighest(). */
    public static int getHighest(Level level, int x, int y, int z, int highest, int liquidId) {
        int depth = getDepth(level, x, y, z, liquidId);
        if (depth < 0) {
            return highest;
        }
        if (depth == 0) {
            ++sourcesAround;
        }
        if (depth >= 8) {
            depth = 0;
        }
        return highest >= 0 && depth >= highest ? highest : depth;
    }

    /** Port of LiquidBlockDynamic::getSpread(). */
    public static boolean[] getSpread(Level level, int x, int y, int z, int liquidId) {
        for (int i = 0; i < 4; ++i) {
            spread[i] = 1000;
            int xs = x;
            int zs = z;
            switch (i) {
                case 0 -> --xs;
                case 1 -> ++xs;
                case 2 -> --zs;
                default -> ++zs;
            }
            if (isWaterBlocking(level, xs, y, zs)) {
                continue;
            }
            int[] idm = level.getBlock(xs, y, zs);
            if (((liquidId == Material.WATER && isWater(idm[0]))
                    || (liquidId == Material.LAVA && isLava(idm[0]))) && idm[1] == 0) {
                continue;
            }
            if (!isWaterBlocking(level, xs, y - 1, zs)) {
                spread[i] = 0;
            } else {
                spread[i] = getSlopeDistance(level, xs, y, zs, 1, i, liquidId);
            }
        }
        int min = spread[0];
        for (int k = 1; k < 4; ++k) {
            if (spread[k] < min) {
                min = spread[k];
            }
        }
        boolean[] flags = new boolean[4];
        for (int i = 0; i < 4; ++i) {
            flags[i] = min == spread[i];
        }
        return flags;
    }

    /** Port of LiquidBlockDynamic::getSlopeDistance(). */
    private static int getSlopeDistance(Level level, int x, int y, int z, int l, int i1, int liquidId) {
        int j1 = 1000;
        for (int k1 = 0; k1 < 4; ++k1) {
            if (k1 == 0 && i1 == 1 || k1 == 1 && i1 == 0 || k1 == 2 && i1 == 3 || k1 == 3 && i1 == 2) {
                continue;
            }
            int xs = x;
            int zs = z;
            switch (k1) {
                case 0 -> --xs;
                case 1 -> ++xs;
                case 2 -> --zs;
                default -> ++zs;
            }
            if (isWaterBlocking(level, xs, y, zs)) {
                continue;
            }
            int[] idm = level.getBlock(xs, y, zs);
            if (((liquidId == Material.WATER && isWater(idm[0]))
                    || (liquidId == Material.LAVA && isLava(idm[0]))) && idm[1] == 0) {
                continue;
            }
            if (!isWaterBlocking(level, xs, y - 1, zs)) {
                return l;
            }
            if (l >= 4) {
                continue;
            }
            int k2 = getSlopeDistance(level, xs, y, zs, l + 1, k1, liquidId);
            if (k2 < j1) {
                j1 = k2;
            }
        }
        return j1;
    }

    /** Port of LiquidBlockDynamic::trySpreadTo(). */
    public static void trySpreadTo(Level level, int x, int y, int z, int meta, int liquidId) {
        if (!canSpreadTo(level, x, y, z, liquidId)) {
            return;
        }
        int[] idm = level.getBlock(x, y, z);
        if (idm[0] > 0 && !(isLava(idm[0]) && isLava(liquidId))) {
            java.util.List<int[]> drops = BlockRegistry.get(idm[0], idm[1])
                    .getDrops(BlockRegistry.getItem(Material.AIR, 0, 0), null);
            Server server = Server.current;
            if (server != null) {
                for (int[] drop : drops) {
                    server.getEntityManager().dropRawPos(level, x, y, z,
                            BlockRegistry.getItem(drop[0], drop[1], drop[2]), 0, 0, 0);
                }
            }
        }
        level.fastSetBlockUpdate(x, y, z, liquidId, meta, false, true);
    }

    /** Port of LiquidBlockDynamic::onPlace(). */
    public static void onPlace(Level level, int x, int y, int z, int liquidId) {
        updateLiquid(level, x, y, z);
        if (level.getBlockId(x, y, z) == liquidId) {
            level.scheduleBlockUpdate(x, y, z, Level.BLOCK_UPDATE_SCHEDULED, getTickDelay(liquidId));
        }
    }

    /** Port of LiquidBlockDynamic::onUpdate(). */
    public static boolean onUpdate(Level level, int x, int y, int z, int type, int liquidId) {
        blockID = liquidId;
        int depth = getDepth(level, x, y, z, liquidId);
        int flowAdd = liquidId == Material.LAVA ? 2 : 1;
        boolean flag = true;

        if (depth > 0) {
            sourcesAround = 0;
            int highest = getHighest(level, x - 1, y, z, -100, liquidId);
            highest = getHighest(level, x + 1, y, z, highest, liquidId);
            highest = getHighest(level, x, y, z - 1, highest, liquidId);
            highest = getHighest(level, x, y, z + 1, highest, liquidId);
            int j1 = highest + flowAdd;
            if (j1 >= 8 || highest < 0) {
                j1 = -1;
            }
            int l1 = getDepth(level, x, y + 1, z, liquidId);
            if (l1 >= 0) {
                j1 = l1 >= 8 ? l1 : l1 + 8;
            }
            if (sourcesAround >= 2 && liquidId == Material.WATER) {
                int idBot = level.getBlockId(x, y - 1, z);
                if (idBot > 0) {
                    if (level.isSolidBlock(idBot)
                            || (isWater(idBot) && level.getBlock(x, y, z)[1] == 0)) {
                        j1 = 0;
                    }
                }
            }
            if (j1 != depth) {
                depth = j1;
                if (depth < 0) {
                    level.fastSetBlockUpdate(x, y, z, 0, 0, false, true);
                } else {
                    level.fastSetBlockUpdateMeta(x, y, z, depth, true);
                    level.scheduleBlockUpdate(x, y, z, Level.BLOCK_UPDATE_SCHEDULED, getTickDelay(liquidId));
                    level.updateNeighborsAt(x, y, z, liquidId);
                }
            } else if (flag) {
                setStatic(level, x, y, z, liquidId);
            }
        } else {
            setStatic(level, x, y, z, liquidId);
        }

        if (canSpreadTo(level, x, y - 1, z, liquidId)) {
            level.fastSetBlockUpdate(x, y - 1, z, liquidId,
                    (depth >= 8 ? depth : depth + 8) & 0xf, false, true);
        } else if (depth >= 0 && (depth == 0 || isWaterBlocking(level, x, y - 1, z))) {
            boolean[] flags = getSpread(level, x, y, z, liquidId);
            int k1 = depth >= 8 ? 1 : depth + flowAdd;
            if (k1 >= 8) {
                return true;
            }
            if (flags[0]) {
                trySpreadTo(level, x - 1, y, z, k1, liquidId);
            }
            if (flags[1]) {
                trySpreadTo(level, x + 1, y, z, k1, liquidId);
            }
            if (flags[2]) {
                trySpreadTo(level, x, y, z - 1, k1, liquidId);
            }
            if (flags[3]) {
                trySpreadTo(level, x, y, z + 1, k1, liquidId);
            }
        }
        return true;
    }

    /** Port of LiquidBlock::neighborChanged() and LiquidBlockStatic::neighborChanged(). */
    public static void neighborChanged(Level level, int x, int y, int z, int oldID, int liquidId) {
        if (isWater(liquidId) && liquidId == Material.STILL_WATER
                || isLava(liquidId) && liquidId == Material.STILL_LAVA) {
            int before = level.getBlockId(x, y, z);
            updateLiquid(level, x, y, z);
            if (before == level.getBlockId(x, y, z)) {
                setDynamic(level, x, y, z);
            }
            return;
        }
        updateLiquid(level, x, y, z);
    }
}
