package org.cloudburstmc.server.block;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.trait.BlockTrait;
import org.cloudburstmc.api.block.trait.BooleanBlockTrait;
import org.cloudburstmc.api.block.trait.IntegerBlockTrait;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.api.util.data.BlockRotation;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;

import java.util.*;
import java.util.stream.Collectors;

@UtilityClass
public class CustomBlockCompiler {

    private static final int MAX_STATES = 256;
    private static final int DESTRUCTION_PARTICLE_COUNT = 48;
    private static final int FACE_DIMMING = 0x1;
    private static final String CUSTOM_COMPONENTS = "minecraft:custom_components";
    private static final Set<BlockTrait<?>> PLACEMENT_TRAITS = Set.of(PlacementTraits.CARDINAL_DIRECTION, PlacementTraits.FACING_DIRECTION, PlacementTraits.BLOCK_FACE, PlacementTraits.VERTICAL_HALF);
    private static final float FACE_PLAYER_ROTATION = 180;
    private static final BoundingBox FULL_BLOCK = new BoundingBox(0, 0, 0, 1, 1, 1);

    /**
     * @param definition the block definition
     * @param usable     whether the block handles being used, so the client does not predict placing an item on it
     */
    public static CustomBlockDefinition compile(BlockDefinition definition, boolean usable) {
        List<BlockTrait<?>> traits = definition.getTraits();
        requireStateCount(traits);
        requireTraitNames(traits);
        BlockSettings settings = definition.getSettings();
        if (settings.getGeometry().isBlank()) {
            throw new IllegalArgumentException("Expected a geometry identifier");
        }

        float breakSeconds = settings.getHardness() * 1.5f;
        requireNonnegative(breakSeconds, "Mining duration");
        requireNonnegative(settings.getExplosionResistance(), "Explosion resistance");
        requireNonnegative(settings.getFriction(), "Friction");
        if (settings.getFriction() > 1) {
            throw new IllegalArgumentException("Friction must not exceed 1");
        }

        if (settings.getFlameOdds() < 0 || settings.getBurnOdds() < 0) {
            throw new IllegalArgumentException("Fire odds must not be negative");
        }

        CloudBlockType type = new CloudBlockType(definition.getId(), traits.toArray(BlockTrait<?>[]::new));
        Map<BlockState, BlockStateSettings> resolved = new LinkedHashMap<>();
        type.getStates().forEach(state -> resolved.put(state, resolve(settings, state)));

        Map<BlockState, BlockStateProperties> states = new IdentityHashMap<>();
        resolved.forEach((state, stateSettings) -> states.put(state, stateProperties(settings, stateSettings)));

        NbtMapBuilder components = sharedComponents(definition, breakSeconds, usable).toBuilder();
        components.putAll(stateComponents(resolved.get(type.getDefaultState())));
        NbtMap client = NbtMap.builder()
                .putCompound("components", components.build())
                .putCompound("menu_category", menuCategory(definition))
                .putInt("molangVersion", 1)
                .putList("properties", NbtType.COMPOUND, traits.stream()
                        .filter(trait -> !PLACEMENT_TRAITS.contains(trait))
                        .map(CustomBlockCompiler::clientProperty)
                        .toList())
                .putList("traits", NbtType.COMPOUND, placementTraits(traits))
                .putList("permutations", NbtType.COMPOUND, permutations(traits, resolved))
                .build();
        return new CustomBlockDefinition(type, (builder, _, values) -> {
            NbtMapBuilder properties = NbtMap.builder();
            traits.forEach(trait -> properties.put(trait.getName().toString(), encodedValue(values.get(trait))));
            builder.putCompound("states", properties.build());
        }, states, client);
    }

    private static NbtMap menuCategory(BlockDefinition definition) {
        String category = definition.getItem().flatMap(BlockItemDefinition::getCreativeCategory)
                .map(value -> value.name().toLowerCase(Locale.ROOT))
                .orElse("none");
        String group = definition.getItem().map(BlockItemDefinition::getCreativeGroup).orElse("");
        return NbtMap.builder().putString("category", category).putString("group", group)
                .putBoolean("is_hidden_in_commands", false).build();
    }

