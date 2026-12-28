package org.cloudburstmc.server.registry;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.blockentity.*;
import org.cloudburstmc.api.registry.BlockEntityRegistry;
import org.cloudburstmc.api.registry.RegistryException;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.blockentity.*;
import org.cloudburstmc.server.level.chunk.LevelChunk;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;

import static com.google.common.base.Preconditions.*;

/**
 * Singleton registry that maps {@link BlockEntityType} tokens to their
 * {@link BlockEntityFactory} implementations. Supports registration of custom factories by plugins
 * and is used to create block entity instances by type or from persisted NBT data.
 */
public final class CloudBlockEntityRegistry implements BlockEntityRegistry {
    private static final CloudBlockEntityRegistry INSTANCE = new CloudBlockEntityRegistry();
    private static final RegistryServiceProvider<BlockEntityFactory<?>> UNKNOWN_PROVIDER = new RegistryServiceProvider<>(new RegistryProvider<>(UnknownBlockEntity::new, null, 1000));

    private final Map<BlockEntityType<?>, RegistryServiceProvider<BlockEntityFactory<?>>> providers = new IdentityHashMap<>();
    private final Map<BlockEntityType<?>, BiFunction<BlockEntityType<?>, NbtMap, BlockEntityState>> stateFactories = new IdentityHashMap<>();
    private final BiMap<BlockEntityType<?>, String> persistentMap = HashBiMap.create();
    private final Map<BlockEntityType<?>, Set<BlockType>> validBlocks = new IdentityHashMap<>();
    private final Map<BlockType, BlockEntityType<?>> createdByBlock = new IdentityHashMap<>();
    private final Map<String, BlockEntityType<?>> unknownTypes = new java.util.HashMap<>();
    private final Map<BlockEntityType<?>, String> unknownPersistentIds = new IdentityHashMap<>();
    private final AtomicLong unknownTypeIds = new AtomicLong();

    private volatile boolean closed;

    private CloudBlockEntityRegistry() {
        this.registerVanillaEntities();
    }

    public static CloudBlockEntityRegistry get() {
        return INSTANCE;
    }

    @Override
    public synchronized <T extends BlockEntity> void register(BlockEntityType<T> type,
                                                              BlockEntityFactory<T> factory,
                                                              String persistentId,
                                                              Set<BlockType> validBlocks) throws RegistryException {
        checkClosed();
        checkNotNull(type, "type");
        checkNotNull(factory, "factory");
        checkNotNull(persistentId, "persistentId");
        checkNotNull(validBlocks, "validBlocks");
        checkArgument(!type.getId().getNamespace().equals("minecraft"),
                "Custom block entity types must use a non-minecraft namespace: %s", type.getId());
        checkArgument(!persistentId.isBlank(), "persistentId cannot be blank");
        checkArgument(!validBlocks.isEmpty(), "validBlocks cannot be empty");
        checkArgument(!this.providers.containsKey(type), "Block entity type is already registered: %s", type);
        checkArgument(!this.persistentMap.containsValue(persistentId), "Persistent ID is already registered: %s", persistentId);
        for (BlockType block : validBlocks) {
            checkArgument(!this.createdByBlock.containsKey(block), "%s already creates %s", block, this.createdByBlock.get(block));
        }

        this.persistentMap.put(type, persistentId);
        this.providers.put(type, new RegistryServiceProvider<>(new RegistryProvider<>(factory, null, 0)));
        this.validBlocks.put(type, Set.copyOf(validBlocks));
        this.indexCreatedBy(type, validBlocks);
    }

    public String getPersistentId(BlockEntityType<?> type) {
        String persistentId = this.persistentMap.get(type);
        return persistentId != null ? persistentId : this.unknownPersistentIds.get(type);
    }

    @Override
    public Optional<BlockEntityType<?>> get(Identifier id) {
        checkNotNull(id, "id");
        return this.providers.keySet().stream()
                .filter(type -> type.getId().equals(id))
                .findFirst();
    }

    @Override
    public Collection<BlockEntityType<?>> values() {
        return List.copyOf(this.providers.keySet());
    }

    @NonNull
    public synchronized BlockEntityType<?> getBlockEntityType(String persistentId) {
        BlockEntityType<?> registered = this.persistentMap.inverse().get(persistentId);
        if (registered != null) {
            return registered;
        }
        return this.unknownTypes.computeIfAbsent(persistentId, id -> {
            BlockEntityType<UnknownBlockEntity> unknown = BlockEntityType.from(
                    org.cloudburstmc.api.util.Identifier.from("cloudburst", "unknown_block_entity_" + this.unknownTypeIds.getAndIncrement()),
                    UnknownBlockEntity.class);
            this.unknownPersistentIds.put(unknown, id);
            return unknown;
        });
    }

