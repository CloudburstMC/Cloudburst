package org.cloudburstmc.server.entity.vehicle;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.damage.DamageTypeTags;
import org.cloudburstmc.api.entity.vehicle.Minecart;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.vehicle.VehicleMoveEvent;
import org.cloudburstmc.api.event.vehicle.VehicleUpdateEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.MovementType;
import org.cloudburstmc.api.util.data.MinecartType;
import org.cloudburstmc.api.util.data.RailDirection;
import org.cloudburstmc.math.GenericMath;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.BlockStateCodec;
import org.cloudburstmc.server.block.CloudBlockDefinition;
import org.cloudburstmc.server.block.util.RailConnector;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.EntityInsideBlockScanner;
import org.cloudburstmc.server.entity.EntityMovementSegment;
import org.cloudburstmc.server.entity.data.CloudAbstractMinecartData;
import org.cloudburstmc.server.entity.passive.EntityIronGolem;
import org.cloudburstmc.server.event.entity.CloudEntityDamageEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes.*;

public abstract class EntityAbstractMinecart extends EntityVehicle implements Minecart {

    private static final int DEFAULT_DISPLAY_OFFSET = 6;
    private static final double RIDER_START_IMPULSE = 0.001;
    private static final double RIDER_START_SPEED_SQUARED = 0.01;
    private static final double GRAVITY = 0.04;
    private static final double GRAVITY_IN_WATER = 0.005;
    private static final double SLOPE_SLIDE_SPEED = 0.0078125;
    private static final double MAX_SPEED = 0.4;
    private static final double MAX_SPEED_IN_WATER = 0.2;
    private static final double RAIL_HEIGHT = 0.0625;
    private static final double POWERED_RAIL_BOOST = 0.06;
    private static final double POWERED_RAIL_START_SPEED = 0.02;
    private static final double MIN_PUSH_DISTANCE_SQUARED = 1.0E-4F;

    private boolean wasOnRail = false;
    private boolean flipped = false;
    private Vector2f riderInput = Vector2f.ZERO;

    private final CloudAbstractMinecartData persistenceState;

    public EntityAbstractMinecart(EntityType<?> type, Location location) {
        this(type, location, new CloudAbstractMinecartData());
    }

    protected EntityAbstractMinecart(EntityType<?> type, Location location, CloudAbstractMinecartData state) {
        super(type, location, state);
        this.persistenceState = state;
        this.data.set(CUSTOM_DISPLAY, (byte) 0);
        this.data.set(DISPLAY_OFFSET, DEFAULT_DISPLAY_OFFSET);
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(40);
        this.setHealth(40);

        setHurtTime(0);
        setHurtDirection(1);
    }

    @Override
    protected CloudAbstractMinecartData data() {
        return this.persistenceState;
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        this.setDisplayOffset(tag.containsKey("DisplayOffset")
                ? getInt(tag, "DisplayOffset", DEFAULT_DISPLAY_OFFSET) : DEFAULT_DISPLAY_OFFSET);

        boolean customDisplay = getBoolean(tag, "CustomDisplayTile", false);
        if (tag.containsKey("DisplayBlock") || customDisplay) {
            BlockState displayBlock;
            try {
                displayBlock = BlockStateCodec.read(tag.getCompound("DisplayBlock"));
            } catch (UnsupportedOperationException failure) {
                throw new IllegalArgumentException(failure.getMessage(), failure);
            }

            if (customDisplay) {
                this.setDisplay(true);
                this.setDisplayBlock(displayBlock);
            }
        }
        super.loadCustom(tag);
        if (tag.containsKey("DisplayTile") || tag.containsKey("DisplayData")) {
            throw new UnsupportedOperationException("Numeric minecart display data is no longer supported");
        }
    }

    @Override
    protected void saveCustom(NbtMapBuilder tag) {
        super.saveCustom(tag);
        if (this.getDisplayOffset() != DEFAULT_DISPLAY_OFFSET) {
            tag.putInt("DisplayOffset", this.getDisplayOffset());
        }

        if (this.hasDisplay()) {
            tag.putBoolean("CustomDisplayTile", true);
            tag.putCompound("DisplayBlock", BlockStateCodec.write(this.getDisplayBlock()));
        }
    }

