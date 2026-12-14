package org.cloudburstmc.server.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.blockentity.Beehive;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.passive.Bee;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.event.entity.EntityEnterBlockEvent;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.entity.EntityTargetReason;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.blockentity.data.CloudBeehiveData;
import org.cloudburstmc.server.blockentity.data.StoredBeeData;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.CloudEntitySnapshot;
import org.cloudburstmc.server.entity.passive.EntityBee;
import org.cloudburstmc.server.nbt.ServerNbt;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

public class BeehiveBlockEntity extends BaseBlockEntity implements Beehive {

    private static final int NECTAR_OCCUPATION_TICKS = 2400;
    private static final int OCCUPATION_TICKS = 600;
    private static final BoundingBox SMOKE_COLUMN = new BoundingBox(0.375f, 0, 0.375f, 0.625f, 1, 0.625f);
    private static final Set<String> TRANSIENT_BEE_DATA = Set.of(
            "Air", "Armor", "ArmorDropChances", "Brain", "CanPickUpLoot", "CannotEnterHiveTicks",
            "Cloudburst.HivePos", "CropsGrownSincePollination", "DeathTime", "FallFlying", "Fire",
            "HandDropChances", "HandItems", "HivePos", "HurtTime", "LeftHanded", "NoGravity", "Offhand",
            "TicksSincePollination", "drop_chances", "equipment", "hive_pos", "sleeping_pos"
    );

    private final CloudBeehiveData persistenceState;
    private boolean busy;

