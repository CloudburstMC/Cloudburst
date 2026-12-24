package org.cloudburstmc.api.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.component.ComponentType;
import org.cloudburstmc.api.util.PushReaction;

/**
 * Component keys for block placement, interactions, geometry and destruction.
 *
 * <p>Shape queries return block-local geometry.
 */
@SuppressWarnings("rawtypes")
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BlockComponents {

    /**
     * Applies post-break effects using the original block and tool. Not called for explosion destruction.
     */
    public static final ComponentType<BlockAfterBreakHandler> AFTER_BREAK = ComponentType.of("after_break", BlockAfterBreakHandler.class);

    /**
     * Handles a player's attack on a block. Returning {@code true} consumes the attack.
     */
    public static final ComponentType<AttackBlockHandler> ATTACK = ComponentType.of("attack", AttackBlockHandler.class);

    /**
     * Controls respawn changes, consumption and explosions when a bed is used.
     */
    public static final ComponentType<BedProperties> BED_PROPERTIES = ComponentType.of("bed_properties", BedProperties.class);

    /**
     * Bounciness from {@code 0} for no rebound to {@code 1} for full restitution.
     * Defaults to {@code 0}. Sneaking suppresses bouncing.
     */
    public static final ComponentType<Float> BOUNCE_RESTITUTION = ComponentType.of("bounce_restitution", Float.class);

    /**
     * Makes falling entities carrying this block shatter on landing instead of placing their block.
     */
    public static final ComponentType<Boolean> BREAKS_ON_LANDING = ComponentType.of("breaks_on_landing", Boolean.class);

    /**
     * Resolves the filled bucket for collection, or {@link org.cloudburstmc.api.item.ItemStack#EMPTY} when unavailable.
     */
    public static final ComponentType<BucketPickupHandler> BUCKET_PICKUP = ComponentType.of("bucket_pickup", BucketPickupHandler.class);

    /**
     * Number of ticks a pressed button remains powered before its scheduled release.
     */
    public static final ComponentType<Integer> BUTTON_PRESS_DURATION_TICKS = ComponentType.of("button_press_duration_ticks", Integer.class);

    /**
     * Checks whether a proposed block may initially be placed. By default, checks
     * build limits, layer compatibility and {@link #CAN_SURVIVE} for its block layers.
     */
    public static final ComponentType<BooleanBlockHandler> CAN_BE_PLACED = ComponentType.of("can_be_placed", BooleanBlockHandler.class);

    /**
     * Checks whether placement may replace the existing block with the supplied state.
     */
    public static final ComponentType<ReplaceBlockHandler> CAN_BE_REPLACED = ComponentType.of("can_be_replaced", ReplaceBlockHandler.class);

    /**
     * Checks whether a falling block can replace this block state.
     */
    public static final ComponentType<BooleanBlockStateHandler> CAN_BE_REPLACED_BY_FALLING_BLOCK = ComponentType.of("can_be_replaced_by_falling_block", BooleanBlockStateHandler.class);

    /**
     * Reserved for checking whether commands may target a block.
     */
    public static final ComponentType<BooleanBlockHandler> CAN_BE_USED_IN_COMMANDS = ComponentType.of("can_be_used_in_commands", BooleanBlockHandler.class);

    /**
     * Whether wind charges can open this block.
     */
    public static final ComponentType<Boolean> CAN_OPEN_BY_WIND_CHARGE = ComponentType.of("can_open_by_wind_charge", Boolean.class);

    /**
     * Whether this block can receive random ticks.
     */
    public static final ComponentType<Boolean> CAN_RANDOM_TICK = ComponentType.of("can_random_tick", Boolean.class);

    /**
     * Reserved for block-sliding eligibility checks.
     */
    public static final ComponentType<BooleanBlockHandler> CAN_SLIDE = ComponentType.of("can_slide", BooleanBlockHandler.class);

    /**
     * Reserved for checking whether a block can support entity spawning.
     */
    public static final ComponentType<BooleanBlockHandler> CAN_SPAWN_ON = ComponentType.of("can_spawn_on", BooleanBlockHandler.class);

    /**
     * Checks whether a block can remain at its position.
     */
    public static final ComponentType<SurviveBlockHandler> CAN_SURVIVE = ComponentType.of("can_survive", SurviveBlockHandler.class);

    /**
     * Reserved for block validity checks.
     */
    public static final ComponentType<ComplexBlockHandler> CHECK_ALIVE = ComponentType.of("check_alive", ComplexBlockHandler.class);

    /**
     * Checks whether a block conducts the strong signals it receives to its neighbors. Defaults to
     * states whose collision shape is a full block.
     */
    public static final ComponentType<BooleanBlockStateHandler> CONDUCTS_REDSTONE = ComponentType.of("conducts_redstone", BooleanBlockStateHandler.class);

    /**
     * Determines whether redstone wire can connect to a block, independently of its signal strength.
     * Defaults to {@code true} for signal sources beside the wire and {@code false} otherwise.
     */
    public static final ComponentType<RedstoneConnectionHandler> CONNECTS_TO_REDSTONE_WIRE = ComponentType.of("connects_to_redstone_wire", RedstoneConnectionHandler.class);

    /**
     * Growth stages and speed of a crop. Only present on crops.
     */
    public static final ComponentType<CropGrowth> CROP_GROWTH = ComponentType.of("crop_growth", CropGrowth.class);

    /**
     * Whether explosion yield reduces this block's loot.
     */
    public static final ComponentType<BooleanBlockHandler> EXPLOSION_LOOT_DECAYS = ComponentType.of("explosion_loot_decays", BooleanBlockHandler.class);

    /**
     * Fraction of fall distance removed before damage is calculated, from {@code 0} to {@code 1}.
     * Defaults to {@code 0}.
     */
    public static final ComponentType<Float> FALL_DISTANCE_REDUCTION = ComponentType.of("fall_distance_reduction", Float.class);

    /**
     * Proposes fertilization without applying it. Accepted attempts may produce no changes.
     */
    public static final ComponentType<FertilizeBlockHandler> FERTILIZE = ComponentType.of("fertilize", FertilizeBlockHandler.class);

    /**
     * Reads the analog output a comparator measures. Only read for states with
     * {@link #HAS_ANALOG_OUTPUT_SIGNAL}.
     */
    public static final ComponentType<AnalogOutputHandler> GET_ANALOG_OUTPUT_SIGNAL = ComponentType.of("get_analog_output_signal", AnalogOutputHandler.class);

    /**
     * Reserved for querying a block's associated block entity.
     */
    public static final ComponentType<GenericBlockHandler> GET_BLOCK_ENTITY = ComponentType.of("get_block_entity", GenericBlockHandler.class);

    /**
     * Resolves geometry for face-support checks, which may differ from collision and outline geometry.
     */
    public static final ComponentType<BlockSupportShapeHandler> GET_BLOCK_SUPPORT_SHAPE = ComponentType.of("get_block_support_shape", BlockSupportShapeHandler.class);

    /**
     * Resolves collision geometry using the supplied block and entity context.
     */
    public static final ComponentType<CollisionShapeHandler> GET_COLLISION_SHAPE = ComponentType.of("get_collision_shape", CollisionShapeHandler.class);

    /**
     * Reserved for querying a block's color.
     */
    public static final ComponentType<ColorBlockHandler> GET_COLOR = ComponentType.of("get_color", ColorBlockHandler.class);

    /**
     * Resolves the signal a block feeds into the side of a diode next to it. Defaults to the
     * strong signal of a signal source and zero for any other block.
     */
    public static final ComponentType<RedstoneSignalHandler> GET_CONTROL_INPUT_SIGNAL = ComponentType.of("get_control_input_signal", RedstoneSignalHandler.class);

    /**
     * Returns the loot that survives breaking the block in creative mode.
     */
    public static final ComponentType<BlockLootHandler> GET_CREATIVE_LOOT = ComponentType.of("get_creative_loot", BlockLootHandler.class);

    /**
     * Reserved for querying a block state's description identifier.
     */
    public static final ComponentType<DescriptionBlockHandler> GET_DESCRIPTION_ID = ComponentType.of("get_description_id", DescriptionBlockHandler.class);

    /**
     * Resolves the strong signal emitted toward a receiver. Strong signals pass through conductors.
     */
    public static final ComponentType<RedstoneSignalHandler> GET_DIRECT_REDSTONE_SIGNAL = ComponentType.of("get_direct_redstone_signal", RedstoneSignalHandler.class);

    /**
     * Resolves the shape used to test entity overlap before invoking {@link #ON_ENTITY_INSIDE}.
     * Defaults to a full block, independently of the shape that blocks movement.
     */
    public static final ComponentType<VoxelShapeBlockHandler> GET_ENTITY_INSIDE_COLLISION_SHAPE = ComponentType.of("get_entity_inside_collision_shape", VoxelShapeBlockHandler.class);

    /**
     * Resolves experience for a block break using its loot context. Does not spawn experience.
     */
    public static final ComponentType<BlockExperienceHandler> GET_EXPERIENCE = ComponentType.of("get_experience", BlockExperienceHandler.class);

    /**
     * Resolves explosion drops, including applicable game rules, without spawning items.
     */
    public static final ComponentType<BlockLootHandler> GET_EXPLOSION_LOOT = ComponentType.of("get_explosion_loot", BlockLootHandler.class);

    /**
     * Determines the item to drop when a falling block breaks on landing.
     */
    public static final ComponentType<FallingBlockDropHandler> GET_FALLING_BREAK_DROP = ComponentType.of("get_falling_break_drop", FallingBlockDropHandler.class);

    /**
     * Resolves the damage source used when a falling entity carrying this block lands on another entity.
     */
    public static final ComponentType<FallingBlockDamageSourceHandler> GET_FALLING_DAMAGE_SOURCE = ComponentType.of("get_falling_damage_source", FallingBlockDamageSourceHandler.class);

    /**
     * Reserved for querying block gravity.
     */
    public static final ComponentType<FloatBlockHandler> GET_GRAVITY = ComponentType.of("get_gravity", FloatBlockHandler.class);

    /**
     * Resolves the state produced by lighting an existing block, without changing the level.
     * Returns {@code null} if the block cannot be lit in its current state.
     */
    public static final ComponentType<IgnitionStateHandler> GET_IGNITED_STATE = ComponentType.of("get_ignited_state", IgnitionStateHandler.class);

    /**
     * Resolves geometry that obstructs light across block faces, in addition to light dampening.
     * Defaults to an empty shape.
     */
    public static final ComponentType<LightOcclusionShapeHandler> GET_LIGHT_OCCLUSION_SHAPE = ComponentType.of("get_light_occlusion_shape", LightOcclusionShapeHandler.class);

    /**
     * Resolves item drops for destruction using the supplied loot context. Does not spawn items.
     */
    public static final ComponentType<BlockLootHandler> GET_LOOT = ComponentType.of("get_loot", BlockLootHandler.class);

    /**
     * Resolves the color used to render this block on a map.
     */
    public static final ComponentType<MapColorHandler> GET_MAP_COLOR = ComponentType.of("get_map_color", MapColorHandler.class);

    /**
     * Resolves selection and outline geometry using the supplied block context.
     */
    public static final ComponentType<BlockShapeHandler> GET_OUTLINE_SHAPE = ComponentType.of("get_outline_shape", BlockShapeHandler.class);

    /**
     * Resolves the picked item, or {@link org.cloudburstmc.api.item.ItemStack#EMPTY} when no item is available.
     */
    public static final ComponentType<PickBlockHandler> GET_PICK_BLOCK = ComponentType.of("get_pick_block", PickBlockHandler.class);

    /**
     * Resolves the signal emitted toward a receiver.
     */
    public static final ComponentType<RedstoneSignalHandler> GET_REDSTONE_SIGNAL = ComponentType.of("get_redstone_signal", RedstoneSignalHandler.class);

    /**
     * Checks whether comparators measure the analog output of a state. Defaults to {@code false}.
     */
    public static final ComponentType<BooleanBlockStateHandler> HAS_ANALOG_OUTPUT_SIGNAL = ComponentType.of("has_analog_output_signal", BooleanBlockStateHandler.class);

    /**
     * The ordinary block type an infested block reverts to.
     */
    public static final ComponentType<BlockType> INFESTATION_HOST = ComponentType.of("infestation_host", BlockType.class);

    /**
     * The block type a compatible host becomes when infested.
     */
    public static final ComponentType<BlockType> INFESTED_VARIANT = ComponentType.of("infested_variant", BlockType.class);

    /**
     * Checks whether the supplied item is allowed to break a block. This is separate from mining speed and loot eligibility.
     */
    public static final ComponentType<CanBreakBlockHandler> IS_BREAKABLE = ComponentType.of("is_breakable", CanBreakBlockHandler.class);

    /**
     * Marks diodes, the blocks that carry a signal in one direction with a delay. Defaults to
     * {@code false}.
     */
    public static final ComponentType<Boolean> IS_DIODE = ComponentType.of("is_diode", Boolean.class);

    /**
     * Checks whether a falling block may pass through this block rather than land on it.
     */
    public static final ComponentType<BooleanBlockHandler> IS_FREE_TO_FALL = ComponentType.of("is_free_to_fall", BooleanBlockHandler.class);

    /**
     * Checks whether a state emits redstone signals. Defaults to {@code false}.
     */
    public static final ComponentType<BooleanBlockStateHandler> IS_SIGNAL_SOURCE = ComponentType.of("is_signal_source", BooleanBlockStateHandler.class);

    /**
     * Classifies a state as solid support for survival and placement rules that require a solid block.
     * This does not require a full collision cube or a sturdy face.
     */
    public static final ComponentType<BooleanBlockStateHandler> IS_SOLID_SUPPORT = ComponentType.of("is_solid_support", BooleanBlockStateHandler.class);

    /**
     * Reserved for checking whether a block can be picked.
     */
    public static final ComponentType<BooleanBlockHandler> MAY_PICK = ComponentType.of("may_pick", BooleanBlockHandler.class);

    /**
     * Reserved for checking whether a block can support placement.
     */
    public static final ComponentType<BooleanBlockHandler> MAY_PLACE_ON = ComponentType.of("may_place_on", BooleanBlockHandler.class);

    /**
     * Selects the instrument this block contributes when placed above or below a note block.
     */
    public static final ComponentType<NoteBlockInstrument> NOTE_BLOCK_INSTRUMENT = ComponentType.of("note_block_instrument", NoteBlockInstrument.class);

    /**
     * Runs after a primary state of this block type is stored, including changes between states
     * of the same type, unless the change skips it. Changes to contained liquids do not invoke it.
     */
    public static final ComponentType<BlockAddedHandler> ON_ADDED = ComponentType.of("on_added", BlockAddedHandler.class);

    /**
     * Handles a queued block event. Defaults to ignoring the event.
     */
    public static final ComponentType<BlockEventHandler> ON_BLOCK_EVENT = ComponentType.of("on_block_event", BlockEventHandler.class);

    /**
     * Runs when an entity bounces after landing.
     */
    public static final ComponentType<FallOnBlockHandler> ON_BOUNCE = ComponentType.of("on_bounce", FallOnBlockHandler.class);

    /**
     * Removes a destroyed block and applies any multi-block effects. Loot is resolved separately.
     */
    public static final ComponentType<BlockDestroyHandler> ON_DESTROY = ComponentType.of("on_destroy", BlockDestroyHandler.class);

    /**
     * Handles entity collision with a block. Inside-block behavior is provided separately by {@link #ON_ENTITY_INSIDE}.
     */
    public static final ComponentType<EntityBlockHandler> ON_ENTITY_COLLIDE = ComponentType.of("on_entity_collide", EntityBlockHandler.class);

    /**
     * Handles an entity overlapping the block's inside-collision shape.
     * Called after an accepted {@link org.cloudburstmc.api.event.entity.EntityInsideBlockEvent}.
     */
    public static final ComponentType<EntityInsideBlockHandler> ON_ENTITY_INSIDE = ComponentType.of("on_entity_inside", EntityInsideBlockHandler.class);

    /**
     * Handles explosion hits. Returning {@code false} prevents block destruction.
     */
    public static final ComponentType<BlockExplosionHandler> ON_EXPLOSION_HIT = ComponentType.of("on_explosion_hit", BlockExplosionHandler.class);

    /**
     * Handles a falling-block entity reaching its landing position, before the landing state is placed.
     */
    public static final ComponentType<FallingLandBlockHandler> ON_FALLING_LAND = ComponentType.of("on_falling_land", FallingLandBlockHandler.class);

    /**
     * Handles an entity landing on a block after a fall.
     */
    public static final ComponentType<FallOnBlockHandler> ON_FALL_ON = ComponentType.of("on_fall_on", FallOnBlockHandler.class);

    /**
     * Reacts to lightning striking the block. Defaults to doing nothing.
     */
    public static final ComponentType<ComplexBlockHandler> ON_LIGHTNING_HIT = ComponentType.of("on_lightning_hit", ComplexBlockHandler.class);

    /**
     * Handles a change to the liquid at a block's position after it is applied.
     */
    public static final ComponentType<LiquidChangeBlockHandler> ON_LIQUID_CHANGED = ComponentType.of("on_liquid_changed", LiquidChangeBlockHandler.class);

    /**
     * Handles a scheduled liquid tick. Receives both block layers at the position.
     * Registered on the liquid block type, independently of the primary block's scheduled ticks.
     */
    public static final ComponentType<ComplexBlockHandler> ON_LIQUID_TICK = ComponentType.of("on_liquid_tick", ComplexBlockHandler.class);

    /**
     * Handles a notification from a neighboring position, such as a change of the signal this
     * block receives.
     */
    public static final ComponentType<NeighborBlockHandler> ON_NEIGHBOUR_CHANGED = ComponentType.of("on_neighbour_changed", NeighborBlockHandler.class);

    /**
     * Applies player placement of the resolved state. Returning {@code false} reports unsuccessful placement.
     */
    public static final ComponentType<PlaceBlockHandler> ON_PLACE = ComponentType.of("on_place", PlaceBlockHandler.class);

    /**
     * Handles a projectile hitting a block.
     */
    public static final ComponentType<ProjectileHitBlockHandler> ON_PROJECTILE_HIT = ComponentType.of("on_projectile_hit", ProjectileHitBlockHandler.class);

    /**
     * Handles a randomly selected tick for a block type with {@link #CAN_RANDOM_TICK} enabled.
     */
    public static final ComponentType<TickBlockHandler> ON_RANDOM_TICK = ComponentType.of("on_random_tick", TickBlockHandler.class);

    /**
     * Runs after this block was replaced by a block of another type, when the change notifies
     * neighbors or was made by a piston. Receives the old block after the new state has been stored.
     */
    public static final ComponentType<BlockRemovedHandler> ON_REMOVE = ComponentType.of("on_remove", BlockRemovedHandler.class);

    /**
     * Reserved for callbacks while an entity stands on a block.
     */
    public static final ComponentType<EntityBlockHandler> ON_STAND_ON = ComponentType.of("on_stand_on", EntityBlockHandler.class);

    /**
     * Handles the start of mining. Creative instant breaking does not call this handler.
     */
    public static final ComponentType<EntityBlockHandler> ON_START_MINING = ComponentType.of("on_start_mining", EntityBlockHandler.class);

    /**
     * Handles a change to either block layer. Receives the resulting primary block
     * with both layers available, including changes made without neighbor updates.
     */
    public static final ComponentType<ComplexBlockHandler> ON_STATE_CHANGED = ComponentType.of("on_state_changed", ComplexBlockHandler.class);

    /**
     * Reserved for callbacks when an entity steps off a block.
     */
    public static final ComponentType<EntityBlockHandler> ON_STEP_OFF = ComponentType.of("on_step_off", EntityBlockHandler.class);

    /**
     * Handles contact with the block supporting a grounded entity.
     */
    public static final ComponentType<EntityBlockHandler> ON_STEP_ON = ComponentType.of("on_step_on", EntityBlockHandler.class);

    /**
     * Handles scheduled or explicitly requested block ticks. The random source may be {@code null}.
     */
    public static final ComponentType<TickBlockHandler> ON_TICK = ComponentType.of("on_tick", TickBlockHandler.class);

    /**
     * How pistons move the block. Defaults to {@link PushReaction#PUSH_PULL}.
     */
    public static final ComponentType<PushReaction> PISTON_PUSH_REACTION = ComponentType.of("piston_push_reaction", PushReaction.class);

    /**
     * Marks blocks that read the analog output signal of the blocks beside them, directly or
     * through a conductor. They are notified whenever such an output changes. Defaults to
     * {@code false}.
     */
    public static final ComponentType<Boolean> READS_ANALOG_OUTPUT_SIGNAL = ComponentType.of("reads_analog_output_signal", Boolean.class);

    /**
     * Determines how a falling block settles on landing.
     */
    public static final ComponentType<FallingBlockPlacementHandler> RESOLVE_FALLING_PLACEMENT = ComponentType.of("resolve_falling_placement", FallingBlockPlacementHandler.class);

    /**
     * Resolves the proposed state before survival, collision and placement checks, without changing the level.
     * Returning {@code null} rejects placement.
     */
    public static final ComponentType<PlacementStateHandler> RESOLVE_PLACEMENT_STATE = ComponentType.of("resolve_placement_state", PlacementStateHandler.class);

    /**
     * Selects the placement destination before resolving and validating the placed state.
     */
    public static final ComponentType<PlacementTargetHandler> RESOLVE_PLACEMENT_TARGET = ComponentType.of("resolve_placement_target", PlacementTargetHandler.class);

    /**
     * Handles spectator interaction without invoking ordinary block or item use.
     * Blocks without this component reject spectator interaction.
     */
    public static final ComponentType<UseBlockHandler> SPECTATOR_USE = ComponentType.of("spectator_use", UseBlockHandler.class);

    /**
     * Starts a falling-block operation.
     */
    public static final ComponentType<ComplexBlockHandler> START_FALLING = ComponentType.of("start_falling", ComplexBlockHandler.class);

    /**
     * The block a mature stem grows beside itself. Only present on stems.
     */
    public static final ComponentType<BlockType> STEM_FRUIT = ComponentType.of("stem_fruit", BlockType.class);

    /**
     * Classifies states that participate in suffocation collision checks.
     */
    public static final ComponentType<BooleanBlockStateHandler> SUFFOCATING = ComponentType.of("suffocating", BooleanBlockStateHandler.class);

    /**
     * Marks blocks that carry redstone wire on top even without a sturdy top face. Defaults to
     * {@code false}.
     */
    public static final ComponentType<Boolean> SUPPORTS_REDSTONE_WIRE = ComponentType.of("supports_redstone_wire", Boolean.class);

    /**
     * Selects and plans trees grown from this block. Absent on blocks that cannot grow trees.
     */
    public static final ComponentType<TreeGrower> TREE_GROWER = ComponentType.of("tree_grower", TreeGrower.class);

    /**
     * Updates the shapes of blocks the block reaches without touching them, after it was placed
     * or removed. Defaults to doing nothing.
     */
    public static final ComponentType<IndirectShapeUpdateHandler> UPDATE_INDIRECT_NEIGHBOUR_SHAPES = ComponentType.of("update_indirect_neighbour_shapes", IndirectShapeUpdateHandler.class);

    /**
     * Returns the state a block should have after a neighbor's state changed. Defaults to keeping
     * the current state.
     */
    public static final ComponentType<ShapeUpdateHandler> UPDATE_SHAPE = ComponentType.of("update_shape", ShapeUpdateHandler.class);

    /**
     * Handles a player or other source using the block.
     */
    public static final ComponentType<UseBlockHandler> USE = ComponentType.of("use", UseBlockHandler.class);
}