    @Override
    protected Set<String> customKeys() {
        Set<String> keys = new HashSet<>(super.customKeys());
        keys.add("DisplayOffset");
        keys.add("CustomDisplayTile");
        keys.add("DisplayBlock");
        return Set.copyOf(keys);
    }

    public abstract MinecartType getMinecartType();

    @Override
    protected String getDefaultName() {
        return "Minecart";
    }

    @Override
    public float getHeight() {
        return 0.7F;
    }

    @Override
    public float getWidth() {
        return 0.98F;
    }

    @Override
    public float getBaseOffset() {
        return isOnRail() ? 0f : 0.35f;
    }

    @Override
    public float getDrag() {
        return 0.1F;
    }

    @Override
    public int getDisplayOffset() {
        return this.data.require(DISPLAY_OFFSET);
    }

    @Override
    public void setDisplayOffset(int offset) {
        this.data.set(DISPLAY_OFFSET, offset);
    }

    public BlockState getDisplayBlock() {
        CloudBlockDefinition definition = (CloudBlockDefinition) this.data.get(DISPLAY_BLOCK_STATE);
        return definition != null ? definition.getCloudState() : null;
    }

    public void setDisplayBlock(BlockState blockState) {
        CloudBlockDefinition definition = BlockPalette.INSTANCE.network().getDefinition(blockState);
        this.data.set(DISPLAY_BLOCK_STATE, definition);
    }

    public boolean hasDisplay() {
        return this.data.require(CUSTOM_DISPLAY) != 0;
    }

    public void setDisplay(boolean display) {
        this.data.set(CUSTOM_DISPLAY, (byte) (display ? 1 : 0));
    }

    protected boolean isOnRail() {
        int dx = this.position.getFloorX();
        int dy = this.position.getFloorY();
        int dz = this.position.getFloorZ();

        if (RailConnector.isRail(level.getBlockState(dx, dy, dz))) {
            return true;
        }

        return RailConnector.isRail(level.getBlockState(dx, dy - 1, dz));
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        if (this.isClosed()) {
            return false;
        }

        if (!this.isAlive()) {
            ++this.deadTicks;
            if (this.deadTicks >= 10) {
                this.despawnFromAll();
                this.remove(EntityRemoveCause.DEATH);
            }

            return this.deadTicks < 10;
        }

        this.entityBaseTick(elapsedTicks);
        if (this.isClosed() || !this.isAlive()) {
            return false;
        }

        if (getHealth() < 20) {
            setHealth(getHealth() + 1);
        }

        Location from = this.getLocation();
        Vector3f previous = this.position;
        float previousYaw = this.yaw;
        this.motion = this.motion.sub(0, (float) (this.isTouchingWater() ? GRAVITY_IN_WATER : GRAVITY), 0);
        Vector3i railPosition = this.getCurrentBlockPosOrRailBelow();
        BlockState state = this.level.getBlockState(railPosition);
        if (RailConnector.isRail(state)) {
            this.moveAlongTrack(railPosition, state);
            if (state.getType() == BlockTypes.ACTIVATOR_RAIL) {
                this.activate(railPosition.getX(), railPosition.getY(), railPosition.getZ(), state.ensureTrait(BlockTraits.IS_POWERED));
            }
        } else {
            this.comeOffTrack();
        }

        if (this.isClosed()) {
            return false;
        }

        this.applyEffectsFromPosition();
        boolean nowOnRail = isOnRail();
        if (nowOnRail != wasOnRail) {
            // The seat offset differs on and off rail, so push it to all passengers
            // whenever the cart crosses that boundary.
            for (Entity linked : this.getPassengers()) {
                ((CloudEntity) linked).setSeatOffset(this.getMountedOffset(linked));
                updatePassengerPosition(linked);
            }
            wasOnRail = nowOnRail;
        }

        float yaw = previousYaw;
        double diffX = previous.getX() - this.getX();
        double diffZ = previous.getZ() - this.getZ();
        if (diffX * diffX + diffZ * diffZ > 0.001) {
            yaw = (float) (Math.atan2(diffZ, diffX) * 180.0 / Math.PI);
            if (this.flipped) {
                yaw += 180.0F;
            }
        }

        double turn = wrapDegrees(yaw - previousYaw);
        if (turn < -170.0 || turn >= 170.0) {
            yaw += 180.0F;
            this.flipped = !this.flipped;
        }

        setRotation(yaw % 360.0F, 0);
        this.pushAndPickupEntities();

        this.updatePassengers();
        this.updateMovement();
        this.flushEntityData();

        Location to = this.getLocation();

        this.getServer().getEventManager().fire(new VehicleUpdateEvent(this));

        if (!from.equals(to)) {
            this.getServer().getEventManager().fire(new VehicleMoveEvent(this, from, to));
        }

        for (Entity linked : this.getPassengers()) {
            if (!linked.isAlive()) {
                ((CloudEntity) linked).dismount(this, false);
            }
        }

        return true;
    }

