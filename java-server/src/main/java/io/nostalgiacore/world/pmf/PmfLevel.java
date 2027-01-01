package io.nostalgiacore.world.pmf;

import io.nostalgiacore.util.Binary;
import io.nostalgiacore.util.Console;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Port of src/pmf/PMFLevel.php. Reads/writes the legacy PMF level format:
 * a small big-endian header followed by a 16x16 location table and one gzip
 * file per chunk (<z>.<x>.pmc), each holding concatenated 8 KiB mini-chunks.
 */
public class PmfLevel {
    public static final int EMPTY_MINI_CHUNK_SIZE = 8192;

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
    private byte[][][] chunks;
    private boolean[] loaded;
    private boolean[][] dirty;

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
        chunks = new byte[count][][];
        dirty = new boolean[count][];
        loaded = new boolean[count];
        for (int i = 0; i < count; i++) {
            locationTable[i] = r.getShort();
        }
        Console.info("Preparing level \"" + name + "\"");
    }

    public static int getIndex(int x, int z) {
        return (z << 4) + x;
    }

    private Path chunkPath(int x, int z) {
        return chunkDir.resolve(z + "." + x + ".pmc");
    }

    public synchronized void loadChunk(int x, int z) {
        int index = getIndex(x, z);
        if (index < 0 || index >= locationTable.length || loaded[index]) {
            return;
        }
        chunks[index] = new byte[height][];
        dirty[index] = new boolean[height];
        int flags = locationTable[index];
        Path path = chunkPath(x, z);
        if (Files.exists(path)) {
            try (InputStream raw = Files.newInputStream(path);
                 GZIPInputStream in = new GZIPInputStream(raw)) {
                for (int y = 0; y < height; y++) {
                    if ((flags & (1 << y)) != 0) {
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
                        chunks[index][y] = mini;
                    }
                }
            } catch (IOException e) {
                Console.warn("Could not read chunk " + x + "," + z + ": " + e.getMessage());
            }
        }
        loaded[index] = true;
    }

    public synchronized byte[] getMiniChunk(int x, int z, int y) {
        loadChunk(x, z);
        int index = getIndex(x, z);
        if (index < 0 || index >= chunks.length || chunks[index] == null || y < 0 || y >= height) {
            return new byte[EMPTY_MINI_CHUNK_SIZE];
        }
        byte[] mini = chunks[index][y];
        return mini == null ? new byte[EMPTY_MINI_CHUNK_SIZE] : mini;
    }

    public synchronized boolean setMiniChunk(int x, int z, int y, byte[] data) {
        if (data.length != EMPTY_MINI_CHUNK_SIZE) {
            return false;
        }
        loadChunk(x, z);
        int index = getIndex(x, z);
        if (index < 0 || index >= chunks.length) {
            return false;
        }
        chunks[index][y] = data;
        dirty[index][y] = true;
        locationTable[index] |= 1 << y;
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
        if (x < 0 || x > 255 || z < 0 || z > 255) {
            return 95 << 8; // INVISIBLE_BEDROCK
        }
        if (y < 0 || y > 127) {
            return 0;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        int cy = y >> 4;
        loadChunk(cx, cz);
        int index = getIndex(cx, cz);
        if (index < 0 || index >= chunks.length || chunks[index] == null) {
            return 0;
        }
        byte[] mini = chunks[index][cy];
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

    public synchronized boolean setBlock(int x, int y, int z, int block, int meta) {
        if (x < 0 || x > 255 || z < 0 || z > 255 || y < 0 || y > 127) {
            return false;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        int cy = y >> 4;
        loadChunk(cx, cz);
        int index = getIndex(cx, cz);
        if (index < 0 || index >= chunks.length) {
            return false;
        }
        if (chunks[index][cy] == null) {
            chunks[index][cy] = new byte[EMPTY_MINI_CHUNK_SIZE];
            locationTable[index] |= 1 << cy;
        }
        int ax = x & 0xF;
        int ay = y & 0xF;
        int az = z & 0xF;
        int bi = ay + (ax << 5) + (az << 9);
        int mi = (ay >> 1) + 16 + (ax << 5) + (az << 9);
        int oldB = chunks[index][cy][bi] & 0xFF;
        int oldM = chunks[index][cy][mi] & 0xFF;
        int newM = (y & 1) != 0 ? ((meta << 4) | (oldM & 0xF)) : ((oldM & 0xF0) | meta);
        if (oldB == (block & 0xFF) && oldM == newM) {
            return false;
        }
        chunks[index][cy][bi] = (byte) block;
        chunks[index][cy][mi] = (byte) newM;
        dirty[index][cy] = true;
        return true;
    }

    /** Port of PMFLevel::getBlockID(). */
    public synchronized int getBlockId(int x, int y, int z) {
        if (x < 0 || x > 255 || z < 0 || z > 255) {
            return 95; // INVISIBLE_BEDROCK
        }
        if (y < 0 || y > 127) {
            return 0;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        int cy = y >> 4;
        loadChunk(cx, cz);
        int index = getIndex(cx, cz);
        if (index < 0 || index >= chunks.length || chunks[index] == null) {
            return 0;
        }
        byte[] mini = chunks[index][cy];
        if (mini == null) {
            return 0;
        }
        return mini[(y & 0xF) + ((x & 0xF) << 5) + ((z & 0xF) << 9)] & 0xFF;
    }

    /** Port of PMFLevel::setBlockID(): changes only the block id, metadata is kept. */
    public synchronized boolean setBlockId(int x, int y, int z, int block) {
        if (x < 0 || x > 255 || z < 0 || z > 255 || y < 0 || y > 127) {
            return false;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        int cy = y >> 4;
        loadChunk(cx, cz);
        int index = getIndex(cx, cz);
        if (index < 0 || index >= chunks.length) {
            return false;
        }
        if (chunks[index][cy] == null) {
            chunks[index][cy] = new byte[EMPTY_MINI_CHUNK_SIZE];
            locationTable[index] |= 1 << cy;
        }
        int ax = x & 0xF;
        int ay = y & 0xF;
        int az = z & 0xF;
        int bi = ay + (ax << 5) + (az << 9);
        byte value = (byte) block;
        if (chunks[index][cy][bi] == value) {
            return false;
        }
        chunks[index][cy][bi] = value;
        dirty[index][cy] = true;
        return true;
    }

    public synchronized byte[] getOrderedChunk(int chunkX, int chunkZ, int yndex) {
        Map<Integer, byte[]> raw = new TreeMap<>();
        for (int y = 0; y < 8; y++) {
            if ((yndex & (1 << y)) > 0) {
                raw.put(y, getMiniChunk(chunkX, chunkZ, y));
            }
        }
        int count = raw.size();
        ByteArrayOutputStream out = new ByteArrayOutputStream(256 * (1 + 24 * count));
        for (int j = 0; j < 256; j++) {
            out.write(yndex);
            for (byte[] mini : raw.values()) {
                out.write(mini, j << 5, 24);
            }
        }
        return out.toByteArray();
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
            for (int index = 0; index < locationTable.length; index++) {
                if (!loaded[index] || chunks[index] == null || !anyDirty(dirty[index])) {
                    continue;
                }
                int x = index & 0xF;
                int z = index >> 4;
                int bitmap = 0;
                ByteArrayOutputStream raw = new ByteArrayOutputStream();
                for (int y = 0; y < height; y++) {
                    if (chunks[index][y] != null) {
                        raw.write(chunks[index][y]);
                        bitmap |= 1 << y;
                    }
                }
                try (OutputStream os = Files.newOutputStream(chunkPath(x, z));
                     GZIPOutputStream gz = new GZIPOutputStream(os)) {
                    gz.write(raw.toByteArray());
                }
                locationTable[index] = bitmap;
                java.util.Arrays.fill(dirty[index], false);
            }
            writeHeaderAndLocationTable();
        } catch (IOException e) {
            Console.warn("Failed to save level \"" + name + "\": " + e.getMessage());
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
