package org.cloudburstmc.server.registry;

import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.component.ComponentBuilder;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.api.registry.RegistryException;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.PushReaction;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.server.block.*;
import org.cloudburstmc.server.block.component.*;
import org.cloudburstmc.server.block.serializer.DefaultBlockSerializer;
import org.cloudburstmc.server.block.trait.BlockTraitSerializers;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.inventory.ItemTransfer;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.cloudburstmc.server.registry.component.CloudComponentMap;

import java.util.*;

import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.base.Preconditions.checkState;

/**
 * Owns registered block states, tags and behavior components.
 */
@NoArgsConstructor
public class CloudBlockRegistry extends CloudComponentRegistry<BlockType> implements BlockRegistry {

    private final BlockPalette palette = BlockPalette.INSTANCE;
    private final Map<Identifier, BlockType> typesById = new LinkedHashMap<>(VanillaBlockTypes.create());
    private final Set<BlockType> customTypes = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<BlockType, BlockVariants> variants = new IdentityHashMap<>();
    private volatile List<BlockType> types = List.copyOf(this.typesById.values());
    private volatile List<BlockState> states = List.of();
    private boolean initialized;
    private volatile boolean closed;

    /**
     * Binds vanilla state properties and behaviors to the shared block registry, once per
     * process. Later calls return the bound registry.
     *
     * @return the initialized block registry
     */
    public static CloudBlockRegistry initialize() {
        CloudBlockRegistry blocks = get();
        blocks.initializeVanilla(CloudItemRegistry.get());
        return blocks;
    }

    /**
     * Returns the server's block registry.
     *
     * @return the block registry
     */
    public static CloudBlockRegistry get() {
        BlockRegistry registry = BlockRegistry.get();
        checkState(registry instanceof CloudBlockRegistry, "Block registry is not owned by this server");
        return (CloudBlockRegistry) registry;
    }

    public synchronized BlockType registerCustomBlock(BlockDefinition definition) {
        this.requireOpen();
        checkState(this.initialized, "Vanilla block types have not been initialized");
        Identifier id = checkNotNull(definition, "definition").getId();
        if (this.typesById.containsKey(id)) {
            throw new RegistryException("Block type is already registered: " + id);
        }

        CloudComponentMap components = new CloudComponentMap(this);
        definition.getBehavior().accept(components);
        if (!components.isSet(BlockComponents.RESOLVE_PLACEMENT_STATE)) {
            components.set(BlockComponents.RESOLVE_PLACEMENT_STATE, PlacementTraitHandler.INSTANCE);
        }

        CustomBlockDefinition compiled = CustomBlockCompiler.compile(definition, components.isSet(BlockComponents.USE));
        CloudBlockType type = CloudBlockType.require(compiled.type());

        CloudItemRegistry items = CloudItemRegistry.get();
        Optional<BlockItemDefinition> item = definition.getItem();
        if (item.isPresent()) {
            items.checkCustomBlockItemRegistration(id);
        }

        this.palette.addCustomBlock(compiled);
        VanillaBlockTags.bindCustom(type, definition.getTags());
        item.ifPresent(itemDefinition -> {
            ItemType itemType = items.registerCustomBlockItem(type);
            itemDefinition.getCreativeCategory().ifPresent(category -> items.registerCreativeItem(
                    ItemStack.from(itemType), category, itemDefinition.getCreativeGroup()));
        });

        this.putComponents(type, components);
        this.typesById.put(id, type);
        this.customTypes.add(type);
        this.types = List.copyOf(this.typesById.values());
        return type;
    }

    public boolean isCustomBlock(BlockType type) {
        return this.customTypes.contains(type);
    }

    @Override
    public Optional<BlockType> get(Identifier id) {
        return Optional.ofNullable(this.typesById.get(checkNotNull(id, "id")));
    }

    @Override
    public Identifier getId(BlockType type) {
        checkNotNull(type, "type");

        if (this.typesById.get(type.getId()) != type) {
            throw new IllegalArgumentException("Block type is not registered: " + type.getId());
        }

        return type.getId();
    }

    @Override
    public List<BlockType> values() {
        return this.types;
    }

    @Override
    public BlockState getBlock(BlockType type) {
        checkNotNull(type, "type");

        if (this.getComponentMap(type) == null) {
            throw new RegistryException("Block type is not registered: " + type.getId());
        }

        return type.getDefaultState();
    }

    @Override
    public @Nullable BlockState getBlock(ItemStack item) {
        return checkNotNull(item, "item").getBlockState().orElse(null);
    }