    @Override
    protected void checkBlockCollision() {
    }

    @Override
    public void move(MovementType type, float dx, float dy, float dz) {
        super.move(type, dx, dy, dz);
        if (!this.isClosed()) {
            this.applyEffectsFromPosition();
        }
    }

    private void applyEffectsFromPosition() {
        this.drainMovementSegments();
        EntityInsideBlockScanner.scan(this, List.of(new EntityMovementSegment(this.boundingBox, this.boundingBox)));
    }

    private Vector3i getCurrentBlockPosOrRailBelow() {
        int x = GenericMath.floor(this.getX());
        int y = GenericMath.floor(this.getY());
        int z = GenericMath.floor(this.getZ());
        if (RailConnector.isRail(this.level.getBlockState(x, y - 1, z))) {
            y--;
        }

        return Vector3i.from(x, y, z);
    }

    private double getMaxSpeed(boolean inWater) {
        return inWater ? MAX_SPEED_IN_WATER : MAX_SPEED;
    }

    private void moveAlongTrack(Vector3i pos, BlockState state) {
        this.resetFallDistance();
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        double[] oldRailPosition = this.railPosition(x, y, z);
        y = pos.getY();
        boolean powerTrack = false;
        boolean haltTrack = false;
        if (state.getType() == BlockTypes.GOLDEN_RAIL) {
            powerTrack = state.ensureTrait(BlockTraits.IS_POWERED);
            haltTrack = !powerTrack;
        }

        boolean inWater = this.isTouchingWater();
        double slideSpeed = inWater ? SLOPE_SLIDE_SPEED * 0.2 : SLOPE_SLIDE_SPEED;
        double motionX = this.motion.getX();
        double motionY = this.motion.getY();
        double motionZ = this.motion.getZ();
        RailDirection shape = RailConnector.getDirection(state);
        switch (shape) {
            case ASCENDING_EAST -> {
                motionX -= slideSpeed;
                y++;
            }
            case ASCENDING_WEST -> {
                motionX += slideSpeed;
                y++;
            }
            case ASCENDING_NORTH -> {
                motionZ += slideSpeed;
                y++;
            }
            case ASCENDING_SOUTH -> {
                motionZ -= slideSpeed;
                y++;
            }
            default -> {
            }
        }

        int[][] exits = railEndpoints(shape);
        double exitX = exits[1][0] - exits[0][0];
        double exitZ = exits[1][2] - exits[0][2];
        double length = Math.sqrt(exitX * exitX + exitZ * exitZ);
        if (motionX * exitX + motionZ * exitZ < 0.0) {
            exitX = -exitX;
            exitZ = -exitZ;
        }

        double speed = Math.min(2.0, Math.sqrt(motionX * motionX + motionZ * motionZ));
        motionX = speed * exitX / length;
        motionZ = speed * exitZ / length;

        if (this.getFirstPassenger() instanceof Player && motionX * motionX + motionZ * motionZ < RIDER_START_SPEED_SQUARED) {
            Vector3f impulse = this.getRiderStartImpulse();
            if (impulse.lengthSquared() > 0) {
                motionX += impulse.getX();
                motionZ += impulse.getZ();
                haltTrack = false;
            }
        }

        if (haltTrack) {
            if (Math.sqrt(motionX * motionX + motionZ * motionZ) < 0.03) {
                motionX = 0;
                motionY = 0;
                motionZ = 0;
            } else {
                motionX *= 0.5;
                motionY = 0;
                motionZ *= 0.5;
            }
        }

        double x0 = pos.getX() + 0.5 + exits[0][0] * 0.5;
        double z0 = pos.getZ() + 0.5 + exits[0][2] * 0.5;
        double x1 = pos.getX() + 0.5 + exits[1][0] * 0.5;
        double z1 = pos.getZ() + 0.5 + exits[1][2] * 0.5;
        double segmentX = x1 - x0;
        double segmentZ = z1 - z0;
        double progress;
        if (segmentX == 0.0) {
            progress = z - pos.getZ();
        } else if (segmentZ == 0.0) {
            progress = x - pos.getX();
        } else {
            progress = ((x - x0) * segmentX + (z - z0) * segmentZ) * 2.0;
        }

        this.setPosition(Vector3f.from(x0 + segmentX * progress, y, z0 + segmentZ * progress));
        double scale = this.getPassengers().isEmpty() ? 1.0 : 0.75;
        double maxSpeed = this.getMaxSpeed(inWater);
        this.motion = Vector3f.from(motionX, motionY, motionZ);
        this.move(MovementType.SELF, (float) Math.clamp(scale * motionX, -maxSpeed, maxSpeed), 0,
                (float) Math.clamp(scale * motionZ, -maxSpeed, maxSpeed));
        if (this.isClosed()) {
            return;
        }

        int floorX = GenericMath.floor(this.getX());
        int floorZ = GenericMath.floor(this.getZ());
        if (exits[0][1] != 0 && floorX - pos.getX() == exits[0][0] && floorZ - pos.getZ() == exits[0][2]) {
            this.setPosition(this.position.add(0, exits[0][1], 0));
        } else if (exits[1][1] != 0 && floorX - pos.getX() == exits[1][0] && floorZ - pos.getZ() == exits[1][2]) {
            this.setPosition(this.position.add(0, exits[1][1], 0));
        }

        double slowdown = this.getPassengers().isEmpty() ? 0.96 : 0.997;
        motionX = this.motion.getX() * slowdown;
        motionY = 0;
        motionZ = this.motion.getZ() * slowdown;
        if (inWater) {
            motionX *= 0.95F;
            motionZ *= 0.95F;
        }

        double[] newRailPosition = this.railPosition(this.getX(), this.getY(), this.getZ());
        if (newRailPosition != null && oldRailPosition != null) {
            double hillSpeed = (oldRailPosition[1] - newRailPosition[1]) * 0.05;
            double horizontal = Math.sqrt(motionX * motionX + motionZ * motionZ);
            if (horizontal > 0.0) {
                motionX *= (horizontal + hillSpeed) / horizontal;
                motionZ *= (horizontal + hillSpeed) / horizontal;
            }

            this.setPosition(Vector3f.from(this.getX(), newRailPosition[1], this.getZ()));
        }

        int newX = GenericMath.floor(this.getX());
        int newZ = GenericMath.floor(this.getZ());
        if (newX != pos.getX() || newZ != pos.getZ()) {
            double horizontal = Math.sqrt(motionX * motionX + motionZ * motionZ);
            motionX = horizontal * (newX - pos.getX());
            motionZ = horizontal * (newZ - pos.getZ());
        }

        if (powerTrack) {
            double horizontal = Math.sqrt(motionX * motionX + motionZ * motionZ);
            if (horizontal > 0.01) {
                motionX += motionX / horizontal * POWERED_RAIL_BOOST;
                motionZ += motionZ / horizontal * POWERED_RAIL_BOOST;
            } else if (shape == RailDirection.EAST_WEST) {
                if (this.isRedstoneConductor(pos.getX() - 1, pos.getY(), pos.getZ())) {
                    motionX = POWERED_RAIL_START_SPEED;
                } else if (this.isRedstoneConductor(pos.getX() + 1, pos.getY(), pos.getZ())) {
                    motionX = -POWERED_RAIL_START_SPEED;
                }
            } else if (shape == RailDirection.NORTH_SOUTH) {
                if (this.isRedstoneConductor(pos.getX(), pos.getY(), pos.getZ() - 1)) {
                    motionZ = POWERED_RAIL_START_SPEED;
                } else if (this.isRedstoneConductor(pos.getX(), pos.getY(), pos.getZ() + 1)) {
                    motionZ = -POWERED_RAIL_START_SPEED;
                }
            }
        }

        this.motion = Vector3f.from(motionX, motionY, motionZ);
    }

