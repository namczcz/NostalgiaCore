package io.nostalgiacore.world.pmf;

import io.nostalgiacore.util.Binary;
import io.nostalgiacore.util.Console;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Port of src/pmf/PMFLevel.php. Reads/writes the legacy PMF level format:
 * a small big-endian header followed by a 16x16 location table and one gzip
 * file per chunk (<z>.<x>.pmc), each holding concatenated 8 KiB mini-chunks.
 *
 * <p>Chunk storage is sparse: the original 16x16 location table is still honoured for
 * chunks inside the legacy region (0..15 on both axes), while chunks at any other
 * coordinate are stored in the same chunk directory and read with all sections present.
 * This is the storage half of infinite worlds; generation lives in {@code Level}.</p>
 */
public class PmfLevel {
    public static final int EMPTY_MINI_CHUNK_SIZE = 8192;
    private static final byte[] ZERO_MINI = new byte[EMPTY_MINI_CHUNK_SIZE];

    private final Path file;
    private final Path chunkDir;

    public String name = "";
    public int seed;
    public int time;
    public float spawnX;
    public float spawnY;
    public float spawnZ;
    public int width = 16;
    public int height = 8;

    private int[] locationTable;

    private static final class ChunkData {
        /** false = negative cache entry ("no such chunk"), mini/dirty are null. */
        final boolean present;
        /** Features of this chunk have been applied (true for anything read from disk). */
        boolean populated;
        final byte[][] mini;
        final boolean[] dirty;

        ChunkData(int height, boolean present, boolean populated) {
            this.present = present;
            this.populated = populated;
            this.mini = present ? new byte[height][] : null;
            this.dirty = present ? new boolean[height] : null;
        }
    }

    /** Blocking time: at most one chunk per call, but cache last chunk for the hot path. */
    private final Map<Long, ChunkData> chunkMap = new HashMap<>();
    private ChunkData cache;
    private int cacheX;
    private int cacheZ;

    private long seedOffset;
    private long timeOffset;
    private long spawnOffset;
    private long payloadOffset;

    private PmfLevel(Path file) {
        this.file = file;
        this.chunkDir = file.getParent().resolve("chunks");
    }

    public static PmfLevel open(Path file) throws IOException {
        PmfLevel level = new PmfLevel(file);
        level.parse();
        return level;
    }

    public static PmfLevel openOrCreate(Path file, String name, int seed) throws IOException {
        if (!Files.exists(file)) {
            createFlat(file, name, seed);
        }
        return open(file);
    }

