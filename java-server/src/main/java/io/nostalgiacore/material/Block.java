package io.nostalgiacore.material;

import io.nostalgiacore.game.Player;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.Position;
import io.nostalgiacore.world.Tile;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Port of src/material/Block.php. Block behaviour lives here (class per block in
 * PHP, one switch in Java) and mirrors the original place/break/drop rules.
 */
public class Block {
    private static final Random RANDOM = new Random();

    public final int id;
    public int meta;
    public String name;
    public Level level;
    public int x;
    public int y;
    public int z;

    private final BlockRegistry.Def def;

    public Block(BlockRegistry.Def def, int meta) {
        this.def = def;
        this.id = def.id;
        this.meta = meta;
        this.name = BlockRegistry.blockName(def.id, meta, def.name);
    }

    public Block(int id, int meta, String name) {
        this.def = BlockRegistry.getDef(id);
        this.id = id;
        this.meta = meta;
        this.name = name;
    }

    public Block position(Level level, int x, int y, int z) {
        this.level = level;
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public int getId() {
        return id;
    }

    public int getMetadata() {
        return meta & 0x0F;
    }

    public boolean isActivable() {
        return def != null && def.is(BlockRegistry.ACTIVABLE);
    }

    public boolean isBreakable() {
        return def != null && def.is(BlockRegistry.BREAKABLE);
    }

    public boolean isFlowable() {
        return def != null && def.is(BlockRegistry.FLOWABLE);
    }

    public boolean isSolid() {
        return def != null && def.is(BlockRegistry.SOLID);
    }

    public boolean isTransparent() {
        return def != null && def.is(BlockRegistry.TRANSPARENT);
    }

    public boolean isReplaceable() {
        return def != null && def.is(BlockRegistry.REPLACEABLE);
    }

    public boolean isPlaceable() {
        return def != null && def.is(BlockRegistry.PLACEABLE);
    }

    public boolean hasPhysics() {
        return def != null && def.is(BlockRegistry.HAS_PHYSICS);
    }

    public boolean isLiquid() {
        return def != null && def.is(BlockRegistry.LIQUID);
    }

    public boolean isFullBlock() {
        return def != null && def.is(BlockRegistry.FULL_BLOCK);
    }

    public double getHardness() {
        return def == null ? 0 : def.hardness;
    }

    public double getSlipperiness() {
        return def == null ? 0.6 : def.slipperiness;
    }

    private Block neighbor(int bx, int by, int bz) {
        return BlockRegistry.get(idAt(bx, by, bz), metaAt(bx, by, bz)).position(level, bx, by, bz);
    }

    /** Port of Vector3::getSide(): 2 is z-1, 3 is z+1 (same as the original). */
    public Block getSide(int side) {
        return switch (side) {
            case 0 -> neighbor(x, y - 1, z);
            case 1 -> neighbor(x, y + 1, z);
            case 2 -> neighbor(x, y, z - 1);
            case 3 -> neighbor(x, y, z + 1);
            case 4 -> neighbor(x - 1, y, z);
            case 5 -> neighbor(x + 1, y, z);
            default -> BlockRegistry.get(0, 0).position(level, x, y, z);
        };
    }

    private int idAt(int bx, int by, int bz) {
        return level == null ? 0 : level.getBlock(bx, by, bz)[0];
    }

    private int metaAt(int bx, int by, int bz) {
        return level == null ? 0 : level.getBlock(bx, by, bz)[1];
    }

    public double getBreakTime(Item item, Player player) {
        if ((player.getGamemode() & 0x01) == 0x01) {
            return 0.20;
        }
        switch (id) {
            case Material.STONE:
            case Material.COBBLESTONE:
            case Material.GOLD_ORE:
            case Material.IRON_ORE:
            case Material.COAL_ORE:
            case Material.LAPIS_ORE:
            case Material.LAPIS_BLOCK:
            case Material.GOLD_BLOCK:
            case Material.IRON_BLOCK:
            case Material.DOUBLE_SLAB:
            case Material.BRICKS_BLOCK:
            case Material.MOSS_STONE:
            case Material.DIAMOND_ORE:
            case Material.DIAMOND_BLOCK:
            case Material.REDSTONE_ORE:
            case Material.GLOWING_REDSTONE_ORE:
            case Material.STONE_BRICKS:
            case Material.NETHER_BRICKS:
            case Material.COAL_BLOCK:
            case Material.COBBLESTONE_STAIRS:
            case Material.BRICK_STAIRS:
            case Material.STONE_BRICK_STAIRS:
            case Material.NETHER_BRICKS_STAIRS:
            case Material.SANDSTONE_STAIRS:
            case Material.QUARTZ_STAIRS:
                return standardBreak(item);
            case Material.FURNACE:
            case Material.BURNING_FURNACE:
                return switch (item.getPickaxeLevel()) {
                    case 5 -> 0.7;
                    case 4 -> 0.9;
                    case 3 -> 1.35;
                    case 2 -> 0.45;
                    case 1 -> 2.65;
                    default -> 17.5;
                };
            case Material.SANDSTONE:
            case Material.QUARTZ_BLOCK:
                return switch (item.getPickaxeLevel()) {
                    case 5 -> 0.15;
                    case 4 -> 0.2;
                    case 3 -> 0.3;
                    case 2 -> 0.1;
                    case 1 -> 0.6;
                    default -> 4;
                };
            case Material.WOOD_STAIRS:
            case Material.SPRUCE_WOOD_STAIRS:
            case Material.BIRCH_WOOD_STAIRS:
            case Material.JUNGLE_WOOD_STAIRS:
                return 3;
            case Material.SLAB:
                return switch (item.getPickaxeLevel()) {
                    case 5 -> 0.4;
                    case 4 -> 0.5;
                    case 3 -> 0.75;
                    case 2 -> 0.25;
                    case 1 -> 1.5;
                    default -> 10;
                };
            case Material.WOOD_SLAB:
            case Material.DOUBLE_WOOD_SLAB:
                return item.isAxe() ? 1.5 : 3;
            case Material.NETHERRACK:
                return switch (item.getPickaxeLevel()) {
                    case 5 -> 0.1;
                    case 4 -> 0.1;
                    case 3 -> 0.15;
                    case 2 -> 0.05;
                    case 1 -> 0.3;
                    default -> 2;
                };
            case Material.ICE:
                return switch (item.getPickaxeLevel()) {
                    case 5 -> 0.1;
                    case 4 -> 0.15;
                    case 3 -> 0.2;
                    case 2 -> 0.1;
                    case 1 -> 0.4;
                    default -> 0.75;
                };
            case Material.OBSIDIAN:
                return item.getPickaxeLevel() >= 5 ? 2.15 : 250;
            case Material.IRON_DOOR_BLOCK:
                return switch (item.getPickaxeLevel()) {
                    case 5 -> 0.95;
                    case 4 -> 1.25;
                    case 3 -> 1.9;
                    case 2 -> 0.65;
                    case 1 -> 3.75;
                    default -> 25;
                };
            default:
                return 0.20;
        }
    }

    private double standardBreak(Item item) {
        return switch (item.getPickaxeLevel()) {
            case 5 -> 0.4;
            case 4 -> 0.5;
            case 3 -> 0.75;
            case 2 -> 0.25;
            case 1 -> 1.5;
            default -> 7.5;
        };
    }

    public boolean isBreakable(Item item, Player player) {
        return isBreakable();
    }

    private Tile tileAt() {
        return level == null ? null : level.getTile(x, y, z);
    }

    public List<int[]> getDrops(Item item, Player player) {
        List<int[]> drops = new ArrayList<>();
        switch (id) {
            case Material.AIR:
            case Material.WATER:
            case Material.STILL_WATER:
            case Material.LAVA:
            case Material.STILL_LAVA:
            case Material.FIRE:
            case Material.BEDROCK:
            case Material.INVISIBLE_BEDROCK:
                return drops;
            case Material.STONE:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{Material.COBBLESTONE, 0, 1});
                }
                return drops;
            case Material.GLASS:
            case Material.ICE:
            case Material.CAKE_BLOCK:
                return drops;
            case Material.COBBLESTONE:
            case Material.BRICKS_BLOCK:
            case Material.MOSS_STONE:
            case Material.COAL_BLOCK:
            case Material.NETHER_BRICKS:
            case Material.STONE_BRICKS:
            case Material.NETHER_REACTOR:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{id, 0, 1});
                }
                return drops;
            case Material.CHEST: {
                drops.add(new int[]{id, 0, 1});
                Tile tile = tileAt();
                if (tile != null && tile.isChest()) {
                    for (int s = 0; s < Tile.CHEST_SLOTS; s++) {
                        Item slot = tile.getSlot(s);
                        if (slot.getId() > Material.AIR && slot.getCount() > 0) {
                            drops.add(new int[]{slot.getId(), slot.getMetadata(), slot.getCount()});
                        }
                    }
                }
                return drops;
            }
            case Material.FURNACE:
            case Material.BURNING_FURNACE: {
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{Material.FURNACE, 0, 1});
                }
                Tile tile = tileAt();
                if (tile != null && tile.isFurnace()) {
                    for (int s = 0; s < Tile.FURNACE_SLOTS; s++) {
                        Item slot = tile.getSlot(s);
                        if (slot.getId() > Material.AIR && slot.getCount() > 0) {
                            drops.add(new int[]{slot.getId(), slot.getMetadata(), slot.getCount()});
                        }
                    }
                }
                return drops;
            }
            case Material.IRON_BLOCK:
            case Material.LAPIS_BLOCK:
                if (item.getPickaxeLevel() >= 3) {
                    drops.add(new int[]{id, 0, 1});
                }
                return drops;
            case Material.GOLD_BLOCK:
            case Material.DIAMOND_BLOCK:
                if (item.getPickaxeLevel() >= 4) {
                    drops.add(new int[]{id, 0, 1});
                }
                return drops;
            case Material.OBSIDIAN:
            case Material.GLOWING_OBSIDIAN:
                if (item.getPickaxeLevel() >= 5) {
                    drops.add(new int[]{Material.OBSIDIAN, 0, 1});
                }
                return drops;
            case Material.WOOD_STAIRS:
            case Material.COBBLESTONE_STAIRS:
            case Material.BRICK_STAIRS:
            case Material.STONE_BRICK_STAIRS:
            case Material.NETHER_BRICKS_STAIRS:
            case Material.SANDSTONE_STAIRS:
            case Material.SPRUCE_WOOD_STAIRS:
            case Material.BIRCH_WOOD_STAIRS:
            case Material.JUNGLE_WOOD_STAIRS:
            case Material.QUARTZ_STAIRS:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{id, 0, 1});
                }
                return drops;
            case Material.COBWEB:
                if (item.isSword()) {
                    drops.add(new int[]{Material.STRING, 0, 1});
                } else if (item.isShears()) {
                    drops.add(new int[]{Material.COBWEB, 0, 1});
                }
                return drops;
            case Material.DEAD_BUSH:
                if (item.isShears()) {
                    drops.add(new int[]{Material.DEAD_BUSH, 0, 1});
                }
                return drops;
            case Material.SUGARCANE_BLOCK:
                drops.add(new int[]{Material.SUGARCANE, 0, 1});
                return drops;
            case Material.LIT_PUMPKIN:
                drops.add(new int[]{Material.LIT_PUMPKIN, 0, 1});
                return drops;
            case Material.GRASS:
                drops.add(new int[]{Material.DIRT, 0, 1});
                return drops;
            case Material.COAL_ORE:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{Material.COAL, 0, 1});
                }
                return drops;
            case Material.DIAMOND_ORE:
                if (item.getPickaxeLevel() >= 3) {
                    drops.add(new int[]{Material.DIAMOND, 0, 1});
                }
                return drops;
            case Material.GOLD_ORE:
                if (item.getPickaxeLevel() >= 4) {
                    drops.add(new int[]{Material.GOLD_ORE, 0, 1});
                }
                return drops;
            case Material.IRON_ORE:
                if (item.getPickaxeLevel() >= 3) {
                    drops.add(new int[]{Material.IRON_ORE, 0, 1});
                }
                return drops;
            case Material.LAPIS_ORE:
                if (item.getPickaxeLevel() >= 3) {
                    drops.add(new int[]{Material.DYE, 4, 4 + RANDOM.nextInt(5)});
                }
                return drops;
            case Material.REDSTONE_ORE:
            case Material.GLOWING_REDSTONE_ORE:
                if (item.getPickaxeLevel() >= 4) {
                    drops.add(new int[]{Material.REDSTONE, 0, 4 + RANDOM.nextInt(2)});
                }
                return drops;
            case Material.GRAVEL:
                if (RANDOM.nextInt(10) == 0) {
                    drops.add(new int[]{Material.FLINT, 0, 1});
                } else {
                    drops.add(new int[]{Material.GRAVEL, 0, 1});
                }
                return drops;
            case Material.CLAY_BLOCK:
                drops.add(new int[]{Material.CLAY, 0, 4});
                return drops;
            case Material.GLOWSTONE_BLOCK:
                drops.add(new int[]{Material.GLOWSTONE_DUST, 0, 2 + RANDOM.nextInt(3)});
                return drops;
            case Material.LEAVES:
                if (item.isShears()) {
                    drops.add(new int[]{Material.LEAVES, meta & 0x03, 1});
                } else {
                    if (RANDOM.nextInt(20) == 0) {
                        drops.add(new int[]{Material.SAPLING, meta & 0x03, 1});
                    }
                    if ((meta & 0x03) == 0 && RANDOM.nextInt(100) == 0) {
                        drops.add(new int[]{Material.APPLE, 0, 1});
                    }
                }
                return drops;
            case Material.WOOD:
                drops.add(new int[]{Material.WOOD, meta & 0x03, 1});
                return drops;
            case Material.SANDSTONE:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{Material.SANDSTONE, meta & 0x03, 1});
                }
                return drops;
            case Material.QUARTZ_BLOCK:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{Material.QUARTZ_BLOCK, meta & 0x03, 1});
                }
                return drops;
            case Material.TALL_GRASS:
                if (item.isShears()) {
                    drops.add(new int[]{Material.TALL_GRASS, meta & 0x03, 1});
                } else if (RANDOM.nextInt(15) == 0) {
                    drops.add(new int[]{Material.SEEDS, 0, 1});
                }
                return drops;
            case Material.DOUBLE_SLAB:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{Material.SLAB, meta & 0x07, 2});
                }
                return drops;
            case Material.DOUBLE_WOOD_SLAB:
                drops.add(new int[]{Material.WOOD_SLAB, meta & 0x07, 2});
                return drops;
            case Material.SLAB:
                if (item.getPickaxeLevel() >= 1) {
                    drops.add(new int[]{Material.SLAB, meta & 0x07, 1});
                }
                return drops;
            case Material.WOOD_SLAB:
                drops.add(new int[]{Material.WOOD_SLAB, meta & 0x07, 1});
                return drops;
            case Material.SNOW_LAYER:
                if (item.isShovel()) {
                    drops.add(new int[]{Material.SNOWBALL, 0, 1});
                }
                return drops;
            case Material.SNOW_BLOCK:
                if (item.isShovel()) {
                    drops.add(new int[]{Material.SNOWBALL, 0, 4});
                }
                return drops;
            case Material.MELON_BLOCK:
                drops.add(new int[]{Material.MELON, 0, 3 + RANDOM.nextInt(5)});
                return drops;
            case Material.WOOL:
                drops.add(new int[]{Material.WOOL, meta & 0x0F, 1});
                return drops;
            case Material.CARPET:
                drops.add(new int[]{Material.CARPET, meta & 0x0F, 1});
                return drops;
            case Material.SIGN_POST:
            case Material.WALL_SIGN:
                drops.add(new int[]{Material.SIGN, 0, 1});
                return drops;
            case Material.WOOD_DOOR_BLOCK:
                drops.add(new int[]{Material.WOODEN_DOOR, 0, 1});
                return drops;
            case Material.IRON_DOOR_BLOCK:
                drops.add(new int[]{Material.IRON_DOOR, 0, 1});
                return drops;
            case Material.BED_BLOCK:
                drops.add(new int[]{Material.BED, 0, 1});
                return drops;
            case Material.WHEAT_BLOCK:
                if ((meta & 0x07) >= 7) {
                    drops.add(new int[]{Material.WHEAT, 0, 1});
                    drops.add(new int[]{Material.SEEDS, 0, 1 + RANDOM.nextInt(3)});
                } else {
                    drops.add(new int[]{Material.SEEDS, 0, 1});
                }
                return drops;
            case Material.PUMPKIN_STEM:
            case Material.MELON_STEM:
            case Material.CARROT_BLOCK:
            case Material.POTATO_BLOCK:
            case Material.BEETROOT_BLOCK:
                return drops;
            default:
                if (isBreakable()) {
                    drops.add(new int[]{id, meta & 0x0F, 1});
                }
                return drops;
        }
    }

    public boolean onBreak(Item item, Player player) {
        switch (id) {
            case Material.CHEST: {
                Tile tile = tileAt();
                if (tile != null) {
                    tile.unpair();
                }
                level.setBlock(x, y, z, Material.AIR, 0, true);
                return true;
            }
            case Material.FURNACE:
            case Material.BURNING_FURNACE:
                level.setBlock(x, y, z, Material.AIR, 0, true);
                return true;
            case Material.WOOD_DOOR_BLOCK:
            case Material.IRON_DOOR_BLOCK: {
                if ((meta & 0x08) == 0x08) {
                    Block down = getSide(0);
                    if (down.getId() == id) {
                        level.setBlock(down.x, down.y, down.z, Material.AIR, 0);
                    }
                } else {
                    Block up = getSide(1);
                    if (up.getId() == id) {
                        level.setBlock(up.x, up.y, up.z, Material.AIR, 0);
                    }
                }
                level.setBlock(x, y, z, Material.AIR, 0);
                return true;
            }
            case Material.BED_BLOCK: {
                if ((meta & 0x08) == 0x08) {
                    Block partner = switch (meta & 0x07) {
                        case 0 -> getSide(2);
                        case 1 -> getSide(5);
                        case 2 -> getSide(3);
                        case 3 -> getSide(4);
                        default -> null;
                    };
                    if (partner != null && partner.id == id) {
                        level.setBlock(partner.x, partner.y, partner.z, Material.AIR, 0);
                    }
                } else {
                    Block partner = switch (meta & 0x07) {
                        case 0 -> getSide(3);
                        case 1 -> getSide(4);
                        case 2 -> getSide(2);
                        case 3 -> getSide(5);
                        default -> null;
                    };
                    if (partner != null && partner.id == id) {
                        level.setBlock(partner.x, partner.y, partner.z, Material.AIR, 0);
                    }
                }
                level.setBlock(x, y, z, Material.AIR, 0);
                return true;
            }
            case Material.SIGN_POST:
            case Material.WALL_SIGN:
                level.setBlock(x, y, z, Material.AIR, 0);
                return true;
            case Material.WOOD: {
                level.setBlock(x, y, z, Material.AIR, 0);
                for (int xOff = -4; xOff <= 4; xOff++) {
                    for (int yOff = -4; yOff <= 4; yOff++) {
                        for (int zOff = -4; zOff <= 4; zOff++) {
                            int[] b = level.getBlock(x + xOff, y + yOff, z + zOff);
                            if (b[0] == Material.LEAVES && (b[1] & 0x8) == 0) {
                                level.setBlock(x + xOff, y + yOff, z + zOff, b[0], b[1] | 0x8);
                            }
                        }
                    }
                }
                return true;
            }
            default:
                level.setBlock(x, y, z, Material.AIR, 0);
                return true;
        }
    }

    public boolean place(Item item, Player player, Block block, Block target, int face, double fx, double fy, double fz) {
        switch (id) {
            case Material.CHEST: {
                int[] faces = {4, 2, 5, 3};
                meta = faces[player.getEntity().getDirection()];
                Tile chest = null;
                for (int side = 2; side <= 5; side++) {
                    if ((meta == 4 || meta == 5) && (side == 4 || side == 5)) {
                        continue;
                    } else if ((meta == 3 || meta == 2) && (side == 2 || side == 3)) {
                        continue;
                    }
                    Block sideBlock = getSide(side);
                    if (sideBlock.getId() == Material.CHEST && sideBlock.getMetadata() == meta) {
                        Tile tile = level.getTile(sideBlock.x, sideBlock.y, sideBlock.z);
                        if (tile != null && !tile.isPaired()) {
                            chest = tile;
                            break;
                        }
                    }
                }
                level.setBlock(block.x, block.y, block.z, id, meta);
                Tile placed = level.addTile(Tile.CLASS_CHEST, x, y, z);
                level.spawnTileToAll(placed);
                if (chest != null) {
                    chest.pairWith(placed);
                    placed.pairWith(chest);
                }
                return true;
            }
            case Material.FURNACE:
            case Material.BURNING_FURNACE: {
                int[] faces = {4, 2, 5, 3};
                meta = faces[player.getEntity().getDirection()];
                return level.setBlock(block.x, block.y, block.z, id, meta);
            }
            case Material.SLAB: {
                meta &= 0x07;
                if (face == 0) {
                    if (target.id == Material.SLAB && (target.meta & 0x08) == 0x08 && (target.meta & 0x07) == (meta & 0x07)) {
                        return level.setBlock(target.x, target.y, target.z, Material.DOUBLE_SLAB, meta);
                    } else if (block.id == Material.SLAB && (block.meta & 0x07) == (meta & 0x07)) {
                        return level.setBlock(block.x, block.y, block.z, Material.DOUBLE_SLAB, meta);
                    } else {
                        meta |= 0x08;
                    }
                } else if (face == 1) {
                    if (target.id == Material.SLAB && (target.meta & 0x08) == 0 && (target.meta & 0x07) == (meta & 0x07)) {
                        return level.setBlock(target.x, target.y, target.z, Material.DOUBLE_SLAB, meta);
                    } else if (block.id == Material.SLAB && (block.meta & 0x07) == (meta & 0x07)) {
                        return level.setBlock(block.x, block.y, block.z, Material.DOUBLE_SLAB, meta);
                    }
                } else if (!player.getEntity().inBlock(block)) {
                    if (block.id == Material.SLAB) {
                        if ((block.meta & 0x07) == (meta & 0x07)) {
                            return level.setBlock(block.x, block.y, block.z, Material.DOUBLE_SLAB, meta);
                        }
                        return false;
                    } else if (fy > 0.5) {
                        meta |= 0x08;
                    }
                } else {
                    return false;
                }
                if (block.id == Material.SLAB && (target.meta & 0x07) != (meta & 0x07)) {
                    return false;
                }
                return level.setBlock(block.x, block.y, block.z, id, meta);
            }
            case Material.WOOD_SLAB: {
                return placeWoodSlab(player, block, target, face, fy);
            }
            case Material.TORCH: {
                if (!target.isTransparent() && face != 0) {
                    int[] faces = {0, 5, 4, 3, 2, 1};
                    meta = faces[face];
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                } else {
                    Block down = getSide(0);
                    if (!down.isTransparent() || down.id == Material.FENCE || down.id == Material.STONE_WALL) {
                        meta = 0;
                        return level.setBlock(block.x, block.y, block.z, id, meta);
                    }
                }
                return false;
            }
            case Material.LADDER: {
                if (face == 0 || face == 1) {
                    return false;
                }
                if (!target.isTransparent()) {
                    meta = face;
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                }
                return false;
            }
            case Material.SIGN_POST: {
                if ((target.isSolid() || target.id == Material.SIGN_POST || target.id == Material.WALL_SIGN) && face != 0) {
                    if (face < 2 || face > 5) {
                        meta = (int) Math.floor(((player.getEntity().yaw + 180) * 16 / 360) + 0.5) & 0x0F;
                        return level.setBlock(block.x, block.y, block.z, Material.SIGN_POST, meta);
                    } else {
                        meta = face;
                        return level.setBlock(block.x, block.y, block.z, Material.WALL_SIGN, meta);
                    }
                }
                return false;
            }
            case Material.TRAPDOOR: {
                Block targetBlock = target;
                int tid = targetBlock.id;
                boolean canAttach = tid == Material.SLAB || tid == Material.GLOWSTONE_BLOCK
                        || tid == Material.WOOD_SLAB || (!targetBlock.isTransparent() || isStair(tid));
                if (canAttach && face != 0 && face != 1) {
                    int[] faces = {0, 0, 0, 1, 2, 3};
                    meta = faces[face] & 0x03;
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                }
                return false;
            }
            case Material.WOOD_DOOR_BLOCK:
            case Material.IRON_DOOR_BLOCK: {
                if (face != 1) {
                    return false;
                }
                Block blockUp = getSide(1);
                Block blockDown = getSide(0);
                if (!blockUp.isReplaceable() || blockDown.isTransparent()) {
                    return false;
                }
                int direction = player.getEntity().getDirection();
                int[] faces = {3, 4, 2, 5};
                Block next = getSide(faces[((direction + 2) % 4)]);
                Block next2 = getSide(faces[direction]);
                int metaUp = 0x08;
                if (next.id == id || (!next2.isTransparent() && next.isTransparent())) {
                    metaUp |= 0x01;
                }
                level.setBlock(blockUp.x, blockUp.y, blockUp.z, id, metaUp);
                meta = direction & 0x03;
                return level.setBlock(block.x, block.y, block.z, id, meta);
            }
            case Material.BED_BLOCK: {
                Block down = getSide(0);
                if (!down.isTransparent()) {
                    int d = player.getEntity().getDirection();
                    int[] faces = {3, 4, 2, 5};
                    Block next = getSide(faces[((d + 3) % 4)]);
                    Block downNext = next.getSide(0);
                    if (next.isReplaceable() && !downNext.isTransparent()) {
                        int bedMeta = ((d + 3) % 4) & 0x03;
                        level.setBlock(block.x, block.y, block.z, id, bedMeta);
                        level.setBlock(next.x, next.y, next.z, id, bedMeta | 0x08);
                        return true;
                    }
                }
                return false;
            }
            case Material.WOOD: {
                int[] faces = {0, 0, 0x08, 0x08, 0x04, 0x04};
                meta = (meta & 0x03) | faces[face];
                return level.setBlock(block.x, block.y, block.z, id, meta);
            }
            case Material.LEAVES: {
                meta |= 0x04;
                return level.setBlock(block.x, block.y, block.z, id, meta);
            }
            case Material.CARPET: {
                if (getSide(0).getId() != Material.AIR) {
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                }
                return false;
            }
            case Material.SNOW_LAYER: {
                if (getSide(0).isSolid()) {
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                }
                return false;
            }
            case Material.TALL_GRASS: {
                int downId = getSide(0).getId();
                if (downId == Material.GRASS || downId == Material.DIRT || downId == Material.FARMLAND) {
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                }
                return false;
            }
            case Material.DEAD_BUSH:
            case Material.DANDELION:
            case Material.CYAN_FLOWER:
            case Material.BROWN_MUSHROOM:
            case Material.RED_MUSHROOM:
            case Material.SAPLING: {
                int downId = getSide(0).getId();
                if (downId == Material.GRASS || downId == Material.DIRT || downId == Material.FARMLAND) {
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                }
                return false;
            }
            default: {
                if (id == Material.WOOD_STAIRS || id == Material.COBBLESTONE_STAIRS
                        || id == Material.BRICK_STAIRS || id == Material.STONE_BRICK_STAIRS
                        || id == Material.NETHER_BRICKS_STAIRS || id == Material.SANDSTONE_STAIRS
                        || id == Material.SPRUCE_WOOD_STAIRS || id == Material.BIRCH_WOOD_STAIRS
                        || id == Material.JUNGLE_WOOD_STAIRS || id == Material.QUARTZ_STAIRS) {
                    int[] faces = {0, 2, 1, 3};
                    meta = faces[player.getEntity().getDirection()] & 0x03;
                    if ((fy > 0.5 && face != 1) || face == 0) {
                        meta |= 0x04;
                    }
                    return level.setBlock(block.x, block.y, block.z, id, meta);
                }
                boolean placed = level.setBlock(block.x, block.y, block.z, id, meta);
                if (hasPhysics()) { // Port of FallableBlock::place()
                    BlockUpdate.neighborChanged(level, block.x, block.y, block.z, id, meta);
                }
                return placed;
            }
        }
    }

    private boolean placeWoodSlab(Player player, Block block, Block target, int face, double fy) {
        meta &= 0x07;
        if (face == 0) {
            if (target.id == Material.WOOD_SLAB && (target.meta & 0x08) == 0x08 && (target.meta & 0x07) == (meta & 0x07)) {
                return level.setBlock(target.x, target.y, target.z, Material.DOUBLE_WOOD_SLAB, meta);
            } else if (block.id == Material.WOOD_SLAB && (block.meta & 0x07) == (meta & 0x07)) {
                return level.setBlock(block.x, block.y, block.z, Material.DOUBLE_WOOD_SLAB, meta);
            } else {
                meta |= 0x08;
            }
        } else if (face == 1) {
            if (target.id == Material.WOOD_SLAB && (target.meta & 0x08) == 0 && (target.meta & 0x07) == (meta & 0x07)) {
                return level.setBlock(target.x, target.y, target.z, Material.DOUBLE_WOOD_SLAB, meta);
            } else if (block.id == Material.WOOD_SLAB && (block.meta & 0x07) == (meta & 0x07)) {
                return level.setBlock(block.x, block.y, block.z, Material.DOUBLE_WOOD_SLAB, meta);
            }
        } else if (!player.getEntity().inBlock(block)) {
            if (block.id == Material.WOOD_SLAB) {
                if ((block.meta & 0x07) == (meta & 0x07)) {
                    return level.setBlock(block.x, block.y, block.z, Material.DOUBLE_WOOD_SLAB, meta);
                }
                return false;
            } else if (fy > 0.5) {
                meta |= 0x08;
            }
        } else {
            return false;
        }
        if (block.id == Material.WOOD_SLAB && (target.meta & 0x07) != (meta & 0x07)) {
            return false;
        }
        return level.setBlock(block.x, block.y, block.z, id, meta);
    }

    private static boolean isStair(int id) {
        return id == Material.WOOD_STAIRS || id == Material.COBBLESTONE_STAIRS
                || id == Material.BRICK_STAIRS || id == Material.STONE_BRICK_STAIRS
                || id == Material.NETHER_BRICKS_STAIRS || id == Material.SANDSTONE_STAIRS
                || id == Material.SPRUCE_WOOD_STAIRS || id == Material.BIRCH_WOOD_STAIRS
                || id == Material.JUNGLE_WOOD_STAIRS || id == Material.QUARTZ_STAIRS;
    }

    public boolean onActivate(Item item, Player player) {
        if (id == Material.CHEST) {
            if (!getSide(1).isTransparent()) {
                return true;
            }
            Tile tile = tileAt();
            Tile chest = tile != null ? tile : level.addTile(Tile.CLASS_CHEST, x, y, z);
            if ((player.getGamemode() & 0x01) == 0x01) {
                return true;
            }
            chest.openInventory(player);
            return true;
        }
        if (id == Material.FURNACE || id == Material.BURNING_FURNACE) {
            Tile tile = tileAt();
            Tile furnace = tile != null ? tile : level.addTile(Tile.CLASS_FURNACE, x, y, z);
            if ((player.getGamemode() & 0x01) == 0x01) {
                return true;
            }
            furnace.openInventory(player);
            return true;
        }
        if (id == Material.WORKBENCH) {
            player.setCraftType(1);
            return true;
        }
        if (id == Material.STONECUTTER) {
            player.setCraftType(2);
            return true;
        }
        if ((id == Material.GRASS || id == Material.DIRT) && item.isHoe()) {
            if (!getSide(1).isTransparent()) {
                return false;
            }
            if ((player.getGamemode() & 0x01) == 0) {
                item.useOn(false);
                if (item.getMetadata() >= item.getMaxDurability()) {
                    player.setSlot(player.getSlotIndex(), BlockRegistry.getItem(Material.AIR, 0, 0), false);
                } else {
                    player.setSlot(player.getSlotIndex(), item, true);
                }
            }
            level.setBlock(x, y, z, Material.FARMLAND, 0);
            return true;
        }
        if (id == Material.TRAPDOOR) {
            meta ^= 0x04;
            return level.setBlock(x, y, z, id, meta);
        }
        if (id == Material.WOOD_DOOR_BLOCK || id == Material.IRON_DOOR_BLOCK) {
            if ((meta & 0x08) == 0x08) {
                Block down = getSide(0);
                if (down.getId() == id) {
                    int newMeta = down.getMetadata() ^ 0x04;
                    return level.setBlock(down.x, down.y, down.z, id, newMeta);
                }
                return false;
            }
            meta ^= 0x04;
            return level.setBlock(x, y, z, id, meta);
        }
        if (id == Material.FENCE_GATE) {
            int newMeta = meta;
            if ((newMeta & 4) != 0) {
                newMeta ^= 4;
            } else {
                double direction = (player.getEntity().yaw * 4 / 360) + 0.5;
                int blockDirection = (int) direction;
                if (direction < blockDirection) {
                    --blockDirection;
                }
                blockDirection &= 3;
                if ((newMeta & 3) == ((blockDirection + 2) & 3)) {
                    newMeta = blockDirection;
                }
                newMeta |= 4;
            }
            return level.setBlock(x, y, z, id, newMeta);
        }
        if (id == Material.BED_BLOCK) {
            // Port of BedBlock::onActivate().
            if (!"night".equals(io.nostalgiacore.world.MobSpawner.getPhase(level))) {
                player.sendChat("You can only sleep at night");
                return true;
            }
            Block blockNorth = getSide(2);
            Block blockSouth = getSide(3);
            Block blockEast = getSide(5);
            Block blockWest = getSide(4);
            Block bed;
            if ((meta & 0x08) == 0x08) {
                bed = this;
            } else if (blockNorth.getId() == id && (blockNorth.meta & 0x08) == 0x08) {
                bed = blockNorth;
            } else if (blockSouth.getId() == id && (blockSouth.meta & 0x08) == 0x08) {
                bed = blockSouth;
            } else if (blockEast.getId() == id && (blockEast.meta & 0x08) == 0x08) {
                bed = blockEast;
            } else if (blockWest.getId() == id && (blockWest.meta & 0x08) == 0x08) {
                bed = blockWest;
            } else {
                player.sendChat("This bed is incomplete");
                return true;
            }
            if (!player.sleepOn(new Position(bed.x, bed.y, bed.z, level))) {
                player.sendChat("This bed is occupied");
            }
            return true;
        }
        return false;
    }

    /** Port of BedBlock::findStandUpPosition(). */
    public static Position findStandUpPosition(Level level, int x, int y, int z) {
        int[][] headOffsets = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
        int direction = level.getBlock(x, y, z)[1] & 0x3;
        for (int v7 = 0; v7 <= 1; ++v7) {
            int minX = x - headOffsets[direction][0] * v7 - 1;
            int minZ = z - headOffsets[direction][1] * v7 - 1;
            int maxX = minX + 2;
            int maxZ = minZ + 2;
            for (int xCheck = minX; xCheck <= maxX; ++xCheck) {
                for (int zCheck = minZ; zCheck <= maxZ; ++zCheck) {
                    int idCheck = level.getBlockId(xCheck, y - 1, zCheck);
                    if (!io.nostalgiacore.material.BlockRegistry.get(idCheck, 0).isTransparent()
                            && level.getBlockId(xCheck, y, zCheck) == 0
                            && level.getBlockId(xCheck, y + 1, zCheck) == 0) {
                        return new Position(xCheck, y, zCheck, level);
                    }
                }
            }
        }
        return null;
    }

    /** Port of Block::onUpdate(); block behaviours that react to updates override it. */
    public boolean onUpdate(Level level, int x, int y, int z, int type) {
        if (LiquidBlock.isLiquid(id)) {
            return LiquidBlock.onUpdate(level, x, y, z, type, id);
        }
        if (id == Material.FIRE) {
            BlockUpdate.onUpdate(level, x, y, z, type);
        }
        return false;
    }

    /** Port of Block::neighborChanged(). */
    public void neighborChanged(Level level, int x, int y, int z, int nX, int nY, int nZ, int oldID) {
        switch (id) {
            case Material.BED_BLOCK -> bedNeighborChanged(level, x, y, z);
            default -> {
                if (LiquidBlock.isLiquid(id)) {
                    LiquidBlock.neighborChanged(level, x, y, z, oldID, id);
                } else {
                    BlockUpdate.neighborChanged(level, x, y, z, id, meta);
                }
            }
        }
    }

    /** Port of BedBlock::neighborChanged(): removes an orphan bed half. */
    private void bedNeighborChanged(Level level, int x, int y, int z) {
        int[][] offsets = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
        int blockMeta = level.getBlock(x, y, z)[1];
        int dir = blockMeta & 3;
        boolean isHead = ((blockMeta >> 3) & 1) != 0;
        int offX = offsets[dir][0];
        int offZ = offsets[dir][1];
        if (isHead) {
            if (level.getBlockId(x - offX, y, z - offZ) != Material.BED_BLOCK) {
                level.fastSetBlockUpdate(x, y, z, 0, 0, true);
            }
        } else if (level.getBlockId(x + offX, y, z + offZ) != Material.BED_BLOCK) {
            level.fastSetBlockUpdate(x, y, z, 0, 0, true);
            io.nostalgiacore.Server server = io.nostalgiacore.Server.current;
            if (server != null) {
                server.getEntityManager().dropRawPos(level,
                        x + (Utils.lcgValue() * 0.7) + 0.15,
                        y + (Utils.lcgValue() * 0.7) + 0.15,
                        z + (Utils.lcgValue() * 0.7) + 0.15,
                        BlockRegistry.getItem(Material.BED, 0, 1),
                        Utils.lcgValue() * 0.2 - 0.1, 0.2, Utils.lcgValue() * 0.2 - 0.1);
            }
        }
    }

    public Position getPosition() {
        return new Position(x, y, z, level);
    }

    @Override
    public String toString() {
        return name + "(" + id + ":" + meta + ")";
    }
}
