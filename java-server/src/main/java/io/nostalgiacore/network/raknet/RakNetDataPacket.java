package io.nostalgiacore.network.raknet;

import io.nostalgiacore.util.Binary;

/**
 * Port of src/network/raknet/RakNetDataPacket.php. Subclasses implement
 * encode()/decode() using the get/put helpers, mirroring the PHP API.
 */
public abstract class RakNetDataPacket {
    public byte[] buffer = new byte[0];
    public int reliability = 0;
    public boolean hasSplit = false;
    public Integer messageIndex;
    public Integer orderIndex;
    public Integer orderChannel;
    public Integer splitCount;
    public Integer splitID;
    public Integer splitIndex;

    protected Binary.Writer writer;
    protected Binary.Reader reader;

    public abstract int pid();

    public void encode() {
    }

    public void decode() {
    }

    public byte[] getBuffer() {
        return buffer;
    }

    public void setBuffer(byte[] buffer) {
        this.buffer = buffer == null ? new byte[0] : buffer;
        this.reader = new Binary.Reader(this.buffer);
    }

    protected void reset() {
        writer = new Binary.Writer();
        writer.writeByte(pid());
    }

    protected void done() {
        buffer = writer.toByteArray();
    }

    protected int getByte() {
        return reader.getByte();
    }

    protected int getSignedByte() {
        return reader.getSignedByte();
    }

    protected int getShort() {
        return reader.getShort();
    }

    protected int getSignedShort() {
        return reader.getSignedShort();
    }

    protected int getInt() {
        return reader.getInt();
    }

    protected long getLong() {
        return reader.getLong();
    }

    protected float getFloat() {
        return reader.getFloat();
    }

    protected String getString() {
        return reader.getString();
    }

    /** Reads a slot as {id, meta, count}. */
    protected int[] getSlot() {
        int id = reader.getShort();
        int count = reader.getByte();
        int meta = reader.getShort();
        return new int[]{id, meta, count};
    }

    protected byte[] get(int len) {
        return reader.getBytes(len);
    }

    protected byte[] getAll() {
        return reader.getBytes(reader.remaining());
    }

    protected int getTriad() {
        return reader.getTriad();
    }

    protected int getLTriad() {
        return reader.getLTriad();
    }

    protected byte[][] getDataArray(int len) {
        int count = Math.min(len, reader.remaining());
        java.util.List<byte[]> list = new java.util.ArrayList<>();
        for (int i = 0; i < count && !reader.eof(); i++) {
            list.add(reader.getBytes(reader.getTriad()));
        }
        return list.toArray(new byte[0][]);
    }

    protected void put(int v) {
        writer.writeByte(v);
    }

    protected void putLong(long v) {
        writer.writeLong(v);
    }

    protected void putInt(int v) {
        writer.writeInt(v);
    }

    protected void putShort(int v) {
        writer.writeShort(v);
    }

    protected void putByte(int v) {
        writer.writeByte(v);
    }

    protected void putFloat(float v) {
        writer.writeFloat(v);
    }

    protected void putString(String v) {
        writer.writeString(v);
    }

    protected void putLTriad(int v) {
        writer.writeLTriad(v);
    }

    protected void putBytes(byte[] v) {
        writer.writeBytes(v);
    }

    protected void putDataArray(byte[]... data) {
        writer.writeDataArray(data);
    }

    protected void putMetadata(java.util.Map<Integer, Binary.MetaValue> metadata) {
        writer.writeMetadata(metadata);
    }

    protected void putSlot(int id, int count, int meta) {
        writer.writeSlot(id, count, meta);
    }
}
