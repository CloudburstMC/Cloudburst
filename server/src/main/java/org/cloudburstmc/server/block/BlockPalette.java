package org.cloudburstmc.server.block;

import lombok.RequiredArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.block.trait.BlockTrait;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.blockstateupdater.BlockStateUpdaters;
import org.cloudburstmc.nbt.*;
import org.cloudburstmc.server.block.serializer.BlockSerializer;
import org.cloudburstmc.server.block.trait.BlockTraitSerializers;
import org.cloudburstmc.server.block.util.BlockStateHash;
import org.cloudburstmc.server.registry.RegistryUtils;
import org.cloudburstmc.server.registry.VanillaRegistryDiagnostics;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Indexes named block states and builds the network palette when registration closes. States
 * that differ only in server-only traits share the serialization and definition of the state
 * that keeps those traits at their default values.
 */
public class BlockPalette {

    public static final BlockPalette INSTANCE = new BlockPalette(BlockPalette::loadVanillaPalette);

    private static final int FIRST_CUSTOM_BLOCK_ID = 10_000;

    private final Supplier<List<NbtMap>> vanillaPalette;
    private final Map<Identifier, SerializedStates> blocks = new LinkedHashMap<>();
    private final Map<NbtMap, BlockState> statesByTag = new LinkedHashMap<>();
    private final Map<BlockState, SerializedRegistration> serializedByState = new IdentityHashMap<>();
    private final Map<BlockState, BlockState> canonicalStates = new IdentityHashMap<>();
    private final Map<BlockType, Set<Identifier>> identifiersByType = new IdentityHashMap<>();

    private final Map<BlockState, BlockPropertyData.StateData> vanillaProperties = new IdentityHashMap<>();

    private final Map<String, CustomRegistration> customBlocks = new TreeMap<>();
    private @Nullable List<WireState> preparedVanillaStates;
    private volatile @Nullable BlockNetworkPalette network;

    public BlockPalette(Supplier<List<NbtMap>> vanillaPalette) {
        this.vanillaPalette = Objects.requireNonNull(vanillaPalette, "vanillaPalette");
    }

    public void addBlock(BlockType type, BlockSerializer serializer) {
        if (this.preparedVanillaStates != null) {
            throw new IllegalStateException("Vanilla block registration is closed");
        }

        this.publishBlock(type, this.collectStates(type, serializer));
    }

    public void addCustomBlock(CustomBlockDefinition definition) {
        if (this.preparedVanillaStates == null || this.network != null) {
            throw new IllegalStateException("Custom blocks must be registered after vanilla preparation and before freeze");
        }

        BlockType type = definition.type();
        List<SerializedRegistration> registrations = this.collectStates(type, definition.serializer());
        for (SerializedRegistration registration : registrations) {
            if (!registration.identifier().equals(type.getId())) {
                throw new IllegalArgumentException("Custom states must use their registered block identifier: " + type.getId());
            }

            CloudBlockState.require(registration.state());
        }

        String name = type.getId().toString();
        requireClientProperties(definition, registrations);
        List<WireState> slots = new ArrayList<>(registrations.size());
        for (SerializedRegistration registration : registrations) {
            NbtMap states = registration.key().getCompound("states");
            long hash = Integer.toUnsignedLong(BlockStateHash.compute(name, states));
            slots.add(new WireState(registration.key(), registration.state(), hash));
        }

        for (BlockState state : type.getStates()) {
            CloudBlockState.require(state).bindProperties(definition.stateProperties().get(state));
        }

        this.publishBlock(type, registrations);
        this.customBlocks.put(name, new CustomRegistration(definition, List.copyOf(slots)));
    }

    private static void requireClientProperties(CustomBlockDefinition definition, List<SerializedRegistration> registrations) {
        for (NbtMap property : definition.clientProperties().getList("properties", NbtType.COMPOUND)) {
            String name = property.getString("name");
            Set<Object> declared = new HashSet<>((List<?>) property.get("enum"));
            Set<Object> serialized = new HashSet<>();
            registrations.forEach(registration -> serialized.add(registration.key().getCompound("states").get(name)));
            if (!declared.equals(serialized)) {
                throw new IllegalArgumentException("Client property " + name + " does not match the states of " + definition.type().getId());
            }
        }
    }

