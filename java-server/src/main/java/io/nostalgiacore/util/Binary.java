package io.nostalgiacore.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Big-endian / little-endian binary helpers. Mirrors src/utils/Utils.php and the
 * get/put methods of RakNetDataPacket.
 */
public final class Binary {

    private Binary() {
    }

    public static final class Reader {
        private final byte[] data;
        private int offset;

        public Reader(byte[] data) {
            this.data = data;
            this.offset = 0;
        }

        public boolean eof() {
            return offset >= data.length;
        }

        public int remaining() {
            return data.length - offset;
        }

        public int position() {
            return offset;
        }

        public void skip(int n) {
            offset = Math.min(data.length, offset + n);
        }

        public int getByte() {
            if (offset >= data.length) {
                return 0;
            }
            return data[offset++] & 0xFF;
        }

        public int getSignedByte() {
            int b = getByte();
            return b >= 0x80 ? b - 256 : b;
        }

        public int getShort() {
            int hi = getByte();
            int lo = getByte();
            return (hi << 8) | lo;
        }

        public int getSignedShort() {
            int v = getShort();
            return v >= 0x8000 ? v - 0x10000 : v;
        }

        public int getLShort() {
            int lo = getByte();
            int hi = getByte();
            return (hi << 8) | lo;
        }

        public int getTriad() {
            int a = getByte();
            int b = getByte();
            int c = getByte();
            return (a << 16) | (b << 8) | c;
        }

        public int getLTriad() {
            int a = getByte();
            int b = getByte();
            int c = getByte();
            return (c << 16) | (b << 8) | a;
        }

        public int getInt() {
            int bits = getIntBits();
            return bits;
        }

        public int getIntBits() {
            int a = getByte();
            int b = getByte();
            int c = getByte();
            int d = getByte();
            return (a << 24) | (b << 16) | (c << 8) | d;
        }

        public int getLInt() {
            int a = getByte();
            int b = getByte();
            int c = getByte();
            int d = getByte();
            return (d << 24) | (c << 16) | (b << 8) | a;
        }

        public long getLong() {
            long hi = getIntBits() & 0xFFFFFFFFL;
            long lo = getIntBits() & 0xFFFFFFFFL;
            return (hi << 32) | lo;
        }

        public long getLLong() {
            // pack("P") is little-endian 64-bit
            long a = getLInt() & 0xFFFFFFFFL;
            long b = getLInt() & 0xFFFFFFFFL;
            return (b << 32) | a;
        }

        public float getFloat() {
            return Float.intBitsToFloat(getIntBits());
        }

        public float getLFloat() {
            return Float.intBitsToFloat(getLInt());
        }

        public String getString() {
            int len = getShort();
            return new String(getBytes(len), StandardCharsets.UTF_8);
        }

        public byte[] getBytes(int len) {
            if (len <= 0) {
                return new byte[0];
            }
            int n = Math.min(len, data.length - offset);
            byte[] out = new byte[n];
            System.arraycopy(data, offset, out, 0, n);
            offset += n;
            return out;
        }

        public byte[] getRemaining() {
            return getBytes(remaining());
        }
    }

    public static final class Writer {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        public void writeByte(int v) {
            out.write(v & 0xFF);
        }

        public void writeShort(int v) {
            out.write((v >>> 8) & 0xFF);
            out.write(v & 0xFF);
        }

        public void writeLShort(int v) {
            out.write(v & 0xFF);
            out.write((v >>> 8) & 0xFF);
        }

        public void writeTriad(int v) {
            out.write((v >>> 16) & 0xFF);
            out.write((v >>> 8) & 0xFF);
            out.write(v & 0xFF);
        }

        public void writeLTriad(int v) {
            out.write(v & 0xFF);
            out.write((v >>> 8) & 0xFF);
            out.write((v >>> 16) & 0xFF);
        }

        public void writeInt(int v) {
            out.write((v >>> 24) & 0xFF);
            out.write((v >>> 16) & 0xFF);
            out.write((v >>> 8) & 0xFF);
            out.write(v & 0xFF);
        }

        public void writeLInt(int v) {
            out.write(v & 0xFF);
            out.write((v >>> 8) & 0xFF);
            out.write((v >>> 16) & 0xFF);
            out.write((v >>> 24) & 0xFF);
        }

        public void writeLong(long v) {
            writeInt((int) (v >>> 32));
            writeInt((int) v);
        }

        public void writeLLong(long v) {
            writeLInt((int) v);
            writeLInt((int) (v >>> 32));
        }

        public void writeFloat(float v) {
            writeInt(Float.floatToIntBits(v));
        }

        public void writeLFloat(float v) {
            writeLInt(Float.floatToIntBits(v));
        }

        public void writeString(String s) {
            byte[] b = s == null ? new byte[0] : s.getBytes(StandardCharsets.UTF_8);
            writeShort(b.length);
            writeBytes(b);
        }

        public void writeBytes(byte[] b) {
            out.write(b, 0, b.length);
        }

        public void writeDataArray(byte[]... entries) {
            for (byte[] e : entries) {
                writeTriad(e.length);
                writeBytes(e);
            }
        }

        public void writeSlot(int id, int count, int meta) {
            writeShort(id);
            writeByte(count);
            writeShort(meta);
        }

        /** Writes the entity metadata dictionary terminated by 0x7F. */
        public void writeMetadata(Map<Integer, MetaValue> metadata) {
            for (Map.Entry<Integer, MetaValue> e : metadata.entrySet()) {
                int index = e.getKey();
                MetaValue v = e.getValue();
                writeByte((v.type() << 5) | (index & 0x1F));
                switch (v.type()) {
                    case 0 -> writeByte(v.a());
                    case 1 -> writeLShort(v.a());
                    case 2 -> writeLInt(v.a());
                    case 3 -> writeLFloat(v.f());
                    case 4 -> {
                        byte[] s = v.bytes();
                        writeLShort(s.length);
                        writeBytes(s);
                    }
                    case 5 -> {
                        writeLShort(v.a());
                        writeByte(v.b());
                        writeLShort(v.c());
                    }
                    case 6 -> {
                        writeLInt(v.a());
                        writeLInt(v.b());
                        writeLInt(v.c());
                    }
                    default -> {
                    }
                }
            }
            writeByte(0x7F);
        }

        public byte[] toByteArray() {
            return out.toByteArray();
        }

        public int size() {
            return out.size();
        }
    }

    /** Small immutable metadata value used by entity metadata packets. */
    public record MetaValue(int type, int a, int b, int c, float f, byte[] bytes) {
        public static MetaValue ofByte(int v) {
            return new MetaValue(0, v, 0, 0, 0, new byte[0]);
        }

        public static MetaValue ofShort(int v) {
            return new MetaValue(1, v, 0, 0, 0, new byte[0]);
        }

        public static MetaValue ofInt(int v) {
            return new MetaValue(2, v, 0, 0, 0, new byte[0]);
        }

        public static MetaValue ofFloat(float v) {
            return new MetaValue(3, 0, 0, 0, v, new byte[0]);
        }

        public static MetaValue ofString(byte[] v) {
            return new MetaValue(4, 0, 0, 0, 0, v);
        }

        public static MetaValue ofVec3(int x, int y, int z) {
            return new MetaValue(6, x, y, z, 0, new byte[0]);
        }
    }
}