    public static long chunkKey(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    private void parse() throws IOException {
        byte[] data = Files.readAllBytes(file);
        Binary.Reader r = new Binary.Reader(data);
        byte[] magic = r.getBytes(3);
        if (magic.length < 3 || magic[0] != 'P' || magic[1] != 'M' || magic[2] != 'F') {
            throw new IOException("Not a PMF file: " + file);
        }
        int version = r.getByte();
        if (version != 1) {
            throw new IOException("Unsupported PMF version " + version);
        }
        r.getByte(); // type
        int levelVersion = r.getByte();
        if (levelVersion > 0) {
            throw new IOException("Unsupported PMF level version " + levelVersion);
        }
        int nameLen = r.getShort();
        name = new String(r.getBytes(nameLen), StandardCharsets.UTF_8);

        seedOffset = r.position();
        seed = r.getInt();
        timeOffset = r.position();
        time = r.getInt();
        spawnOffset = r.position();
        spawnX = r.getFloat();
        spawnY = r.getFloat();
        spawnZ = r.getFloat();
        width = r.getByte();
        height = r.getByte();
        int extraLen = r.getShort();
        r.skip(extraLen);
        payloadOffset = r.position();

        int count = width * width;
        locationTable = new int[count];
        for (int i = 0; i < count; i++) {
            locationTable[i] = r.getShort();
        }
        Console.info("Preparing level \"" + name + "\"");
    }

    public static int getIndex(int x, int z) {
        return (z << 4) + x;
    }

    private boolean isLegacyChunk(int x, int z) {
        return x >= 0 && x < width && z >= 0 && z < width;
    }

    private int legacyIndex(int x, int z) {
        return z * width + x;
    }

    private Path chunkPath(int x, int z) {
        return chunkDir.resolve(z + "." + x + ".pmc");
    }

    private void invalidateCache(int x, int z) {
        if (cache != null && cacheX == x && cacheZ == z) {
            cache = null;
        }
    }

    private ChunkData loadFromDisk(int x, int z, long key) {
        Path path = chunkPath(x, z);
        if (!Files.exists(path)) {
            ChunkData absent = new ChunkData(height, false, true);
            chunkMap.put(key, absent);
            return absent;
        }
        ChunkData data = new ChunkData(height, true, true);
        boolean legacy = isLegacyChunk(x, z);
        int flags = legacy ? locationTable[legacyIndex(x, z)] : ((1 << height) - 1);
        try (InputStream raw = Files.newInputStream(path);
             GZIPInputStream in = new GZIPInputStream(raw)) {
            for (int y = 0; y < height; y++) {
                if ((flags & (1 << y)) == 0) {
                    continue;
                }
                byte[] mini = new byte[EMPTY_MINI_CHUNK_SIZE];
                int read = 0;
                while (read < mini.length) {
                    int n = in.read(mini, read, mini.length - read);
                    if (n < 0) {
                        break;
                    }
                    read += n;
                }
                if (read < mini.length) {
                    Console.warn("Empty corrupt chunk detected [" + x + "," + z + ",:" + y + "], recovering contents");
                }
                data.mini[y] = mini;
            }
        } catch (IOException e) {
            Console.warn("Could not read chunk " + x + "," + z + ": " + e.getMessage());
        }
        chunkMap.put(key, data);
        return data;
    }

    private ChunkData resolve(int cx, int cz) {
        if (cache != null && cacheX == cx && cacheZ == cz) {
            return cache;
        }
        long key = chunkKey(cx, cz);
        ChunkData data = chunkMap.get(key);
        if (data == null) {
            data = loadFromDisk(cx, cz, key);
        }
        cache = data;
        cacheX = cx;
        cacheZ = cz;
        return data;
    }

    public synchronized void loadChunk(int x, int z) {
        resolve(x, z);
    }

    /** True when the chunk is loaded, generated in memory or present on disk. */
    public synchronized boolean chunkExists(int x, int z) {
        return resolve(x, z).present;
    }

    public synchronized boolean isChunkLoaded(int x, int z) {
        ChunkData data = chunkMap.get(chunkKey(x, z));
        return data != null && data.present;
    }

    public synchronized boolean isChunkPopulated(int x, int z) {
        ChunkData data = resolve(x, z);
        return !data.present || data.populated;
    }

    /** Starts on-demand generation of a missing chunk: present, but features not yet applied. */
    public synchronized void beginChunkGeneration(int x, int z) {
        long key = chunkKey(x, z);
        ChunkData existing = chunkMap.get(key);
        if (existing != null && existing.present) {
            return;
        }
        chunkMap.put(key, new ChunkData(height, true, false));
        if (isLegacyChunk(x, z)) {
            locationTable[legacyIndex(x, z)] = 0;
        }
        invalidateCache(x, z);
    }

    public synchronized void markPopulated(int x, int z) {
        ChunkData data = resolve(x, z);
        if (data.present) {
            data.populated = true;
        }
    }

    /** Marks every present section of a generated chunk as needing a write. */
    public synchronized void markGeneratedDirty(int x, int z) {
        ChunkData data = resolve(x, z);
        if (!data.present) {
            return;
        }
        for (int y = 0; y < height; y++) {
            if (data.mini[y] != null) {
                data.dirty[y] = true;
            }
        }
    }

    public synchronized byte[] getMiniChunk(int x, int z, int y) {
        if (y < 0 || y >= height) {
            return new byte[EMPTY_MINI_CHUNK_SIZE];
        }
        ChunkData data = resolve(x, z);
        if (!data.present || data.mini[y] == null) {
            return new byte[EMPTY_MINI_CHUNK_SIZE];
        }
        return data.mini[y];
    }

    public synchronized boolean setMiniChunk(int x, int z, int y, byte[] data) {
        if (data.length != EMPTY_MINI_CHUNK_SIZE || y < 0 || y >= height) {
            return false;
        }
        long key = chunkKey(x, z);
        ChunkData chunk = chunkMap.get(key);
        if (chunk == null || !chunk.present) {
            chunk = new ChunkData(height, true, true);
            chunkMap.put(key, chunk);
            invalidateCache(x, z);
        }
        chunk.mini[y] = data;
        chunk.dirty[y] = true;
        if (isLegacyChunk(x, z)) {
            locationTable[legacyIndex(x, z)] |= 1 << y;
        }
        return true;
    }

    public synchronized int[] getBlock(int x, int y, int z) {
        int packed = getBlockPacked(x, y, z);
        return new int[]{packed >> 8, packed & 0xFF};
    }

    /**
     * Allocation-free variant of {@link #getBlock}: returns {@code (blockId << 8) | meta}.
     * The random block tick calls this 5120 times per tick, so it must not create garbage.
     */
    public synchronized int getBlockPacked(int x, int y, int z) {
        if (y < 0 || y > 127) {
            return 0;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        ChunkData data = resolve(cx, cz);
        if (!data.present) {
            return 0;
        }
        byte[] mini = data.mini[y >> 4];
        if (mini == null) {
            return 0;
        }
        int ax = x & 0xF;
        int ay = y & 0xF;
        int az = z & 0xF;
        int b = mini[ay + (ax << 5) + (az << 9)] & 0xFF;
        int mi = (ay >> 1) + 16 + (ax << 5) + (az << 9);
        int m = mini[mi] & 0xFF;
        m = (y & 1) != 0 ? (m >> 4) : (m & 0xF);
        return (b << 8) | m;
    }

    private ChunkData chunkForWrite(int x, int z) {
        long key = chunkKey(x, z);
        ChunkData data = chunkMap.get(key);
        if (data == null || !data.present) {
            data = new ChunkData(height, true, true);
            chunkMap.put(key, data);
            invalidateCache(x, z);
        }
        return data;
    }

    public synchronized boolean setBlock(int x, int y, int z, int block, int meta) {
        if (y < 0 || y > 127) {
            return false;
        }
        ChunkData data = chunkForWrite(x >> 4, z >> 4);
        int cy = y >> 4;
        if (data.mini[cy] == null) {
            data.mini[cy] = new byte[EMPTY_MINI_CHUNK_SIZE];
            if (isLegacyChunk(x >> 4, z >> 4)) {
                locationTable[legacyIndex(x >> 4, z >> 4)] |= 1 << cy;
            }
        }
        int ax = x & 0xF;
        int ay = y & 0xF;
        int az = z & 0xF;
        int bi = ay + (ax << 5) + (az << 9);
        int mi = (ay >> 1) + 16 + (ax << 5) + (az << 9);
        int oldB = data.mini[cy][bi] & 0xFF;
        int oldM = data.mini[cy][mi] & 0xFF;
        int newM = (y & 1) != 0 ? ((meta << 4) | (oldM & 0xF)) : ((oldM & 0xF0) | meta);
        if (oldB == (block & 0xFF) && oldM == newM) {
            return false;
        }
        data.mini[cy][bi] = (byte) block;
        data.mini[cy][mi] = (byte) newM;
        data.dirty[cy] = true;
        return true;
    }

    /** Port of PMFLevel::getBlockID(). */
    public synchronized int getBlockId(int x, int y, int z) {
        if (y < 0 || y > 127) {
            return 0;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        ChunkData data = resolve(cx, cz);
        if (!data.present) {
            return 0;
        }
        byte[] mini = data.mini[y >> 4];
        if (mini == null) {
            return 0;
        }
        return mini[(y & 0xF) + ((x & 0xF) << 5) + ((z & 0xF) << 9)] & 0xFF;
    }

    /** Port of PMFLevel::setBlockID(): changes only the block id, metadata is kept. */
    public synchronized boolean setBlockId(int x, int y, int z, int block) {
        if (y < 0 || y > 127) {
            return false;
        }
        ChunkData data = chunkForWrite(x >> 4, z >> 4);
        int cy = y >> 4;
        if (data.mini[cy] == null) {
            data.mini[cy] = new byte[EMPTY_MINI_CHUNK_SIZE];
            if (isLegacyChunk(x >> 4, z >> 4)) {
                locationTable[legacyIndex(x >> 4, z >> 4)] |= 1 << cy;
            }
        }
        int bi = (y & 0xF) + ((x & 0xF) << 5) + ((z & 0xF) << 9);
        byte value = (byte) block;
        if (data.mini[cy][bi] == value) {
            return false;
        }
        data.mini[cy][bi] = value;
        data.dirty[cy] = true;
        return true;
    }

    public synchronized byte[] getOrderedChunk(int chunkX, int chunkZ, int yndex) {
        ChunkData data = resolve(chunkX, chunkZ);
        byte[][] frames = new byte[height][];
        int count = 0;
        for (int y = 0; y < height; y++) {
            if ((yndex & (1 << y)) != 0) {
                byte[] mini = (data.present && data.mini[y] != null) ? data.mini[y] : ZERO_MINI;
                frames[count++] = mini;
            }
        }
        byte[] out = new byte[256 * (1 + 24 * count)];
        int pos = 0;
        for (int j = 0; j < 256; j++) {
            out[pos++] = (byte) yndex;
            int offset = j << 5;
            for (int k = 0; k < count; k++) {
                System.arraycopy(frames[k], offset, out, pos, 24);
                pos += 24;
            }
        }
        return out;
    }

    public int getTime() {
        return time;
    }

    public void setTime(int time) {
        this.time = time;
    }

    public int getSeed() {
        return seed;
    }

    public synchronized void saveAll() {
        try {
            for (Map.Entry<Long, ChunkData> entry : chunkMap.entrySet()) {
                ChunkData data = entry.getValue();
                if (!data.present || !anyDirty(data.dirty)) {
                    continue;
                }
                long key = entry.getKey();
                int x = (int) (key >> 32);
                int z = (int) key;
                saveChunk(x, z, data);
                Arrays.fill(data.dirty, false);
            }
            writeHeaderAndLocationTable();
        } catch (IOException e) {
            Console.warn("Failed to save level \"" + name + "\": " + e.getMessage());
        }
    }

    private void saveChunk(int x, int z, ChunkData data) throws IOException {
        boolean legacy = isLegacyChunk(x, z);
        int bitmap = 0;
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        for (int y = 0; y < height; y++) {
            byte[] mini = data.mini[y];
            if (legacy) {
                if (mini != null) {
                    raw.write(mini);
                    bitmap |= 1 << y;
                }
            } else {
                raw.write(mini != null ? mini : ZERO_MINI);
            }
        }
        try (OutputStream os = Files.newOutputStream(chunkPath(x, z));
             GZIPOutputStream gz = new GZIPOutputStream(os)) {
            gz.write(raw.toByteArray());
        }
        if (legacy) {
            locationTable[legacyIndex(x, z)] = bitmap;
        }
    }

    /** Drops clean chunks that are not in {@code keep}; called after {@link #saveAll()}. */
    public synchronized void unloadCleanChunks(Set<Long> keep) {
        java.util.Iterator<Map.Entry<Long, ChunkData>> it = chunkMap.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, ChunkData> entry = it.next();
            if (keep.contains(entry.getKey())) {
                continue;
            }
            ChunkData data = entry.getValue();
            if (data.present && anyDirty(data.dirty)) {
                continue;
            }
            it.remove();
            if (cache == data) {
                cache = null;
            }
        }
    }

    private boolean anyDirty(boolean[] flags) {
        if (flags == null) {
            return false;
        }
        for (boolean b : flags) {
            if (b) {
                return true;
            }
        }
        return false;
    }

    private void writeHeaderAndLocationTable() throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            raf.seek(seedOffset);
            raf.writeInt(seed);
            raf.seek(timeOffset);
            raf.writeInt(time);
            raf.seek(spawnOffset);
            writeFloat(raf, spawnX);
            writeFloat(raf, spawnY);
            writeFloat(raf, spawnZ);
            raf.seek(payloadOffset);
            for (int flags : locationTable) {
                raf.writeShort(flags);
            }
        }
    }

