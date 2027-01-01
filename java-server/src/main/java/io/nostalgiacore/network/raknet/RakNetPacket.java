package io.nostalgiacore.network.raknet;

import java.util.ArrayList;
import java.util.List;

/** Port of src/network/raknet/RakNetPacket.php. */
public class RakNetPacket {
    public final int packetId;

    public String ip = "";
    public int port;

    public long pingId;
    public long serverId;
    public long clientId;
    public int structure;
    public int mtuSize;
    public String security = "";
    public String serverType = "";

    public int seqNumber;
    public List<RakNetDataPacket> data = new ArrayList<>();
    public List<Integer> packets = new ArrayList<>();

    public byte[] buffer;
    public double sendTime;

    public RakNetPacket(int packetId) {
        this.packetId = packetId;
    }

    public int pid() {
        return packetId;
    }
}