    public void prepareVanillaStates() {
        if (this.network != null || this.preparedVanillaStates != null) {
            throw new IllegalStateException("Vanilla block states are already prepared");
        }

        List<NbtMap> vanillaPalette = this.vanillaPalette.get();
        List<WireState> slots = new ArrayList<>(vanillaPalette.size());
        Map<BlockState, BlockPropertyData.StateData> propertiesByState = new IdentityHashMap<>();
        List<String> missingProperties = new ArrayList<>();
        Set<BlockType> missingTypes = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<BlockState> runtimeStates = Collections.newSetFromMap(new IdentityHashMap<>());

        for (NbtMap entry : vanillaPalette) {
            String name = entry.getString("name");
            NbtMap key = stateKey(entry);

            BlockState state = this.statesByTag.get(key);
            if (state == null) {
                VanillaRegistryDiagnostics.missingVanillaBlockState(name, key.getCompound("states"));
                continue;
            }

            if (!runtimeStates.add(state)) {
                throw new IllegalStateException("Multiple runtime definitions for block state: " + state);
            }

            long hash = Integer.toUnsignedLong(BlockStateHash.compute(name, key.getCompound("states")));
            BlockPropertyData.StateData properties = BlockPropertyData.get(hash);
            if (properties == null) {
                missingProperties.add(state + " (state hash " + Long.toUnsignedString(hash) + ')');
                missingTypes.add(state.getType());
                continue;
            }

            propertiesByState.put(state, properties);
            slots.add(new WireState(key, state, hash));
        }

        if (!missingProperties.isEmpty()) {
            throw new IllegalStateException(
                    "Block property data is incompatible with the vanilla palette: "
                            + missingProperties.size() + " state(s) across " + missingTypes.size()
                            + " block type(s) are missing. Update the data export. Examples: "
                            + missingProperties.stream().limit(10).collect(Collectors.joining(", "))
            );
        }

        this.canonicalStates.forEach((state, canonical) -> {
            BlockPropertyData.StateData properties = propertiesByState.get(canonical);
            if (properties != null) {
                bindProperties(state, properties);
                this.vanillaProperties.put(state, properties);
            }
        });

        this.preparedVanillaStates = List.copyOf(slots);
    }

    /**
     * Assigns each state its state hash as runtime ID. Clients are told that runtime IDs are hashes, so
     * the order in which a client enumerates a custom block's states does not matter.
     */
    public void freeze() {
        List<WireState> slots = this.preparedVanillaStates;
        if (this.network != null || slots == null) {
            throw new IllegalStateException("Block palette must be prepared and unfrozen");
        }

        List<WireState> combined = new ArrayList<>(slots);
        this.customBlocks.values().forEach(registration -> combined.addAll(registration.slots()));

        List<CloudBlockDefinition> definitions = new ArrayList<>(combined.size());
        Map<Integer, BlockState> runtimeIds = new HashMap<>();
        for (WireState state : combined) {
            int runtimeId = (int) state.hash();
            BlockState previous = runtimeIds.putIfAbsent(runtimeId, state.state());
            if (previous != null) {
                throw new IllegalStateException("Block states share runtime ID " + runtimeId + ": " + previous + " and " + state.state());
            }
            definitions.add(new CloudBlockDefinition(state.state(), state.key(), runtimeId, state.hash()));
        }

        List<org.cloudburstmc.protocol.bedrock.data.BlockPropertyData> declarations = new ArrayList<>(this.customBlocks.size());
        int blockId = FIRST_CUSTOM_BLOCK_ID;
        for (CustomRegistration registration : this.customBlocks.values()) {
            declarations.add(registration.definition().toClientDeclaration(blockId++));
        }
        this.network = new BlockNetworkPalette(definitions, this.canonicalStates, declarations);
        this.customBlocks.clear();
        this.preparedVanillaStates = null;
    }

    public BlockNetworkPalette network() {
        BlockNetworkPalette snapshot = this.network;
        if (snapshot == null) {
            throw new IllegalStateException("Block network palette has not been frozen");
        }
        return snapshot;
    }

    public @Nullable BlockType getType(Identifier id) {
        SerializedStates states = this.blocks.get(id);
        return states == null ? null : states.type;
    }

