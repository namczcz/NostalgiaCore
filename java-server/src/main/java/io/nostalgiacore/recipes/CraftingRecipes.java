package io.nostalgiacore.recipes;

import io.nostalgiacore.material.Material;
import io.nostalgiacore.material.BlockRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/recipes/CraftingRecipes.php. */
public final class CraftingRecipes {
    public static final int TYPE_SMALL = 0;
    public static final int TYPE_BIG = 1;
    public static final int TYPE_STONE = 2;

    private static final String[] SMALL = {
            "CLAY:?x4=>CLAY_BLOCK:0x1",
            "WOODEN_PLANKS:?x4=>WORKBENCH:0x1",
            "GLOWSTONE_DUST:?x4=>GLOWSTONE_BLOCK:0x1",
            "PUMPKIN:?x1,TORCH:?x1=>LIT_PUMPKIN:0x1",
            "SNOWBALL:?x4=>SNOW_BLOCK:0x1",
            "WOODEN_PLANKS:?x2=>STICK:0x4",
            "COBBLESTONE:?x4=>STONECUTTER:0x1",
            "WOOD:0x1=>WOODEN_PLANKS:0x4",
            "WOOD:1x1=>WOODEN_PLANKS:1x4",
            "WOOD:2x1=>WOODEN_PLANKS:2x4",
            "WOOL:0x1,DYE:0x1=>WOOL:15x1",
            "WOOL:0x1,DYE:1x1=>WOOL:14x1",
            "WOOL:0x1,DYE:2x1=>WOOL:13x1",
            "WOOL:0x1,DYE:3x1=>WOOL:12x1",
            "WOOL:0x1,DYE:4x1=>WOOL:11x1",
            "WOOL:0x1,DYE:5x1=>WOOL:10x1",
            "WOOL:0x1,DYE:6x1=>WOOL:9x1",
            "WOOL:0x1,DYE:7x1=>WOOL:8x1",
            "WOOL:0x1,DYE:8x1=>WOOL:7x1",
            "WOOL:0x1,DYE:9x1=>WOOL:6x1",
            "WOOL:0x1,DYE:10x1=>WOOL:5x1",
            "WOOL:0x1,DYE:11x1=>WOOL:4x1",
            "WOOL:0x1,DYE:12x1=>WOOL:3x1",
            "WOOL:0x1,DYE:13x1=>WOOL:2x1",
            "WOOL:0x1,DYE:14x1=>WOOL:1x1",
            "STRING:?x4=>WOOL:0x1",
            "IRON_INGOT:?x1,FLINT:?x1=>FLINT_STEEL:0x1",
            "IRON_INGOT:?x2=>SHEARS:0x1",
            "COAL:0x1,STICK:?x1=>TORCH:0x4",
            "COAL:1x1,STICK:?x1=>TORCH:0x4",
            "MELON_SLICE:?x1=>MELON_SEEDS:0x1",
            "PUMPKIN:?x1=>PUMPKIN_SEEDS:0x4",
            "PUMPKIN:?x1,EGG:?x1,SUGAR:?x1=>PUMPKIN_PIE:0x1",
            "BROWN_MUSHROOM:?x1,RED_MUSHROOM:?x1,BOWL:?x1=>MUSHROOM_STEW:0x1",
            "SUGARCANE:?x1=>SUGAR:0x1",
            "HAY_BALE:?x1=>WHEAT:0x9",
            "DIAMOND_BLOCK:?x1=>DIAMOND:0x9",
            "GOLD_BLOCK:?x1=>GOLD_INGOT:0x9",
            "IRON_BLOCK:?x1=>IRON_INGOT:0x9",
            "LAPIS_BLOCK:?x1=>DYE:4x9",
            "DANDELION:?x1=>DYE:11x2",
            "BONE:?x1=>DYE:15x3",
            "DYE:0x1,DYE:14x1=>DYE:3x2",
            "DYE:0x1,DYE:1x1,DYE:11x1=>DYE:3x3",
            "DYE:1x1,DYE:15x1=>DYE:9x2",
            "DYE:1x1,DYE:11x1=>DYE:14x2",
            "DYE:2x1,DYE:15x1=>DYE:10x2",
            "DYE:4x1,DYE:15x1=>DYE:12x2",
            "DYE:2x1,DYE:4x1=>DYE:6x2",
            "DYE:1x1,DYE:4x1=>DYE:5x2",
            "DYE:1x1,DYE:4x1,DYE:15x1=>DYE:13x3",
            "BEETROOT:?x1=>DYE:1x2",
            "DYE:15x1,DYE:1x2,DYE:4x1=>DYE:13x4",
            "DYE:5x1,DYE:9x1=>DYE:13x2",
            "DYE:0x1,DYE:15x1=>DYE:8x2",
            "DYE:0x1,DYE:15x2=>DYE:7x3",
            "DYE:0x1,DYE:8x1=>DYE:7x2",
            "WOOL:14x2=>CARPET:14x3",
    };