    private static BlockStateSettings resolve(BlockSettings settings, BlockState state) {
        BlockStateSettings resolved = settings.getStates().apply(state);
        if (resolved == null) {
            throw new IllegalArgumentException("No settings for " + state);
        }

        requireMaterial(resolved.getMaterial());
        resolved.getFaces().values().forEach(CustomBlockCompiler::requireMaterial);
        resolved.getCollision().forEach(box -> requireBounds(box, "Collision bounds"));
        requireBounds(resolved.getSelection(), "Selection bounds");
        requireLightLevel(resolved.getLightEmission(), "Light emission");
        requireLightLevel(resolved.getLightDampening(), "Light dampening");
        return resolved;
    }

    private static BlockStateProperties stateProperties(BlockSettings settings, BlockStateSettings state) {
        List<BoundingBox> collision = state.getCollision().stream().map(box -> rotate(box, state)).toList();
        boolean full = collision.equals(List.of(FULL_BLOCK));
        float thickness = collision.isEmpty() ? 0 : (float) (collision.stream().mapToDouble(BoundingBox::getMaxY).max().orElseThrow() - collision.stream().mapToDouble(BoundingBox::getMinY).min().orElseThrow());
        return new BlockStateProperties(shape(collision), shape(List.of(rotate(state.getSelection(), state))),
                settings.getHardness(), settings.getExplosionResistance(), settings.getFriction(), full ? 0 : 1,
                thickness, settings.getBurnOdds(), settings.getFlameOdds(),
                state.getLightDampening(), state.getLightEmission(), full, settings.isRequiresCorrectToolForDrops(),
                state.getMapColor(), false, settings.getLiquidReaction()
        );
    }

