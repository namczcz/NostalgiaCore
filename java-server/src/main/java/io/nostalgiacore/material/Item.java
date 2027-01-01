package io.nostalgiacore.material;

/** Port of src/material/Item.php plus the simple item subclasses (data driven). */
public class Item {
    private final int id;
    private int meta;
    private int count;
    private final int maxStackSize;
    private final String name;
    private final BlockRegistry.ItemDef def;

    Item(BlockRegistry.ItemDef def, int meta, int count) {
        this.id = def.id;
        this.meta = meta;
        this.count = count;
        this.maxStackSize = def.maxStackSize;
        this.name = def.name;
        this.def = def;
    }

    Item(int id, int meta, int count, String name) {
        this.id = id;
        this.meta = meta;
        this.count = count;
        this.name = name;
        this.def = null;
        this.maxStackSize = 64;
    }

    public int getId() {
        return id;
    }

    public int getMetadata() {
        return meta;
    }

    public void setMeta(int meta) {
        this.meta = meta;
    }

    /** Port of ItemTool::useOn() / Item::useOn(). Meta carries the durability. */
    public boolean useOn(boolean entity) {
        if (!isTool()) {
            return false;
        }
        if (isSword() && !entity) {
            meta += 2;
        } else if (entity && !isSword()) {
            meta += 2;
        } else {
            meta++;
        }
        return true;
    }