    private boolean isRedstoneConductor(int x, int y, int z) {
        return this.level.isRedstoneConductor(this.level.getBlock(x, y, z));
    }

    private void comeOffTrack() {
        double maxSpeed = this.getMaxSpeed(this.isTouchingWater());
        this.motion = Vector3f.from(
                Math.clamp(this.motion.getX(), -maxSpeed, maxSpeed),
                this.motion.getY(),
                Math.clamp(this.motion.getZ(), -maxSpeed, maxSpeed)
        );
        if (this.isOnGround()) {
            this.motion = this.motion.mul(0.5f);
        }

        this.move(MovementType.SELF, this.motion);
        if (!this.isOnGround()) {
            this.motion = this.motion.mul(0.95f);
        }
    }

    private static int[][] railEndpoints(RailDirection direction) {
        return switch (direction) {
            case NORTH_SOUTH -> new int[][]{{0, 0, -1}, {0, 0, 1}};
            case EAST_WEST -> new int[][]{{-1, 0, 0}, {1, 0, 0}};
            case ASCENDING_EAST -> new int[][]{{-1, -1, 0}, {1, 0, 0}};
            case ASCENDING_WEST -> new int[][]{{-1, 0, 0}, {1, -1, 0}};
            case ASCENDING_NORTH -> new int[][]{{0, 0, -1}, {0, -1, 1}};
            case ASCENDING_SOUTH -> new int[][]{{0, -1, -1}, {0, 0, 1}};
            case SOUTH_EAST -> new int[][]{{0, 0, 1}, {1, 0, 0}};
            case SOUTH_WEST -> new int[][]{{0, 0, 1}, {-1, 0, 0}};
            case NORTH_WEST -> new int[][]{{0, 0, -1}, {-1, 0, 0}};
            case NORTH_EAST -> new int[][]{{0, 0, -1}, {1, 0, 0}};
        };
    }