    @Override
    public @Nullable BlockState getBlock(Identifier id) {
        return this.palette.getState(checkNotNull(id, "id"));
    }

    @Override
    public List<BlockState> getBlockStates() {
        checkState(this.closed, "Block states are listed once registration closes");
        return this.states;
    }

    @Override
    public LiquidState getEmptyLiquidState() {
        return EmptyLiquidState.INSTANCE;
    }

    @Override
    public BlockTag getTag(BlockTagKey key) {
        return VanillaBlockTags.resolve(checkNotNull(key, "key"));
    }

    @Override
    public VoxelShape getBlockSupportShape(BlockState state) {
        return BlockSupport.getBlockSupportShape(this, checkNotNull(state, "state"));
    }

    @Override
    public boolean isFaceSturdy(BlockState state, Direction face, SupportType supportType) {
        return BlockSupport.isFaceSturdy(
                this,
                checkNotNull(state, "state"),
                checkNotNull(face, "face"),
                checkNotNull(supportType, "supportType")
        );
    }

    @Override
    public synchronized ComponentBuilder configure(BlockType type) {
        this.requireOpen();

        CloudComponentMap components = this.getComponentMap(checkNotNull(type, "type"));
        if (components == null) {
            throw new RegistryException("Block type is not registered: " + type.getId());
        }

        return components;
    }

    /**
     * Registers two types as the off and on variant of one block.
     *
     * @param variants the variants
     */
    public synchronized void registerVariants(BlockVariants variants) {
        this.requireOpen();
        checkNotNull(variants, "variants");
        for (BlockType type : List.of(variants.off(), variants.on())) {
            if (this.getComponentMap(type) == null) {
                throw new RegistryException("Block type is not registered: " + type.getId());
            }

            if (this.variants.containsKey(type)) {
                throw new RegistryException("Block type already has variants: " + type.getId());
            }
        }

        this.variants.put(variants.off(), variants);
        this.variants.put(variants.on(), variants);
    }

    /**
     * Returns the variants a type belongs to.
     *
     * @param type a block type
     * @return the variants, or null if the type has none
     */
    public @Nullable BlockVariants getVariants(BlockType type) {
        return this.variants.get(type);
    }

    /**
     * Returns the variants a type belongs to.
     *
     * @param type a block type with variants
     * @return the variants
     * @throws RegistryException if the type has no variants
     */
    public BlockVariants requireVariants(BlockType type) {
        BlockVariants variants = this.variants.get(type);
        if (variants == null) {
            throw new RegistryException("Block type has no variants: " + type.getId());
        }

        return variants;
    }

    /**
     * Returns the type that represents every variant of a block.
     *
     * @param type a block type
     * @return the off variant if the type has variants, otherwise the type itself
     */
    public BlockType baseType(BlockType type) {
        BlockVariants variants = this.variants.get(type);
        return variants == null ? type : variants.off();
    }

