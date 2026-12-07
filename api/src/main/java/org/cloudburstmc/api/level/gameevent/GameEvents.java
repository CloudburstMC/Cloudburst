package org.cloudburstmc.api.level.gameevent;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.internal.BuiltInTypeCatalog;
import org.cloudburstmc.api.util.Identifier;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.cloudburstmc.api.level.gameevent.GameEventTags.IGNORE_VIBRATIONS_SNEAKING;
import static org.cloudburstmc.api.level.gameevent.GameEventTags.VIBRATIONS;

/**
 * Built-in game events.
 */
@UtilityClass
public class GameEvents {
    private static final BuiltInTypeCatalog<GameEvent> EVENTS = BuiltInTypeCatalog.create(GameEvent::getId);

    public static final GameEvent BLOCK_ACTIVATE = event("block_activate", 10, VIBRATIONS);
    public static final GameEvent BLOCK_ATTACH = event("block_attach", 10, VIBRATIONS);
    public static final GameEvent BLOCK_CHANGE = event("block_change", 11, VIBRATIONS);
    public static final GameEvent BLOCK_CLOSE = event("block_close", 9, VIBRATIONS);
    public static final GameEvent BLOCK_DEACTIVATE = event("block_deactivate", 9, VIBRATIONS);
    public static final GameEvent BLOCK_DESTROY = event("block_destroy", 12, VIBRATIONS);
    public static final GameEvent BLOCK_DETACH = event("block_detach", 9, VIBRATIONS);
    public static final GameEvent BLOCK_OPEN = event("block_open", 10, VIBRATIONS);
    public static final GameEvent BLOCK_PLACE = event("block_place", 13, VIBRATIONS);
    public static final GameEvent BOUNCE = event("bounce", 2, VIBRATIONS);
    public static final GameEvent CONTAINER_CLOSE = event("container_close", 9, VIBRATIONS);
    public static final GameEvent CONTAINER_OPEN = event("container_open", 10, VIBRATIONS);
    public static final GameEvent DRINK = event("drink", 8, VIBRATIONS);
    public static final GameEvent EAT = event("eat", 8, VIBRATIONS);
    public static final GameEvent ELYTRA_GLIDE = event("elytra_glide", 4, VIBRATIONS);
    public static final GameEvent ENTITY_DAMAGE = event("entity_damage", 7, VIBRATIONS);
    public static final GameEvent ENTITY_DIE = event("entity_die", 15, VIBRATIONS);
    public static final GameEvent ENTITY_DISMOUNT = event("entity_dismount", 5, VIBRATIONS);
    public static final GameEvent ENTITY_INTERACT = event("entity_interact", 6, VIBRATIONS);
    public static final GameEvent ENTITY_MOUNT = event("entity_mount", 6, VIBRATIONS);
    public static final GameEvent ENTITY_PLACE = event("entity_place", 14, VIBRATIONS);
    public static final GameEvent ENTITY_ACTION = event("entity_action", 4, VIBRATIONS);
    public static final GameEvent EQUIP = event("equip", 5, VIBRATIONS);
    public static final GameEvent EXPLODE = event("explode", 15, VIBRATIONS);
    public static final GameEvent FLAP = event("flap", 1, VIBRATIONS);
    public static final GameEvent FLUID_PICKUP = event("fluid_pickup", 12, VIBRATIONS);
    public static final GameEvent FLUID_PLACE = event("fluid_place", 13, VIBRATIONS);
    public static final GameEvent HIT_GROUND = event("hit_ground", 2, VIBRATIONS, IGNORE_VIBRATIONS_SNEAKING);
    public static final GameEvent INSTRUMENT_PLAY = event("instrument_play", 3, VIBRATIONS);
    public static final GameEvent ITEM_INTERACT_FINISH = event("item_interact_finish", 3, VIBRATIONS, IGNORE_VIBRATIONS_SNEAKING);
    public static final GameEvent ITEM_INTERACT_START = event("item_interact_start", 0, IGNORE_VIBRATIONS_SNEAKING);
    public static final GameEvent JUKEBOX_PLAY = event("jukebox_play", 10, 0);
    public static final GameEvent JUKEBOX_STOP_PLAY = event("jukebox_stop_play", 10, 0);
    public static final GameEvent LIGHTNING_STRIKE = event("lightning_strike", 14, VIBRATIONS);
    public static final GameEvent NOTE_BLOCK_PLAY = event("note_block_play", 10, VIBRATIONS);
    public static final GameEvent PRIME_FUSE = event("prime_fuse", 10, VIBRATIONS);
    public static final GameEvent PROJECTILE_LAND = event("projectile_land", 2, VIBRATIONS);
    public static final GameEvent PROJECTILE_SHOOT = event("projectile_shoot", 3, VIBRATIONS, IGNORE_VIBRATIONS_SNEAKING);
    public static final GameEvent SCULK_SENSOR_TENDRILS_CLICKING = event("sculk_sensor_tendrils_clicking", 0);
    public static final GameEvent SHEAR = event("shear", 6, VIBRATIONS);
    public static final GameEvent SHRIEK = event("shriek", 32, 0);
    public static final GameEvent SPLASH = event("splash", 2, VIBRATIONS);
    public static final GameEvent STEP = event("step", 1, VIBRATIONS, IGNORE_VIBRATIONS_SNEAKING);
    public static final GameEvent SWIM = event("swim", 1, VIBRATIONS, IGNORE_VIBRATIONS_SNEAKING);
    public static final GameEvent TELEPORT = event("teleport", 14, VIBRATIONS);
    public static final GameEvent UNEQUIP = event("unequip", 4, VIBRATIONS);
    public static final GameEvent RESONATE_1 = event("resonate_1", 1, VIBRATIONS);
    public static final GameEvent RESONATE_2 = event("resonate_2", 2, VIBRATIONS);
    public static final GameEvent RESONATE_3 = event("resonate_3", 3, VIBRATIONS);
    public static final GameEvent RESONATE_4 = event("resonate_4", 4, VIBRATIONS);
    public static final GameEvent RESONATE_5 = event("resonate_5", 5, VIBRATIONS);
    public static final GameEvent RESONATE_6 = event("resonate_6", 6, VIBRATIONS);
    public static final GameEvent RESONATE_7 = event("resonate_7", 7, VIBRATIONS);
    public static final GameEvent RESONATE_8 = event("resonate_8", 8, VIBRATIONS);
    public static final GameEvent RESONATE_9 = event("resonate_9", 9, VIBRATIONS);
    public static final GameEvent RESONATE_10 = event("resonate_10", 10, VIBRATIONS);
    public static final GameEvent RESONATE_11 = event("resonate_11", 11, VIBRATIONS);
    public static final GameEvent RESONATE_12 = event("resonate_12", 12, VIBRATIONS);
    public static final GameEvent RESONATE_13 = event("resonate_13", 13, VIBRATIONS);
    public static final GameEvent RESONATE_14 = event("resonate_14", 14, VIBRATIONS);
    public static final GameEvent RESONATE_15 = event("resonate_15", 15, VIBRATIONS);

