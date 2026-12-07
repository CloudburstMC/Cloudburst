package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.trait.BooleanBlockTrait;
import org.cloudburstmc.api.block.trait.EnumBlockTrait;
import org.cloudburstmc.api.block.trait.IntegerBlockTrait;
import org.cloudburstmc.api.item.CreativeCategory;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.BlockRotation;
import org.cloudburstmc.api.util.data.SlabSlot;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CustomBlockCompilerTest {

    private static final BooleanBlockTrait ACTIVE = BooleanBlockTrait.of("example:active", true);
    private static final BlockStateSettings RELAY = BlockStateSettings.builder().material(material("example:relay")).build();

    @Test
    void compilesTraitsAndBoundsIntoMatchingServerAndClientDefinitions() {
        BoundingBox bounds = new BoundingBox(0.125f, 0, 0.25f, 0.625f, 0.75f, 0.75f);
        IntegerBlockTrait stage = IntegerBlockTrait.of("example:stage", 0, 2, 2);
        EnumBlockTrait<Face> face = EnumBlockTrait.of("example:face", Face.class, Face.WEST);
        BlockStateSettings settings = RELAY.toBuilder().collision(List.of(bounds)).selection(bounds).lightEmission(7).build();

        CustomBlockDefinition compiled = CustomBlockCompiler.compile(example(BlockSettings.builder()
                .hardness(2).states(_ -> settings).build())
                .trait(ACTIVE).trait(stage).trait(face).build(), false);
        BlockState defaultState = compiled.type().getDefaultState();
        BlockStateProperties properties = compiled.stateProperties().get(defaultState);

        assertEquals(12, compiled.type().getStates().size());
        assertEquals(bounds, properties.collisionShape().bounds());
        assertEquals(bounds, properties.outlineShape().bounds());
        assertEquals(2f, properties.hardness());
        assertEquals(7, properties.lightEmission());

        NbtMap components = compiled.clientProperties().getCompound("components");
        assertEquals(3f, components.getCompound("minecraft:destructible_by_mining").getFloat("value"));
        assertEquals((byte) 7, components.getCompound("minecraft:light_emission").getByte("emission"));
        NbtMap collision = components.getCompound("minecraft:collision_box")
                .getList("boxes", NbtType.COMPOUND).getFirst();
        assertEquals(6f, collision.getFloat("minX"));
        assertEquals(14f, collision.getFloat("maxX"));
        NbtMap selection = components.getCompound("minecraft:selection_box");
        assertEquals(List.of(-6f, 0f, -4f), selection.getList("origin", NbtType.FLOAT));
        assertTrue(compiled.clientProperties().getList("permutations", NbtType.COMPOUND).isEmpty());

        List<NbtMap> clientTraits = compiled.clientProperties().getList("properties", NbtType.COMPOUND);
        assertEquals(List.of((byte) 1, (byte) 0), clientTraits.get(0).getList("enum", NbtType.BYTE));
        assertEquals(List.of(2, 0, 1), clientTraits.get(1).getList("enum", NbtType.INT));
        assertEquals(List.of("west", "east"), clientTraits.get(2).getList("enum", NbtType.STRING));
    }

    @Test
    void resolvesStateSettingsIntoServerLightAndClientPermutations() {
        BlockStateSettings active = RELAY.toBuilder().lightEmission(10).build();
        BlockStateSettings inactive = RELAY.toBuilder().material(material("example:relay_inactive")).build();

        CustomBlockDefinition compiled = CustomBlockCompiler.compile(example(BlockSettings.builder()
                .states(state -> state.ensureTrait(ACTIVE) ? active : inactive).build())
                .trait(ACTIVE).build(), false);
        BlockState activeState = compiled.type().getDefaultState();

        assertEquals(10, compiled.stateProperties().get(activeState).lightEmission());
        assertEquals(0, compiled.stateProperties().get(activeState.withTrait(ACTIVE, false)).lightEmission());
        assertEquals("example:relay", texture(compiled.clientProperties().getCompound("components")));

        Map<String, NbtMap> permutations = permutations(compiled);
        assertEquals(Set.of("q.block_state('example:active')", "!q.block_state('example:active')"), permutations.keySet());
        NbtMap inactiveComponents = permutations.get("!q.block_state('example:active')");
        assertEquals("example:relay_inactive", texture(inactiveComponents));
        assertEquals((byte) 0, inactiveComponents.getCompound("minecraft:light_emission").getByte("emission"));
    }

    @Test
    void conditionsOnlyUseTraitsThatChangeSettings() {
        EnumBlockTrait<Face> face = EnumBlockTrait.of("example:face", Face.class, Face.WEST);
        IntegerBlockTrait stage = IntegerBlockTrait.of("example:stage", 0, 2, 0);

        CustomBlockDefinition compiled = CustomBlockCompiler.compile(example(BlockSettings.builder()
                .states(state -> {
                    if (state.ensureTrait(stage) != 1) {
                        return RELAY;
                    }

                    return RELAY.toBuilder().lightEmission(state.ensureTrait(face) == Face.EAST ? 9 : 4).build();
                })
                .build())
                .trait(ACTIVE).trait(stage).trait(face).build(), false);
        BlockState state = compiled.type().getDefaultState().withTrait(stage, 1);

        assertEquals(4, compiled.stateProperties().get(state).lightEmission());
        assertEquals(9, compiled.stateProperties().get(state.withTrait(face, Face.EAST)).lightEmission());
        Map<String, NbtMap> permutations = permutations(compiled);
        assertEquals(3, permutations.size());
        assertTrue(permutations.containsKey("q.block_state('example:stage') == 1 && q.block_state('example:face') == 'west'"));
        assertTrue(permutations.containsKey("q.block_state('example:stage') == 1 && q.block_state('example:face') == 'east'"));
        assertTrue(permutations.keySet().stream().noneMatch(condition -> condition.contains("example:active")));
    }

    @Test
    void resolvesShapesMaterialsAndDampeningPerState() {
        BoundingBox open = new BoundingBox(0, 0, 0, 1, 0.25f, 1);
        BlockMaterial glass = BlockMaterial.builder().texture("example:glass")
                .renderMethod(BlockRenderMethod.ALPHA_TEST).ambientOcclusion(false).faceDimming(false).build();
        BlockStateSettings closed = RELAY.toBuilder().face(Direction.UP, material("example:relay_top")).build();
        BlockStateSettings opened = closed.toBuilder()
                .collision(List.of(open)).selection(open).lightDampening(0).face(Direction.NORTH, glass).build();

        CustomBlockDefinition compiled = CustomBlockCompiler.compile(example(BlockSettings.builder()
                .states(state -> state.ensureTrait(ACTIVE) ? closed : opened).build())
                .trait(ACTIVE).build(), false);
        BlockState active = compiled.type().getDefaultState();
        BlockStateProperties closedProperties = compiled.stateProperties().get(active);
        BlockStateProperties openProperties = compiled.stateProperties().get(active.withTrait(ACTIVE, false));

        assertEquals(new BoundingBox(0, 0, 0, 1, 1, 1), closedProperties.collisionShape().bounds());
        assertEquals(15, closedProperties.lightDampening());
        assertTrue(closedProperties.solid());
        assertEquals(open, openProperties.collisionShape().bounds());
        assertEquals(open, openProperties.outlineShape().bounds());
        assertEquals(0, openProperties.lightDampening());
        assertFalse(openProperties.solid());

        NbtMap openComponents = permutations(compiled).get("!q.block_state('example:active')");
        assertEquals((byte) 0, openComponents.getCompound("minecraft:light_dampening").getByte("lightLevel"));
        assertEquals(4f, openComponents.getCompound("minecraft:collision_box")
                .getList("boxes", NbtType.COMPOUND).getFirst().getFloat("maxY"));
        NbtMap materials = openComponents.getCompound("minecraft:material_instances").getCompound("materials");
        assertEquals(Set.of("*", "up", "north"), materials.keySet());
        assertEquals("example:relay_top", materials.getCompound("up").getString("texture"));
        NbtMap north = materials.getCompound("north");
        assertEquals("example:glass", north.getString("texture"));
        assertEquals("alpha_test", north.getString("render_method"));
        assertEquals(0f, north.getFloat("ambient_occlusion"));
        assertEquals((byte) 0, north.getByte("packed_bools"));
        assertEquals((byte) 1, materials.getCompound("*").getByte("packed_bools"));
    }

    @Test
    void rotatesServerShapesAndSendsUnrotatedBoxesWithTransformation() {
        BoundingBox slab = new BoundingBox(0, 0, 0, 1, 0.5f, 1);
        BoundingBox post = new BoundingBox(0, 0, 0, 0.25f, 1, 0.25f);
        BlockStateSettings settings = RELAY.toBuilder()
                .collision(List.of(slab, post)).selection(slab).rotationX(BlockRotation.COUNTERCLOCKWISE_90).build();

        CustomBlockDefinition compiled = compile(settings);
        BlockStateProperties properties = compiled.stateProperties().get(compiled.type().getDefaultState());

        assertEquals(new BoundingBox(0, 0, 0, 1, 1, 0.5f), properties.outlineShape().bounds());
        assertEquals(new BoundingBox(0, 0, 0, 1, 1, 1), properties.collisionShape().bounds());
        assertFalse(properties.solid());

        NbtMap components = compiled.clientProperties().getCompound("components");
        List<NbtMap> boxes = components.getCompound("minecraft:collision_box").getList("boxes", NbtType.COMPOUND);
        assertEquals(2, boxes.size());
        assertEquals(8f, boxes.getFirst().getFloat("maxY"));
        NbtMap transformation = components.getCompound("minecraft:transformation");
        assertEquals(1, transformation.getInt("RX"));
        assertEquals(0, transformation.getInt("RY"));
        assertEquals(1f, transformation.getFloat("SX"));
    }

    @Test
    void disablesCollisionWithoutBoxes() {
        CustomBlockDefinition compiled = compile(RELAY.toBuilder().collision(List.of()).build());
        BlockStateProperties properties = compiled.stateProperties().get(compiled.type().getDefaultState());

        assertTrue(properties.collisionShape().isEmpty());
        assertEquals(0f, properties.thickness());
        assertFalse(compiled.clientProperties().getCompound("components")
                .getCompound("minecraft:collision_box").getBoolean("enabled"));
    }

    @Test
    void compilesPhysicalSettingsAndMenuCategory() {
        CustomBlockDefinition compiled = CustomBlockCompiler.compile(example(BlockSettings.builder()
                .friction(0.98f).flameOdds(5).burnOdds(20).requiresCorrectToolForDrops(true)
                .liquidReaction(LiquidReaction.POPPED)
                .states(_ -> RELAY.toBuilder().mapColor(Color.BLUE).build()).build())
                .item(BlockItemDefinition.builder().creativeCategory(CreativeCategory.CONSTRUCTION)
                        .creativeGroup("example.relays").build())
                .build(), false);
        BlockStateProperties properties = compiled.stateProperties().get(compiled.type().getDefaultState());

        assertEquals(0.98f, properties.friction());
        assertEquals(5, properties.flameOdds());
        assertEquals(20, properties.burnOdds());
        assertTrue(properties.requiresCorrectToolForDrops());
        assertEquals(LiquidReaction.POPPED, properties.liquidReaction());
        assertEquals(Color.BLUE, properties.mapColor());
        assertEquals(0.02f, compiled.clientProperties().getCompound("components")
                .getCompound("minecraft:friction").getFloat("value"), 0.0001f);

        NbtMap menu = compiled.clientProperties().getCompound("menu_category");
        assertEquals("construction", menu.getString("category"));
        assertEquals("example.relays", menu.getString("group"));
        assertEquals("none", compile(RELAY).clientProperties().getCompound("menu_category").getString("category"));
    }

    @Test
    void declaresInteractionOnlyForUsableBlocks() {
        BlockDefinition definition = example(BlockSettings.builder().states(_ -> RELAY).build()).build();

        NbtMap usable = CustomBlockCompiler.compile(definition, true).clientProperties().getCompound("components")
                .getCompound("minecraft:custom_components");
        assertTrue(usable.getBoolean("hasPlayerInteract"));
        assertFalse(usable.getBoolean("hasPlayerPlacing"));
        assertFalse(CustomBlockCompiler.compile(definition, false).clientProperties().getCompound("components")
                .containsKey("minecraft:custom_components"));
    }

    @Test
    void sendsPlacementTraitsInsteadOfProperties() {
        CustomBlockDefinition compiled = CustomBlockCompiler.compile(example(BlockSettings.builder().states(_ -> RELAY).build())
                .trait(ACTIVE).trait(PlacementTraits.CARDINAL_DIRECTION).trait(PlacementTraits.BLOCK_FACE).build(), false);

        List<NbtMap> properties = compiled.clientProperties().getList("properties", NbtType.COMPOUND);
        assertEquals(List.of("example:active"), properties.stream().map(property -> property.getString("name")).toList());
        List<NbtMap> traits = compiled.clientProperties().getList("traits", NbtType.COMPOUND);
        assertEquals(List.of("minecraft:placement_direction", "minecraft:placement_position"),
                traits.stream().map(trait -> trait.getString("name")).toList());
        assertTrue(traits.get(0).getCompound("enabled_states").getBoolean("cardinal_direction"));
        assertEquals(180f, traits.get(0).getFloat("y_rotation_offset"));
        assertTrue(traits.get(1).getCompound("enabled_states").getBoolean("block_face"));
        assertEquals(2 * 4 * 6, compiled.type().getStates().size());
    }

    @Test
    void enablesFacingAndVerticalHalfPlacementStates() {
        CustomBlockDefinition compiled = CustomBlockCompiler.compile(example(BlockSettings.builder()
                .states(state -> state.ensureTrait(PlacementTraits.VERTICAL_HALF) == SlabSlot.TOP
                        ? RELAY.toBuilder().rotationX(BlockRotation.CLOCKWISE_180).build() : RELAY)
                .build())
                .trait(PlacementTraits.FACING_DIRECTION).trait(PlacementTraits.VERTICAL_HALF).build(), false);

        assertTrue(compiled.clientProperties().getList("properties", NbtType.COMPOUND).isEmpty());
        List<NbtMap> traits = compiled.clientProperties().getList("traits", NbtType.COMPOUND);
        NbtMap direction = traits.get(0).getCompound("enabled_states");
        assertTrue(direction.getBoolean("facing_direction"));
        assertFalse(direction.getBoolean("cardinal_direction"));
        NbtMap position = traits.get(1).getCompound("enabled_states");
        assertTrue(position.getBoolean("vertical_half"));
        assertFalse(position.getBoolean("block_face"));
        assertEquals(Set.of("q.block_state('minecraft:vertical_half') == 'bottom'",
                        "q.block_state('minecraft:vertical_half') == 'top'"),
                permutations(compiled).keySet());
    }

    @Test
    void rejectsOtherTraitsInTheMinecraftNamespace() {
        assertThrows(IllegalArgumentException.class, () -> CustomBlockCompiler.compile(
                example(BlockSettings.builder().states(_ -> RELAY).build()).trait(BlockTraits.CARDINAL_DIRECTION).build(), false));
    }

    @Test
    void rejectsInvalidSettings() {
        assertThrows(IllegalArgumentException.class, () -> compile(
                RELAY.toBuilder().collision(List.of(new BoundingBox(0, 0, 0, 2, 1, 1))).build()));
        assertThrows(IllegalArgumentException.class, () -> compile(
                RELAY.toBuilder().selection(new BoundingBox(0, 0, 0, 1, 0, 1)).build()));
        assertThrows(IllegalArgumentException.class, () -> compile(RELAY.toBuilder().lightEmission(16).build()));
        assertThrows(IllegalArgumentException.class, () -> compile(RELAY.toBuilder().lightDampening(-1).build()));
        assertThrows(IllegalArgumentException.class, () -> compile(
                RELAY.toBuilder().face(Direction.UP, material(" ")).build()));
        assertThrows(IllegalArgumentException.class, () -> compile(null));
        assertThrows(IllegalArgumentException.class, () -> CustomBlockCompiler.compile(
                example(BlockSettings.builder().friction(1.5f).states(_ -> RELAY).build()).build(), false));
        assertThrows(IllegalArgumentException.class, () -> CustomBlockCompiler.compile(
                example(BlockSettings.builder().burnOdds(-1).states(_ -> RELAY).build()).build(), false));
        assertThrows(IllegalArgumentException.class, () -> CustomBlockCompiler.compile(
                example(BlockSettings.builder().states(_ -> RELAY).build())
                        .trait(IntegerBlockTrait.of("example:index", 0, 256)).build(), false));
        assertThrows(IllegalArgumentException.class, () -> CustomBlockCompiler.compile(
                example(BlockSettings.builder().geometry(" ").states(_ -> RELAY).build()).build(), false));
    }

    private static CustomBlockDefinition compile(BlockStateSettings settings) {
        return CustomBlockCompiler.compile(example(BlockSettings.builder().states(_ -> settings).build()).build(), false);
    }

    private static Map<String, NbtMap> permutations(CustomBlockDefinition compiled) {
        return compiled.clientProperties().getList("permutations", NbtType.COMPOUND).stream()
                .collect(Collectors.toMap(permutation -> permutation.getString("condition"),
                        permutation -> permutation.getCompound("components")));
    }

    private static String texture(NbtMap components) {
        return components.getCompound("minecraft:material_instances").getCompound("materials")
                .getCompound("*").getString("texture");
    }

    private static BlockMaterial material(String texture) {
        return BlockMaterial.builder().texture(texture).build();
    }

    private static BlockDefinition.BlockDefinitionBuilder example(BlockSettings settings) {
        return BlockDefinition.builder().id(Identifier.parse("example:relay")).settings(settings);
    }

    private enum Face {

        EAST,
        WEST
    }
}