    public Set<Identifier> getTypeIdentifiers(BlockType type) {
        return this.identifiersByType.getOrDefault(type, Set.of());
    }

    public @Nullable BlockState getState(Identifier id) {
        SerializedStates states = this.blocks.get(id);
        return states == null ? null : states.defaultState;
    }

    public Identifier getIdentifier(BlockState state) {
        return this.requireSerialized(state).identifier();
    }

    public @Nullable BlockState getState(Identifier id, Map<String, Object> properties) {
        SerializedStates states = this.blocks.get(id);
        if (states == null) {
            return null;
        }

        NbtMapBuilder builder = NbtMap.builder();
        builder.putAll(properties);
        return states.states.get(builder.build());
    }

    public NbtMap getDefaultProperties(Identifier id) {
        return this.requireStates(id).defaultProperties;
    }

    public Map<NbtMap, BlockState> getStates(Identifier id) {
        return Collections.unmodifiableMap(this.requireStates(id).states);
    }

    public @Nullable BlockState getBlockState(NbtMap tag) {
        return this.statesByTag.get(stateKey(tag));
    }

    public @Nullable BlockGeometryData getGeometry(BlockState state) {
        BlockPropertyData.StateData properties = this.vanillaProperties.get(state);
        return properties == null ? null : properties.geometry();
    }

    public @Nullable String getTranslationKey(BlockState state) {
        BlockPropertyData.StateData properties = this.vanillaProperties.get(state);
        return properties == null ? null : properties.translationKey();
    }

    public NbtMap getSerialized(BlockState state) {
        return this.requireSerialized(state).tag();
    }

    public NbtMap getStateKey(BlockState state) {
        return this.requireSerialized(state).key();
    }

    public Map<NbtMap, BlockState> getSerializedPalette() {
        return Collections.unmodifiableMap(this.statesByTag);
    }

    /**
     * Returns the state that is serialized and sent in place of the given state.
     *
     * @param state a registered state
     * @return the state with every server-only trait at its default value
     */
    public BlockState getCanonicalState(BlockState state) {
        BlockState canonical = this.canonicalStates.get(state);
        if (canonical == null) {
            throw new IllegalArgumentException("Unregistered block state: " + state);
        }
        return canonical;
    }

    private List<SerializedRegistration> collectStates(BlockType type, BlockSerializer serializer) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(serializer, "serializer");

        if (this.network != null) {
            throw new IllegalStateException("Block palette registration is closed");
        }

        if (this.blocks.containsKey(type.getId()) || this.identifiersByType.containsKey(type)) {
            throw new IllegalArgumentException("Duplicate block type: " + type.getId());
        }

        List<SerializedRegistration> registrations = new ArrayList<>(type.getStates().size());
        Set<NbtMap> serializedStates = new HashSet<>();
        for (BlockState state : type.getStates()) {
            if (canonical(state) != state) {
                continue;
            }

            NbtMap tag = serialize(state, serializer);
            Identifier identifier = Identifier.parse(tag.getString("name"));
            NbtMap key = stateKey(tag);
            SerializedStates existing = this.blocks.get(identifier);

            if (existing != null && existing.type != type) {
                throw new IllegalArgumentException("Block identifier already belongs to another type: " + identifier);
            }

            if (!serializedStates.add(key) || this.statesByTag.containsKey(key)) {
                throw new IllegalArgumentException("Duplicate serialized block state: " + key);
            }

            registrations.add(new SerializedRegistration(identifier, state, tag, key));
        }

