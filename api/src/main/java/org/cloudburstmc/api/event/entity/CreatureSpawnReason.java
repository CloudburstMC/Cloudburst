package org.cloudburstmc.api.event.entity;

/**
 * The reason a living entity is being spawned.
 */
public enum CreatureSpawnReason {
    /**
     * Released from a beehive or bee nest.
     */
    BEEHIVE,
    /**
     * Spawned through breeding.
     */
    BREEDING,
    /**
     * Released from a bucket.
     */
    BUCKET,
    /**
     * Spawned from a constructed copper golem.
     */
    BUILD_COPPERGOLEM,
    /**
     * Spawned from a constructed iron golem.
     */
    BUILD_IRONGOLEM,
    /**
     * Spawned from a constructed snow golem.
     */
    BUILD_SNOWMAN,
    /**
     * Spawned from a constructed wither.
     */
    BUILD_WITHER,
    /**
     * Spawned by a command.
     */
    COMMAND,
    /**
     * Spawned by curing another mob.
     */
    CURED,
    /**
     * Spawned by a plugin.
     */
    CUSTOM,
    /**
     * Spawned without a more specific reason.
     */
    DEFAULT,
    /**
     * Spawned from a spawn egg used by a dispenser.
     */
    DISPENSE_EGG,
    /**
     * Spawned when a mob converts after prolonged submersion.
     */
    DROWNED,
    /**
     * Spawned when an allay duplicates itself.
     */
    DUPLICATION,
    /**
     * Hatched from an egg.
     */
    EGG,
    /**
     * Spawned by an enchantment.
     */
    ENCHANTMENT,
    /**
     * Spawned after an ender pearl is used.
     */
    ENDER_PEARL,
    /**
     * Spawned as a result of an explosion.
     */
    EXPLOSION,
    /**
     * Spawned when a mob converts after exposure to powder snow.
     */
    FROZEN,
    /**
     * Spawned by infecting another mob.
     */
    INFECTION,
    /**
     * Spawned as the passenger of another entity.
     */
    JOCKEY,
    /**
     * Spawned as a result of a lightning strike.
     */
    LIGHTNING,
    /**
     * Spawned when a tadpole becomes a frog.
     */
    METAMORPHOSIS,
    /**
     * Spawned as a mount.
     */
    MOUNT,
    /**
     * Spawned by the level's natural spawning rules.
     */
    NATURAL,
    /**
     * Spawned by a Nether portal.
     */
    NETHER_PORTAL,
    /**
     * Spawned as an ocelot offspring.
     */
    OCELOT_BABY,
    /**
     * Spawned by an ominous item spawner.
     */
    OMINOUS_ITEM_SPAWNER,
    /**
     * Spawned as part of a patrol.
     */
    PATROL,
    /**
     * Spawned when a piglin converts into a zombified piglin.
     */
    PIGLIN_ZOMBIFIED,
    /**
     * Spawned by an active potion effect.
     */
    POTION_EFFECT,
    /**
     * Spawned as part of a raid.
     */
    RAID,
    /**
     * Spawned when a copper golem statue becomes a copper golem.
     */
    REANIMATE,
    /**
     * Spawned by rehydrating a dried ghast.
     */
    REHYDRATION,
    /**
     * Spawned as reinforcement for another mob.
     */
    REINFORCEMENTS,
    /**
     * Spawned as a result of shearing.
     */
    SHEARED,
    /**
     * Restored from a player's shoulder.
     */
    SHOULDER_ENTITY,
    /**
     * Spawned from an infested block.
     */
    SILVERFISH_BLOCK,
    /**
     * Spawned when a slime divides.
     */
    SLIME_SPLIT,
    /**
     * Spawned by a mob spawner.
     */
    SPAWNER,
    /**
     * Spawned by using a spawn egg.
     */
    SPAWNER_EGG,
    /**
     * Spawned by a cast spell.
     */
    SPELL,
    /**
     * Spawned as part of a trap.
     */
    TRAP,
    /**
     * Spawned by a trial spawner.
     */
    TRIAL_SPAWNER,
    /**
     * Spawned while defending a village.
     */
    VILLAGE_DEFENSE,
    /**
     * Spawned while attacking a village.
     */
    VILLAGE_INVASION
}
