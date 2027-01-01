package io.nostalgiacore.entity;

import io.nostalgiacore.Server;
import io.nostalgiacore.game.Player;
import io.nostalgiacore.material.Block;
import io.nostalgiacore.material.BlockRegistry;
import io.nostalgiacore.material.Material;
import io.nostalgiacore.network.protocol.packet.Packets;
import io.nostalgiacore.util.Aabb;
import io.nostalgiacore.util.Binary;
import io.nostalgiacore.util.MtRandom;
import io.nostalgiacore.util.PhpRandom;
import io.nostalgiacore.util.Utils;
import io.nostalgiacore.util.Vec3;
import io.nostalgiacore.world.Level;
import io.nostalgiacore.world.Position;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Port of src/entity/Entity.php. */
public class Entity {
    public static final int ENTITY_PLAYER = 1;
    public static final int ENTITY_MOB = 2;
    public static final int ENTITY_OBJECT = 3;
    public static final int ENTITY_ITEM = 4;
    public static final int ENTITY_FALLING = 5;

    public static final int MOB_CHICKEN = 10;
    public static final int MOB_COW = 11;
    public static final int MOB_PIG = 12;
    public static final int MOB_SHEEP = 13;
    public static final int MOB_ZOMBIE = 32;
    public static final int MOB_CREEPER = 33;
    public static final int MOB_SKELETON = 34;
    public static final int MOB_SPIDER = 35;
    public static final int MOB_PIGMAN = 36;

    public static final int OBJECT_TRIPOD_CAMERA = 62;
    public static final int OBJECT_PRIMEDTNT = 65;
    public static final int OBJECT_ARROW = 80;
    public static final int OBJECT_SNOWBALL = 81;
    public static final int OBJECT_EGG = 82;
    public static final int OBJECT_PAINTING = 83;
    public static final int OBJECT_MINECART = 84;

    public static final int ENTITY_ITEM_TYPE = 64;
    public static final int FALLING_SAND = 66;

    /** Anything below will send 0 to player. */
    public static final double MIN_POSSIBLE_SPEED = 1.0 / 8000;

    public static final int EVENT_DAMAGE = 2;
    public static final int EVENT_DEAD = 3;

    public static boolean updateOnTick;
    public static boolean allowedAI = true;
    public static boolean allowFly = true;
    public static boolean keepInventory = false;

    public boolean searchForClosestPlayers = false;
    public boolean modifySpeedY = false;
    public double modifiedSpeedY = 0.0;
    public int counter = 0;
    public double fallDistance = 0;
    public boolean canBeAttacked;
    public int moveTime;
    public int lookTime;
    public int idleTime;
    public int knockbackTime = 0;
    public double attackTimeout = 0;
    public boolean needsUpdate = true;
    public double speedModifier;
    public boolean hasGravity;
    public Aabb boundingBox;
    public int age;
    public int air;
    public int maxAir = 300;
    public double spawntime;
    public double[] dmgcounter = new double[]{0, 0, 0};
    public int eid;
    public int type;
    public String name = "";
    public int delayBeforePickup;
    public double x;
    public double y;
    public double z;
    public double speedX;
    public double speedY;
    public double speedZ;
    public double speed;
    public double lastX;
    public double lastY;
    public double lastZ;
    public double lastYaw;
    public double lastPitch;
    public double lastTime;
    public double lastHeadYaw;
    public double lastSpeedX;
    public double lastSpeedY;
    public double lastSpeedZ;
    public double yaw;
    public double headYaw;
    public double pitch;
    public boolean dead;
    public Map<String, Object> data;
    public int classType;
    public Object attach;
    public boolean closed;
    public Player player;
    public double fallY;
    public double fallStart;
    private int state;
    private int tickCounter;
    private final double[] speedMeasure = new double[]{0, 0, 0, 0, 0, 0, 0};
    public Server server;
    public boolean isStatic;
    public Level level;
    public boolean isRiding = false;
    public double lastUpdate;
    public int linkedEntity = 0;
    public boolean isRider = false;
    public boolean check = true;
    public double width = 1;
    public double height = 1;
    public PhpRandom random;
    public double radius;
    public boolean inAction = false;
    public int inActionCounter = 0;
    public boolean hasKnockback;
    public boolean hasJumped;
    public boolean invincible;
    public boolean crouched;
    public int fire;
    public int health;
    public int status;
    public boolean onGround;
    public boolean inWater;
    public double carryoverDamage;
    public double gravity;

    public double stepHeight = 0.5;
    public boolean enableAutojump = false;
    public double yOffset = 0.0;
    public boolean noClip = false;

    public int chunkX = 0;
    public int chunkZ = 0;

    public boolean isCollidedHorizontally;
    public boolean isCollidedVertically;
    public boolean isCollided;
    /** Amount of ticks you can be in fire until you start receiving damage. */
    public int fireResistance = 1;

    public boolean isImmuneToFire = false;

    public boolean inWeb;
    public boolean inLava;
    public int notOnGroundTicks = 0;

    public double moveStrafing;
    public double moveForward;

    public Entity(Level level, int eid) {
        this(level, eid, ENTITY_OBJECT, 0, new LinkedHashMap<>());
    }

    public Entity(Level level, int eid, int classType, int type, Map<String, Object> data) {
        this.random = new PhpRandom((int) (Math.random() * Integer.MAX_VALUE));
        this.canBeAttacked = false;
        this.hasKnockback = false;
        this.level = level;
        this.server = level != null && level.server != null ? level.server : Server.current;
        this.speedModifier = 1;
        this.fallY = 0;
        this.fallStart = 0;
        this.eid = eid;
        this.type = type;
        this.classType = classType;
        this.player = null;
        this.attach = null;
        this.data = data == null ? new LinkedHashMap<>() : data;
        this.status = 0;
        this.health = 20;
        this.hasGravity = false;
        this.air = maxAir;
        this.fire = 0;
        this.crouched = false;
        this.invincible = false;
        this.lastUpdate = this.spawntime = now();
        this.dead = false;
        this.closed = false;
        this.isStatic = false;
        this.name = "";
        this.gravity = 0.08;
        this.state = intData("State", 0);
        this.data.put("State", state);
        this.tickCounter = 0;
        this.x = doubleData("x", 0);
        this.y = doubleData("y", 0);
        this.z = doubleData("z", 0);
        this.speedX = doubleData("speedX", 0);
        this.speedY = doubleData("speedY", 0);
        this.speedZ = doubleData("speedZ", 0);
        this.speed = 0;
        this.yaw = (float) doubleData("yaw", 0);
        this.headYaw = (float) doubleData("headYaw", yaw);
        this.pitch = (float) doubleData("pitch", 0);
        this.moveTime = 0;
        this.lookTime = 0;
        this.onGround = false;
        switch (classType) {
            case ENTITY_PLAYER -> {
                Object p = this.data.get("player");
                if (p instanceof Player pl) {
                    this.player = pl;
                }
                setHealth(this.health, "generic");
                this.speedModifier = 1;
                this.width = 0.6;
                this.height = 1.8;
                this.hasKnockback = true;
                this.hasGravity = true;
                this.canBeAttacked = true;
                this.fireResistance = 20;
            }
            case ENTITY_OBJECT -> {
                if (this.type == OBJECT_PAINTING) {
                    break;
                }
                this.x = doubleData("TileX", this.x);
                this.y = doubleData("TileY", this.y);
                this.z = doubleData("TileZ", this.z);
                setHealth(1, "generic");
                this.stepHeight = 0;
                setSize(1, 1);
            }
            default -> {
            }
        }
        this.radius = this.width / 2;
        this.boundingBox = new Aabb(this.x - this.radius, this.y, this.z - this.radius,
                this.x + this.radius, this.y + this.height, this.z + this.radius);
        updateLast();
        updatePosition();
        if (isInVoid()) {
            outOfWorld();
        }
    }