        return registrations;
    }

    private void publishBlock(BlockType type, List<SerializedRegistration> registrations) {
        Set<Identifier> identifiers = new LinkedHashSet<>();
        for (SerializedRegistration registration : registrations) {
            Identifier identifier = registration.identifier();
            BlockState state = registration.state();
            NbtMap properties = registration.key().getCompound("states");

            this.blocks.computeIfAbsent(identifier, ignored -> new SerializedStates(type)).add(state, properties);
            this.statesByTag.put(registration.key(), state);
            this.serializedByState.put(state, registration);
            this.canonicalStates.put(state, state);
            identifiers.add(identifier);
        }

        for (BlockState state : type.getStates()) {
            BlockState canonical = canonical(state);
            if (canonical != state) {
                this.serializedByState.put(state, this.serializedByState.get(canonical));
                this.canonicalStates.put(state, canonical);
            }
        }

        this.identifiersByType.put(type, Collections.unmodifiableSet(identifiers));
    }

    private SerializedRegistration requireSerialized(BlockState state) {
        SerializedRegistration registration = this.serializedByState.get(state);
        if (registration == null) {
            throw new IllegalArgumentException("Unregistered block state: " + state);
        }
        return registration;
    }

    private SerializedStates requireStates(Identifier id) {
        SerializedStates states = this.blocks.get(id);
        if (states == null) {
            throw new IllegalArgumentException("Unknown block identifier: " + id);
        }
        return states;
    }

    private static List<NbtMap> loadVanillaPalette() {
        try (InputStream stream = RegistryUtils.getOrAssertResource("data/block_palette.nbt");
             NBTInputStream reader = NbtUtils.createGZIPReader(stream)) {
            NbtMap root = (NbtMap) reader.readTag();
            List<NbtMap> palette = root.getList("blocks", NbtType.COMPOUND);
            if (palette.isEmpty()) {
                throw new IllegalStateException("Vanilla block palette is empty");
            }
            return palette;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read vanilla block palette", exception);
        }
    }

    private static NbtMap serialize(BlockState state, BlockSerializer serializer) {
        NbtMapBuilder builder = NbtMap.builder();
        serializer.serialize(builder, state.getType(), state.getTraits());
        Object serializedName = builder.getOrDefault("name", state.getType().getId().toString());
        if (!(serializedName instanceof String name) || name.isBlank()) {
            throw new IllegalArgumentException("Block serializer produced an invalid name for " + state);
        }

        if (!(builder.get("states") instanceof NbtMap)) {
            throw new IllegalArgumentException("Block serializer must produce a states compound for " + state);
        }

        BlockStateUpdaters.serializeCommon(builder, name);
        return builder.build();
    }

    private static BlockState canonical(BlockState state) {
        BlockState canonical = state;
        BlockState defaults = state.getType().getDefaultState();
        for (BlockTrait<?> trait : state.getTraits().keySet()) {
            if (BlockTraitSerializers.isServerOnly(trait)) {
                canonical = withDefault(canonical, defaults, trait);
            }
        }
        return canonical;
    }

    private static <T extends Comparable<T>> BlockState withDefault(BlockState state, BlockState defaults, BlockTrait<T> trait) {
        return state.withTrait(trait, trait.getValueClass().cast(defaults.getTraits().get(trait)));
    }

    private static NbtMap stateKey(NbtMap tag) {
        return NbtMap.builder()
                .putString("name", tag.getString("name"))
                .putCompound("states", tag.getCompound("states", NbtMap.EMPTY))
                .build();
    }

    private static void bindProperties(BlockState state, BlockPropertyData.StateData properties) {
        BlockGeometryData geometry = properties.geometry();
        CloudBlockState.require(state).bindProperties(new BlockStateProperties(
                geometry.collisionShape(),
                geometry.outlineShape(),
                properties.hardness(),
                properties.explosionResistance(),
                properties.friction(),
                properties.translucency(),
                properties.thickness(),
                properties.burnOdds(),
                properties.flameOdds(),
                properties.lightDampening(),
                properties.lightEmission(),
                properties.solid(),
                properties.requiresCorrectToolForDrops(),
                BlockMapColors.resolve(properties.mapColor(), properties.tintMethod(), state.getType()),
                properties.canContainLiquidSource(),
                properties.liquidReactionOnTouch()
        ));
    }

    @RequiredArgsConstructor
    private static class SerializedStates {

        private final BlockType type;
        private final Map<NbtMap, BlockState> states = new LinkedHashMap<>();
        private BlockState defaultState;
        private NbtMap defaultProperties;

        private void add(BlockState state, NbtMap properties) {
            this.states.put(properties, state);
            if (this.defaultState == null || state == this.type.getDefaultState()) {
                this.defaultState = state;
                this.defaultProperties = properties;
            }
        }
    }

    private record SerializedRegistration(Identifier identifier, BlockState state, NbtMap tag, NbtMap key) {
    }

    private record WireState(NbtMap key, BlockState state, long hash) {
    }

    private record CustomRegistration(CustomBlockDefinition definition, List<WireState> slots) {
    }
}