    /**
     * Checks whether two types are the same block, either equal or variants of one block.
     *
     * @param first  a block type
     * @param second another block type
     * @return whether both types are one block
     */
    public boolean sameBlock(BlockType first, BlockType second) {
        return first == second || this.baseType(first) == this.baseType(second);
    }

    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }

        checkState(this.initialized, "Block registry has not been initialized");
        this.states = this.collectRegisteredStates();
        requireProperties(this.states);
        this.palette.freeze();
        this.freezeComponentMaps();
        for (BlockState state : this.states) {
            CloudBlockType type = (CloudBlockType) state.getType();
            type.setRandomlyTicking(this.requireComponent(type, BlockComponents.CAN_RANDOM_TICK));
        }
        this.closed = true;
    }

    /**
     * Returns whether blocks of a type tick randomly. Once registration closes the component can no longer change,
     * so the flag cached on the type is read instead.
     */
    public boolean isRandomlyTicking(BlockType type) {
        if (this.closed) {
            return ((CloudBlockType) type).isRandomlyTicking();
        }
        return this.requireComponent(type, BlockComponents.CAN_RANDOM_TICK);
    }

    private synchronized void initializeVanilla(CloudItemRegistry itemRegistry) {
        checkNotNull(itemRegistry, "itemRegistry");
        if (this.initialized) {
            return;
        }

        BlockTraitSerializers.init();
        this.registerDefaultComponents();
        this.types.forEach(this::registerVanilla);

        this.palette.prepareVanillaStates();
        this.types.forEach(this::configureModelOffsetShapes);

        VanillaBlockItems.register(itemRegistry);
        VanillaBlockBehaviors.configure(this);
        VanillaBlockTags.freeze();
        this.initialized = true;
    }

    private List<BlockState> collectRegisteredStates() {
        Map<BlockState, List<BlockState>> byCanonical = new LinkedHashMap<>();
        for (BlockState canonical : this.palette.getSerializedPalette().values()) {
            byCanonical.putIfAbsent(canonical, new ArrayList<>());
        }

        Set<BlockType> collected = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockState canonical : byCanonical.keySet()) {
            if (!collected.add(canonical.getType())) {
                continue;
            }

            for (BlockState state : canonical.getType().getStates()) {
                List<BlockState> aliases = byCanonical.get(this.palette.getCanonicalState(state));
                if (aliases != null) {
                    aliases.add(state);
                }
            }
        }

        List<BlockState> registered = new ArrayList<>();
        byCanonical.values().forEach(registered::addAll);
        return List.copyOf(registered);
    }

    /**
     * Fails when a registered state has no physical properties. Every state can sit in a chunk, where light,
     * collision and saving read them, so a trait wider than the block's real values must not register its extra
     * states.
     */
    private static void requireProperties(List<BlockState> states) {
        List<String> missing = new ArrayList<>();
        for (BlockState state : states) {
            if (!CloudBlockState.require(state).hasProperties()) {
                missing.add(state.toString());
            }
        }

        checkState(missing.isEmpty(), "%s block state(s) have no properties, so a trait allows values the block does "
                + "not have. Examples: %s", missing.size(), missing.subList(0, Math.min(10, missing.size())));
    }

    private void registerDefaultComponents() {
        this.registerComponent(BlockComponents.AFTER_BREAK, (block, context) -> {});
        this.registerComponent(BlockComponents.ATTACK, DefaultBlockHandlers.ATTACK);
        this.registerComponent(BlockComponents.BED_PROPERTIES, VanillaBedProperties.REUSABLE);
        this.registerComponent(BlockComponents.BOUNCE_RESTITUTION, 0f);
        this.registerComponent(BlockComponents.BREAKS_ON_LANDING, false);
        this.registerComponent(BlockComponents.BUCKET_PICKUP, (block, player) -> ItemStack.EMPTY);
        this.registerComponent(BlockComponents.BUTTON_PRESS_DURATION_TICKS, ButtonBlockHandlers.WOODEN_PRESS_TICKS);
        this.registerComponent(BlockComponents.CAN_BE_PLACED, block -> block.isSupported(block.getLevel(), block.getPosition()));
        this.registerComponent(BlockComponents.CAN_BE_REPLACED, (block, replacement, context) -> block.getState().isReplaceable() && block.getState().getType() != replacement.getType());
        this.registerComponent(BlockComponents.CAN_BE_REPLACED_BY_FALLING_BLOCK, BlockState::isReplaceable);
        this.registerComponent(BlockComponents.CAN_BE_USED_IN_COMMANDS, DefaultBlockHandlers.CAN_BE_USED_IN_COMMANDS);
        this.registerComponent(BlockComponents.CAN_OPEN_BY_WIND_CHARGE, false);
        this.registerComponent(BlockComponents.CAN_RANDOM_TICK, false);
        this.registerComponent(BlockComponents.CAN_SLIDE, (block) -> false);
        this.registerComponent(BlockComponents.CAN_SPAWN_ON, DefaultBlockHandlers.CAN_SPAWN_ON);
        this.registerComponent(BlockComponents.CAN_SURVIVE, (block) -> true);
        this.registerComponent(BlockComponents.CHECK_ALIVE, (block) -> {});
        this.registerComponent(BlockComponents.CONDUCTS_REDSTONE, BlockSupport::isCollisionShapeFullBlock);
        this.registerComponent(BlockComponents.CONNECTS_TO_REDSTONE_WIRE, (block, direction) ->
                direction != null && block.requireComponent(BlockComponents.IS_SIGNAL_SOURCE).execute(block.getState()));
        this.registerComponent(BlockComponents.CROP_GROWTH);
        this.registerComponent(BlockComponents.FALL_DISTANCE_REDUCTION, 0f);
        this.registerComponent(BlockComponents.FERTILIZE, (block, player, random) -> FertilizationResult.none());
        this.registerComponent(BlockComponents.GET_BLOCK_ENTITY, (block) -> Optional.empty());
        this.registerComponent(BlockComponents.GET_BLOCK_SUPPORT_SHAPE, new CollisionSupportShapeHandler(this));
        this.registerComponent(BlockComponents.GET_COLLISION_SHAPE, new GetCollisionShapeHandler());
        this.registerComponent(BlockComponents.GET_COLOR, (block) -> null);
        this.registerComponent(BlockComponents.GET_ANALOG_OUTPUT_SIGNAL, (block, direction) -> 0);
        this.registerComponent(BlockComponents.GET_DESCRIPTION_ID, (state) -> state.getType().getId().toString());
        this.registerComponent(BlockComponents.GET_CONTROL_INPUT_SIGNAL, (block, direction) ->
                block.requireComponent(BlockComponents.IS_SIGNAL_SOURCE).execute(block.getState())
                        ? block.requireComponent(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL).execute(block, direction) : 0);
        this.registerComponent(BlockComponents.GET_DIRECT_REDSTONE_SIGNAL, (block, face) -> 0);
        this.registerComponent(BlockComponents.GET_ENTITY_INSIDE_COLLISION_SHAPE, DefaultBlockHandlers.GET_ENTITY_INSIDE_COLLISION_SHAPE);
        this.registerComponent(BlockComponents.GET_EXPERIENCE, DefaultBlockHandlers.GET_EXPERIENCE);
        this.registerComponent(BlockComponents.GET_EXPLOSION_LOOT, DefaultBlockHandlers.GET_EXPLOSION_LOOT);
        this.registerComponent(BlockComponents.EXPLOSION_LOOT_DECAYS, block -> true);
        this.registerComponent(BlockComponents.GET_FALLING_DAMAGE_SOURCE, entity -> DamageSource.of(DamageTypes.FALLING_BLOCK, entity));
        this.registerComponent(BlockComponents.GET_FALLING_BREAK_DROP, FallingBlockHandlers.BLOCK_ITEM_DROP);
        this.registerComponent(BlockComponents.GET_GRAVITY, (block) -> 0.02f);
        this.registerComponent(BlockComponents.GET_IGNITED_STATE, block -> null);
        this.registerComponent(BlockComponents.GET_LIGHT_OCCLUSION_SHAPE, state -> CloudVoxelShapes.empty());
        this.registerComponent(BlockComponents.GET_LOOT, DefaultBlockHandlers.GET_LOOT);
        this.registerComponent(BlockComponents.GET_CREATIVE_LOOT, DefaultBlockHandlers.NO_LOOT);
        this.registerComponent(BlockComponents.GET_MAP_COLOR, (block) -> block.getState().getMapColor());
        this.registerComponent(BlockComponents.GET_OUTLINE_SHAPE, new GetOutlineShapeHandler());
        this.registerComponent(BlockComponents.GET_PICK_BLOCK, DefaultBlockHandlers.GET_PICK_BLOCK);
        this.registerComponent(BlockComponents.GET_REDSTONE_SIGNAL, (block, face) -> 0);
        this.registerComponent(BlockComponents.HAS_ANALOG_OUTPUT_SIGNAL, state -> false);
        this.registerComponent(BlockComponents.NOTE_BLOCK_INSTRUMENT, NoteBlockInstrument.HARP);
        this.registerComponent(BlockComponents.PISTON_PUSH_REACTION, PushReaction.PUSH_PULL);
        this.registerComponent(BlockComponents.INFESTATION_HOST);
        this.registerComponent(BlockComponents.INFESTED_VARIANT);
        this.registerComponent(SculkSensorHandlers.COMPONENT);
        this.registerComponent(ItemTransfer.CONTAINER);
        this.registerComponent(BlockComponents.IS_BREAKABLE, (block, item) -> true);
        this.registerComponent(BlockComponents.IS_FREE_TO_FALL, (block) -> false);
        this.registerComponent(BlockComponents.IS_DIODE, false);
        this.registerComponent(BlockComponents.IS_SIGNAL_SOURCE, state -> false);
        this.registerComponent(BlockComponents.IS_SOLID_SUPPORT, BlockState::isSolid);
        this.registerComponent(BlockComponents.MAY_PICK, (block) -> true);
        this.registerComponent(BlockComponents.MAY_PLACE_ON, (block) -> true);
        this.registerComponent(BlockComponents.ON_ADDED, DefaultBlockHandlers.ON_ADDED);
        this.registerComponent(BlockComponents.ON_BLOCK_EVENT, (block, event, data) -> false);
        this.registerComponent(BlockComponents.ON_BOUNCE, (_, _, _) -> {});
        this.registerComponent(BlockComponents.ON_DESTROY, DefaultBlockHandlers.ON_DESTROY);
        this.registerComponent(BlockComponents.ON_ENTITY_COLLIDE, (block, entity) -> {});
        this.registerComponent(BlockComponents.ON_ENTITY_INSIDE, DefaultBlockHandlers.ON_ENTITY_INSIDE);
        this.registerComponent(BlockComponents.ON_EXPLOSION_HIT, DefaultBlockHandlers.ON_EXPLOSION_HIT);
        this.registerComponent(BlockComponents.ON_FALL_ON, DefaultBlockHandlers.ON_FALL_ON);
        this.registerComponent(BlockComponents.ON_FALLING_LAND, (entity, target, fallDistance) -> {});
        this.registerComponent(BlockComponents.ON_LIGHTNING_HIT, DefaultBlockHandlers.ON_LIGHTNING_HIT);
        this.registerComponent(BlockComponents.ON_LIQUID_CHANGED, (block, previousLiquid) -> {});
        this.registerComponent(BlockComponents.ON_LIQUID_TICK, block -> {});
        this.registerComponent(BlockComponents.ON_NEIGHBOUR_CHANGED, (block, _, _) -> {});
        this.registerComponent(BlockComponents.ON_PLACE, new DefaultBlockPlaceHandler());
        this.registerComponent(BlockComponents.ON_PROJECTILE_HIT, DefaultBlockHandlers.ON_PROJECTILE_HIT);
        this.registerComponent(BlockComponents.ON_RANDOM_TICK, (block, randomGenerator) -> {});
        this.registerComponent(BlockComponents.ON_REMOVE, DefaultBlockHandlers.ON_REMOVE);
        this.registerComponent(BlockComponents.ON_STAND_ON, DefaultBlockHandlers.ON_STAND_ON);
        this.registerComponent(BlockComponents.ON_START_MINING, (block, entity) -> {});
        this.registerComponent(BlockComponents.ON_STATE_CHANGED, block -> {});
        this.registerComponent(BlockComponents.ON_STEP_OFF, DefaultBlockHandlers.ON_STEP_OFF);
        this.registerComponent(BlockComponents.ON_STEP_ON, DefaultBlockHandlers.ON_STEP_ON);
        this.registerComponent(BlockComponents.ON_TICK, (block, randomGenerator) -> {});
        this.registerComponent(BlockComponents.READS_ANALOG_OUTPUT_SIGNAL, false);
        this.registerComponent(BlockComponents.RESOLVE_FALLING_PLACEMENT, FallingBlockHandlers.RESOLVE_PLACEMENT);
        this.registerComponent(BlockComponents.RESOLVE_PLACEMENT_STATE, DefaultPlacementStateHandler.INSTANCE);
        this.registerComponent(BlockComponents.RESOLVE_PLACEMENT_TARGET, BlockPlacementTargets::defaultTarget);
        this.registerComponent(BlockComponents.SPECTATOR_USE);
        this.registerComponent(BlockComponents.START_FALLING, (block) -> {});
        this.registerComponent(BlockComponents.STEM_FRUIT);
        this.registerComponent(BlockComponents.SUFFOCATING, DefaultBlockHandlers.SUFFOCATING);
        this.registerComponent(BlockComponents.SUPPORTS_REDSTONE_WIRE, false);
        this.registerComponent(BlockComponents.TREE_GROWER);
        this.registerComponent(BlockComponents.UPDATE_INDIRECT_NEIGHBOUR_SHAPES, (block, flags, limit) -> {});
        this.registerComponent(BlockComponents.UPDATE_SHAPE, (block, direction, neighbor) -> block.getState());
        this.registerComponent(BlockComponents.USE, (block, player, direction, clickPosition, item) -> UseResult.PASS);
    }

    private void registerVanilla(BlockType type) {
        VanillaBlockTags.bind(type);
        this.putComponents(type, new CloudComponentMap(this));
        this.palette.addBlock(type, DefaultBlockSerializer.INSTANCE);
    }

    private void configureModelOffsetShapes(BlockType type) {
        ComponentBuilder components = this.configure(type);

        boolean collisionOffset = type.getStates().stream().anyMatch(state -> {
            BlockGeometryData geometry = this.palette.getGeometry(state);
            return geometry != null && geometry.collisionOffset() != null;
        });

        if (collisionOffset) {
            components.set(BlockComponents.GET_COLLISION_SHAPE, new ModelOffsetShapeHandler(this.palette, false));
        }

        boolean outlineOffset = type.getStates().stream().anyMatch(state -> {
            BlockGeometryData geometry = this.palette.getGeometry(state);
            return geometry != null && geometry.outlineOffset() != null;
        });

        if (outlineOffset) {
            components.set(BlockComponents.GET_OUTLINE_SHAPE, new ModelOffsetShapeHandler(this.palette, true));
        }
    }

    private void requireOpen() {
        if (this.closed) {
            throw new RegistryException("Block registration is closed");
        }
    }
}