    private static void writeFloat(RandomAccessFile raf, float v) throws IOException {
        raf.writeInt(Float.floatToIntBits(v));
    }

    /** Creates a flat world using the default Superflat preset (2;7,59x1,3x3,2). */
    public static void createFlat(Path file, String name, int seed) throws IOException {
        createFlat(file, name, seed, 128.5f, 64f, 128.5f);
    }

    /** Creates an empty level file (all chunks absent) with the given spawn; see PMFLevel::__construct(). */
    public static void create(Path file, String name, int seed, float spawnX, float spawnY, float spawnZ) throws IOException {
        Files.createDirectories(file.getParent().resolve("chunks"));
        Binary.Writer w = new Binary.Writer();
        w.writeBytes(new byte[]{'P', 'M', 'F', 1, 0});
        w.writeByte(0); // level version
        w.writeShort(name.getBytes(StandardCharsets.UTF_8).length);
        w.writeBytes(name.getBytes(StandardCharsets.UTF_8));
        w.writeInt(seed);
        w.writeInt(0);
        w.writeFloat(spawnX);
        w.writeFloat(spawnY);
        w.writeFloat(spawnZ);
        w.writeByte(16);
        w.writeByte(8);
        byte[] emptyDeflate = deflateEmpty();
        w.writeShort(emptyDeflate.length);
        w.writeBytes(emptyDeflate);
        for (int i = 0; i < 256; i++) {
            w.writeShort(0);
        }
        Files.write(file, w.toByteArray());
        Console.info("Generated level \"" + name + "\" (seed " + seed + ")");
    }