    /**
     * Port of Item::useOn($object, $force): tools always wear through the
     * ItemTool override, every other item (armour included) only wears when
     * $force is set.
     */
    public boolean useOn(boolean entity, boolean force) {
        if (isTool()) {
            return useOn(entity);
        }
        if (!force) {
            return false;
        }
        if (entity && !isSword()) {
            meta += 2;
        } else {
            meta++;
        }
        return true;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public int getMaxStackSize() {
        return maxStackSize;
    }

    public String getName() {
        return name;
    }

    public boolean isTool() {
        return def != null && def.is(BlockRegistry.I_TOOL);
    }

    public boolean isArmor() {
        return def != null && def.is(BlockRegistry.I_ARMOR);
    }

    public boolean isSword() {
        return def != null && def.is(BlockRegistry.I_SWORD);
    }

    public boolean isPickaxe() {
        return def != null && def.is(BlockRegistry.I_PICKAXE);
    }

    public boolean isAxe() {
        return def != null && def.is(BlockRegistry.I_AXE);
    }

    public boolean isShovel() {
        return def != null && def.is(BlockRegistry.I_SHOVEL);
    }

    public boolean isHoe() {
        return def != null && def.is(BlockRegistry.I_HOE);
    }

    public boolean isShears() {
        return def != null && def.is(BlockRegistry.I_SHEARS);
    }

    /** ItemTool::getLevel(). */
    public int getLevel() {
        return def == null ? 0 : Math.max(0, def.level);
    }

    public int getPickaxeLevel() {
        return isPickaxe() ? getLevel() : 0;
    }

    public int getMaxDurability() {
        return def == null ? -1 : def.maxDurability;
    }

    /** Port of Item::DEF_DAMAGE. */
    public static final int DEF_DAMAGE = 1;

    /**
     * Port of Item::getDamageAgainstOf() together with the per tool overrides in
     * src/material/item/tool/*.php (the values only depend on the item id).
     */
    public int getDamageAgainstOf(io.nostalgiacore.entity.Entity e) {
        return switch (id) {
            case Material.WOODEN_SWORD, Material.GOLDEN_SWORD -> 4;
            case Material.STONE_SWORD -> 5;
            case Material.IRON_SWORD -> 6;
            case Material.DIAMOND_SWORD -> 7;
            case Material.WOODEN_AXE, Material.GOLDEN_AXE -> 3;
            case Material.STONE_AXE -> 4;
            case Material.IRON_AXE -> 5;
            case Material.DIAMOND_AXE -> 6;
            case Material.WOODEN_PICKAXE, Material.GOLDEN_PICKAXE -> 2;
            case Material.STONE_PICKAXE -> 3;
            case Material.IRON_PICKAXE -> 4;
            case Material.DIAMOND_PICKAXE -> 5;
            case Material.STONE_SHOVEL -> 2;
            case Material.IRON_SHOVEL -> 3;
            case Material.DIAMOND_SHOVEL -> 4;
            default -> DEF_DAMAGE;
        };
    }

    /** Port of ArmorItem::getDamageReduceAmount() for every armour piece. */
    public int getDamageReduceAmount() {
        return switch (id) {
            case Material.LEATHER_CAP, Material.LEATHER_BOOTS -> 1;
            case Material.LEATHER_TUNIC -> 3;
            case Material.LEATHER_PANTS -> 2;
            case Material.CHAIN_HELMET, Material.CHAIN_BOOTS -> 1;
            case Material.CHAIN_CHESTPLATE -> 5;
            case Material.CHAIN_LEGGINGS -> 4;
            case Material.IRON_HELMET, Material.IRON_BOOTS -> 2;
            case Material.IRON_CHESTPLATE -> 6;
            case Material.IRON_LEGGINGS -> 5;
            case Material.DIAMOND_HELMET, Material.DIAMOND_BOOTS -> 3;
            case Material.DIAMOND_CHESTPLATE -> 8;
            case Material.DIAMOND_LEGGINGS -> 6;
            case Material.GOLDEN_HELMET, Material.GOLDEN_BOOTS -> 1;
            case Material.GOLDEN_CHESTPLATE -> 5;
            case Material.GOLDEN_LEGGINGS -> 3;
            default -> 0;
        };
    }

    /** Item id used when this item is placed (some items map to a block id). */
    private int blockId() {
        if (id > 0 && id <= 0xFF) {
            return id;
        }
        return switch (id) {
            case Material.WOODEN_DOOR -> Material.WOOD_DOOR_BLOCK;
            case Material.IRON_DOOR -> Material.IRON_DOOR_BLOCK;
            case Material.SIGN -> Material.SIGN_POST;
            case Material.BED -> Material.BED_BLOCK;
            case Material.SEEDS -> Material.WHEAT_BLOCK;
            case Material.CAKE -> Material.CAKE_BLOCK;
            case Material.PUMPKIN_SEEDS -> Material.PUMPKIN_STEM;
            case Material.MELON_SEEDS -> Material.MELON_STEM;
            case Material.BEETROOT_SEEDS -> Material.BEETROOT_BLOCK;
            case Material.SUGARCANE -> Material.SUGARCANE_BLOCK;
            default -> 0;
        };
    }

    public boolean isPlaceable() {
        int b = blockId();
        return b > 0 && BlockRegistry.isBlock(b) && BlockRegistry.getDef(b).is(BlockRegistry.PLACEABLE);
    }

    public Block getBlock() {
        int b = blockId();
        if (b <= 0) {
            return BlockRegistry.get(Material.AIR, 0);
        }
        return BlockRegistry.get(b, meta);
    }

    private static final java.util.Map<Integer, Integer> FUEL = new java.util.HashMap<>();
    private static final java.util.Map<Integer, int[]> SMELTING = new java.util.HashMap<>();

    static {
        // Port of src/recipes/FuelData.php.
        FUEL.put(Material.COAL, 80);
        FUEL.put(Material.COAL_BLOCK, 800);
        FUEL.put(Material.WOOD, 15);
        FUEL.put(Material.PLANKS, 15);
        FUEL.put(Material.SAPLING, 5);
        FUEL.put(Material.WOODEN_AXE, 10);
        FUEL.put(Material.WOODEN_PICKAXE, 10);
        FUEL.put(Material.WOODEN_SWORD, 10);
        FUEL.put(Material.WOODEN_SHOVEL, 10);
        FUEL.put(Material.WOODEN_HOE, 10);
        FUEL.put(Material.STICK, 5);
        FUEL.put(Material.FENCE, 15);
        FUEL.put(Material.FENCE_GATE, 15);
        FUEL.put(Material.WOOD_STAIRS, 15);
        FUEL.put(Material.SPRUCE_WOOD_STAIRS, 15);
        FUEL.put(Material.BIRCH_WOOD_STAIRS, 15);
        FUEL.put(Material.JUNGLE_WOOD_STAIRS, 15);
        FUEL.put(Material.TRAPDOOR, 15);
        FUEL.put(Material.WORKBENCH, 15);
        FUEL.put(Material.BOOKSHELF, 15);
        FUEL.put(Material.CHEST, 15);
        FUEL.put(Material.BUCKET, 1000);

        // Port of src/recipes/SmeltingData.php.
        SMELTING.put(Material.COBBLESTONE, new int[]{Material.STONE, 0});
        SMELTING.put(Material.SAND, new int[]{Material.GLASS, 0});
        SMELTING.put(Material.WOOD, new int[]{Material.COAL, 1});
        SMELTING.put(Material.GOLD_ORE, new int[]{Material.GOLD_INGOT, 0});
        SMELTING.put(Material.IRON_ORE, new int[]{Material.IRON_INGOT, 0});
        SMELTING.put(Material.NETHERRACK, new int[]{Material.NETHER_BRICK, 0});
        SMELTING.put(Material.RAW_PORKCHOP, new int[]{Material.COOKED_PORKCHOP, 0});
        SMELTING.put(Material.CLAY, new int[]{Material.BRICK, 0});
        SMELTING.put(Material.CACTUS, new int[]{Material.DYE, 2});
        SMELTING.put(Material.RED_MUSHROOM, new int[]{Material.DYE, 1});
        SMELTING.put(Material.BEEF, new int[]{Material.STEAK, 0});
        SMELTING.put(Material.RAW_CHICKEN, new int[]{Material.COOKED_CHICKEN, 0});
        SMELTING.put(Material.POTATO, new int[]{Material.BAKED_POTATO, 0});
    }

    /** Port of Item::getFuelTime(). Returns -1 when this item is not a fuel. */
    public int getFuelTime() {
        Integer duration = FUEL.get(id);
        if (duration == null) {
            return -1;
        }
        if (id != Material.BUCKET || meta == 10) {
            return duration;
        }
        return -1;
    }

    /** Port of Item::getSmeltItem(). Returns null when this item cannot be smelted. */
    public Item getSmeltItem() {
        int[] product = SMELTING.get(id);
        if (product == null) {
            return null;
        }
        return BlockRegistry.getItem(product[0], product[1], 1);
    }

    public int getFoodHeal() {
        return switch (id) {
            case Material.APPLE -> 4;
            case Material.MUSHROOM_STEW -> 10;
            case Material.BEETROOT_SOUP -> 10;
            case Material.BREAD -> 5;
            case Material.RAW_PORKCHOP -> 3;
            case Material.COOKED_PORKCHOP -> 8;
            case Material.MELON -> 2;
            case Material.BEEF -> 3;
            case Material.STEAK -> 8;
            case Material.RAW_CHICKEN -> 2;
            case Material.COOKED_CHICKEN -> 6;
            case Material.CARROT -> 4;
            case Material.POTATO -> 1;
            case Material.BAKED_POTATO -> 6;
            case Material.PUMPKIN_PIE -> 8;
            case Material.GOLDEN_APPLE -> 10;
            case Material.BEETROOT -> 1;
            default -> 0;
        };
    }

    @Override
    public String toString() {
        return "Item(" + id + ":" + meta + " x" + count + ")";
    }
}
