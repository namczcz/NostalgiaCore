package io.nostalgiacore.world.generator.object.tree;

import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.world.Level;

/** Port of src/world/generator/object/tree/TreeObject.php. */
public class TreeObject {

    /** Block ids a tree may grow through (PHP: array keys 0, 6, 8, 9, 18). */
    protected static boolean isOverridable(int id) {
        return id == 0 || id == 6 || id == 8 || id == 9 || id == 18;
    }

    /** Sapling metadata values, see SaplingBlock. */
    public static final int OAK = 0;
    public static final int SPRUCE = 1;
    public static final int BIRCH = 2;
    public static final int JUNGLE = 3;

    public int type = 0;

    public static void growTree(Level level, int x, int y, int z, PhpRandom random, int type) {
        TreeObject tree;
        switch (type & 0x03) {
            case SPRUCE:
                if (random.nextRange(0, 1) == 1) {
                    tree = new SpruceTreeObject();
                } else {
                    tree = new PineTreeObject();
                }
                break;
            case BIRCH:
                tree = new SmallTreeObject();
                tree.type = BIRCH;
                break;
            case JUNGLE:
                tree = new SmallTreeObject();
                tree.type = JUNGLE;
                break;
            default:
            case OAK:
                tree = new SmallTreeObject();
                break;
        }
        if (tree.canPlaceObject(level, x, y, z, random)) {
            tree.placeObject(level, x, y, z, random);
        }
    }

    public boolean canPlaceObject(Level level, int x, int y, int z, PhpRandom random) {
        return false;
    }

    public void placeObject(Level level, int x, int y, int z, PhpRandom random) {
    }
}