    private static final String[] BIG = {
            "WOOL:?x3,WOODEN_PLANKS:?x3=>BED:0x1",
            "WOODEN_PLANKS:?x8=>CHEST:0x1",
            "STICK:?x6=>FENCE:0x2",
            "STICK:?x4,WOODEN_PLANKS:?x2=>FENCE_GATE:0x1",
            "COBBLESTONE:?x8=>FURNACE:0x1",
            "GLASS:?x6=>GLASS_PANE:0x16",
            "STICK:?x7=>LADDER:0x2",
            "DIAMOND:?x3,IRON_INGOT:?x6=>NETHER_REACTOR:0x1",
            "WOODEN_PLANKS:?x6=>TRAPDOOR:0x2",
            "WOODEN_PLANKS:?x6=>WOODEN_DOOR:0x1",
            "WOODEN_PLANKS:0x6=>WOODEN_STAIRS:0x4",
            "WOODEN_PLANKS:0x3=>WOOD_SLAB:0x6",
            "WOODEN_PLANKS:1x6=>SPRUCE_WOOD_STAIRS:0x4",
            "WOODEN_PLANKS:1x3=>WOOD_SLAB:1x6",
            "WOODEN_PLANKS:2x6=>BIRCH_WOOD_STAIRS:0x4",
            "WOODEN_PLANKS:2x3=>WOOD_SLAB:2x6",
            "STICK:?x1,FEATHER:?x1,FLINT:?x1=>ARROW:0x4",
            "STICK:?x3,STRING:?x3=>BOW:0x1",
            "IRON_INGOT:?x3=>BUCKET:0x1",
            "GOLD_INGOT:?x4,REDSTONE_DUST:?x1=>CLOCK:0x1",
            "IRON_INGOT:?x4,REDSTONE_DUST:?x1=>COMPASS:0x1",
            "DIAMOND:?x3,STICK:?x2=>DIAMOND_AXE:0x1",
            "DIAMOND:?x2,STICK:?x2=>DIAMOND_HOE:0x1",
            "DIAMOND:?x3,STICK:?x2=>DIAMOND_PICKAXE:0x1",
            "DIAMOND:?x1,STICK:?x2=>DIAMOND_SHOVEL:0x1",
            "DIAMOND:?x2,STICK:?x1=>DIAMOND_SWORD:0x1",
            "GOLD_INGOT:?x3,STICK:?x2=>GOLDEN_AXE:0x1",
            "GOLD_INGOT:?x2,STICK:?x2=>GOLDEN_HOE:0x1",
            "GOLD_INGOT:?x3,STICK:?x2=>GOLDEN_PICKAXE:0x1",
            "GOLD_INGOT:?x1,STICK:?x2=>GOLDEN_SHOVEL:0x1",
            "GOLD_INGOT:?x2,STICK:?x1=>GOLDEN_SWORD:0x1",
            "IRON_INGOT:?x3,STICK:?x2=>IRON_AXE:0x1",
            "IRON_INGOT:?x2,STICK:?x2=>IRON_HOE:0x1",
            "IRON_INGOT:?x3,STICK:?x2=>IRON_PICKAXE:0x1",
            "IRON_INGOT:?x1,STICK:?x2=>IRON_SHOVEL:0x1",
            "IRON_INGOT:?x2,STICK:?x1=>IRON_SWORD:0x1",
            "COBBLESTONE:?x3,STICK:?x2=>STONE_AXE:0x1",
            "COBBLESTONE:?x2,STICK:?x2=>STONE_HOE:0x1",
            "COBBLESTONE:?x3,STICK:?x2=>STONE_PICKAXE:0x1",
            "COBBLESTONE:?x1,STICK:?x2=>STONE_SHOVEL:0x1",
            "COBBLESTONE:?x2,STICK:?x1=>STONE_SWORD:0x1",
            "SAND:?x4,GUNPOWDER:?x5=>TNT:0x1",
            "WOODEN_PLANKS:?x3,STICK:?x2=>WOODEN_AXE:0x1",
            "WOODEN_PLANKS:?x2,STICK:?x2=>WOODEN_HOE:0x1",
            "WOODEN_PLANKS:?x3,STICK:?x2=>WOODEN_PICKAXE:0x1",
            "WOODEN_PLANKS:?x1,STICK:?x2=>WOODEN_SHOVEL:0x1",
            "WOODEN_PLANKS:?x2,STICK:?x1=>WOODEN_SWORD:0x1",
            "IRON_INGOT:?x6,STICK:?x1=>RAIL:0x16",
            "GOLD_INGOT:?x6,STICK:?x1,REDSTONE:?x1=>POWERED_RAIL:0x6",
            "BEETROOT:?x4,BOWL:?x1=>BEETROOT_SOUP:0x1",
            "WOODEN_PLANKS:?x3=>BOWL:0x4",
            "WHEAT:?x3=>BREAD:0x1",
            "WHEAT:?x3,BUCKET:1x3,EGG:?x1,SUGAR:?x2=>CAKE:0x1",
            "DIAMOND:?x4=>DIAMOND_BOOTS:0x1",
            "DIAMOND:?x8=>DIAMOND_CHESTPLATE:0x1",
            "DIAMOND:?x5=>DIAMOND_HELMET:0x1",
            "DIAMOND:?x7=>DIAMOND_LEGGINGS:0x1",
            "GOLD_INGOT:?x4=>GOLDEN_BOOTS:0x1",
            "GOLD_INGOT:?x8=>GOLDEN_CHESTPLATE:0x1",
            "GOLD_INGOT:?x5=>GOLDEN_HELMET:0x1",
            "GOLD_INGOT:?x7=>GOLDEN_LEGGINGS:0x1",
            "IRON_INGOT:?x4=>IRON_BOOTS:0x1",
            "IRON_INGOT:?x8=>IRON_CHESTPLATE:0x1",
            "IRON_INGOT:?x5=>IRON_HELMET:0x1",
            "IRON_INGOT:?x7=>IRON_LEGGINGS:0x1",
            "LEATHER:?x4=>LEATHER_BOOTS:0x1",
            "LEATHER:?x8=>LEATHER_TUNIC:0x1",
            "LEATHER:?x5=>LEATHER_CAP:0x1",
            "LEATHER:?x7=>LEATHER_PANTS:0x1",
            "DIAMOND:?x9=>DIAMOND_BLOCK:0x1",
            "GOLD_INGOT:?x9=>GOLD_BLOCK:0x1",
            "IRON_INGOT:?x9=>IRON_BLOCK:0x1",
            "IRON_INGOT:?x5=>MINECART:0x1",
            "WHEAT:?x9=>HAY_BALE:0x1",
            "PAPER:?x3=>BOOK:0x1",
            "WOODEN_PLANKS:?x6,BOOK:?x3=>BOOKSHELF:0x1",
            "DYE:4x9=>LAPIS_BLOCK:0x1",
            "WOOL:?x1,STICK:?x8=>PAINTING:0x1",
            "SUGARCANE:?x3=>PAPER:0x3",
            "WOODEN_PLANKS:?x6,STICK:?x1=>SIGN:0x1",
            "IRON_INGOT:?x6=>IRON_BARS:0x16",
            "COAL:0x9=>COAL_BLOCK:0x1",
            "COAL_BLOCK:?x1=>COAL:0x9",
            "MELON_SLICE:?x9=>MELON_BLOCK:0x1",
    };