    private double @Nullable [] railPosition(double x, double y, double z) {
        int railX = GenericMath.floor(x);
        int railY = GenericMath.floor(y);
        int railZ = GenericMath.floor(z);
        if (RailConnector.isRail(this.level.getBlockState(railX, railY - 1, railZ))) {
            --railY;
        }

        BlockState railState = this.level.getBlockState(railX, railY, railZ);
        if (!RailConnector.isRail(railState)) {
            return null;
        }

        int[][] exits = railEndpoints(RailConnector.getDirection(railState));
        double startX = railX + 0.5 + exits[0][0] * 0.5;
        double startY = railY + RAIL_HEIGHT + exits[0][1] * 0.5;
        double startZ = railZ + 0.5 + exits[0][2] * 0.5;
        double endX = railX + 0.5 + exits[1][0] * 0.5;
        double endY = railY + RAIL_HEIGHT + exits[1][1] * 0.5;
        double endZ = railZ + 0.5 + exits[1][2] * 0.5;
        double deltaX = endX - startX;
        double deltaY = (endY - startY) * 2.0;
        double deltaZ = endZ - startZ;
        double progress;
        if (deltaX == 0.0) {
            progress = z - railZ;
        } else if (deltaZ == 0.0) {
            progress = x - railX;
        } else {
            progress = ((x - startX) * deltaX + (z - startZ) * deltaZ) * 2.0;
        }

        double railHeight = startY + deltaY * progress;
        if (deltaY < 0.0) {
            railHeight++;
        } else if (deltaY > 0.0) {
            railHeight += 0.5;
        }

        return new double[]{startX + deltaX * progress, railHeight, startZ + deltaZ * progress};
    }

