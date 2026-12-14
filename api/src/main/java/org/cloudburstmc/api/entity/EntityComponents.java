package org.cloudburstmc.api.entity;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.component.ComponentType;
import org.cloudburstmc.api.entity.component.*;

/**
 * Standard components for configuring entity behavior per {@link EntityType}.
 */
@UtilityClass
public class EntityComponents {

    /**
     * Delay in ticks after dismounting before an entity can mount through interaction.
     * Defaults to {@code 60}. Players use {@code 0}.
     */
    public static final ComponentType<Integer> BOARDING_COOLDOWN = ComponentType.of("entity_boarding_cooldown", Integer.class);

    /**
     * Defines the liquids an entity floats in and its flotation settings.
     * Absent on entity types without buoyancy.
     */
    public static final ComponentType<Buoyancy> BUOYANCY = ComponentType.of("buoyancy", Buoyancy.class);

    /**
     * Whether this entity type can receive a custom name tag.
     */
    public static final ComponentType<BooleanEntityHandler> CAN_BE_NAMED = ComponentType.of("entity_can_be_named", BooleanEntityHandler.class);

    /**
     * Whether powder snow slows this entity's movement.
     */
    public static final ComponentType<BooleanEntityHandler> CAN_BE_SLOWED_BY_POWDER_SNOW = ComponentType.of("entity_can_be_slowed_by_powder_snow", BooleanEntityHandler.class);

    /**
     * Whether stepping on brittle ice can crack it.
     */
    public static final ComponentType<BooleanEntityHandler> CAN_BREAK_BRITTLE_ICE = ComponentType.of("entity_can_break_brittle_ice", BooleanEntityHandler.class);

    /**
     * Whether this entity type is susceptible to freezing.
     */
    public static final ComponentType<BooleanEntityHandler> CAN_FREEZE = ComponentType.of("entity_can_freeze", BooleanEntityHandler.class);

    /**
     * Whether entities of this type can receive the freezing status effect.
     */
    public static final ComponentType<BooleanEntityHandler> CAN_RECEIVE_FREEZING_EFFECT = ComponentType.of("entity_can_receive_freezing_effect", BooleanEntityHandler.class);

    /**
     * Whether entities of this type can stand on powder snow without leather boots.
     */
    public static final ComponentType<BooleanEntityHandler> CAN_WALK_ON_POWDER_SNOW = ComponentType.of("entity_can_walk_on_powder_snow", BooleanEntityHandler.class);

    /**
     * Returns the base melee attack damage this entity deals.
     */
    public static final ComponentType<FloatEntityHandler> GET_ATTACK_DAMAGE = ComponentType.of("entity_get_attack_damage", FloatEntityHandler.class);

    /**
     * Returns the multiplier applied to freezing damage for this entity type.
     */
    public static final ComponentType<FloatEntityHandler> GET_FREEZING_DAMAGE_MULTIPLIER = ComponentType.of("entity_get_freezing_damage_multiplier", FloatEntityHandler.class);

    /**
     * Resolves the interaction prompt available to a viewing player.
     * Defaults to no prompt.
     */
    public static final ComponentType<InteractionPromptEntityHandler> GET_INTERACTION_PROMPT = ComponentType.of("entity_get_interaction_prompt", InteractionPromptEntityHandler.class);

    /**
     * Resolves the item representing an entity when it is picked.
     */
    public static final ComponentType<PickItemEntityHandler> GET_PICK_ITEM = ComponentType.of("entity_get_pick_item", PickItemEntityHandler.class);

    /**
     * Default base damage for newly created projectiles.
     */
    public static final ComponentType<FloatEntityHandler> GET_PROJECTILE_BASE_DAMAGE = ComponentType.of("entity_get_projectile_base_damage", FloatEntityHandler.class);

    /**
     * Resolves the damage type used by this projectile type.
     */
    public static final ComponentType<DamageTypeEntityHandler> GET_PROJECTILE_DAMAGE_TYPE = ComponentType.of("entity_get_projectile_damage_type", DamageTypeEntityHandler.class);

    /**
     * Resolves the initial item for a mob's empty main hand before its spawn event.
     */
    public static final ComponentType<SpawnMainHandHandler> GET_SPAWN_MAIN_HAND_ITEM = ComponentType.of("entity_get_spawn_main_hand_item", SpawnMainHandHandler.class);

    /**
     * Whether an entity is undead for potion effects and combat.
     */
    public static final ComponentType<BooleanEntityHandler> IS_UNDEAD = ComponentType.of("entity_is_undead", BooleanEntityHandler.class);

    /**
     * Called when a player interacts with this entity.
     */
    public static final ComponentType<InteractEntityHandler> ON_INTERACT = ComponentType.of("entity_on_interact", InteractEntityHandler.class);

    /**
     * Optional behavior run after a live entity's normal tick.
     */
    public static final ComponentType<TickEntityHandler> ON_TICK = ComponentType.of("entity_on_tick", TickEntityHandler.class);

    /**
     * Conversion properties for zombie types exposed to powder snow.
     * Without this component, the type does not convert from powder snow.
     */
    public static final ComponentType<ZombieConversionProperties> POWDER_SNOW_CONVERSION = ComponentType.of("entity_powder_snow_conversion", ZombieConversionProperties.class);

    /**
     * Whether this entity prevents a nearby player from resting.
     */
    public static final ComponentType<RestPreventionHandler> PREVENTS_PLAYER_REST = ComponentType.of("entity_prevents_player_rest", RestPreventionHandler.class);

    /**
     * Whether Bane of Arthropods deals bonus damage and applies slowness to this entity type.
     */
    public static final ComponentType<BooleanEntityHandler> SENSITIVE_TO_BANE_OF_ARTHROPODS = ComponentType.of("entity_sensitive_to_bane_of_arthropods", BooleanEntityHandler.class);
}