    private static final String[] STONE = {
            "QUARTZ:?x4=>QUARTZ_BLOCK:0x1",
            "BRICKS_BLOCK:?x6=>BRICK_STAIRS:0x4",
            "BRICK:?x4=>BRICKS_BLOCK:0x1",
            "BRICKS_BLOCK:?x3=>SLAB:4x6",
            "SLAB:6x2=>QUARTZ_BLOCK:1x1",
            "COBBLESTONE:?x3=>SLAB:3x6",
            "COBBLESTONE:0x6=>STONE_WALL:0x6",
            "MOSSY_STONE:0x6=>STONE_WALL:1x6",
            "NETHER_BRICK:?x4=>NETHER_BRICKS:0x1",
            "NETHER_BRICKS:?x6=>NETHER_BRICKS_STAIRS:0x4",
            "QUARTZ_BLOCK:0x2=>QUARTZ_BLOCK:2x2",
            "QUARTZ_BLOCK:?x3=>SLAB:6x6",
            "SANDSTONE:0x6=>SANDSTONE_STAIRS:0x4",
            "SAND:?x4=>SANDSTONE:0x1",
            "SANDSTONE:0x4=>SANDSTONE:2x4",
            "SLAB:1x2=>SANDSTONE:1x1",
            "SANDSTONE:0x3=>SLAB:1x6",
            "STONE_BRICK:?x6=>STONE_BRICK_STAIRS:0x4",
            "STONE:?x4=>STONE_BRICK:0x4",
            "STONE_BRICKS:?x3=>SLAB:5x6",
            "STONE:?x3=>SLAB:0x6",
            "COBBLESTONE:?x6=>COBBLESTONE_STAIRS:0x4",
    };

