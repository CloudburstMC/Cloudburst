package org.cloudburstmc.server.dispenser;

import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.random.RandomGenerator;

/**
 * The sound a block plays when it shoots a projectile.
 */
@FunctionalInterface
public interface DispenseSound {

    /**
     * Plays the sound.
     *
     * @param level    the level
     * @param position where the sound plays
     * @param random   the random source of the dispense
     */
    void play(CloudLevel level, Vector3f position, RandomGenerator random);

    /**
     * Plays a sound through a level event.
     *
     * @param event the level event
     * @return the sound
     */
    static DispenseSound levelEvent(LevelEvent event) {
        return (level, position, random) -> level.addLevelEvent(position, event, 0);
    }

    /**
     * Plays a sound through a level sound event.
     *
     * @param event the sound event
     * @return the sound
     */
    static DispenseSound soundEvent(SoundEvent event) {
        return (level, position, random) -> level.addLevelSoundEvent(position, event);
    }

    /**
     * Plays a sound through a level sound event made by an entity type.
     *
     * @param event  the sound event
     * @param entity the identifier of the entity type making the sound
     * @return the sound
     */
    static DispenseSound soundEvent(SoundEvent event, String entity) {
        Identifier identifier = Identifier.parse(entity);
        return (level, position, random) -> level.addLevelSoundEvent(position, event, -1, identifier, false, false);
    }

    /**
     * Plays a sound at a fixed volume and pitch.
     *
     * @param sound  the sound
     * @param volume the volume
     * @param pitch  the pitch
     * @return the sound
     */
    static DispenseSound of(SoundType sound, float volume, float pitch) {
        return (level, position, random) -> level.playSound(position, sound, volume, pitch);
    }
}
