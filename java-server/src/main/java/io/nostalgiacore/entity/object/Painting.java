package io.nostalgiacore.entity.object;

import io.nostalgiacore.entity.Entity;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.world.Level;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/entity/object/Painting.php. */
public class Painting extends Entity {
    public static final int TYPE = OBJECT_PAINTING;
    public static final int CLASS_TYPE = ENTITY_OBJECT;

    /** Port of PaintingItem::$motives. */
    public static final Map<String, int[]> MOTIVES = new LinkedHashMap<>();

    static {
        MOTIVES.put("Kebab", new int[]{1, 1});
        MOTIVES.put("Aztec", new int[]{1, 1});
        MOTIVES.put("Alban", new int[]{1, 1});
        MOTIVES.put("Aztec2", new int[]{1, 1});
        MOTIVES.put("Bomb", new int[]{1, 1});
        MOTIVES.put("Plant", new int[]{1, 1});
        MOTIVES.put("Wasteland", new int[]{1, 1});
        MOTIVES.put("Wanderer", new int[]{1, 2});
        MOTIVES.put("Graham", new int[]{1, 2});
        MOTIVES.put("Pool", new int[]{2, 1});
        MOTIVES.put("Courbet", new int[]{2, 1});
        MOTIVES.put("Sunset", new int[]{2, 1});
        MOTIVES.put("Sea", new int[]{2, 1});
        MOTIVES.put("Creebet", new int[]{2, 1});
        MOTIVES.put("Match", new int[]{2, 2});
        MOTIVES.put("Bust", new int[]{2, 2});
        MOTIVES.put("Stage", new int[]{2, 2});
        MOTIVES.put("Void", new int[]{2, 2});
        MOTIVES.put("SkullAndRoses", new int[]{2, 2});
        MOTIVES.put("Fighters", new int[]{4, 2});
        MOTIVES.put("Skeleton", new int[]{4, 3});
        MOTIVES.put("DonkeyKong", new int[]{4, 3});
        MOTIVES.put("Pointer", new int[]{4, 4});
        MOTIVES.put("Pigscene", new int[]{4, 4});
        MOTIVES.put("BurningSkull", new int[]{4, 4});
    }

    private static final int[] DIRECTION_OPPOSITE = {2, 3, 0, 1};

    public String motive;
    public int direction;
    public int xPos;
    public int yPos;
    public int zPos;
    public boolean isValid = true;

    public Painting(Level level, int eid, int classType, int type, Map<String, Object> data) {
        super(level, eid, classType, type, data);
        this.x = doubleData("TileX", this.x);
        this.y = doubleData("TileY", this.y);
        this.z = doubleData("TileZ", this.z);

        this.xPos = intData("xPos", (int) this.x);
        this.zPos = intData("zPos", (int) this.z);
        this.yPos = intData("yPos", (int) this.y);

        this.health = 1;
        this.canBeAttacked = true;
        this.width = 1;
        setSize(0.5, 0.5);
        this.isStatic = true;
        Object mot = data == null ? null : data.get("Motive");
        Object dir = data == null ? null : data.get("Direction");
        int direction = dir == null ? (int) Math.floor(this.yaw / 90) : (dir instanceof Number n ? n.intValue() : (int) Math.floor(this.yaw / 90));

        if (mot == null) {
            setRandomMotive(direction);
        } else {
            this.motive = mot.toString();
            this.direction = direction;
            setDirection(direction);
        }
    }

    public boolean update(double now) {
        if (closed) {
            return false;
        }
        if (++counter >= 100) {
            this.counter = 0;
            if (!survives() && !dead) {
                makeDead("nosurvive");
            }
        }
        return true;
    }

    public void setRandomMotive(int dir) {
        List<String> tochoose = new ArrayList<>();
        for (String name : MOTIVES.keySet()) {
            this.motive = name;
            setDirection(dir);
            if (survives()) {
                tochoose.add(name);
            }
        }
        if (!tochoose.isEmpty()) {
            int ind = MtRandom.mtRand(0, tochoose.size() - 1);
            this.motive = tochoose.get(ind);
            setDirection(dir);
        } else {
            this.isValid = false;
        }
    }

    public static double offs(int n) {
        if (n == 32 || n == 64) {
            return 0.5;
        }
        return 0;
    }

