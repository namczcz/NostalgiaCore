package io.nostalgiacore.world.generator.object;

/** Port of src/world/generator/object/OreType.php. */
public class OreType {
    public final int block;
    public final int clusterCount;
    public final int clusterSize;
    public final int maxHeight;
    public final int minHeight;

    public OreType(int block, int clusterCount, int clusterSize, int minHeight, int maxHeight) {
        this.block = block;
        this.clusterCount = clusterCount;
        this.clusterSize = clusterSize;
        this.maxHeight = maxHeight;
        this.minHeight = minHeight;
    }
}