    public BeehiveBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudBeehiveData state = new CloudBeehiveData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    /**
     * Creates occupants for a grown nest without spawning bees during tree planning.
     */
    public static BlockEntitySnapshot generatedSnapshot(RandomGenerator random) {
        CloudBeehiveData data = new CloudBeehiveData();
        int count = 2 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            StoredBeeData bee = new StoredBeeData();
            int elapsed = random.nextInt(599);
            bee.setTicksInHive(elapsed);
            bee.setTicksLeftToStay(OCCUPATION_TICKS - elapsed);
            data.getOccupants().add(bee);
        }
        return new CloudBlockEntitySnapshot(BlockEntityTypes.BEEHIVE, ServerNbt.MAPPER.write(data));
    }

    @Override
    protected CloudBeehiveData data() {
        return this.persistenceState;
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        this.data().setMaximum(Math.max(1, this.data().getMaximum()));
        for (StoredBeeData bee : this.data().getOccupants()) {
            bee.setTicksInHive(Math.max(0, bee.getTicksInHive()));
            bee.setTicksLeftToStay(Math.max(-1, bee.getTicksLeftToStay()));
        }
        this.scheduleUpdate();
    }

    @Override
    public boolean isFull() {
        return this.getEntityCount() >= this.getMaxEntities();
    }

    @Override
    public int getEntityCount() {
        return this.data().getOccupants().size();
    }

    @Override
    public int getMaxEntities() {
        return this.data().getMaximum();
    }

    @Override
    public void setMaxEntities(int maximum) {
        if (maximum < 1) {
            throw new IllegalArgumentException("Hive capacity must be positive");
        }

        this.data().setMaximum(maximum);
        this.setDirty();
    }

    @Override
    public @Nullable Vector3i getFlower() {
        return this.data().getFlower();
    }

    @Override
    public void setFlower(@Nullable Vector3i position) {
        this.data().setFlower(position);
        this.setDirty();
    }

    @Override
    public void addEntity(Bee entity) {
        if (!(entity instanceof EntityBee bee) || entity.getLevel() != this.getLevel()) {
            throw new IllegalArgumentException("Bee must belong to this hive's level");
        }

        if (this.busy || this.isClosed() || !this.isValid() || this.isFull() || !bee.isAlive()) {
            return;
        }

        this.busy = true;
        try {
            EntityEnterBlockEvent event = new EntityEnterBlockEvent(bee, this.getBlock());
            this.server.getEventManager().fire(event);

            if (event.cancellation().isCancelled()) {
                bee.setCannotEnterHiveTicks(400);
                return;
            }

            if (this.isClosed() || !this.isValid() || this.isFull() || !bee.isAlive() || bee.getLevel() != this.getLevel()) {
                return;
            }

            StoredBeeData occupant = new StoredBeeData();
            occupant.setActorIdentifier(bee.getType().getId() + "<>");
            occupant.setEntityData(storedData(CloudEntitySnapshot.capture(bee).copyData()));
            occupant.setTicksLeftToStay(bee.hasNectar() ? NECTAR_OCCUPATION_TICKS : OCCUPATION_TICKS);
            this.data().getOccupants().add(occupant);

            if (bee.getFlower() != null && (this.getFlower() == null || this.getLevel().getRandom().nextBoolean())) {
                this.setFlower(bee.getFlower());
            }

            this.busy = false;
            bee.remove(EntityRemoveCause.ENTER_BLOCK);
            this.getLevel().playSound(this.getPosition(), SoundTypes.BLOCK_BEEHIVE_ENTER);
            this.getLevel().sendGameEvent(bee, GameEvents.BLOCK_CHANGE, this.getPosition());
            this.setDirty();
            this.scheduleUpdate();
        } finally {
            this.busy = false;
        }
    }

    @Override
    public List<Bee> releaseEntities() {
        return this.isClosed() ? List.of() : this.release(this.getBlockState(), BeeReleaseReason.NORMAL, true, null);
    }

    public List<Bee> release(BlockState state, BeeReleaseReason reason, boolean force, @Nullable Player player) {
        if (this.busy || this.isClosed()) {
            return List.of();
        }

        List<Bee> released = new ArrayList<>();
        for (StoredBeeData occupant : List.copyOf(this.data().getOccupants())) {
            EntityBee bee = this.releaseOne(occupant, state, reason, force);
            if (bee != null) {
                released.add(bee);
                if (player != null && bee.getPosition().distanceSquared(player.getPosition()) <= 16) {
                    if (this.isSedated()) {
                        bee.setCannotEnterHiveTicks(400);
                    } else if (!player.isCreative() && !player.isSpectator()) {
                        bee.changeTarget(player, EntityTargetReason.CLOSEST_PLAYER);
                    }
                }
            }
        }

        return List.copyOf(released);
    }

    @Override
    public void clearEntities() {
        this.data().getOccupants().clear();
        this.setDirty();
    }

    @Override
    public boolean isSedated() {
        for (int depth = 1; depth <= 5; depth++) {
            Block block = this.getLevel().getLoadedBlock(this.getPosition().sub(0, depth, 0));
            if (block == null) {
                return false;
            }

            if (litCampfire(block.getState())) {
                return true;
            }

            if (block.getCollisionShape(CollisionContext.empty()).overlaps(SMOKE_COLUMN)) {
                Block below = this.getLevel().getLoadedBlock(block.getPosition().sub(0, 1, 0));
                return below != null && litCampfire(below.getState());
            }
        }

        return false;
    }

    @Override
    public void setChanged() {
        if (!this.isLoading() && !this.isClosed() && this.getLevel() != null && this.isValid() && this.fireNearby()) {
            this.release(this.getBlockState(), BeeReleaseReason.EMERGENCY, false, null);
        }

        super.setChanged();
    }

    @Override
    public boolean onUpdate() {
        if (this.isClosed() || !this.isValid()) {
            return false;
        }

        super.onUpdate();

        if (!this.busy) {
            for (StoredBeeData bee : List.copyOf(this.data().getOccupants())) {
                int remaining = bee.getTicksLeftToStay();
                bee.setTicksLeftToStay(Math.max(-1, remaining - 1));
                bee.setTicksInHive((int) Math.min(Integer.MAX_VALUE, (long) bee.getTicksInHive() + 1));
                if (remaining < 0) {
                    this.releaseOne(bee, this.getBlockState(), nectar(bee) ? BeeReleaseReason.HONEY_DELIVERED : BeeReleaseReason.NORMAL, false);
                }
            }
        }

        if (this.isClosed() || !this.isValid()) {
            return false;
        }

        if (this.getEntityCount() > 0) {
            this.setDirty();
            if (this.getLevel().getRandom().nextDouble() < 0.005) {
                this.getLevel().playSound(this.getPosition(), SoundTypes.BLOCK_BEEHIVE_WORK);
            }

            return true;
        }

        return false;
    }

    private @Nullable EntityBee releaseOne(StoredBeeData occupant, BlockState state, BeeReleaseReason reason, boolean force) {
        if (this.busy || this.isClosed() || !this.data().getOccupants().contains(occupant)) {
            return null;
        }

        if (!force && reason != BeeReleaseReason.EMERGENCY && (this.getLevel().isNightTime() || this.getLevel().isRaining())) {
            return null;
        }

        Direction facing = state.ensureTrait(BlockTraits.DIRECTION);
        Block front = this.getLevel().getLoadedBlock(facing.relative(this.getPosition()));
        if (front == null) {
            return null;
        }

        boolean blocked = !front.getCollisionShape(CollisionContext.empty()).isEmpty();
        if (blocked && reason != BeeReleaseReason.EMERGENCY) {
            return null;
        }

        this.busy = true;
        try {
            EntityType<?> type = storedType(occupant);
            if (type == null || !Bee.class.isAssignableFrom(type.getEntityClass())) {
                return null;
            }

            CloudEntity created = new CloudEntitySnapshot(type, storedData(occupant.getEntityData()))
                    .createEntity(Location.from(this.getPosition(), this.getLevel()));
            if (!(created instanceof EntityBee bee)) {
                created.remove(EntityRemoveCause.DISCARD);
                return null;
            }

            int age = bee.getAge();
            bee.setAge(age < 0 ? (int) Math.min(0L, (long) age + occupant.getTicksInHive()) : Math.max(0, age - occupant.getTicksInHive()));
            bee.setHive(this.getPosition());

            if (this.getFlower() != null && bee.getFlower() == null && this.getLevel().getRandom().nextFloat() < 0.9f) {
                bee.setFlower(this.getFlower());
            }

            double offset = blocked ? 0 : 0.55 + bee.getWidth() / 2;
            bee.setPosition(Vector3f.from(this.getPosition().getX() + 0.5 + offset * facing.getStepX(),
                    this.getPosition().getY() + 0.5 - bee.getHeight() / 2,
                    this.getPosition().getZ() + 0.5 + offset * facing.getStepZ()));

            if (!bee.spawnFromHive(() -> !this.isClosed() && this.data().getOccupants().contains(occupant) && (reason == BeeReleaseReason.EMERGENCY || this.isValid()))) {
                if (!bee.isClosed()) {
                    bee.remove(EntityRemoveCause.DISCARD);
                }
                return null;
            }

            this.data().getOccupants().remove(occupant);
            if (reason == BeeReleaseReason.HONEY_DELIVERED) {
                bee.setNectar(false);
                this.deliverHoney(bee);
            }

            this.getLevel().playSound(this.getPosition(), SoundTypes.BLOCK_BEEHIVE_EXIT);
            this.getLevel().sendGameEvent(bee, GameEvents.BLOCK_CHANGE, this.getPosition());
            this.setDirty();
            return bee;
        } finally {
            this.busy = false;
        }
    }

    private void deliverHoney(EntityBee bee) {
        if (this.isClosed() || !this.isValid()) {
            return;
        }

        Block block = this.getBlock();
        int honey = block.getState().ensureTrait(BlockTraits.HONEY_LEVEL);
        if (honey >= 5) {
            return;
        }

        BlockState replacement = block.getState().withTrait(BlockTraits.HONEY_LEVEL, Math.min(5, honey + (this.getLevel().getRandom().nextInt(100) == 0 ? 2 : 1)));
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(bee, block, replacement);
        this.server.getEventManager().fire(event);

        if (!event.cancellation().isCancelled() && !this.isClosed() && this.getBlockState() == block.getState()) {
            block.set(replacement);
        }
    }

    private boolean fireNearby() {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    Block block = this.getLevel().getLoadedBlock(this.getPosition().add(x, y, z));
                    if (block != null && block.getState().is(BlockTags.FIRE)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static boolean litCampfire(BlockState state) {
        return state.is(BlockTags.CAMPFIRES) && state.getType().getTraits().contains(BlockTraits.IS_EXTINGUISHED) && !state.ensureTrait(BlockTraits.IS_EXTINGUISHED);
    }

    private static boolean nectar(StoredBeeData bee) {
        return bee.getEntityData().getCompound("properties").getBoolean("minecraft:has_nectar");
    }

    private static NbtMap storedData(NbtMap data) {
        NbtMapBuilder stored = data.toBuilder();
        TRANSIENT_BEE_DATA.forEach(stored::remove);
        return stored.build();
    }

    private static @Nullable EntityType<?> storedType(StoredBeeData occupant) {
        String actor = occupant.getActorIdentifier();
        String identifier = actor.endsWith("<>") ? actor.substring(0, actor.length() - 2) : actor;
        try {
            return CloudEntityRegistry.get().get(Identifier.parse(identifier)).orElse(null);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