    private static BoundingBox rotate(BoundingBox box, BlockStateSettings state) {
        Vector3f first = turn(Vector3f.from(box.getMinX(), box.getMinY(), box.getMinZ()), state);
        Vector3f second = turn(Vector3f.from(box.getMaxX(), box.getMaxY(), box.getMaxZ()), state);
        Vector3f min = first.min(second);
        Vector3f max = first.max(second);
        return new BoundingBox(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    private static Vector3f turn(Vector3f point, BlockStateSettings state) {
        Vector3f turned = point.sub(0.5f, 0.5f, 0.5f);
        for (int quarter = 0; quarter < counterclockwiseTurns(state.getRotationX()); quarter++) {
            turned = Vector3f.from(turned.getX(), -turned.getZ(), turned.getY());
        }

        for (int quarter = 0; quarter < counterclockwiseTurns(state.getRotationY()); quarter++) {
            turned = Vector3f.from(turned.getZ(), turned.getY(), -turned.getX());
        }

        for (int quarter = 0; quarter < counterclockwiseTurns(state.getRotationZ()); quarter++) {
            turned = Vector3f.from(-turned.getY(), turned.getX(), turned.getZ());
        }

        return turned.add(0.5f, 0.5f, 0.5f);
    }

    private static List<NbtMap> placementTraits(List<BlockTrait<?>> traits) {
        List<NbtMap> placement = new ArrayList<>();
        boolean cardinal = traits.contains(PlacementTraits.CARDINAL_DIRECTION);
        boolean facing = traits.contains(PlacementTraits.FACING_DIRECTION);
        if (cardinal || facing) {
            placement.add(NbtMap.builder()
                    .putString("name", "minecraft:placement_direction")
                    .putCompound("enabled_states", NbtMap.builder()
                            .putBoolean("cardinal_direction", cardinal)
                            .putBoolean("facing_direction", facing)
                            .putBoolean("corner_and_cardinal_direction", false)
                            .build())
                    .putFloat("y_rotation_offset", FACE_PLAYER_ROTATION)
                    .putList("blocks_to_corner_with", NbtType.COMPOUND, List.of())
                    .build());
        }

        boolean blockFace = traits.contains(PlacementTraits.BLOCK_FACE);
        boolean verticalHalf = traits.contains(PlacementTraits.VERTICAL_HALF);
        if (blockFace || verticalHalf) {
            placement.add(NbtMap.builder()
                    .putString("name", "minecraft:placement_position")
                    .putCompound("enabled_states", NbtMap.builder()
                            .putBoolean("block_face", blockFace)
                            .putBoolean("vertical_half", verticalHalf)
                            .build())
                    .build());
        }

        return placement;
    }

    private static NbtMap clientProperty(BlockTrait<?> trait) {
        List<Comparable<?>> values = new ArrayList<>();
        values.add(trait.getDefaultValue());
        trait.getPossibleValues().stream().filter(value -> !value.equals(trait.getDefaultValue())).forEach(values::add);

        NbtMapBuilder property = NbtMap.builder().putString("name", trait.getName().toString());
        switch (trait) {
            case BooleanBlockTrait ignored -> property.putList("enum", NbtType.BYTE, values.stream().map(CustomBlockCompiler::encodedValue).map(Byte.class::cast).toList());
            case IntegerBlockTrait ignored -> property.putList("enum", NbtType.INT, values.stream().map(Integer.class::cast).toList());
            default -> property.putList("enum", NbtType.STRING, values.stream().map(CustomBlockCompiler::encodedValue).map(String.class::cast).toList());
        }

        return property.build();
    }

    private static Comparable<?> encodedValue(Comparable<?> value) {
        return switch (value) {
            case Boolean flag -> (byte) (flag ? 1 : 0);
            case Integer number -> number;
            case Enum<?> constant -> constant.name().toLowerCase(Locale.ROOT);
            default -> throw new IllegalArgumentException("Unsupported custom block trait value: " + value);
        };
    }

    private static List<NbtMap> permutations(List<BlockTrait<?>> traits, Map<BlockState, BlockStateSettings> resolved) {
        Map<BlockStateSettings, List<BlockState>> groups = new LinkedHashMap<>();
        resolved.forEach((state, settings) -> groups.computeIfAbsent(settings, _ -> new ArrayList<>()).add(state));
        if (groups.size() < 2) {
            return List.of();
        }

        List<BlockTrait<?>> selectors = traits.stream().filter(trait -> selectsSettings(trait, resolved)).toList();
        return groups.entrySet().stream().map(group -> NbtMap.builder()
                .putString("condition", condition(selectors, group.getValue()))
                .putCompound("components", stateComponents(group.getKey()))
                .build()).toList();
    }

    private static boolean selectsSettings(BlockTrait<?> trait, Map<BlockState, BlockStateSettings> resolved) {
        return resolved.keySet().stream().anyMatch(state -> changesSettings(trait, state, resolved));
    }

    private static <T extends Comparable<T>> boolean changesSettings(BlockTrait<T> trait, BlockState state, Map<BlockState, BlockStateSettings> resolved) {
        BlockStateSettings settings = resolved.get(state);
        return trait.getPossibleValues().stream()
                .anyMatch(value -> !settings.equals(resolved.get(state.withTrait(trait, value))));
    }

    private static String condition(List<BlockTrait<?>> selectors, List<BlockState> states) {
        List<String> alternatives = states.stream()
                .map(state -> selectors.stream()
                        .map(trait -> stateQuery(trait, state.getTraits().get(trait)))
                        .collect(Collectors.joining(" && ")))
                .distinct()
                .toList();
        if (alternatives.size() == 1) {
            return alternatives.getFirst();
        }

        return alternatives.stream().map(alternative -> "(" + alternative + ")").collect(Collectors.joining(" || "));
    }

    private static String stateQuery(BlockTrait<?> trait, Comparable<?> value) {
        String query = "q.block_state('" + trait.getName() + "')";
        return switch (value) {
            case Boolean flag -> flag ? query : "!" + query;
            case Integer number -> query + " == " + number;
            default -> query + " == '" + encodedValue(value) + "'";
        };
    }

    private static NbtMap sharedComponents(BlockDefinition definition, float breakSeconds, boolean usable) {
        NbtMapBuilder client = NbtMap.builder()
                .putCompound(id(BlockDefinitionComponents.DESTRUCTIBLE_BY_MINING), NbtMap.builder().putFloat("value", breakSeconds).build())
                .putCompound(id(BlockDefinitionComponents.GEOMETRY), NbtMap.builder().putString("identifier", definition.getSettings().getGeometry()).build())
                .putCompound(id(BlockDefinitionComponents.FRICTION), NbtMap.builder()
                        .putFloat("value", Math.clamp(1 - definition.getSettings().getFriction(), 0f, 0.9f)).build());
        if (!definition.getDisplayName().isBlank()) {
            client.putCompound(id(BlockDefinitionComponents.DISPLAY_NAME), NbtMap.builder().putString("value", definition.getDisplayName()).build());
        }

        if (usable) {
            client.putCompound(CUSTOM_COMPONENTS, NbtMap.builder()
                    .putBoolean("hasPlayerInteract", true)
                    .putBoolean("hasPlayerPlacing", false)
                    .putBoolean("isV1Component", true)
                    .build());
        }

        return client.build();
    }

    private static NbtMap stateComponents(BlockStateSettings settings) {
        NbtMapBuilder materials = NbtMap.builder().putCompound("*", materialTag(settings.getMaterial()));
        settings.getFaces().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(face ->
                materials.putCompound(face.getKey().name().toLowerCase(Locale.ROOT), materialTag(face.getValue())));
        return NbtMap.builder()
                .putCompound(id(BlockDefinitionComponents.COLLISION_BOX), collisionTag(settings.getCollision()))
                .putCompound(id(BlockDefinitionComponents.SELECTION_BOX), selectionTag(settings.getSelection()))
                .putCompound(id(BlockDefinitionComponents.TRANSFORMATION), transformationTag(settings))
                .putCompound(id(BlockDefinitionComponents.DESTRUCTION_PARTICLES), NbtMap.builder()
                        .putInt("particle_count", DESTRUCTION_PARTICLE_COUNT)
                        .putString("texture", settings.getMaterial().getTexture()).putString("tint_method", "none").build())
                .putCompound(id(BlockDefinitionComponents.LIGHT_DAMPENING), NbtMap.builder().putByte("lightLevel", (byte) settings.getLightDampening()).build())
                .putCompound(id(BlockDefinitionComponents.LIGHT_EMISSION), NbtMap.builder().putByte("emission", (byte) settings.getLightEmission()).build())
                .putCompound(id(BlockDefinitionComponents.MATERIAL_INSTANCES), NbtMap.builder()
                        .putCompound("mappings", NbtMap.EMPTY)
                        .putCompound("materials", materials.build()).build())
                .build();
    }

    private static NbtMap materialTag(BlockMaterial material) {
        return NbtMap.builder()
                .putString("texture", material.getTexture())
                .putString("render_method", material.getRenderMethod().name().toLowerCase(Locale.ROOT))
                .putFloat("ambient_occlusion", material.isAmbientOcclusion() ? 1 : 0)
                .putBoolean("isotropic", false)
                .putByte("packed_bools", (byte) (material.isFaceDimming() ? FACE_DIMMING : 0))
                .build();
    }

    private static NbtMap collisionTag(List<BoundingBox> boxes) {
        List<NbtMap> bounds = boxes.stream().map(box -> NbtMap.builder()
                .putFloat("minX", (1 - box.getMaxX()) * 16)
                .putFloat("minY", box.getMinY() * 16)
                .putFloat("minZ", box.getMinZ() * 16)
                .putFloat("maxX", (1 - box.getMinX()) * 16)
                .putFloat("maxY", box.getMaxY() * 16)
                .putFloat("maxZ", box.getMaxZ() * 16).build()).toList();
        return NbtMap.builder().putBoolean("enabled", !bounds.isEmpty())
                .putList("boxes", NbtType.COMPOUND, bounds).build();
    }

    private static int counterclockwiseTurns(BlockRotation rotation) {
        return switch (rotation) {
            case NONE -> 0;
            case COUNTERCLOCKWISE_90 -> 1;
            case CLOCKWISE_180 -> 2;
            case CLOCKWISE_90 -> 3;
        };
    }

    private static NbtMap transformationTag(BlockStateSettings settings) {
        return NbtMap.builder()
                .putInt("RX", counterclockwiseTurns(settings.getRotationX()))
                .putInt("RY", counterclockwiseTurns(settings.getRotationY()))
                .putInt("RZ", counterclockwiseTurns(settings.getRotationZ()))
                .putFloat("SX", 1).putFloat("SY", 1).putFloat("SZ", 1)
                .putFloat("TX", 0).putFloat("TY", 0).putFloat("TZ", 0)
                .build();
    }

    private static NbtMap selectionTag(BoundingBox box) {
        return NbtMap.builder().putBoolean("enabled", true)
                .putList("origin", NbtType.FLOAT, box.getMinX() * 16 - 8, box.getMinY() * 16, box.getMinZ() * 16 - 8)
                .putList("size", NbtType.FLOAT, (box.getMaxX() - box.getMinX()) * 16,
                        (box.getMaxY() - box.getMinY()) * 16, (box.getMaxZ() - box.getMinZ()) * 16).build();
    }

    private static VoxelShape shape(List<BoundingBox> boxes) {
        float[] coordinates = new float[boxes.size() * 6];
        for (int index = 0; index < boxes.size(); index++) {
            BoundingBox box = boxes.get(index);
            int offset = index * 6;
            coordinates[offset] = box.getMinX();
            coordinates[offset + 1] = box.getMinY();
            coordinates[offset + 2] = box.getMinZ();
            coordinates[offset + 3] = box.getMaxX();
            coordinates[offset + 4] = box.getMaxY();
            coordinates[offset + 5] = box.getMaxZ();
        }

        return CloudVoxelShapes.fromBoxes(coordinates);
    }

    private static void requireTraitNames(List<BlockTrait<?>> traits) {
        for (BlockTrait<?> trait : traits) {
            if ("minecraft".equals(trait.getName().getNamespace()) && !PLACEMENT_TRAITS.contains(trait)) {
                throw new IllegalArgumentException("Trait " + trait.getName() + " is not a placement trait. Custom blocks may only use minecraft traits from PlacementTraits");
            }
        }
    }

    private static void requireStateCount(List<BlockTrait<?>> traits) {
        int combinations = 1;
        for (BlockTrait<?> trait : traits) {
            int size = trait.getPossibleValues().size();
            if (size > MAX_STATES / combinations) {
                throw new IllegalArgumentException("Custom blocks may define at most " + MAX_STATES + " states");
            }

            combinations *= size;
        }
    }

    private static void requireMaterial(BlockMaterial material) {
        if (material.getTexture().isBlank()) {
            throw new IllegalArgumentException("Expected a texture key");
        }
    }

    private static void requireLightLevel(int level, String name) {
        if (level < 0 || level > 15) {
            throw new IllegalArgumentException(name + " must be between 0 and 15");
        }
    }

    private static void requireBounds(BoundingBox box, String name) {
        if (invalidAxis(box.getMinX(), box.getMaxX()) || invalidAxis(box.getMinY(), box.getMaxY()) || invalidAxis(box.getMinZ(), box.getMaxZ())) {
            throw new IllegalArgumentException(name + " must have positive volume and fit within the block");
        }
    }

    private static boolean invalidAxis(float min, float max) {
        return !(min >= 0 && max <= 1 && min < max);
    }

    private static void requireNonnegative(float value, String name) {
        if (!Float.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(name + " must be finite and nonnegative");
        }
    }

    private static String id(BlockDefinitionComponentType type) {
        return type.getId().toString();
    }
}
