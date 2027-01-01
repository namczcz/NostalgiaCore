package io.nostalgiacore.world.generator;

/**
 * Port of the loading parts of src/world/PocketChunkParser.php (a PocketMine map reader).
 */
public class PocketChunkParser {

    public static final int SECTOR_LENGTH = 4096;

    private int chunkLength;
    private byte[] raw;
    private int[] location = new int[1024];
    private byte[][][][] map;

    public boolean loadRaw(byte[] data) {
        this.raw = data;
        this.chunkLength = SECTOR_LENGTH * (data[0] & 0xFF);
        return true;
    }

    public boolean loadMap() {
        if (raw == null || raw.length == 0) {
            return false;
        }
        loadLocationTable();
        map = new byte[16][16][][];
        for (int x = 0; x < 16; ++x) {
            for (int z = 0; z < 16; ++z) {
                map[x][z] = parseChunk(x, z);
            }
        }
        raw = null;
        return true;
    }

    private void loadLocationTable() {
        location = new int[1024];
        for (int offset = 0; offset < 0x1000; offset += 4) {
            int data = readLInt(raw, offset);
            int sectors = data & 0xFF;
            if (sectors == 0) {
                continue;
            }
            int sectorLocation = data >> 8;
            location[offset >> 2] = sectorLocation * SECTOR_LENGTH;
        }
    }

    private byte[][] parseChunk(int x, int z) {
        int offset = location[x + (z << 5)];
        offset += 4;
        byte[][] sections = new byte[4][];
        for (int section = 0; section < 4; ++section) {
            int length = section == 0 ? 128 : 64;
            byte[] data = new byte[256 * length];
            System.arraycopy(raw, offset, data, 0, 256 * length);
            offset += 256 * length;
            sections[section] = data;
        }
        return sections;
    }

    public byte[] getChunkColumn(int chunkX, int chunkZ, int x, int z, int type) {
        int length = type == 0 ? 128 : 64;
        int index = z + (x << 4);
        byte[] section = map[chunkX][chunkZ][type];
        byte[] out = new byte[length];
        System.arraycopy(section, index * length, out, 0, length);
        return out;
    }

    public int getChunkLength() {
        return chunkLength;
    }

    private static int readLInt(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }
}