    private static final class Recipe {
        final Map<Integer, int[]> ingredients;
        final int[] result;
        final String string;
        final int type;

        Recipe(Map<Integer, int[]> ingredients, int[] result, String string, int type) {
            this.ingredients = ingredients;
            this.result = result;
            this.string = string;
            this.type = type;
        }
    }

    private static final List<Recipe> RECIPES = new ArrayList<>();

    private CraftingRecipes() {
    }

    static {
        for (String recipe : SMALL) {
            RECIPES.add(parse(recipe, TYPE_SMALL));
        }
        for (String recipe : BIG) {
            RECIPES.add(parse(recipe, TYPE_BIG));
        }
        for (String recipe : STONE) {
            RECIPES.add(parse(recipe, TYPE_STONE));
        }
    }

    private static Recipe parse(String recipe, int type) {
        String[] parts = recipe.split("=>");
        Map<Integer, int[]> items = new LinkedHashMap<>();
        for (String ingredient : parts[0].split(",")) {
            String[] item = ingredient.split("x");
            String[] idMeta = item[0].split(":");
            String idName = idMeta[0];
            String metaText = idMeta.length > 1 ? idMeta[1] : "?";
            int id = Material.byName(idName);
            int meta = metaText.equals("?") ? -1 : parseInt(metaText, 0);
            int count = parseInt(item.length > 1 ? item[1] : "1", 1);
            if (!items.containsKey(id)) {
                items.put(id, new int[]{id, meta, count});
            } else {
                int[] existing = items.get(id);
                if (existing[1] != meta) {
                    existing[1] = -1;
                }
                existing[2] += 1;
            }
        }
        List<Integer> keys = new ArrayList<>(items.keySet());
        keys.sort(Comparator.naturalOrder());
        Map<Integer, int[]> sorted = new LinkedHashMap<>();
        for (int key : keys) {
            sorted.put(key, items.get(key));
        }
        String[] resultParts = parts[1].split("x");
        String[] resIdMeta = resultParts[0].split(":");
        int resultId = Material.byName(resIdMeta[0]);
        int resultMeta = parseInt(resIdMeta.length > 1 ? resIdMeta[1] : "0", 0);
        int resultCount = parseInt(resultParts.length > 1 ? resultParts[1] : "1", 1);
        int[] craftItem = {resultId, resultMeta, resultCount};

        StringBuilder sb = new StringBuilder();
        for (int[] item : sorted.values()) {
            sb.append(item[0]).append('x').append(item[2]).append(',');
        }
        sb.setLength(sb.length() - 1);
        sb.append("=>").append(craftItem[0]).append('x').append(craftItem[2]);
        return new Recipe(sorted, craftItem, sb.toString(), type);
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /**
     * Port of CraftingRecipes::canCraft(). recipeItems entries are {id, meta or -1, count}.
     */
    public static boolean canCraft(int[] craftItem, List<int[]> recipeItems, int type) {
        List<int[]> sorted = new ArrayList<>(recipeItems);
        sorted.sort(Comparator.comparingInt(a -> a[0]));
        StringBuilder sb = new StringBuilder();
        for (int[] item : sorted) {
            int count = item[2];
            if (craftItem[0] == Material.CAKE && item[0] == Material.BUCKET && item[1] == 1) {
                count = 3;
            }
            sb.append(item[0]).append('x').append(count).append(',');
        }
        if (sb.length() == 0) {
            return false;
        }
        sb.setLength(sb.length() - 1);
        sb.append("=>").append(craftItem[0]).append('x').append(craftItem[2]);
        String recipeString = sb.toString();

        for (Recipe recipe : RECIPES) {
            if (recipe.type != type || !recipe.string.equals(recipeString)) {
                continue;
            }
            boolean match = true;
            for (int[] ingredient : recipe.ingredients.values()) {
                int[] found = null;
                for (int[] item : sorted) {
                    if (item[0] == ingredient[0]) {
                        found = item;
                        break;
                    }
                }
                if (found == null) {
                    match = false;
                    break;
                }
                int foundCount = found[2];
                if (craftItem[0] == Material.CAKE && found[0] == Material.BUCKET && ingredient[1] == 1) {
                    foundCount = 3;
                }
                if ((found[1] != ingredient[1] && ingredient[1] != -1) || foundCount != ingredient[2]) {
                    match = false;
                    break;
                }
            }
            if (match && craftItem[0] == recipe.result[0]) {
                return true;
            }
        }
        return false;
    }
}