    private void pushAndPickupEntities() {
        BoundingBox hitbox = this.boundingBox.inflate(0.2f, 0, 0.2f);
        if (this.isRideable() && this.motion.getX() * this.motion.getX() + this.motion.getZ() * this.motion.getZ() >= 0.01) {
            for (Entity entity : this.level.getNearbyEntities(this, hitbox)) {
                if (!(entity instanceof CloudEntity other) || !other.isPushable()) {
                    continue;
                }

                if (!(entity instanceof Player)
                        && !(entity instanceof EntityIronGolem)
                        && !(entity instanceof EntityAbstractMinecart)
                        && this.getPassengers().isEmpty()
                        && entity.getVehicle() == null) {
                    other.tryMount(this);
                } else {
                    other.onEntityCollision(this);
                }
            }
        } else {
            for (Entity entity : this.level.getNearbyEntities(this, hitbox)) {
                if (!this.hasPassenger(entity) && entity instanceof EntityAbstractMinecart other && other.isPushable()) {
                    other.onEntityCollision(this);
                }
            }
        }
    }

    private static double wrapDegrees(double degrees) {
        double wrapped = degrees % 360.0;
        if (wrapped >= 180.0) {
            wrapped -= 360.0;
        }

        if (wrapped < -180.0) {
            wrapped += 360.0;
        }

        return wrapped;
    }

    protected void activate(int x, int y, int z, boolean powered) {
    }

    public abstract boolean isRideable();

    public void handleRiderInput(Player driver, Vector2f input) {
        if (!this.isRideable() || this.isClosed() || !driver.isAlive() || !this.isControlling(driver)) {
            return;
        }

        float strafe = input.getX();
        float forward = input.getY();
        this.riderInput = Float.isFinite(strafe) && Float.isFinite(forward)
                ? Vector2f.from(Math.clamp(strafe, -1f, 1f), Math.clamp(forward, -1f, 1f))
                : Vector2f.ZERO;
    }

    private Vector3f getRiderStartImpulse() {
        float strafe = this.riderInput.getX();
        float forward = this.riderInput.getY();
        if ((strafe == 0 && forward == 0) || !(this.getControllingPassenger() instanceof Player driver)) {
            return Vector3f.ZERO;
        }

        double yaw = Math.toRadians(driver.getYaw());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double strength = RIDER_START_IMPULSE / Math.max(1, Math.hypot(strafe, forward));
        return Vector3f.from((strafe * cos - forward * sin) * strength, 0,
                (forward * cos + strafe * sin) * strength);
    }

    @Override
    protected void onDismount(Entity passenger, @Nullable Vector3f preferredPosition, boolean wasControlling) {
        if (wasControlling) {
            this.riderInput = Vector2f.ZERO;
        }
        super.onDismount(passenger, preferredPosition, wasControlling);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.isRideable() && this.getPassengers().isEmpty() && super.canAddPassenger(passenger);
    }

    @Override
    protected Vector3f getPassengerAttachmentPoint(Entity passenger) {
        return Vector3f.from(0f, this.getBaseOffset() + this.getMountedOffset(passenger).getY(), 0f);
    }

    @Override
    public Vector3f getMountedOffset(Entity passenger) {
        return Vector3f.from(0f, 1.02001f, 0f);
    }

    @Override
    public String getInteractionPrompt() {
        return this.isRideable() ? super.getInteractionPrompt() : "";
    }

