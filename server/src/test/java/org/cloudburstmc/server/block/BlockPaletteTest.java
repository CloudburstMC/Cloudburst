package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.block.LiquidReaction;
import org.cloudburstmc.api.block.trait.IntegerBlockTrait;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.block.serializer.BlockSerializer;
import org.cloudburstmc.server.block.util.BlockStateHash;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class BlockPaletteTest {

    private static final IntegerBlockTrait STAGE = IntegerBlockTrait.of("palette_stage", 0, 3, 2);
    private static final Identifier ID = Identifier.parse("cloudburst:palette_test");
    private static final BlockSerializer SERIALIZER = (builder, type, traits) ->
            builder.putCompound("states", NbtMap.builder().putInt("stage", (Integer) traits.get(STAGE)).build());

    @Test
    void identifierLookupUsesTheDeclaredDefaultInsteadOfTheFirstPermutation() {
        BlockPalette palette = new BlockPalette(List::of);
        BlockType type = new CloudBlockType(ID, STAGE);

        palette.addBlock(type, SERIALIZER);

        assertSame(type.getDefaultState(), palette.getState(ID));
        assertSame(type, palette.getType(ID));
        assertEquals(2, palette.getDefaultProperties(ID).getInt("stage"));
        assertSame(type.getDefaultState().withTrait(STAGE, 0), palette.getState(ID, Map.of("stage", 0)));
    }

    @Test
    void stateIdentityIgnoresEnvelopeMetadataButPreservesProperties() {
        BlockPalette palette = new BlockPalette(List::of);
        BlockType type = new CloudBlockType(ID, STAGE);
        palette.addBlock(type, SERIALIZER);
        BlockState state = type.getDefaultState().withTrait(STAGE, 1);
        NbtMap serialized = palette.getSerialized(state);
        NbtMap decorated = serialized.toBuilder()
                .putInt("version", 123)
                .putInt("name_hash", 456)
                .putInt("network_id", 789)
                .putInt("block_id", 12)
                .build();

        assertSame(state, palette.getBlockState(decorated));
        assertSame(ID, palette.getIdentifier(state));
        assertNull(palette.getState(ID, Map.of("stage", 10)));
    }

    @Test
    void namedStatesCanBeSerializedBeforeWireIdsAreAvailable() {
        BlockPalette palette = new BlockPalette(List::of);
        BlockType type = new CloudBlockType(ID, STAGE);
        palette.addBlock(type, SERIALIZER);

        BlockState state = type.getDefaultState();
        NbtMap key = palette.getStateKey(state);
        assertEquals(ID.toString(), key.getString("name"));
        assertEquals(2, key.getCompound("states").getInt("stage"));
        assertEquals(2, key.size());
        assertSame(state, palette.getBlockState(key));
        assertThrows(IllegalStateException.class, palette::network);
    }

    @Test
    void duplicateSerializationDoesNotPublishAPartialRegistration() {
        BlockPalette palette = new BlockPalette(List::of);
        BlockType type = new CloudBlockType(ID, STAGE);
        BlockSerializer duplicate = (builder, blockType, traits) -> builder.putCompound("states", NbtMap.EMPTY);

        assertThrows(IllegalArgumentException.class, () -> palette.addBlock(type, duplicate));

        assertNull(palette.getType(ID));
        assertTrue(palette.getSerializedPalette().isEmpty());
        assertTrue(palette.getTypeIdentifiers(type).isEmpty());
        assertDoesNotThrow(() -> palette.addBlock(type, SERIALIZER));
        assertThrows(IllegalArgumentException.class, () -> palette.addBlock(type, SERIALIZER));
    }

    @Test
    void malformedSerializationDoesNotPublishARegistration() {
        BlockPalette palette = new BlockPalette(List::of);
        BlockType type = new CloudBlockType(ID, STAGE);
        BlockSerializer invalidName = (builder, blockType, traits) -> {
            builder.putInt("name", 1);
            builder.putCompound("states", NbtMap.EMPTY);
        };
        BlockSerializer blankName = (builder, blockType, traits) -> {
            builder.putString("name", " ");
            builder.putCompound("states", NbtMap.EMPTY);
        };
        BlockSerializer invalidProperties = (builder, blockType, traits) -> builder.putString("states", "invalid");
        BlockSerializer missingProperties = (builder, blockType, traits) -> { };

        assertThrows(IllegalArgumentException.class, () -> palette.addBlock(type, invalidName));
        assertThrows(IllegalArgumentException.class, () -> palette.addBlock(type, blankName));
        assertThrows(IllegalArgumentException.class, () -> palette.addBlock(type, invalidProperties));
        assertThrows(IllegalArgumentException.class, () -> palette.addBlock(type, missingProperties));

        assertNull(palette.getType(ID));
        assertTrue(palette.getSerializedPalette().isEmpty());
        assertDoesNotThrow(() -> palette.addBlock(type, SERIALIZER));
    }

    @Test
    void exposedIndexesCannotBeModified() {
        BlockPalette palette = new BlockPalette(List::of);
        BlockType type = new CloudBlockType(ID, STAGE);
        palette.addBlock(type, SERIALIZER);

        assertThrows(UnsupportedOperationException.class, () -> palette.getSerializedPalette().clear());
        assertThrows(UnsupportedOperationException.class, () -> palette.getStates(ID).clear());
        assertThrows(UnsupportedOperationException.class, () -> palette.getTypeIdentifiers(type).clear());
    }

    @Test
    void freezesStatesWithHashRuntimeIds() {
        Identifier airId = Identifier.parse("minecraft:air");
        NbtMap airState = NbtMap.builder().putString("name", airId.toString()).putCompound("states", NbtMap.EMPTY).build();
        BlockPalette palette = new BlockPalette(() -> List.of(airState));
        BlockType air = new CloudBlockType(airId);
        palette.addBlock(air, (builder, _, _) -> builder.putCompound("states", NbtMap.EMPTY));
        palette.prepareVanillaStates();

        BlockType custom = new CloudBlockType(ID, STAGE);
        assertThrows(IllegalArgumentException.class,
                () -> palette.addCustomBlock(customDefinition(custom, List.of(3, 2, 1, 4))));
        assertNull(palette.getType(ID));

        List<Integer> stageOrder = List.of(3, 2, 1, 0);
        CustomBlockDefinition definition = customDefinition(custom, stageOrder);
        palette.addCustomBlock(definition);
        palette.freeze();
        BlockNetworkPalette network = palette.network();

        for (BlockState state : custom.getStates()) {
            CloudBlockDefinition runtime = network.getDefinition(state);
            assertEquals(BlockStateHash.compute(ID.toString(), runtime.getState().getCompound("states")), runtime.getRuntimeId());
            assertSame(state, network.getDefinition(runtime.getRuntimeId()).getCloudState());
        }
        assertEquals(BlockStateHash.compute(airId.toString(), NbtMap.EMPTY),
                network.getDefinition(air.getDefaultState()).getRuntimeId());
        assertNull(network.getDefinition(0));
        assertThrows(IllegalStateException.class, () -> palette.addCustomBlock(definition));
        assertThrows(UnsupportedOperationException.class, () -> network.getRuntimeMap().clear());

        assertEquals(1, network.customBlockProperties().size());
        assertEquals(ID.toString(), network.customBlockProperties().getFirst().getName());
        assertEquals(stageOrder, network.customBlockProperties().getFirst().getProperties()
                .getList("properties", NbtType.COMPOUND).getFirst().getList("enum", NbtType.INT));
    }

    private static CustomBlockDefinition customDefinition(BlockType type, List<Integer> stageOrder) {
        VoxelShape empty = CloudVoxelShapes.empty();
        BlockStateProperties properties = new BlockStateProperties(
                empty, empty, 1, 1, 0.6f, 0, 1, 0, 0, 0, 0,
                false, false, Color.BLACK, false, LiquidReaction.BLOCKING);
        Map<BlockState, BlockStateProperties> physical = type.getStates().stream()
                .collect(Collectors.toUnmodifiableMap(state -> state, _ -> properties));
        NbtMap clientProperties = NbtMap.builder()
                .putCompound("components", NbtMap.EMPTY)
                .putCompound("menu_category", NbtMap.EMPTY)
                .putList("properties", NbtType.COMPOUND, List.of(NbtMap.builder()
                        .putString("name", "stage")
                        .putList("enum", NbtType.INT, stageOrder)
                        .build()))
                .build();
        return new CustomBlockDefinition(type, SERIALIZER, physical, clientProperties);
    }
}