    public static void createFlat(Path file, String name, int seed, float spawnX, float spawnY, float spawnZ) throws IOException {
        Files.createDirectories(file.getParent().resolve("chunks"));

        int width = 16;
        int height = 8;

        byte[][] minis = new byte[4][];
        for (int my = 0; my < 4; my++) {
            minis[my] = new byte[EMPTY_MINI_CHUNK_SIZE];
        }
        for (int y = 0; y < 64; y++) {
            int id;
            if (y == 0) {
                id = 7;      // bedrock
            } else if (y <= 59) {
                id = 1;      // stone
            } else if (y <= 62) {
                id = 3;      // dirt
            } else {
                id = 2;      // grass
            }
            int my = y >> 4;
            int ay = y & 0xF;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    minis[my][ay + (x << 5) + (z << 9)] = (byte) id;
                }
            }
        }

        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                try (OutputStream os = Files.newOutputStream(file.getParent().resolve("chunks").resolve(z + "." + x + ".pmc"));
                     GZIPOutputStream gz = new GZIPOutputStream(os)) {
                    for (byte[] mini : minis) {
                        gz.write(mini);
                    }
                }
            }
        }

        Binary.Writer w = new Binary.Writer();
        w.writeBytes(new byte[]{'P', 'M', 'F', 1, 0});
        w.writeByte(0); // level version
        w.writeShort(name.getBytes(StandardCharsets.UTF_8).length);
        w.writeBytes(name.getBytes(StandardCharsets.UTF_8));
        w.writeInt(seed);
        w.writeInt(0);
        w.writeFloat(spawnX);
        w.writeFloat(spawnY);
        w.writeFloat(spawnZ);
        w.writeByte(width);
        w.writeByte(height);
        byte[] emptyDeflate = deflateEmpty();
        w.writeShort(emptyDeflate.length);
        w.writeBytes(emptyDeflate);
        for (int i = 0; i < width * width; i++) {
            w.writeShort(0x0F);
        }
        Files.write(file, w.toByteArray());
        Console.info("Generated flat level \"" + name + "\" (seed " + seed + ")");
    }

    private static byte[] deflateEmpty() {
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        deflater.finish();
        byte[] buf = new byte[16];
        int n = deflater.deflate(buf);
        deflater.end();
        byte[] out = new byte[n];
        System.arraycopy(buf, 0, out, 0, n);
        return out;
    }
}