    public void setDirection(int dir) {
        this.direction = dir;
        this.lastYaw = this.yaw = dir * 90;
        int[] size = MOTIVES.getOrDefault(this.motive, new int[]{1, 1});
        int width = size[0] * 16;
        int height = size[1] * 16;
        double v9;
        double v10;
        if (dir == 2 || dir == 0) {
            v10 = 2;
            v9 = width;
            this.yaw = this.lastYaw = 90 * DIRECTION_OPPOSITE[dir];
        } else {
            v9 = 2;
            v10 = width;
        }

        double v12 = v9 * 0.03125;
        double v13 = height * 0.03125;
        double v14 = v10 * 0.03125;
        double v15 = this.xPos + 0.5;
        double v16 = this.yPos + 0.5;
        double v17 = this.zPos + 0.5;

        if (dir == 2) {
            v17 = v17 - 0.5625;
            v15 = v15 - offs(width);
        } else if (dir == 1) {
            v15 = v15 - 0.5625;
            v17 = v17 + offs(width);
        } else if (dir == 3) {
            v15 = v15 + 0.5625;
            v17 = v17 - offs(width);
        } else {
            v17 = v17 + 0.5625;
            v15 = v15 + offs(width);
        }

        double v23 = v16 + offs(height);
        setPos(v15, v23, v17);
        boundingBox.minX = (v15 - v12) + 0.03125;
        boundingBox.minY = (v23 - v13) + 0.03125;
        boundingBox.minZ = (v17 - v14) + 0.03125;
        boundingBox.maxX = (v15 + v12) - 0.03125;
        boundingBox.maxY = (v23 + v13) - 0.03125;
        boundingBox.maxZ = (v17 + v14) - 0.03125;
    }

    public List<int[]> getDrops() {
        List<int[]> drops = new ArrayList<>();
        drops.add(new int[]{Material.PAINTING, 0, 1});
        return drops;
    }

    public boolean isPickable() {
        return true;
    }

    /** Port of Painting::spawn(). */
    @Override
    public void spawn(io.nostalgiacore.game.Player player) {
        io.nostalgiacore.network.protocol.packet.Packets.AddPaintingPacket pk =
                new io.nostalgiacore.network.protocol.packet.Packets.AddPaintingPacket();
        pk.eid = eid;
        pk.x = xPos;
        pk.y = yPos;
        pk.z = zPos;
        pk.direction = direction;
        pk.title = motive;
        player.dataPacket(pk);
    }

    public boolean survives() {
        List<io.nostalgiacore.util.Aabb> cubes = level.getCubes(this, boundingBox);
        if (cubes.isEmpty()) {
            int[] size = MOTIVES.getOrDefault(this.motive, new int[]{1, 1});
            int width = size[0];
            double width2 = width * 16 / 32.0;
            int height = size[1];
            double height2 = height * 16 / 32.0;
            if (width < 1) width = 1;
            if (height < 1) height = 1;
            int positionX = this.xPos;
            int positionZ = this.zPos;
            if (this.direction == 2 || this.direction == 0) positionX = (int) Math.floor(this.x - width2);
            if (this.direction == 1 || this.direction == 3) positionZ = (int) Math.floor(this.z - width2);

            int minY = (int) Math.floor(this.y - height2);

            for (int off = 0; off < width; ++off) {
                for (int yoff = 0; yoff < height; ++yoff) {
                    int y = minY + yoff;
                    int id;
                    if (this.direction == 1 || this.direction == 3) {
                        id = level.getBlockId(this.xPos, y, positionZ + off);
                    } else {
                        id = level.getBlockId(positionX + off, y, this.zPos);
                    }
                    if (!level.isSolidBlock(id)) {
                        return false;
                    }
                }
            }

            for (Entity e : level.getEntitiesInAABBOfType(boundingBox, ENTITY_OBJECT)) {
                if (e.eid == eid) {
                    continue;
                }
                if (e.type == OBJECT_PAINTING) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    public Map<String, Object> createSaveData() {
        Map<String, Object> data = super.createSaveData();
        data.put("Motive", motive);
        data.put("Direction", direction);
        data.put("xPos", xPos);
        data.put("yPos", yPos);
        data.put("zPos", zPos);
        return data;
    }
}
