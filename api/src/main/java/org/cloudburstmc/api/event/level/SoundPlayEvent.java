package org.cloudburstmc.api.event.level;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.math.vector.Vector3f;

import java.util.Objects;

/**
 * Called before the server plays a named sound. Cancelling stops the playback.
 */
public class SoundPlayEvent extends CancellableLevelEvent {

    private final Vector3f position;
    private final @Nullable Entity source;
    private SoundPlayback playback;

    /**
     * Creates a sound playback event.
     *
     * @param level    the level where the sound plays
     * @param position the sound origin
     * @param source   the entity making the sound, if known
     * @param playback the initial playback settings
     */
    public SoundPlayEvent(Level level, Vector3f position, @Nullable Entity source, SoundPlayback playback) {
        super(level);
        this.position = Objects.requireNonNull(position, "position");
        this.source = source;
        this.playback = Objects.requireNonNull(playback, "playback");
    }

    /**
     * Returns the sound origin.
     *
     * @return the sound position in the level
     */
    public Vector3f getPosition() {
        return this.position;
    }

    /**
     * Returns the entity making the sound, if known.
     *
     * @return the sound source, or {@code null} if no entity was associated with it
     */
    public @Nullable Entity getSource() {
        return this.source;
    }

    /**
     * Returns the sound and its current playback settings.
     *
     * @return the playback settings
     */
    public SoundPlayback getPlayback() {
        return this.playback;
    }

    /**
     * Changes the volume without changing the other playback settings.
     *
     * @param volume the finite, non-negative volume multiplier
     */
    public void setVolume(float volume) {
        SoundPlayback playback = this.playback;
        this.playback = new SoundPlayback(playback.sound(), volume, playback.pitch(), playback.repeatCount(), playback.ignoreDistance(), playback.startOffset());
    }
}
