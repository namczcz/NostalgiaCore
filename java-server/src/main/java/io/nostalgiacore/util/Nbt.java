package io.nostalgiacore.util;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal little-endian (Pocket Edition) NBT implementation, matching src/utils/NBT.php.
 * The 0.8.1 client (and the PHP server it talks to) encode every multi-byte field
 * (string lengths, shorts, ints, floats, ...) in little-endian order.
 */
public final class Nbt {
    public static final int TAG_END = 0;
    public static final int TAG_BYTE = 1;
    public static final int TAG_SHORT = 2;
    public static final int TAG_INT = 3;
    public static final int TAG_LONG = 4;
    public static final int TAG_FLOAT = 5;
    public static final int TAG_DOUBLE = 6;
    public static final int TAG_BYTE_ARRAY = 7;
    public static final int TAG_STRING = 8;
    public static final int TAG_LIST = 9;
    public static final int TAG_COMPOUND = 10;

    private Nbt() {
    }

    /** Root tag as {name, value}; value is a Map for compounds. */
    public static Map<String, Object> read(byte[] data) throws IOException {
        Reader in = new Reader(data);
        int type = in.u8();
        if (type != TAG_COMPOUND) {
            throw new IOException("Root tag is not a compound");
        }
        String name = in.string();
        Object value = readPayload(in, type);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("name", name);
        root.put("value", value);
        return root;
    }