    @Override
    public boolean isValid(BlockEntityType<?> type, BlockState state) {
        Set<BlockType> blocks = this.validBlocks.get(type);
        return blocks != null
                ? blocks.contains(state.getType())
                : type.getBlockEntityClass() == UnknownBlockEntity.class;
    }

    @Override
    public Optional<BlockEntityType<?>> forBlock(BlockType blockType) {
        return Optional.ofNullable(this.createdByBlock.get(blockType));
    }

    @Override
    public Optional<BlockEntityState> createState(BlockState state) {
        return this.forBlock(state.getType()).map(type -> this.newState(type, NbtMap.EMPTY));
    }

    public BlockEntityState newState(BlockEntityType<?> type, NbtMap contents) {
        return this.stateFactories.getOrDefault(type, CloudBlockEntityState::new).apply(type, contents);
    }

    public <T extends BlockEntity> T newEntity(BlockEntityType<T> type, Block block) {
        return newEntity(type, (LevelChunk) block.getChunk(), block.getPosition());
    }

    /**
     * Creates new entity of given type
     *
     * @param type     entity type
     * @param chunk    chunk of block entity
     * @param position position of block entity in world
     * @param <T>      entity class type
     * @return new entity
     */
    public <T extends BlockEntity> T newEntity(BlockEntityType<T> type, LevelChunk chunk, Vector3i position) {
        checkState(closed, "Cannot create entity till registry is closed");
        checkNotNull(type, "type");
        checkNotNull(chunk, "chunk");
        checkNotNull(position, "position");
        BlockEntityFactory<T> factory = getServiceProvider(type).getProvider().getValue();
        return factory.create(type, chunk, position);
    }

    @Override
    public synchronized void close() throws RegistryException {
        if (this.closed) {
            return;
        }

        // Bake registry providers
        this.providers.values().forEach(RegistryServiceProvider::bake);

        this.closed = true;
    }

