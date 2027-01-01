package io.nostalgiacore.material;

import io.nostalgiacore.Server;
import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.Position;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Port of the per block StaticBlock::neighborChanged()/onRandomTick() methods
 * (src/material/block/**). Block keeps a single switch based implementation,
 * this class holds the update/react code that used to live in each block class.
 */
public final class BlockUpdate {
    private BlockUpdate() {
    }

    /** Port of Level::$randomUpdateBlocks. */
    public static boolean isRandomUpdateBlock(int id) {
        return switch (id) {
            case Material.FIRE, Material.FARMLAND, Material.GLOWING_REDSTONE_ORE, Material.BEETROOT_BLOCK,
                 Material.SAPLING, Material.CACTUS, Material.CARROT_BLOCK, Material.MELON_STEM,
                 Material.POTATO_BLOCK, Material.PUMPKIN_STEM, Material.SUGARCANE_BLOCK, Material.WHEAT_BLOCK,
                 Material.DIRT, Material.GRASS, Material.ICE, Material.LEAVES -> true;
            default -> false;
        };
    }

    // ------------------------------------------------------------- helpers

    private static boolean transparent(Level level, int x, int y, int z) {
        return BlockRegistry.get(level.getBlockId(x, y, z), 0).isTransparent();
    }

    private static boolean flowable(Level level, int x, int y, int z) {
        return BlockRegistry.get(level.getBlockId(x, y, z), 0).isFlowable();
    }

    private static void drop(Level level, double x, double y, double z, int id, int meta, int count) {
        Server server = Server.current;
        if (server == null) {
            return;
        }
        server.getEntityManager().drop(new Position(x, y, z, level), BlockRegistry.getItem(id, meta, count));
    }

    private static void remove(Level level, int x, int y, int z, boolean updateBlocksAround) {
        level.fastSetBlockUpdate(x, y, z, 0, 0, false, updateBlocksAround);
    }

    // ----------------------------------------------------- neighborChanged

    public static void neighborChanged(Level level, int x, int y, int z, int id, int meta) {
        switch (id) {
            case Material.WOOD_DOOR_BLOCK, Material.IRON_DOOR_BLOCK -> door(level, x, y, z);
            case Material.TORCH -> torch(level, x, y, z, meta);
            case Material.LADDER -> ladder(level, x, y, z, meta);
            case Material.SIGN_POST -> signPost(level, x, y, z);
            case Material.WALL_SIGN -> wallSign(level, x, y, z, meta);
            case Material.TRAPDOOR -> trapdoor(level, x, y, z, meta);
            case Material.FIRE -> fire(level, x, y, z);
            case Material.CAKE -> cake(level, x, y, z);
            case Material.CARPET -> carpet(level, x, y, z, id, meta);
            case Material.FARMLAND -> farmlandNeighbor(level, x, y, z);
            case Material.RAIL, Material.POWERED_RAIL -> rail(level, x, y, z, id, meta);
            case Material.SNOW_LAYER -> snowLayer(level, x, y, z);
            case Material.BEETROOT_BLOCK, Material.CARROT_BLOCK, Material.POTATO_BLOCK, Material.WHEAT_BLOCK ->
                    crop(level, x, y, z, id);
            case Material.MELON_STEM, Material.PUMPKIN_STEM -> stemNeighbor(level, x, y, z, id);
            case Material.BROWN_MUSHROOM -> mushroom(level, x, y, z, Material.BROWN_MUSHROOM);
            case Material.RED_MUSHROOM -> mushroom(level, x, y, z, Material.RED_MUSHROOM);
            case Material.DEAD_BUSH -> deadBush(level, x, y, z);
            case Material.CYAN_FLOWER, Material.DANDELION -> flower(level, x, y, z);
            case Material.SAPLING -> saplingNeighbor(level, x, y, z, id, meta);
            case Material.TALL_GRASS -> tallGrass(level, x, y, z);
            case Material.SUGARCANE_BLOCK -> sugarcaneNeighbor(level, x, y, z);
            case Material.CACTUS -> cactusNeighbor(level, x, y, z);
            case Material.LEAVES -> leavesNeighbor(level, x, y, z, id, meta);
            case Material.BED_BLOCK -> bed(level, x, y, z);
            default -> {
                if (BlockRegistry.get(id, meta).hasPhysics()) {
                    falling(level, x, y, z, id);
                }
            }
        }
    }

    /** Port of GenericBlock::neighborChanged() (falling sand/gravel). */
    private static void falling(Level level, int x, int y, int z, int id) {
        int down = level.getBlockId(x, y - 1, z);
        if (down == Material.AIR || LiquidBlock.isLiquid(down)) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("x", x + 0.5);
            data.put("y", y - 0.5);
            data.put("z", z + 0.5);
            data.put("Tile", id);
            Server server = Server.current;
            level.fastSetBlockUpdate(x, y, z, 0, 0, false, true);
            if (server != null) {
                Entity e = server.getEntityManager().add(level, Entity.ENTITY_FALLING, Entity.FALLING_SAND, data);
                if (e != null) {
                    server.getEntityManager().spawnToAll(e);
                }
            }
        }
    }

    /** Port of DoorBlock::neighborChanged() (the original reads the id after clearing, so it never drops). */
    private static void door(Level level, int x, int y, int z) {
        if (level.getBlockId(x, y - 1, z) == Material.AIR) {
            level.fastSetBlockUpdate(x, y, z, 0, 0);
            int top = level.getBlockId(x, y + 1, z);
            if (top == Material.IRON_DOOR_BLOCK || top == Material.WOOD_DOOR_BLOCK) {
                level.fastSetBlockUpdate(x, y + 1, z, 0, 0);
            }
        }
    }

    /** Port of TorchBlock::neighborChanged(). */
    private static void torch(Level level, int x, int y, int z, int side) {
        int attach = switch (side) {
            case 1 -> level.getBlockId(x - 1, y, z);
            case 2 -> level.getBlockId(x + 1, y, z);
            case 3 -> level.getBlockId(x, y, z - 1);
            case 4 -> level.getBlockId(x, y, z + 1);
            default -> level.getBlockId(x, y - 1, z);
        };
        if (BlockRegistry.get(attach, 0).isTransparent() && !(side == 0 && attach == Material.FENCE)) {
            drop(level, x, y, z, Material.TORCH, 0, 1);
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of LadderBlock::neighborChanged(). */
    private static void ladder(Level level, int x, int y, int z, int side) {
        int attached = switch (side) {
            case 3 -> level.getBlockId(x, y, z - 1);
            case 2 -> level.getBlockId(x, y, z + 1);
            case 5 -> level.getBlockId(x - 1, y, z);
            case 4 -> level.getBlockId(x + 1, y, z);
            default -> 0;
        };
        if (attached == Material.AIR) {
            drop(level, x, y, z, Material.LADDER, 0, 1);
            remove(level, x, y, z, true);
        }
    }

    /** Port of SignPostBlock::neighborChanged(). */
    private static void signPost(Level level, int x, int y, int z) {
        if (level.getBlockId(x, y - 1, z) == Material.AIR) {
            drop(level, x, y, z, Material.SIGN, 0, 1);
            level.fastSetBlockUpdate(x, y, z, 0, 0, true, true);
        }
    }

    /** Port of WallSignBlock::neighborChanged(). */
    private static void wallSign(Level level, int x, int y, int z, int meta) {
        int attached = switch (meta) {
            case 2 -> level.getBlockId(x, y, z + 1);
            case 3 -> level.getBlockId(x, y, z - 1);
            case 4 -> level.getBlockId(x + 1, y, z);
            case 5 -> level.getBlockId(x - 1, y, z);
            default -> Material.WALL_SIGN;
        };
        if (!level.isSolidBlock(attached) && attached != Material.SIGN_POST && attached != Material.WALL_SIGN) {
            level.fastSetBlockUpdate(x, y, z, 0, 0, true, true);
            drop(level, x + 0.5, y + 0.5, z + 0.5, Material.SIGN, 0, 1);
        }
    }

    /** Port of TrapdoorBlock::neighborChanged(). */
    private static void trapdoor(Level level, int x, int y, int z, int meta) {
        int attach = switch (meta) {
            case 0, 4 -> level.getBlockId(x, y, z + 1);
            case 1, 5 -> level.getBlockId(x, y, z - 1);
            case 2, 6 -> level.getBlockId(x + 1, y, z);
            case 3, 7 -> level.getBlockId(x - 1, y, z);
            default -> 0;
        };
        if (attach == Material.AIR) {
            drop(level, x, y, z, Material.TRAPDOOR, 0, 1);
            remove(level, x, y, z, true);
        }
    }

    /** Port of FireBlock::neighborChanged(). */
    private static void fire(Level level, int x, int y, int z) {
        if (!level.isSolidBlock(level.getBlockId(x, y - 1, z))) {
            remove(level, x, y, z, true);
        }
    }

    /** Port of CakeBlock::neighborChanged(). */
    private static void cake(Level level, int x, int y, int z) {
        if (level.getBlockId(x, y - 1, z) == Material.AIR) {
            remove(level, x, y, z, true);
        }
    }

    /** Port of CarpetBlock::neighborChanged(). */
    private static void carpet(Level level, int x, int y, int z, int id, int meta) {
        if (level.getBlockId(x, y - 1, z) == Material.AIR) {
            drop(level, x + 0.5, y, z + 0.5, id, meta, 1);
            remove(level, x, y, z, true);
        }
    }

    /** Port of FarmlandBlock::neighborChanged(). */
    private static void farmlandNeighbor(Level level, int x, int y, int z) {
        if (!transparent(level, x, y + 1, z)) {
            level.fastSetBlockUpdate(x, y, z, Material.DIRT, 0, false, true);
        }
    }

    /** Port of RailBaseBlock::neighborChanged(). */
    private static void rail(Level level, int x, int y, int z, int id, int meta) {
        if (id == Material.POWERED_RAIL) {
            meta &= 7;
        }
        if (level.getBlockId(x, y - 1, z) == 0
                || (meta == 2 && level.getBlockId(x + 1, y, z) == 0)
                || (meta == 3 && level.getBlockId(x - 1, y, z) == 0)
                || (meta == 4 && level.getBlockId(x, y, z - 1) == 0)
                || (meta == 5 && level.getBlockId(x, y, z + 1) == 0)) {
            remove(level, x, y, z, true);
            drop(level, x, y, z, id, meta, 1);
        }
    }

    /** Port of SnowLayerBlock::neighborChanged(). */
    private static void snowLayer(Level level, int x, int y, int z) {
        if (level.getBlockId(x, y - 1, z) == Material.AIR) {
            remove(level, x, y, z, true);
        }
    }

    /** Port of WheatBlock/CarrotBlock/PotatoBlock/BeetrootBlock::neighborChanged(). */
    private static void crop(Level level, int x, int y, int z, int id) {
        if (level.getBlockId(x, y - 1, z) != Material.FARMLAND) {
            int dropId = switch (id) {
                case Material.CARROT_BLOCK -> Material.CARROT;
                case Material.POTATO_BLOCK -> Material.POTATO;
                case Material.BEETROOT_BLOCK -> Material.BEETROOT_SEEDS;
                default -> Material.SEEDS;
            };
            drop(level, x + 0.5, y, z + 0.5, dropId, 0, 1);
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of MelonStemBlock/PumpkinStemBlock::neighborChanged(). */
    private static void stemNeighbor(Level level, int x, int y, int z, int id) {
        if (level.getBlockId(x, y - 1, z) != Material.FARMLAND) {
            int dropId = id == Material.MELON_STEM ? Material.MELON_SEEDS : Material.PUMPKIN_SEEDS;
            drop(level, x + 0.5, y, z + 0.5, dropId, MtRandom.mtRand(0, 2), 1);
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of Brown/RedMushroomBlock::neighborChanged(). */
    private static void mushroom(Level level, int x, int y, int z, int dropId) {
        if (transparent(level, x, y - 1, z)) {
            drop(level, x + 0.5, y, z + 0.5, dropId, 0, 1);
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of DeadBushBlock::neighborChanged(). */
    private static void deadBush(Level level, int x, int y, int z) {
        if (transparent(level, x, y - 1, z)) {
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of Dandelion/CyanFlower::neighborChanged() (the original always drops CYAN_FLOWER). */
    private static void flower(Level level, int x, int y, int z) {
        int down = level.getBlockId(x, y - 1, z);
        if (BlockRegistry.get(down, 0).isTransparent() && down != Material.FARMLAND) {
            drop(level, x + 0.5, y, z + 0.5, Material.CYAN_FLOWER, 0, 1);
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of SaplingBlock::neighborChanged(). */
    private static void saplingNeighbor(Level level, int x, int y, int z, int id, int meta) {
        int down = level.getBlockId(x, y - 1, z);
        if (BlockRegistry.get(down, 0).isTransparent() && down != Material.FARMLAND) {
            drop(level, x + 0.5, y, z + 0.5, id, meta, 1);
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of TallGrassBlock::neighborChanged(). */
    private static void tallGrass(Level level, int x, int y, int z) {
        int down = level.getBlockId(x, y - 1, z);
        if (BlockRegistry.get(down, 0).isTransparent() && down != Material.FARMLAND) {
            if (Utils.chance(15)) {
                drop(level, x + 0.5, y, z + 0.5, Material.SEEDS, 0, 1);
            }
            level.fastSetBlockUpdate(x, y, z, 0, 0);
        }
    }

    /** Port of SugarcaneBlock::neighborChanged(). */
    private static void sugarcaneNeighbor(Level level, int x, int y, int z) {
        int down = level.getBlockId(x, y - 1, z);
        if (down == Material.GRASS || down == Material.DIRT || down == Material.SAND) {
            int b0 = level.getBlockId(x, y - 1, z - 1);
            int b1 = level.getBlockId(x, y - 1, z + 1);
            int b2 = level.getBlockId(x - 1, y - 1, z);
            int b3 = level.getBlockId(x + 1, y - 1, z);
            if (!LiquidBlock.isWater(b0) && !LiquidBlock.isWater(b1)
                    && !LiquidBlock.isWater(b2) && !LiquidBlock.isWater(b3)) {
                remove(level, x, y, z, true);
                drop(level, x, y, z, Material.SUGARCANE, 0, 1);
            }
        }
        if (BlockRegistry.get(down, 0).isTransparent() && down != Material.SUGARCANE_BLOCK) {
            drop(level, x + 0.5, y, z + 0.5, Material.SUGARCANE, 0, 1);
            remove(level, x, y, z, true);
        }
    }

    /** Port of CactusBlock::neighborChanged(). */
    private static void cactusNeighbor(Level level, int x, int y, int z) {
        int down = level.getBlockId(x, y - 1, z);
        int b0 = level.getBlockId(x, y, z - 1);
        int b1 = level.getBlockId(x, y, z + 1);
        int b2 = level.getBlockId(x - 1, y, z);
        int b3 = level.getBlockId(x + 1, y, z);
        if (!flowable(level, x, y, z - 1) || !flowable(level, x, y, z + 1)
                || !flowable(level, x - 1, y, z) || !flowable(level, x + 1, y, z)
                || (down != Material.SAND && down != Material.CACTUS)) {
            remove(level, x, y, z, true);
            drop(level, x + 0.5, y, z + 0.5, Material.CACTUS, 0, 1);
        }
    }

    /** Port of LeavesBlock::neighborChanged(). */
    private static void leavesNeighbor(Level level, int x, int y, int z, int id, int meta) {
        if ((meta & 0x0C) == 0) {
            level.fastSetBlockUpdate(x, y, z, id, meta | 0x08);
        }
    }

    /** Port of BedBlock::neighborChanged(). */
    private static void bed(Level level, int x, int y, int z) {
        BlockRegistry.get(Material.BED_BLOCK, 0).position(level, x, y, z)
                .neighborChanged(level, x, y, z, x, y, z, Material.BED_BLOCK);
    }

    // -------------------------------------------------------- random ticks

    public static void onRandomTick(Level level, int x, int y, int z, int id, int meta) {
        switch (id) {
            case Material.FIRE -> {
                if (level.getBlockId(x, y - 1, z) != Material.NETHERRACK) {
                    remove(level, x, y, z, true);
                }
            }
            case Material.FARMLAND -> farmlandTick(level, x, y, z, meta);
            case Material.GLOWING_REDSTONE_ORE -> level.fastSetBlockUpdate(x, y, z, Material.REDSTONE_ORE, 0);
            case Material.BEETROOT_BLOCK, Material.CARROT_BLOCK, Material.POTATO_BLOCK, Material.WHEAT_BLOCK -> {
                if (MtRandom.mtRand(0, 2) == 1 && meta < 0x07) {
                    level.fastSetBlockUpdate(x, y, z, id, meta + 1);
                }
            }
            case Material.MELON_STEM -> stemTick(level, x, y, z, meta, Material.MELON_BLOCK);
            case Material.PUMPKIN_STEM -> stemTick(level, x, y, z, meta, Material.PUMPKIN);
            case Material.SAPLING -> saplingTick(level, x, y, z, meta);
            case Material.CACTUS -> cactusTick(level, x, y, z, id, meta);
            case Material.SUGARCANE_BLOCK -> sugarcaneTick(level, x, y, z, meta);
            case Material.GRASS -> grassTick(level, x, y, z);
            case Material.LEAVES -> leavesTick(level, x, y, z, id, meta);
            default -> {
            }
        }
    }

    /** Port of FarmlandBlock::onRandomTick(). */
    private static void farmlandTick(Level level, int x, int y, int z, int meta) {
        int above = level.getBlockId(x, y + 1, z);
        if (!flowable(level, x, y + 1, z)) {
            level.fastSetBlockUpdate(x, y, z, Material.DIRT, 0, false, true);
        } else if (meta == 0 && MtRandom.mtRand(0, 5) == 0) {
            if (hasWaterAround(level, x, y, z)) {
                level.fastSetBlockUpdate(x, y, z, Material.FARMLAND, 1, false, true);
            } else if (above != 0 && BlockRegistry.get(above, 0).isTransparent()) {
                level.fastSetBlockUpdate(x, y, z, Material.DIRT, 0, false, true);
            }
        }
    }

    /** Port of FarmlandBlock::checkWaterStatic(). */
    private static boolean hasWaterAround(Level level, int x, int y, int z) {
        for (int bx = x - 4; bx <= x + 4; bx++) {
            for (int by = y; by <= y + 1; by++) {
                for (int bz = z - 4; bz <= z + 4; bz++) {
                    int id = level.getBlockId(bx, by, bz);
                    if (id == 8 || id == 9) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Port of MelonStemBlock/PumpkinStemBlock::onRandomTick(). */
    private static void stemTick(Level level, int x, int y, int z, int meta, int fruitId) {
        if (MtRandom.mtRand(0, 2) != 1) {
            return;
        }
        if (meta < 0x07) {
            level.fastSetBlockUpdate(x, y, z, level.getBlockId(x, y, z), meta + 1);
            return;
        }
        for (int side = 2; side <= 5; side++) {
            int[] off = sideOffsets(side);
            if (level.getBlockId(x + off[0], y, z + off[1]) == fruitId) {
                return;
            }
        }
        int side = MtRandom.mtRand(2, 5);
        int[] off = sideOffsets(side);
        int sx = x + off[0];
        int sz = z + off[1];
        int down = level.getBlockId(sx, y - 1, sz);
        if (level.getBlockId(sx, y, sz) == Material.AIR
                && (down == Material.FARMLAND || down == Material.GRASS || down == Material.DIRT)) {
            level.setBlock(sx, y, sz, fruitId, 0, true);
        }
    }

    private static int[] sideOffsets(int side) {
        return switch (side) {
            case 2 -> new int[]{0, -1};
            case 3 -> new int[]{0, 1};
            case 4 -> new int[]{-1, 0};
            default -> new int[]{1, 0};
        };
    }

    /** Port of SaplingBlock::onRandomTick(). */
    private static void saplingTick(Level level, int x, int y, int z, int meta) {
        if (MtRandom.mtRand(1, 7) != 1) {
            return;
        }
        if ((meta & 0x08) == 0x08) {
            io.nostalgiacore.world.generator.object.tree.TreeObject.growTree(level, x, y, z,
                    new PhpRandom((int) (System.nanoTime() & 0x7fffffff)), meta & 0x03);
        } else {
            level.fastSetBlockUpdate(x, y, z, Material.SAPLING, meta | 0x08);
        }
    }

    /** Port of CactusBlock::onRandomTick(). */
    private static void cactusTick(Level level, int x, int y, int z, int id, int meta) {
        if (level.getBlockId(x, y - 1, z) == Material.CACTUS) {
            return;
        }
        if (meta == 0x0F) {
            for (int yy = 1; yy < 3; ++yy) {
                if (level.getBlockId(x, y + yy, z) == Material.AIR) {
                    level.fastSetBlockUpdate(x, y + yy, z, Material.CACTUS, 0, false, true);
                    break;
                }
            }
            level.fastSetBlockUpdate(x, y, z, id, 0);
        } else {
            level.fastSetBlockUpdate(x, y, z, id, meta + 1);
        }
    }

    /** Port of SugarcaneBlock::onRandomTick(). */
    private static void sugarcaneTick(Level level, int x, int y, int z, int meta) {
        if (level.getBlockId(x, y + 1, z) != Material.AIR) {
            return;
        }
        int l = 0;
        while (level.getBlockId(x, y - (++l), z) == Material.SUGARCANE_BLOCK) {
            // keep counting the stack height
        }
        if (l < 3) {
            if (meta == 0x0F) {
                level.fastSetBlockUpdate(x, y + 1, z, Material.SUGARCANE_BLOCK, 0);
                level.fastSetBlockUpdateMeta(x, y, z, 0, false);
            } else {
                level.fastSetBlockUpdateMeta(x, y, z, 1 + meta, false);
            }
        }
    }

    /** Port of GrassBlock::onRandomTick() (the original accumulates the random offsets). */
    private static void grassTick(Level level, int x, int y, int z) {
        if (!transparent(level, x, y + 1, z) && MtRandom.mtRand(0, 2) == 1) {
            level.fastSetBlockUpdate(x, y, z, Material.DIRT, 0);
            return;
        }
        for (int cnt = 0; cnt < 4; ++cnt) {
            x = x + MtRandom.mtRand(0, 2) - 1;
            y = y + MtRandom.mtRand(0, 4) - 3;
            z = z + MtRandom.mtRand(0, 2) - 1;
            int up = level.getBlockId(x, y + 1, z);
            if (BlockRegistry.get(up, 0).isTransparent() && !LiquidBlock.isLiquid(up) && up != 60
                    && level.getBlockId(x, y, z) == Material.DIRT) {
                level.fastSetBlockUpdate(x, y, z, Material.GRASS, 0);
            }
        }
    }

    /** Port of LeavesBlock::onRandomTick(). */
    private static void leavesTick(Level level, int x, int y, int z, int id, int meta) {
        if ((meta & 0x0C) != 0x08) {
            return;
        }
        int type = meta & 0x03;
        if (!findLog(level, x, y, z, new HashSet<>(), 0)) {
            level.fastSetBlockUpdate(x, y, z, 0, 0);
            if (MtRandom.mtRand(1, 20) == 1) {
                drop(level, x, y, z, Material.SAPLING, type, 1);
            }
            if (type == 0 && MtRandom.mtRand(1, 200) == 1) {
                drop(level, x, y, z, Material.APPLE, 0, 1);
            }
        } else {
            level.fastSetBlockUpdate(x, y, z, id, type);
        }
    }

    /** Port of LeavesBlock::findLog(). */
    private static boolean findLog(Level level, int x, int y, int z, Set<String> visited, int distance) {
        String index = x + "." + y + "." + z;
        if (!visited.add(index)) {
            return false;
        }
        int block = level.getBlockId(x, y, z);
        if (block == Material.WOOD) {
            return true;
        }
        if (block == Material.LEAVES && distance <= 4) {
            return findLog(level, x - 1, y, z, visited, distance + 1)
                    || findLog(level, x + 1, y, z, visited, distance + 1)
                    || findLog(level, x, y, z - 1, visited, distance + 1)
                    || findLog(level, x, y, z + 1, visited, distance + 1);
        }
        return false;
    }

    // -------------------------------------------------------------- fire

    /** Port of FireBlock::$flammability / $fireCatchingChance (StaticBlock::init fills 0 for every block). */
    private static final int[] FLAMMABILITY = new int[512];
    private static final int[] FIRE_CATCHING_CHANCE = new int[512];

    static {
        setFireData(Material.PLANKS, 5, 20);
        setFireData(Material.DOUBLE_WOOD_SLAB, 5, 20);
        setFireData(Material.WOOD_SLAB, 5, 20);
        setFireData(Material.FENCE, 5, 20);
        setFireData(Material.FENCE_GATE, 5, 20);
        setFireData(323, 5, 20); // The original passes the SIGN item id here.
        setFireData(Material.WALL_SIGN, 5, 20);
        setFireData(Material.WOOD_STAIRS, 5, 20);
        setFireData(Material.BIRCH_WOOD_STAIRS, 5, 20);
        setFireData(Material.SPRUCE_WOOD_STAIRS, 5, 20);
        setFireData(Material.JUNGLE_WOOD_STAIRS, 5, 20);
        setFireData(Material.WOOD, 5, 5);
        setFireData(Material.LEAVES, 30, 60);
        setFireData(Material.BOOKSHELF, 30, 20);
        setFireData(Material.TNT, 15, 100);
        setFireData(Material.TALL_GRASS, 60, 100);
        setFireData(Material.WOOL, 30, 60);
        setFireData(Material.CARPET, 30, 60);
        setFireData(Material.COAL_BLOCK, 5, 5);
        setFireData(Material.HAY_BALE, 60, 20);
        setFireData(Material.SPONGE, 30, 60);
    }

    private static void setFireData(int id, int flammability, int catchingChance) {
        FLAMMABILITY[id] = flammability;
        FIRE_CATCHING_CHANCE[id] = catchingChance;
    }

    /** Port of FireBlock::canBurn(). */
    public static boolean canBurn(Level level, int x, int y, int z) {
        return FLAMMABILITY[level.getBlockId(x, y, z)] > 0;
    }

    /** Port of FireBlock::onPlace(): the original schedules from PMFLevel::setBlock(). */
    public static void onPlace(Level level, int x, int y, int z) {
        level.scheduleBlockUpdate(x, y, z, Level.BLOCK_UPDATE_SCHEDULED, 30);
    }

    /** Port of FireBlock::onUpdate() (only BLOCK_UPDATE_SCHEDULED does anything). */
    public static void onUpdate(Level level, int x, int y, int z, int type) {
        if (type != Level.BLOCK_UPDATE_SCHEDULED) {
            return;
        }
        int idBelow = level.getBlockId(x, y - 1, z);
        int[] block = level.getBlock(x, y, z);
        int id = block[0];
        int meta = block[1];
        boolean alwaysBurn = idBelow == Material.NETHERRACK;

        if (meta < 15) {
            int newMeta = meta + 1;
            if (newMeta > 15) {
                newMeta = 15;
            }
            level.fastSetBlockUpdate(x, y, z, id, newMeta);
        }
        if (meta == 15
                && !alwaysBurn && !canBurn(level, x, y - 1, z) && MtRandom.mtRand(0, 4) == 0) {
            level.fastSetBlockUpdate(x, y, z, 0, 0);
            return;
        }
        int chance = FIRE_CATCHING_CHANCE[idBelow];
        if (MtRandom.mtRand(0, 249) < chance) {
            level.fastSetBlockUpdate(x, y - 1, z, 0, 0, false, true);
            level.fastSetBlockUpdate(x, y, z, 0, 0);
            return;
        }
        level.scheduleBlockUpdate(x, y, z, Level.BLOCK_UPDATE_SCHEDULED, 30);
    }
}