    private static double now() {
        return System.currentTimeMillis() / 1000.0;
    }

    // ------------------------------------------------------------- data utils

    protected int intData(String key, int def) {
        Object v = data.get(key);
        return v instanceof Number n ? n.intValue() : (v instanceof Boolean b ? (b ? 1 : 0) : def);
    }

    protected double doubleData(String key, double def) {
        Object v = data.get(key);
        return v instanceof Number n ? n.doubleValue() : def;
    }

    protected boolean boolData(String key, boolean def) {
        Object v = data.get(key);
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            return n.intValue() != 0;
        }
        return def;
    }

    public void handlePrePlayerSearcher() {
    }

    public boolean isType(int... types) {
        for (int t : types) {
            if (this.type == t) {
                return true;
            }
        }
        return false;
    }

    public boolean attackEntity(Entity entity, double distance) {
        return false;
    }

    public void setInWeb() {
        this.inWeb = true;
        this.fallDistance = 0;
    }

    public void addVelocity(double vX, double vY, double vZ) {
        this.speedX += vX;
        this.speedY += vY;
        this.speedZ += vZ;
    }

    public boolean isPushable() {
        return isPlayer();
    }

    /** Port of Entity::applyCollision(). */
    public void applyCollision(Entity collided) {
        if (!(isPlayer() && collided.isPlayer()) && eid != collided.eid) {
            double diffX = collided.x - x;
            double diffZ = collided.z - z;
            double maxDiff = Math.max(Math.abs(diffX), Math.abs(diffZ));
            if (maxDiff > 0.01) {
                double sqrtMax = Math.sqrt(maxDiff);
                diffX /= sqrtMax;
                diffZ /= sqrtMax;
                double v = 1 / sqrtMax;
                double col = v > 1 ? 1 : v;
                diffX *= col;
                diffZ *= col;
                diffX *= 0.05;
                diffZ *= 0.05;
                addVelocity(-diffX, 0, -diffZ);
                collided.addVelocity(diffX, 0, diffZ);
            }
        }
    }

    public boolean isMovingHorizontally() {
        return (speedX >= MIN_POSSIBLE_SPEED || speedX <= -MIN_POSSIBLE_SPEED)
                || (speedZ >= MIN_POSSIBLE_SPEED || speedZ <= -MIN_POSSIBLE_SPEED);
    }

    public boolean isMoving() {
        return isMovingHorizontally() || (speedY > MIN_POSSIBLE_SPEED || speedY < -MIN_POSSIBLE_SPEED);
    }

    public void setVelocity(double vX, double vY, double vZ) {
        this.speedX = vX;
        this.speedY = vY;
        this.speedZ = vZ;
    }

    public double getHeight() {
        return height;
    }

    public double getWidth() {
        return width;
    }

    /** Port of Entity::getDrops(): entries of {id, meta, count}. */
    public List<int[]> getDrops() {
        List<int[]> result = new ArrayList<>();
        if (classType == ENTITY_PLAYER && player != null && (player.getGamemode() & 0x01) == 0) {
            if (keepInventory) {
                return result;
            }
            for (int i = 0; i < 36; ++i) {
                io.nostalgiacore.material.Item slot = player.getSlot(i);
                player.setSlot(i, BlockRegistry.getItem(Material.AIR, 0, 0), true);
                if (slot.getId() != Material.AIR && slot.getCount() > 0) {
                    result.add(new int[]{slot.getId(), slot.getMetadata(), slot.getCount()});
                }
            }
            for (int re = 0; re < 4; re++) {
                io.nostalgiacore.material.Item slot = player.getArmor(re);
                player.setArmor(re, BlockRegistry.getItem(Material.AIR, 0, 0));
                if (slot.getId() != Material.AIR && slot.getCount() > 0) {
                    result.add(new int[]{slot.getId(), slot.getMetadata(), slot.getCount()});
                }
            }
        }
        return result;
    }

    private void spawnDrops() {
        if (server == null) {
            return;
        }
        for (int[] drop : getDrops()) {
            server.getEntityManager().drop(this, BlockRegistry.getItem(drop[0] & 0xFFFF, drop[1] & 0xFFFF, drop[2] & 0xFF));
        }
    }

    public boolean canSee(Entity e) {
        return level.rayTraceBlocks(new Vec3(x, y + getEyeHeight(), z),
                new Vec3(e.x, e.y + e.getEyeHeight(), e.z)) == null;
    }

    public boolean isPickable() {
        return isPlayer() && !dead;
    }

    public boolean handleLavaMovement() {
        this.inLava = level.isLavaInBb(boundingBox.expand(-0.1, -0.4, -0.1));
        return inLava;
    }

    public boolean handleWaterMovement() {
        if (level.handleMaterialAcceleration(boundingBox.expand(0, -0.4, 0).contract(0.001, 0.001, 0.001), 0, this)) {
            this.fallDistance = 0;
            this.inWater = true;
            if (this.fire > 0) {
                this.fire = 0;
                updateMetadata();
            } else {
                this.fire = 0;
            }
        } else {
            this.inWater = false;
        }
        return inWater;
    }

    /** Port of Entity::environmentUpdate(). */
    public boolean environmentUpdate(double time) {
        boolean hasUpdate = classType == ENTITY_MOB;

        double tickDiff = (time - lastUpdate) / 0.05;
        if (attackTimeout > 0) {
            attackTimeout -= tickDiff;
        }
        if (attackTimeout < 0) {
            attackTimeout = 0;
        }

        if (isPlayer() && player.isSpawned() && !player.isBlocked() && !dead) {
            Aabb myBB = boundingBox.grow(1, 0.5, 1);
            for (Entity item : server.getEntityManager().getRadius(this, 2, false)) {
                if (item.classType == ENTITY_ITEM && !item.closed && item.spawntime > 0 && item.delayBeforePickup <= 0) {
                    if (item.boundingBox.intersectsWith(myBB)) {
                        Map<String, Object> pkData = new LinkedHashMap<>();
                        pkData.put("eid", player.getEid());
                        pkData.put("player", player);
                        pkData.put("entity", item);
                        pkData.put("block", ((ItemEntity) item).itemId);
                        pkData.put("meta", ((ItemEntity) item).meta);
                        pkData.put("target", item.eid);
                        boolean creative = (player.getGamemode() & 0x01) == 1;
                        if ((creative || player.hasSpace(((ItemEntity) item).itemId, ((ItemEntity) item).meta, ((ItemEntity) item).stack))
                                && server.dhandle("player.pickup", pkData) != Boolean.FALSE) {
                            if (creative) {
                                Packets.TakeItemEntityPacket take = new Packets.TakeItemEntityPacket();
                                take.eid = 0;
                                take.target = item.eid;
                                player.dataPacket(take);
                            } else {
                                Packets.TakeItemEntityPacket take = new Packets.TakeItemEntityPacket();
                                take.eid = 0;
                                take.target = item.eid;
                                player.dataPacket(take);
                                player.addItem(((ItemEntity) item).itemId, ((ItemEntity) item).meta, ((ItemEntity) item).stack, false);
                                Packets.TakeItemEntityPacket other = new Packets.TakeItemEntityPacket();
                                other.eid = player.getEid();
                                other.target = item.eid;
                                for (Player p : level.getPlayers()) {
                                    if (p != player) {
                                        p.dataPacket(other);
                                    }
                                }
                            }
                            item.close();
                        }
                    }
                } else if (item.classType == ENTITY_OBJECT && !item.closed && item.type == OBJECT_ARROW
                        && item instanceof Arrow arrow && arrow.shotByPlayer && arrow.inGround && arrow.shake <= 0
                        && item.boundingBox.intersectsWith(myBB)) {
                    if ((player.getGamemode() & 0x01) == 1 || player.hasSpace(Material.ARROW, 0, 1)) {
                        player.addItem(Material.ARROW, 0, 1, false);
                        item.close();
                    }
                }
            }
        } else if (classType == ENTITY_ITEM) {
            if ((time - spawntime) >= 300) {
                close();
                return false;
            }
        } else if (classType == ENTITY_OBJECT && type == OBJECT_SNOWBALL) {
            if ((time - spawntime) >= 60) {
                close();
                return false;
            }
        }

        if (dead) {
            this.fire = 0;
            this.air = maxAir;
            return false;
        }

        handleWaterMovement();
        if (fire > 0) {
            if (!isImmuneToFire) {
                if ((fire % 20) == 0) {
                    harm(1, "burning");
                }
                --fire;
            } else {
                fire -= 4;
                if (fire <= 0) {
                    fire = 0;
                }
            }
            if (fire <= 0) {
                updateMetadata();
            } else {
                hasUpdate = true;
            }
        }

        if (handleLavaMovement()) {
            if (!isImmuneToFire) {
                harm(4, "fire");
                if (fire < 20 * 30) {
                    fire = 20 * 30;
                }
            }
        }

        if (isInVoid()) {
            outOfWorld();
            hasUpdate = true;
        }

        if (!(this instanceof io.nostalgiacore.entity.object.Painting) && !(isPlayer() && player.isSleeping())) {
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y + getEyeHeight());
            int bz = (int) Math.floor(z);
            if (!isTransparent(level.getBlockId(bx, by, bz))) {
                harm(1, "suffocation");
            }
        }

        if (isPlayer() || this instanceof Living) {
            double d = y + getEyeHeight();
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(d);
            int bz = (int) Math.floor(z);
            int id = level.getBlockId(bx, by, bz);
            if (id == Material.WATER || id == Material.STILL_WATER) {
                double f = percentAir(level.getBlock(bx, by, bz)[1]) - 0.1111111;
                double f1 = (by + 1) - f;
                if (d < f1) {
                    this.air -= tickDiff;
                    if (this.air <= -20) {
                        harm(2, "water");
                        this.air = 0;
                    }
                } else {
                    this.air = maxAir;
                }
            } else {
                this.air = maxAir;
            }
        }
        return hasUpdate;
    }

    private static boolean isTransparent(int id) {
        BlockRegistry.Def def = BlockRegistry.getDef(id);
        return def != null && def.is(BlockRegistry.TRANSPARENT);
    }

    /** Port of LiquidBlock::getPercentAir(). */
    public static double percentAir(int meta) {
        if (meta >= 8) {
            meta = 0;
        }
        return (meta + 1) / 9.0;
    }

    public void moveFlying(double strafe, double forward, double speed) {
        double v4 = strafe * strafe + forward * forward;
        if (v4 >= 0.0001) {
            v4 = Math.sqrt(v4);
            if (v4 < 1) {
                v4 = 1;
            }
            v4 = speed / v4;
            strafe *= v4;
            forward *= v4;
            double v5 = Math.sin(yaw * Math.PI / 180);
            double v6 = Math.cos(yaw * Math.PI / 180);
            this.speedX += strafe * v6 - forward * v5;
            this.speedZ += forward * v6 + strafe * v5;
        }
    }

    public void updateEntityMovement() {
    }

    /** Port of Entity::doBlocksCollision() for the blocks that react to entities. */
    public void doBlocksCollision() {
        int minY = (int) Math.floor(boundingBox.minY + 0.001);
        int maxY = (int) Math.floor(boundingBox.maxY - 0.001);
        int minX = (int) Math.floor(boundingBox.minX + 0.001);
        int minZ = (int) Math.floor(boundingBox.minZ + 0.001);
        int maxX = (int) Math.floor(boundingBox.maxX - 0.001);
        int maxZ = (int) Math.floor(boundingBox.maxZ - 0.001);

        for (int bx = minX; bx <= maxX; ++bx) {
            for (int by = minY; by <= maxY; ++by) {
                for (int bz = minZ; bz <= maxZ; ++bz) {
                    int id = level.getBlockId(bx, by, bz);
                    if (id == Material.COBWEB) {
                        setInWeb();
                    } else if (id == Material.CACTUS) {
                        harm(1, "cactus");
                    }
                }
            }
        }
    }

    /** Port of Entity::move(). */
    public void move(double dx, double dy, double dz) {
        if (this.inWeb) {
            this.inWeb = false;
            dx *= 0.25;
            dy *= 0.05;
            dz *= 0.25;
            this.speedX = 0;
            this.speedY = 0;
            this.speedZ = 0;
        }

        double savedDX = dx;
        double savedDY = dy;
        double savedDZ = dz;

        Aabb oldBB = boundingBox.copy();

        List<Aabb> aaBBs = level.getCubes(this, boundingBox.addCoord(dx, dy, dz));
        for (Aabb bb : aaBBs) {
            dy = bb.calculateYOffset(boundingBox, dy);
        }
        boundingBox.offset(0, dy, 0);
        for (Aabb bb : aaBBs) {
            dx = bb.calculateXOffset(boundingBox, dx);
        }
        boundingBox.offset(dx, 0, 0);
        for (Aabb bb : aaBBs) {
            dz = bb.calculateZOffset(boundingBox, dz);
        }
        boundingBox.offset(0, 0, dz);

        boolean fallingFlag = onGround || (savedDY != dy && savedDY < 0);

        if (stepHeight > 0 && fallingFlag && (savedDX != dx || savedDZ != dz)) {
            double cx = dx;
            double cy = dy;
            double cz = dz;

            dx = savedDX;
            dy = stepHeight;
            dz = savedDZ;
            Aabb aabb1 = boundingBox.copy();
            boundingBox.setBB(oldBB);

            aaBBs = level.getCubes(this, boundingBox.addCoord(dx, dy, dz));
            for (Aabb bb : aaBBs) {
                dy = bb.calculateYOffset(boundingBox, dy);
            }
            boundingBox.offset(0, dy, 0);
            for (Aabb bb : aaBBs) {
                dx = bb.calculateXOffset(boundingBox, dx);
            }
            boundingBox.offset(dx, 0, 0);
            for (Aabb bb : aaBBs) {
                dz = bb.calculateZOffset(boundingBox, dz);
            }
            boundingBox.offset(0, 0, dz);

            if (cx * cx + cz * cz >= dx * dx + dz * dz) {
                dx = cx;
                dy = cy;
                dz = cz;
                boundingBox.setBB(aabb1);
            } else {
                this.modifySpeedY = true;
                this.modifiedSpeedY = 0.5;
            }
        }

        this.x = (boundingBox.minX + boundingBox.maxX) / 2;
        this.y = boundingBox.minY + yOffset;
        this.z = (boundingBox.minZ + boundingBox.maxZ) / 2;
        this.isCollidedHorizontally = savedDX != dx || savedDZ != dz;
        this.isCollidedVertically = savedDY != dy;
        this.onGround = savedDY != dy && savedDY < 0.0;
        this.isCollided = isCollidedHorizontally || isCollidedVertically;
        updateFallState(this.speedY);

        if (savedDX != dx) speedX = 0;
        if (savedDY != dy) speedY = 0;
        if (savedDZ != dz) speedZ = 0;

        doBlocksCollision();

        int oldFire = fire;
        if (level.isBoundingBoxOnFire(boundingBox.contract(0.001, 0.001, 0.001))) {
            harm(1, "fire");
            if (!inWater) {
                ++fire;
                if (fire == 0) {
                    fire = 8 * 20;
                }
            }
        } else if (fire <= 0) {
            fire = -fireResistance;
        }

        if (inWater && fire > 0) {
            fire = -fireResistance;
        }

        if ((oldFire > 0 && fire <= 0) || (oldFire <= 0 && fire > 0)) {
            updateMetadata();
        }
    }

    /** Port of Entity::isFree(). */
    public boolean isFree(double offsetX, double offsetY, double offsetZ) {
        Aabb offsetBB = boundingBox.getOffsetBoundingBox(offsetX, offsetY, offsetZ);

        int minX = (int) Math.floor(offsetBB.minX);
        int minY = (int) Math.floor(offsetBB.minY);
        int minZ = (int) Math.floor(offsetBB.minZ);
        int maxX = (int) Math.floor(offsetBB.maxX + 1);
        int maxY = (int) Math.floor(offsetBB.maxY + 1);
        int maxZ = (int) Math.floor(offsetBB.maxZ + 1);

        boolean hasLiquid = false;
        boolean result = false;
        outer:
        for (int bx = minX; bx < maxX; ++bx) {
            for (int bz = minZ; bz < maxZ; ++bz) {
                for (int by = minY - 1; by < maxY; ++by) {
                    int id = level.getBlockId(bx, by, bz);
                    if (by != (minY - 1)) {
                        BlockRegistry.Def def = BlockRegistry.getDef(id);
                        hasLiquid |= def != null && def.is(BlockRegistry.LIQUID);
                    }
                    if (id != 0) {
                        result = true;
                        break outer;
                    }
                }
            }
        }
        if (result) {
            return !hasLiquid;
        }
        return false;
    }

    public boolean isInVoid() {
        return y < -1.6;
    }

    public void handlePlayerSearcher(Player player, double dist) {
    }

    /** Port of Entity::update(). */
    public boolean update(double now) {
        if (closed) {
            return false;
        }
        if (!check) {
            this.lastUpdate = now;
            return false;
        }
        boolean hasUpdate = environmentUpdate(now);

        if (closed) {
            return false;
        }
        ++counter;

        if (!isStatic) {
            if (!isPlayer()) {
                updateLast();
                updatePosition();
                updateEntityMovement();
                boolean update = false;
                if (lastX != x || lastZ != z || lastY != y) {
                    update = true;
                } else if (lastYaw != yaw || lastPitch != pitch || lastHeadYaw != headYaw) {
                    update = true;
                }
                if (update) {
                    hasUpdate = true;
                }
            } else {
                boolean prevGroundState = onGround;
                onGround = false;
                speedX = -(lastX - x);
                speedY = -(lastY - y);
                speedZ = -(lastZ - z);

                Aabb contractedCollisionBB = boundingBox.contract(0.001, 0.001, 0.001);
                int fireMinX = (int) Math.floor(contractedCollisionBB.minX);
                int fireMinY = (int) Math.floor(contractedCollisionBB.minY);
                int fireMinZ = (int) Math.floor(contractedCollisionBB.minZ);
                int fireMaxX = (int) Math.floor(contractedCollisionBB.maxX + 1);
                int fireMaxY = (int) Math.floor(contractedCollisionBB.maxY + 1);
                int fireMaxZ = (int) Math.floor(contractedCollisionBB.maxZ + 1);

                Aabb bbBottom = boundingBox.addCoord(0, -0.05, 0);
                bbBottom.minX = Math.round(x * 1000.0) / 1000.0 - radius;
                bbBottom.maxX = Math.round(x * 1000.0) / 1000.0 + radius;
                bbBottom.minZ = Math.round(z * 1000.0) / 1000.0 - radius;
                bbBottom.maxZ = Math.round(z * 1000.0) / 1000.0 + radius;

                boolean handleFire = false;
                boolean handleCactus = false;
                for (int bx = (int) Math.floor(boundingBox.minX); bx < (int) Math.ceil(boundingBox.maxX); ++bx) {
                    for (int bz = (int) Math.floor(boundingBox.minZ); bz < (int) Math.ceil(boundingBox.maxZ); ++bz) {
                        for (int by = (int) Math.floor(boundingBox.minY - 1); by < (int) Math.ceil(boundingBox.maxY); ++by) {
                            int intersects = 0;
                            int id = level.getBlockId(bx, by, bz);
                            if (level.isSolidBlock(id) && bbBottom.intersectsWith(new Aabb(bx, by, bz, bx + 1, by + 1, bz + 1))) {
                                ++intersects;
                            }
                            if (id == Material.WATER || id == Material.STILL_WATER || id == Material.COBWEB
                                    || id == Material.LAVA || id == Material.STILL_LAVA) {
                                this.notOnGroundTicks = 0;
                            }
                            if (by <= (int) Math.floor(boundingBox.minY) && !onGround) {
                                if (intersects > 0) {
                                    onGround = true;
                                }
                            }
                            if (by >= (int) Math.floor(boundingBox.minY)) {
                                int[] block = level.getBlock(bx, by, bz);
                                id = block[0];
                                handleFire = handleFire || ((id == Material.FIRE || id == Material.STILL_LAVA || id == Material.LAVA)
                                        && bx >= fireMinX && bx < fireMaxX && by >= fireMinY && by < fireMaxY && bz >= fireMinZ && bz < fireMaxZ);
                                handleCactus = handleCactus || (id == Material.CACTUS
                                        && bx >= fireMinX && bx < fireMaxX && by >= fireMinY && by < fireMaxY && bz >= fireMinZ && bz < fireMaxZ);
                                if (id == Material.WATER || id == Material.STILL_WATER || id == Material.COBWEB) {
                                    this.fallDistance = 0;
                                    this.fallStart = this.y;
                                }
                            }
                        }
                    }
                }

                if (prevGroundState == onGround && !onGround && player != null && !player.isSleeping() && !dead) {
                    ++notOnGroundTicks;
                } else if (onGround) {
                    notOnGroundTicks = 0;
                }

                if (notOnGroundTicks > 80) {
                    if ((player.getGamemode() & 1) != 1 && !player.isBlocked() && player.isSpawned()) {
                        if (!allowFly) {
                            player.close("flying");
                        }
                    }
                }

                if (isOnLadder()) {
                    this.fallDistance = 0;
                    this.notOnGroundTicks = 0;
                    this.fallStart = this.y;
                }

                if (!onGround && prevGroundState) {
                    this.fallStart = this.y;
                }

                updateFallState(speedY < 0 ? speedY : 0);
                if (onGround) {
                    this.fallDistance = 0;
                }

                if (handleCactus) {
                    harm(1, "cactus");
                }
                int oldFire = fire;
                if (handleFire) {
                    harm(1, "fire");
                    if (!inWater) {
                        ++fire;
                        if (fire == 0) {
                            fire = 8 * 20;
                        }
                    }
                } else if (fire <= 0) {
                    fire = -fireResistance;
                }

                if (inWater && fire > 0) {
                    fire = -fireResistance;
                }

                if ((oldFire > 0 && fire <= 0) || (oldFire <= 0 && fire > 0)) {
                    updateMetadata();
                }
                hasUpdate = true;
            }
        }

        counterUpdate();

        if (isPlayer()) {
            updateMovement();
        }

        needsUpdate = hasUpdate;
        lastUpdate = now;
        return hasUpdate;
    }

    public boolean isOnLadder() {
        int bx = (int) x;
        int by = (int) boundingBox.minY;
        int bz = (int) z;
        return level.getBlockId(bx, by, bz) == Material.LADDER;
    }

    public void fall() {
        if (isPlayer() && player != null) {
            int dmg = (int) Math.ceil(fallStart - y - 3);
            if (dmg > 0) {
                harm(dmg, "fall");
            }
        }
    }

    public boolean canBeShot() {
        return isPlayer();
    }

    public void updateFallState(double fallTick) {
        if (onGround && fallDistance > 0) {
            fall();
            this.fallDistance = 0;
        } else if (fallTick < 0) {
            this.fallDistance -= fallTick;
        }
    }

    /** Port of Entity::updateMovement(). */
    public void updateMovement() {
        if (closed) {
            return;
        }
        double now = now();
        if (!isStatic && (lastX != x || lastY != y || lastZ != z || lastYaw != yaw || lastPitch != pitch || lastHeadYaw != headYaw)) {
            if (classType == ENTITY_PLAYER) {
                if (server.handle("entity.move", this) == Boolean.FALSE) {
                    if (player != null) {
                        player.teleport(new Position(lastX, lastY, lastZ, level), false);
                    }
                } else {
                    List<Player> players = new ArrayList<>(server.getPlayerManager().getAll(level));
                    if (player != null) {
                        updateLast();
                        players.remove(player);
                        Packets.MovePlayerPacket pk = new Packets.MovePlayerPacket();
                        pk.eid = eid;
                        pk.x = (float) x;
                        pk.y = (float) y;
                        pk.z = (float) z;
                        pk.yaw = (float) yaw;
                        pk.pitch = (float) pitch;
                        pk.bodyYaw = (float) yaw;
                        server.getPlayerManager().broadcastPacket(players, pk);
                    }
                }
            }
        }
        lastUpdate = now;
    }

    /** Handle fall out of world. */
    public void outOfWorld() {
        if (isPlayer()) {
            this.health = 0;
            makeDead("void");
        } else {
            close();
        }
    }

    public double getEyeHeight() {
        return isPlayer() ? height - 0.12 : height * 0.85;
    }

    /** Port of Entity::interactWith(). Action 1 = HOLD, 2 = ATTACK (InteractPacket). */
    public boolean interactWith(Entity e, int action) {
        if (isPlayer() && (!server.getProperties().getBoolean("pvp", true)
                || server.getDifficulty() <= 0 || (player.getGamemode() & 0x01) == 0x01)) {
            return false;
        }
        if (action == 2 && e.isPlayer()) {
            io.nostalgiacore.material.Item slot = e.player.getHeldItem();
            int damage = slot.getDamageAgainstOf(this);
            harm(damage, e.eid);
            if (slot.isTool() && (!isPlayer() || (player.getGamemode() & 0x01) == 0)) {
                if (slot.useOn(true) && slot.getMetadata() >= slot.getMaxDurability()) {
                    e.player.removeItem(slot.getId(), slot.getMetadata(), 1, true);
                }
            }
            return true;
        }
        return false;
    }

    public int getDirection() {
        int rotation = (int) (yaw - 90) % 360;
        if (rotation < 0) {
            rotation += 360;
        }
        if ((0 <= rotation && rotation < 45) || (315 <= rotation && rotation < 360)) {
            return 2;
        } else if (45 <= rotation && rotation < 135) {
            return 3;
        } else if (135 <= rotation && rotation < 225) {
            return 0;
        }
        return 1;
    }

    public Map<Integer, Binary.MetaValue> getMetadata() {
        int flags = 0;
        flags ^= fire > 0 ? 0b1 : 0;
        flags ^= (crouched ? 0b1 : 0) << 1;
        flags ^= (inAction ? 0b1 : 0) << 4;

        Map<Integer, Binary.MetaValue> d = new LinkedHashMap<>();
        d.put(0, Binary.MetaValue.ofByte(flags));
        d.put(1, Binary.MetaValue.ofShort(air));
        d.put(14, Binary.MetaValue.ofByte(0));
        d.put(17, Binary.MetaValue.ofVec3(0, 0, 0));
        d.put(16, Binary.MetaValue.ofByte(state));
        if (isPlayer() && player.isSleeping()) {
            d.put(16, Binary.MetaValue.ofByte(2));
            Position bed = player.getSleepingPosition();
            d.put(17, Binary.MetaValue.ofVec3((int) bed.x(), (int) bed.y(), (int) bed.z()));
        }
        return d;
    }

    public void updateMetadata() {
        if (server == null) {
            return;
        }
        Packets.SetEntityDataPacket pk = new Packets.SetEntityDataPacket();
        pk.eid = eid;
        pk.metadata = getMetadata();
        if (level != null) {
            for (Player p : level.getPlayers()) {
                p.dataPacket(pk);
            }
        }
    }

    public void spawn(Player player) {
        if (player == null || player.getEid() == eid || closed) {
            return;
        }
        if (player.getLevel() != level && classType != ENTITY_PLAYER) {
            return;
        }
        switch (classType) {
            case ENTITY_PLAYER -> {
                if (this.player == null) {
                    return;
                }
                Packets.AddPlayerPacket pk = new Packets.AddPlayerPacket();
                pk.clientID = 0;
                pk.username = this.player.getUsername();
                pk.eid = eid;
                pk.x = (float) x;
                pk.y = (float) y;
                pk.z = (float) z;
                pk.yaw = 0;
                pk.pitch = 0;
                pk.itemID = 0;
                pk.itemAuxValue = 0;
                pk.metadata = getMetadata();
                player.dataPacket(pk);

                Packets.SetEntityMotionPacket motion = new Packets.SetEntityMotionPacket();
                motion.eid = eid;
                motion.speedX = (float) speedX;
                motion.speedY = (float) speedY;
                motion.speedZ = (float) speedZ;
                player.dataPacket(motion);

                Packets.PlayerEquipmentPacket equipment = new Packets.PlayerEquipmentPacket();
                equipment.eid = eid;
                io.nostalgiacore.material.Item held = this.player.getHeldItem();
                equipment.item = held.getId();
                equipment.meta = held.getMetadata();
                equipment.slot = 0;
                player.dataPacket(equipment);
                this.player.sendArmor(player);
            }
            case ENTITY_FALLING -> {
                Packets.AddEntityPacket pk = new Packets.AddEntityPacket();
                pk.eid = eid;
                pk.type = type;
                pk.x = (float) x;
                pk.y = (float) y;
                pk.z = (float) z;
                pk.speedX = speedX;
                pk.speedY = speedY;
                pk.speedZ = speedZ;
                pk.did = -intData("Tile", 0);
                player.dataPacket(pk);
            }
            default -> {
            }
        }

        if (linkedEntity != 0 && isRider) {
            Packets.SetEntityLinkPacket pk = new Packets.SetEntityLinkPacket();
            pk.rider = eid;
            pk.riding = linkedEntity;
            pk.type = 0;
            player.dataPacket(pk);
        }
    }

    public void counterUpdate() {
        if (knockbackTime > 0) --knockbackTime;
        if (delayBeforePickup > 0) --delayBeforePickup;
        if (moveTime > 0) --moveTime;
        if (lookTime > 0) --lookTime;
        if (idleTime > 0) --idleTime;
        if (inAction) ++inActionCounter;
    }

    public void close() {
        if (!closed) {
            closed = true;
            if (server != null && server.getEntityManager() != null) {
                server.getEntityManager().remove(eid);
            } else if (level != null) {
                level.removeEntity(this);
            }
        }
    }

    public int getEID() {
        return eid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    /** Port of Entity::look(), which uses Utils::angle3D(). */
    public void look(Vec3 pos2) {
        double X = x - pos2.x;
        double Z = z - pos2.z;
        double Y = y - pos2.y;
        double dXZ = Math.sqrt(X * X + Z * Z);
        this.yaw = Math.toDegrees(Math.atan2(Z, X) - Math.PI / 2);
        this.pitch = Math.toDegrees(-Math.atan2(Y, dXZ));
    }

    public Aabb getBoundingBox() {
        return boundingBox;
    }

    public void updateAABB() {
        boundingBox.setBounds(x - radius, y - yOffset, z - radius,
                x + radius, y + height - yOffset, z + radius);
    }

    public void updatePosition() {
        sendMoveUpdate();
        updateAABB();
    }

    public void setPosition(double x, double y, double z, float yaw, float pitch, float headYaw) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.headYaw = headYaw;
    }

    public void setPosition(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        updateAABB();
    }

    public boolean inBlockNonVector(int bx, int by, int bz, double radius) {
        return by == (int) Math.ceil(this.y) || by == (int) Math.ceil(this.y) + 1
                && Math.max(Math.abs(bx - (this.x - 0.5)), Math.abs(bz - (this.z - 0.5))) < radius;
    }

    public boolean inBlock(Block block) {
        return inBlock(block, 0.8);
    }

    public boolean inBlock(Block block, double radius) {
        double meX = x - 0.5;
        double meZ = z - 0.5;
        double dist = Math.max(Math.abs(block.x - meX), Math.abs(block.z - meZ));
        return (block.y == (int) Math.ceil(y) || block.y == (int) Math.ceil(y) + 1) && dist < radius;
    }

    public boolean touchingBlock(Block block, double radius) {
        double meX = x - 0.5;
        double meZ = z - 0.5;
        double dist = Math.max(Math.abs(block.x - meX), Math.abs(block.z - meZ));
        int ey = (int) y;
        return (block.y == ey - 1 || block.y == ey || block.y == ey + 1) && dist < radius;
    }

    public boolean isSupport(Position pos, double radius) {
        double dx = (x - 0.5) - pos.x();
        double dz = (z - 0.5) - pos.z();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double diff = y - pos.y();
        return dist < radius && diff > -0.7 && diff < 1.6;
    }

    public void resetSpeed() {
        for (int i = 0; i < speedMeasure.length; i++) {
            speedMeasure[i] = 0;
        }
    }

    public double getSpeed() {
        return speed;
    }

    public double getSpeedMeasure() {
        double sum = 0;
        for (double v : speedMeasure) {
            sum += v;
        }
        return sum / speedMeasure.length;
    }

    public void calculateVelocity() {
        double diffTime = Math.max(0.05, Math.abs(now() - lastTime));
        double speedX = (lastX - x) / diffTime;
        double speedY = (lastY - y) / diffTime;
        double speedZ = (lastZ - z) / diffTime;
        if (this.speedX != speedX || this.speedY != speedY || this.speedZ != speedZ) {
            this.speedX = speedX;
            this.speedY = speedY;
            this.speedZ = speedZ;
            if (server != null) {
                server.handle("entity.motion", this);
            }
        }
        double dx = lastX - x;
        double dz = lastZ - z;
        this.speed = Math.sqrt(dx * dx + dz * dz) / diffTime;
        System.arraycopy(speedMeasure, 1, speedMeasure, 0, speedMeasure.length - 1);
        speedMeasure[speedMeasure.length - 1] = this.speed;
    }

    /** Port of Entity::createSaveData(). */
    public Map<String, Object> createSaveData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", type);
        data.put("Health", health);
        List<Object> pos = new ArrayList<>(3);
        pos.add(x);
        pos.add(y);
        pos.add(z);
        data.put("Pos", pos);
        List<Object> rotation = new ArrayList<>(2);
        rotation.add((double) yaw);
        rotation.add((double) pitch);
        data.put("Rotation", rotation);
        data.put("speedX", speedX);
        data.put("speedY", speedY);
        data.put("speedZ", speedZ);
        if (classType == ENTITY_OBJECT) {
            data.put("TileX", x);
            data.put("TileY", y);
            data.put("TileZ", z);
        }
        if (classType == ENTITY_FALLING) {
            data.put("Tile", this.data.get("Tile"));
        }
        if (classType == ENTITY_ITEM) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ((ItemEntity) this).itemId);
            item.put("Damage", ((ItemEntity) this).meta);
            item.put("Count", ((ItemEntity) this).stack);
            data.put("Item", item);
            data.put("id", 64);
        }
        return data;
    }

    public void updateLast() {
        this.lastX = x;
        this.lastY = y;
        this.lastZ = z;
        this.lastYaw = yaw;
        this.lastPitch = pitch;
        this.lastTime = now();
        this.lastHeadYaw = headYaw;
        this.lastSpeedZ = speedZ;
        this.lastSpeedY = speedY;
        this.lastSpeedX = speedX;
    }

    public Position getPosition() {
        return new Position(x, y, z, level);
    }

    public double distance(Position pos) {
        return Math.sqrt((x - pos.x()) * (x - pos.x()) + (y - pos.y()) * (y - pos.y()) + (z - pos.z()) * (z - pos.z()));
    }

    public double distanceSquared(Entity other) {
        double dx = x - other.x;
        double dy = y - other.y;
        double dz = z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    /** Port of Entity::harm(). */
    public boolean harm(double dmg, Object cause) {
        return harm(dmg, cause, false);
    }

    public boolean harm(double dmg, Object cause, boolean force) {
        if (!canBeAttacked) {
            return false;
        }
        Entity causeEntity = null;
        if (cause instanceof Number n && server != null) {
            causeEntity = server.getEntityManager().get(n.intValue());
            if (causeEntity != null) {
                if (attackTimeout > 0) {
                    return false;
                }
                if (!causeEntity.isPlayer()) {
                    switch (server.getDifficulty()) {
                        case 1 -> dmg = (int) (dmg / 3) + 1;
                        case 3 -> dmg = 3 * (int) (dmg / 2);
                        default -> {
                        }
                    }
                }
            }
        }
        dmg = applyArmor(dmg, cause);
        boolean ret = setHealth(Math.max(-128, getHealth() - ((int) dmg)), cause, force);

        if (ret && causeEntity != null) {
            this.attackTimeout = 10;
        }

        if (ret && hasKnockback && causeEntity != null) {
            double d = causeEntity.x - x;
            double d1 = causeEntity.z - z;
            while (d * d + d1 * d1 < 0.0001) {
                d = (Utils.lcgValue() - Utils.lcgValue()) * 0.01;
                d1 = (Utils.lcgValue() - Utils.lcgValue()) * 0.01;
            }
            knockBack(d, d1);
            if (isPlayer() && player != null) {
                Packets.SetEntityMotionPacket pk = new Packets.SetEntityMotionPacket();
                pk.eid = 0;
                pk.speedX = (float) speedX;
                pk.speedY = (float) speedY;
                pk.speedZ = (float) speedZ;
                player.dataPacket(pk);
            }
            this.knockbackTime = 10;
        }
        return ret;
    }

    public void setState(int v) {
        this.state = v;
        this.data.put("State", v);
        updateMetadata();
    }

    public int getState() {
        return state;
    }

    public boolean heal(int health, Object cause) {
        return setHealth(Math.min(20, getHealth() + health), cause);
    }

    public void stopRiding() {
        if (level != null && level.getEntity(linkedEntity) != null) {
            Entity e = level.getEntity(linkedEntity);
            if (!e.dead && !e.closed) {
                this.linkedEntity = 0;
                e.linkedEntity = 0;
                emitLink(eid, -1, 1);
                emitLink(this.linkedEntity, -1, 1);
                this.isRider = false;
            }
        } else {
            this.linkedEntity = 0;
        }
    }

    /** Port of the per player "entity.link" event handler in Player::eventHandler(). */
    private void emitLink(int rider, int riding, int type) {
        if (server == null) {
            return;
        }
        server.dhandle("entity.link", linkData(rider, riding, type));
        if (server.getPlayerManager() == null) {
            return;
        }
        for (io.nostalgiacore.game.Player p : server.getPlayerManager().getAll()) {
            Entity viewer = p.getEntity();
            if (viewer == null) {
                continue;
            }
            Packets.SetEntityLinkPacket pk = new Packets.SetEntityLinkPacket();
            pk.rider = rider == viewer.eid ? 0 : rider;
            pk.riding = riding == viewer.eid ? 0 : riding;
            pk.type = 0;
            p.dataPacket(pk);
        }
    }

    private static Map<String, Object> linkData(int rider, int riding, int type) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("rider", rider);
        data.put("riding", riding);
        data.put("type", type);
        return data;
    }

    public void setPos(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        boundingBox.minX = x - radius;
        boundingBox.minY = y - yOffset;
        boundingBox.minZ = z - radius;
        boundingBox.maxX = x + radius;
        boundingBox.maxY = boundingBox.minY + height;
        boundingBox.maxZ = z + radius;
    }

    public void setRiding(Entity e, int type) {
        if (level == null || level.getEntity(e.eid) == null) {
            return;
        }
        if (linkedEntity == e.eid || e.eid == eid) {
            this.linkedEntity = 0;
            e.linkedEntity = 0;
            emitLink(eid, e.eid, type);
        } else {
            this.linkedEntity = e.eid;
            e.linkedEntity = eid;
            this.isRider = true;
            emitLink(eid, e.eid, 0);
        }
    }

    public boolean isPlayer() {
        return player != null;
    }

    public void sendMoveUpdate() {
        if (classType == ENTITY_PLAYER && player != null) {
            player.teleport(new Position(x, y, z, level), false);
        }
    }

    public void moveEntityWithOffset(double oX, double oY, double oZ) {
        double vx = oX == 0 ? speedX : (getSpeedModifier() * oX * getSpeed());
        double vy = oY <= 0 ? speedY : (0.40);
        double vz = oZ == 0 ? speedZ : (getSpeedModifier() * oZ * getSpeed());
        setVelocity(vx, vy, vz);
    }

    public double getSpeedModifier() {
        return speedModifier;
    }

    public int getArmorValue() {
        int pnts = 0;
        if (isPlayer() && player != null) {
            for (int slot = 0; slot < 4; slot++) {
                io.nostalgiacore.material.Item part = player.getArmor(slot);
                if (part.isArmor()) {
                    pnts += part.getDamageReduceAmount();
                    player.damageArmorPart(slot, part);
                }
            }
            player.sendArmor(player);
        }
        return pnts;
    }

    public double applyArmor(double damage, Object cause) {
        if (cause instanceof Number || "explosion".equals(cause)) {
            double var3 = 25 - getArmorValue();
            double var4 = damage * var3 + carryoverDamage;
            damage = var4 / 25;
            this.carryoverDamage = var4 % 25;
        }
        return damage;
    }

    /** Port of Entity::setHealth(). */
    public boolean setHealth(int health, Object cause) {
        return setHealth(health, cause, false, true);
    }

    public boolean setHealth(int health, Object cause, boolean force) {
        return setHealth(health, cause, force, true);
    }

    public boolean setHealth(int health, Object cause, boolean force, boolean allowHarm) {
        boolean harm = false;
        if (health < this.health) {
            harm = true;
            int dmg = this.health - health;
            boolean allowed = classType != ENTITY_PLAYER
                    || (player != null && ((player.getGamemode() & 0x01) == 0x00 || force));
            if (allowed && (dmgcounter[0] < now() || dmgcounter[1] < dmg) && !dead) {
                dmgcounter[0] = now() + 0.5;
                dmgcounter[1] = dmg;
            } else {
                return false;
            }
        } else if (health == this.health && !dead) {
            harm = true;
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("entity", this);
        data.put("eid", eid);
        data.put("health", health);
        data.put("cause", cause);
        if (server == null || server.dhandle("entity.health.change", data) != Boolean.FALSE || force) {
            this.health = Math.min(127, Math.max(-127, health));
            if (harm && allowHarm && level != null) {
                for (Player p : level.getPlayers()) {
                    Packets.EntityEventPacket pk = new Packets.EntityEventPacket();
                    pk.eid = p.getEntity() != null && p.getEntity().eid == eid ? 0 : eid;
                    pk.event = EVENT_DAMAGE;
                    p.dataPacket(pk);
                }
            }
            if (player != null) {
                Packets.SetHealthPacket pk = new Packets.SetHealthPacket();
                pk.health = this.health;
                player.dataPacket(pk);
            }
            if (this.health <= 0 && !dead) {
                makeDead(cause);
            } else if (this.health > 0) {
                this.dead = false;
            }
            return true;
        }
        return false;
    }

    public void setSize(double w, double h) {
        this.width = w;
        this.height = h;
        this.radius = w / 2;
    }

    /** Port of Entity::makeDead(). */
    public void makeDead(Object cause) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("entity", this);
        data.put("cause", cause);
        if (server != null && server.dhandle("entity.death", data) == Boolean.FALSE) {
            return;
        }
        spawnDrops();
        this.air = maxAir;
        this.fire = 0;
        this.crouched = false;
        this.fallY = 0;
        this.fallStart = 0;
        updateMetadata();
        this.dead = true;
        if (player != null && level != null) {
            Packets.MoveEntityPacketPosRot pk = new Packets.MoveEntityPacketPosRot();
            pk.eid = eid;
            pk.x = -256;
            pk.y = 128;
            pk.z = -256;
            pk.yaw = 0;
            pk.pitch = 0;
            for (Player p : level.getPlayers()) {
                p.dataPacket(pk);
            }
            player.setBlocked(true);
            Map<String, Object> deathData = new LinkedHashMap<>();
            deathData.put("player", player);
            deathData.put("cause", cause);
            if (server != null) {
                server.dhandle("player.death", deathData);
            }
        } else if (level != null) {
            Packets.EntityEventPacket pk = new Packets.EntityEventPacket();
            pk.eid = eid;
            pk.event = EVENT_DEAD;
            for (Player p : level.getPlayers()) {
                p.dataPacket(pk);
            }
        }
        if (player == null) {
            if (this instanceof io.nostalgiacore.entity.object.Painting
                    || this instanceof io.nostalgiacore.entity.object.Minecart) {
                close();
            } else if (server != null) {
                server.schedule(40, this::close, false);
            }
        }
    }

    public int getAttackDamage() {
        return 0;
    }

    public void setSpeed(double s) {
        this.speed = s;
    }

    public void knockBack(double d, double d1) {
        if (closed || dead) {
            return;
        }
        double f = Math.sqrt(d * d + d1 * d1);
        double f1 = 0.4;
        this.speedX /= 2;
        this.speedY /= 2;
        this.speedZ /= 2;
        this.speedX -= (d / f) * f1;
        this.speedY += 0.4;
        this.speedZ -= (d1 / f) * f1;
        if (this.speedY > 0.4) {
            this.speedY = 0.4;
        }
    }

    public int getHealth() {
        return health;
    }

    @Override
    public String toString() {
        return "Entity(x=" + x + ",y=" + y + ",z=" + z + ",level="
                + (level == null ? "null" : level.getName()) + ",class=" + classType + ",type=" + type + ")";
    }
}