    /**
     * Returns whether registration is closed. Test fixtures use this to close
     * the shared registry exactly once, regardless of test execution order.
     *
     * @return true if {@link #close()} has completed
     */
    public boolean isClosed() {
        return closed;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private <T extends BlockEntity> RegistryServiceProvider<BlockEntityFactory<T>> getServiceProvider(BlockEntityType<T> type) {
        RegistryServiceProvider<BlockEntityFactory<T>> service = (RegistryServiceProvider) this.providers.get(type);
        if (service == null) {
            if (type.getBlockEntityClass() != UnknownBlockEntity.class) {
                throw new RegistryException(type.getId() + " is not a registered entity");
            }

            service = (RegistryServiceProvider) UNKNOWN_PROVIDER;
        }

        return service;
    }

    private <T extends BlockEntity> void registerVanilla(BlockEntityType<T> type, BlockEntityFactory<? extends T> factory, String persistentId) {
        this.registerVanilla(type, factory, persistentId, CloudBlockEntityState::new);
    }

    private <T extends BlockEntity> void registerVanilla(BlockEntityType<T> type, BlockEntityFactory<? extends T> factory, String persistentId, BiFunction<BlockEntityType<?>, NbtMap, BlockEntityState> stateFactory) {
        checkNotNull(type, "type");
        checkNotNull(factory, "factory");
        checkNotNull(persistentId, "persistentId");

        this.persistentMap.put(type, persistentId);
        this.stateFactories.put(type, stateFactory);
        this.providers.put(type, new RegistryServiceProvider<>(new RegistryProvider<>(factory, null, 1000)));
        this.validBlocks.put(type, VanillaBlockEntityBlocks.get(type));

        if (VanillaBlockEntityBlocks.createdWithBlock(type)) {
            this.indexCreatedBy(type, VanillaBlockEntityBlocks.get(type));
        }
    }

    private void indexCreatedBy(BlockEntityType<?> type, Set<BlockType> blocks) {
        for (BlockType block : blocks) {
            BlockEntityType<?> existing = this.createdByBlock.putIfAbsent(block, type);
            checkArgument(existing == null, "%s already creates %s", block, existing);
        }
    }

    private void checkClosed() {
        checkState(!closed, "Registration is already closed");
    }

    private void registerVanillaEntities() {
        registerVanilla(BlockEntityTypes.BANNER, BannerBlockEntity::new, "Banner");
        registerVanilla(BlockEntityTypes.BARREL, BarrelBlockEntity::new, "Barrel");
        registerVanilla(BlockEntityTypes.BEACON, BeaconBlockEntity::new, "Beacon");
        registerVanilla(BlockEntityTypes.BED, BedBlockEntity::new, "Bed");
        registerVanilla(BlockEntityTypes.BEEHIVE, BeehiveBlockEntity::new, "Beehive", CloudBeehiveState::new);
        registerVanilla(BlockEntityTypes.BELL, BellBlockEntity::new, "Bell");
        registerVanilla(BlockEntityTypes.BLAST_FURNACE, BlastFurnaceBlockEntity::new, "BlastFurnace");
        registerVanilla(BlockEntityTypes.BREWING_STAND, BrewingStandBlockEntity::new, "BrewingStand");
        registerVanilla(BlockEntityTypes.CALIBRATED_SCULK_SENSOR, SculkSensorBlockEntity::new, "CalibratedSculkSensor");
        registerVanilla(BlockEntityTypes.CAMPFIRE, CampfireBlockEntity::new, "Campfire");
        registerVanilla(BlockEntityTypes.CAULDRON, CauldronBlockEntity::new, "Cauldron");
        registerVanilla(BlockEntityTypes.CHEST, ChestBlockEntity::new, "Chest");
        registerVanilla(BlockEntityTypes.CHISELED_BOOKSHELF, ChiseledBookshelfBlockEntity::new, "ChiseledBookshelf");
        registerVanilla(BlockEntityTypes.COMPARATOR, ComparatorBlockEntity::new, "Comparator");
        registerVanilla(BlockEntityTypes.CONDUIT, ConduitBlockEntity::new, "Conduit");
        registerVanilla(BlockEntityTypes.COPPER_GOLEM_STATUE, CopperGolemStatueBlockEntity::new, "CopperGolemStatue");
        registerVanilla(BlockEntityTypes.CRAFTER, CrafterBlockEntity::new, "Crafter");
        registerVanilla(BlockEntityTypes.DAYLIGHT_DETECTOR, DaylightDetectorBlockEntity::new, "DaylightDetector");
        registerVanilla(BlockEntityTypes.DECORATED_POT, DecoratedPotBlockEntity::new, "DecoratedPot");
        registerVanilla(BlockEntityTypes.DISPENSER, DispenserBlockEntity::new, "Dispenser");
        registerVanilla(BlockEntityTypes.DROPPER, DropperBlockEntity::new, "Dropper");
        registerVanilla(BlockEntityTypes.ENCHANTING_TABLE, EnchantingTableBlockEntity::new, "EnchantTable");
        registerVanilla(BlockEntityTypes.END_GATEWAY, EndGatewayBlockEntity::new, "EndGateway");
        registerVanilla(BlockEntityTypes.ENDER_CHEST, EnderChestBlockEntity::new, "EnderChest");
        registerVanilla(BlockEntityTypes.FLOWER_POT, FlowerPotBlockEntity::new, "FlowerPot");
        registerVanilla(BlockEntityTypes.FURNACE, FurnaceBlockEntity::new, "Furnace");
        registerVanilla(BlockEntityTypes.GLOW_ITEM_FRAME, ItemFrameBlockEntity::new, "GlowItemFrame");
        registerVanilla(BlockEntityTypes.HANGING_SIGN, SignBlockEntity::new, "HangingSign");
        registerVanilla(BlockEntityTypes.HOPPER, HopperBlockEntity::new, "Hopper");
        registerVanilla(BlockEntityTypes.ITEM_FRAME, ItemFrameBlockEntity::new, "ItemFrame");
        registerVanilla(BlockEntityTypes.JUKEBOX, JukeboxBlockEntity::new, "Jukebox");
        registerVanilla(BlockEntityTypes.LECTERN, LecternBlockEntity::new, "Lectern");
        registerVanilla(BlockEntityTypes.MOVING_BLOCK, MovingBlockEntity::new, "MovingBlock");
        registerVanilla(BlockEntityTypes.NOTE_BLOCK, NoteBlockEntity::new, "Music");
        registerVanilla(BlockEntityTypes.PISTON, PistonBlockEntity::new, "PistonArm");
        registerVanilla(BlockEntityTypes.SCULK_SENSOR, SculkSensorBlockEntity::new, "SculkSensor");
        registerVanilla(BlockEntityTypes.SHULKER_BOX, ShulkerBoxBlockEntity::new, "ShulkerBox");
        registerVanilla(BlockEntityTypes.SIGN, SignBlockEntity::new, "Sign");
        registerVanilla(BlockEntityTypes.SKULL, SkullBlockEntity::new, "Skull");
        registerVanilla(BlockEntityTypes.SMOKER, SmokerBlockEntity::new, "Smoker");
    }
}