    @Override
    protected boolean interactDefault(Player player, ItemStack item, Vector3f clickedPos) {
        if (isRideable() && this.getPassengers().isEmpty()) {
            ((CloudEntity) player).tryMount(this);
        }

        return true;
    }

    @Override
    public void onEntityCollision(Entity entity) {
        if (this.noPhysics || entity instanceof CloudEntity other && other.hasNoPhysics() || this.hasPassenger(entity)) {
            return;
        }

        double pushX = entity.getX() - this.getX();
        double pushZ = entity.getZ() - this.getZ();
        double distance = pushX * pushX + pushZ * pushZ;
        if (distance < MIN_PUSH_DISTANCE_SQUARED) {
            return;
        }

        distance = Math.sqrt(distance);
        pushX /= distance;
        pushZ /= distance;
        double strength = Math.min(1.0, 1.0 / distance);
        pushX *= strength * 0.1F * 0.5;
        pushZ *= strength * 0.1F * 0.5;
        if (entity instanceof EntityAbstractMinecart other) {
            this.pushOtherMinecart(other, pushX, pushZ);
        } else {
            this.motion = this.motion.add(-pushX, 0, -pushZ);
            entity.setMotion(entity.getMotion().add((float) (pushX / 4.0), 0, (float) (pushZ / 4.0)));
        }
    }

    private void pushOtherMinecart(EntityAbstractMinecart other, double pushX, double pushZ) {
        double offsetX = other.getX() - this.getX();
        double offsetZ = other.getZ() - this.getZ();
        double offsetLength = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
        if (offsetLength < 1.0E-5) {
            return;
        }

        double radians = this.yaw * (Math.PI / 180.0);
        double alignment = Math.abs((offsetX * Math.cos(radians) + offsetZ * Math.sin(radians)) / offsetLength);
        if (alignment < 0.8F) {
            return;
        }

        Vector3f movement = this.motion;
        Vector3f otherMovement = other.motion;
        boolean furnace = this.getMinecartType() == MinecartType.MINECART_FURNACE;
        boolean otherFurnace = other.getMinecartType() == MinecartType.MINECART_FURNACE;
        if (otherFurnace && !furnace) {
            this.motion = movement.mul(0.2f, 1, 0.2f).add((float) (otherMovement.getX() - pushX), 0, (float) (otherMovement.getZ() - pushZ));
            other.motion = otherMovement.mul(0.95f, 1, 0.95f);
        } else if (!otherFurnace && furnace) {
            other.motion = otherMovement.mul(0.2f, 1, 0.2f).add((float) (movement.getX() + pushX), 0, (float) (movement.getZ() + pushZ));
            this.motion = movement.mul(0.95f, 1, 0.95f);
        } else {
            double averageX = (otherMovement.getX() + movement.getX()) / 2.0;
            double averageZ = (otherMovement.getZ() + movement.getZ()) / 2.0;
            this.motion = movement.mul(0.2f, 1, 0.2f).add((float) (averageX - pushX), 0, (float) (averageZ - pushZ));
            other.motion = otherMovement.mul(0.2f, 1, 0.2f).add((float) (averageX + pushX), 0, (float) (averageZ + pushZ));
        }
    }

    @Override
    protected boolean applyDamage(CloudEntityDamageEvent event) {
        if (this.isInvulnerable() && !event.getDamageType().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }

        event.setDamage((float) Math.min((double) event.getDamage() * 15, Float.MAX_VALUE));
        boolean applied = super.applyDamage(event);
        if (applied && this.isAlive()) {
            this.performHurtAnimation();
        }
        return applied;
    }

    @Override
    public void kill() {
        if (this.isClosed() || !this.isAlive()) {
            return;
        }

        super.kill();

        if (this.getLevel().getGameRules().get(GameRules.DO_ENTITY_DROPS)) {
            this.getLevel().dropItem(this.getPosition(), ItemStack.from(this.getDropItemType()));
            this.dropContents();
        }
    }

    protected void dropContents() {
    }

    protected ItemType getDropItemType() {
        return ItemTypes.MINECART;
    }
}
