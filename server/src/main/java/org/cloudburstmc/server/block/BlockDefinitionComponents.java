package org.cloudburstmc.server.block;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.internal.BuiltInTypeCatalog;
import org.cloudburstmc.api.util.Identifier;

import java.util.List;
import java.util.Optional;

/**
 * Built-in block definition component identifiers. A listed identifier does not imply server support.
 *
 * <p>Generated catalog. Do not edit by hand.
 */
@UtilityClass
public class BlockDefinitionComponents {
    private static final BuiltInTypeCatalog<BlockDefinitionComponentType> TYPES = BuiltInTypeCatalog.create(BlockDefinitionComponentType::getId);

    public static final BlockDefinitionComponentType BLOCK_ENTITY = type("block_entity");
    public static final BlockDefinitionComponentType BREATHABILITY = type("breathability");
    public static final BlockDefinitionComponentType CHEST_OBSTRUCTION = type("chest_obstruction");
    public static final BlockDefinitionComponentType COLLISION_BOX = type("collision_box");
    public static final BlockDefinitionComponentType CONNECTION_RULE = type("connection_rule");
    public static final BlockDefinitionComponentType CRAFTING_TABLE = type("crafting_table");
    public static final BlockDefinitionComponentType DESTRUCTIBLE_BY_EXPLOSION = type("destructible_by_explosion");
    public static final BlockDefinitionComponentType DESTRUCTIBLE_BY_MINING = type("destructible_by_mining");
    public static final BlockDefinitionComponentType DESTRUCTION_PARTICLES = type("destruction_particles");
    public static final BlockDefinitionComponentType DISPLAY_NAME = type("display_name");
    public static final BlockDefinitionComponentType EMBEDDED_VISUAL = type("embedded_visual");
    public static final BlockDefinitionComponentType ENCHANTMENT_POWER_TRANSMITTER = type("enchantment_power_transmitter");
    public static final BlockDefinitionComponentType ENTITY_FALL_ON = type("entity_fall_on");
    public static final BlockDefinitionComponentType FLAMMABLE = type("flammable");
    public static final BlockDefinitionComponentType FLOWER_POTTABLE = type("flower_pottable");
    public static final BlockDefinitionComponentType FRICTION = type("friction");
    public static final BlockDefinitionComponentType GEOMETRY = type("geometry");
    public static final BlockDefinitionComponentType INSTRUMENT_SOUND = type("instrument_sound");
    public static final BlockDefinitionComponentType ITEM_VISUAL = type("item_visual");
    public static final BlockDefinitionComponentType JUKEBOX_PLAYLIST_SOURCE = type("jukebox_playlist_source");
    public static final BlockDefinitionComponentType LEASHABLE = type("leashable");
    public static final BlockDefinitionComponentType LIGHT_DAMPENING = type("light_dampening");
    public static final BlockDefinitionComponentType LIGHT_EMISSION = type("light_emission");
    public static final BlockDefinitionComponentType LIQUID_DETECTION = type("liquid_detection");
    public static final BlockDefinitionComponentType LOOT = type("loot");
    public static final BlockDefinitionComponentType MAP_COLOR = type("map_color");
    public static final BlockDefinitionComponentType MATERIAL_INSTANCES = type("material_instances");
    public static final BlockDefinitionComponentType MOVABLE = type("movable");
    public static final BlockDefinitionComponentType NEIGHBOR_CHANGE = type("neighbor_change");
    public static final BlockDefinitionComponentType ON_FALL_ON = type("on_fall_on");
    public static final BlockDefinitionComponentType ON_INTERACT = type("on_interact");
    public static final BlockDefinitionComponentType ON_PLACED = type("on_placed");
    public static final BlockDefinitionComponentType ON_PLAYER_DESTROYED = type("on_player_destroyed");
    public static final BlockDefinitionComponentType ON_PLAYER_PLACING = type("on_player_placing");
    public static final BlockDefinitionComponentType ON_STEP_OFF = type("on_step_off");
    public static final BlockDefinitionComponentType ON_STEP_ON = type("on_step_on");
    public static final BlockDefinitionComponentType PLACEMENT_FILTER = type("placement_filter");
    public static final BlockDefinitionComponentType PRECIPITATION_INTERACTIONS = type("precipitation_interactions");
    public static final BlockDefinitionComponentType QUEUED_TICKING = type("queued_ticking");
    public static final BlockDefinitionComponentType RANDOM_OFFSET = type("random_offset");
    public static final BlockDefinitionComponentType RANDOM_TICKING = type("random_ticking");
    public static final BlockDefinitionComponentType REDSTONE_CONDUCTIVITY = type("redstone_conductivity");
    public static final BlockDefinitionComponentType REDSTONE_CONSUMER = type("redstone_consumer");
    public static final BlockDefinitionComponentType REDSTONE_PRODUCER = type("redstone_producer");
    public static final BlockDefinitionComponentType REPLACEABLE = type("replaceable");
    public static final BlockDefinitionComponentType SELECTION_BOX = type("selection_box");
    public static final BlockDefinitionComponentType SOUND = type("sound");
    public static final BlockDefinitionComponentType SUPPORT = type("support");
    public static final BlockDefinitionComponentType TAGS = type("tags");
    public static final BlockDefinitionComponentType TICK = type("tick");
    public static final BlockDefinitionComponentType TRANSFORMATION = type("transformation");
    public static final BlockDefinitionComponentType UNIT_CUBE = type("unit_cube");
    public static final BlockDefinitionComponentType VIBRATION_PROPERTIES = type("vibration_properties");

    /**
     * Finds a built-in type by identifier.
     *
     * @param id the identifier
     * @return the matching type, if present
     */
    public static Optional<BlockDefinitionComponentType> get(Identifier id) {
        return TYPES.get(id);
    }

    /**
     * Returns the built-in types in declaration order.
     *
     * @return an unmodifiable list of built-in types
     */
    public static List<BlockDefinitionComponentType> values() {
        return TYPES.values();
    }

    private static BlockDefinitionComponentType type(String id) {
        return TYPES.register(BlockDefinitionComponentType.of(Identifier.parse(id)));
    }
}