    public static byte[] write(Map<String, Object> compound, String name) throws IOException {
        Writer out = new Writer();
        out.u8(TAG_COMPOUND);
        out.string(name == null ? "" : name);
        writePayload(out, TAG_COMPOUND, compound);
        return out.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static Object readPayload(Reader in, int type) throws IOException {
        switch (type) {
            case TAG_BYTE:
                return in.i8();
            case TAG_SHORT:
                return in.i16();
            case TAG_INT:
                return in.i32();
            case TAG_LONG:
                return in.i64();
            case TAG_FLOAT:
                return in.f32();
            case TAG_DOUBLE:
                return in.f64();
            case TAG_BYTE_ARRAY: {
                int len = in.i32();
                return in.bytes(len);
            }
            case TAG_STRING:
                return in.string();
            case TAG_LIST: {
                int elemType = in.u8();
                int len = in.i32();
                List<Object> list = new ArrayList<>(len);
                for (int i = 0; i < len; i++) {
                    list.add(readPayload(in, elemType));
                }
                return list;
            }
            case TAG_COMPOUND: {
                Map<String, Object> map = new LinkedHashMap<>();
                while (true) {
                    int t;
                    try {
                        t = in.u8();
                    } catch (EOFException e) {
                        break;
                    }
                    if (t == TAG_END) {
                        break;
                    }
                    String name = in.string();
                    map.put(name, readPayload(in, t));
                }
                return map;
            }
            default:
                throw new IOException("Unknown NBT tag " + type);
        }
    }

    @SuppressWarnings("unchecked")
    private static void writePayload(Writer out, int type, Object value) throws IOException {
        switch (type) {
            case TAG_BYTE -> out.u8(((Number) value).intValue());
            case TAG_SHORT -> out.i16(((Number) value).intValue());
            case TAG_INT -> out.i32(((Number) value).intValue());
            case TAG_LONG -> out.i64(((Number) value).longValue());
            case TAG_FLOAT -> out.f32(((Number) value).floatValue());
            case TAG_DOUBLE -> out.f64(((Number) value).doubleValue());
            case TAG_BYTE_ARRAY -> {
                byte[] b = (byte[]) value;
                out.i32(b.length);
                out.bytes(b);
            }
            case TAG_STRING -> out.string((String) value);
            case TAG_LIST -> {
                List<Object> list = (List<Object>) value;
                int elemType = list.isEmpty() ? TAG_END : typeOf(list.get(0));
                out.u8(elemType);
                out.i32(list.size());
                for (Object o : list) {
                    writePayload(out, elemType, o);
                }
            }
            case TAG_COMPOUND -> {
                for (Map.Entry<String, Object> e : ((Map<String, Object>) value).entrySet()) {
                    Object v = e.getValue();
                    int t = typeOf(v);
                    out.u8(t);
                    out.string(e.getKey());
                    writePayload(out, t, v);
                }
                out.u8(TAG_END);
            }
            default -> throw new IOException("Unknown NBT tag " + type);
        }
    }

    private static int typeOf(Object value) {
        if (value instanceof Byte) return TAG_BYTE;
        if (value instanceof Short) return TAG_SHORT;
        if (value instanceof Integer) return TAG_INT;
        if (value instanceof Long) return TAG_LONG;
        if (value instanceof Float) return TAG_FLOAT;
        if (value instanceof Double) return TAG_DOUBLE;
        if (value instanceof byte[]) return TAG_BYTE_ARRAY;
        if (value instanceof String) return TAG_STRING;
        if (value instanceof List) return TAG_LIST;
        if (value instanceof Map) return TAG_COMPOUND;
        return TAG_STRING;
    }

    /** Little-endian binary reader. */
    private static final class Reader {
        private final byte[] data;
        private int pos;

        Reader(byte[] data) {
            this.data = data;
        }

        private void need(int n) throws EOFException {
            if (pos + n > data.length) {
                throw new EOFException("NBT: need " + n + " bytes at " + pos + ", have " + data.length);
            }
        }

        int u8() throws EOFException {
            need(1);
            return data[pos++] & 0xFF;
        }

        byte i8() throws EOFException {
            need(1);
            return data[pos++];
        }

        int i16() throws EOFException {
            need(2);
            int v = (data[pos] & 0xFF) | ((data[pos + 1] & 0xFF) << 8);
            pos += 2;
            return (short) v;
        }

        int i32() throws EOFException {
            need(4);
            int v = (data[pos] & 0xFF)
                    | ((data[pos + 1] & 0xFF) << 8)
                    | ((data[pos + 2] & 0xFF) << 16)
                    | ((data[pos + 3] & 0xFF) << 24);
            pos += 4;
            return v;
        }

        long i64() throws EOFException {
            need(8);
            long v = 0;
            for (int i = 7; i >= 0; i--) {
                v = (v << 8) | (data[pos + i] & 0xFFL);
            }
            pos += 8;
            return v;
        }

        float f32() throws EOFException {
            return Float.intBitsToFloat(i32());
        }

        double f64() throws EOFException {
            return Double.longBitsToDouble(i64());
        }

        byte[] bytes(int len) throws EOFException {
            if (len < 0) {
                throw new EOFException("NBT: negative length " + len);
            }
            need(len);
            byte[] b = new byte[len];
            System.arraycopy(data, pos, b, 0, len);
            pos += len;
            return b;
        }

        String string() throws EOFException {
            int len = i16() & 0xFFFF;
            byte[] b = bytes(len);
            return new String(b, StandardCharsets.UTF_8);
        }
    }

    /** Little-endian binary writer. */
    private static final class Writer {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        void u8(int v) {
            out.write(v & 0xFF);
        }

        void i16(int v) {
            out.write(v & 0xFF);
            out.write((v >> 8) & 0xFF);
        }

        void i32(int v) {
            out.write(v & 0xFF);
            out.write((v >> 8) & 0xFF);
            out.write((v >> 16) & 0xFF);
            out.write((v >> 24) & 0xFF);
        }

        void i64(long v) {
            for (int i = 0; i < 8; i++) {
                out.write((int) ((v >> (8 * i)) & 0xFF));
            }
        }

        void f32(float v) {
            i32(Float.floatToIntBits(v));
        }

        void f64(double v) {
            i64(Double.doubleToLongBits(v));
        }

        void bytes(byte[] b) {
            out.write(b, 0, b.length);
        }

        void string(String s) {
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            i16(b.length);
            bytes(b);
        }

        byte[] toByteArray() {
            return out.toByteArray();
        }
    }
}