    /**
     * Returns the built-in game event with an identifier.
     *
     * @param id the identifier
     * @return the game event, or empty when none is built in
     */
    public static Optional<GameEvent> get(Identifier id) {
        return EVENTS.get(id);
    }

    /**
     * Returns every built-in game event.
     *
     * @return the game events
     */
    public static List<GameEvent> values() {
        return EVENTS.values();
    }

    /**
     * Returns the resonance game event that amethyst emits for a vibration frequency.
     *
     * @param frequency the frequency from {@code 1} to {@code 15}
     * @return the resonance game event
     */
    public static GameEvent resonance(int frequency) {
        return switch (frequency) {
            case 1 -> RESONATE_1;
            case 2 -> RESONATE_2;
            case 3 -> RESONATE_3;
            case 4 -> RESONATE_4;
            case 5 -> RESONATE_5;
            case 6 -> RESONATE_6;
            case 7 -> RESONATE_7;
            case 8 -> RESONATE_8;
            case 9 -> RESONATE_9;
            case 10 -> RESONATE_10;
            case 11 -> RESONATE_11;
            case 12 -> RESONATE_12;
            case 13 -> RESONATE_13;
            case 14 -> RESONATE_14;
            case 15 -> RESONATE_15;
            default -> throw new IllegalArgumentException("frequency must be between 1 and 15");
        };
    }

    private static GameEvent event(String id, int vibrationLevel, GameEventTag... tags) {
        return event(id, GameEvent.DEFAULT_RANGE, vibrationLevel, tags);
    }

    private static GameEvent event(String id, int range, int vibrationLevel, GameEventTag... tags) {
        return EVENTS.register(new GameEvent(Identifier.parse(id), range, vibrationLevel, Set.of(tags)));
    }
}
