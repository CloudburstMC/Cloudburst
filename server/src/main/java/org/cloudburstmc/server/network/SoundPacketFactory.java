package org.cloudburstmc.server.network;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.packet.LevelSoundEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlaySoundPacket;
import org.cloudburstmc.protocol.bedrock.packet.StopSoundPacket;

import java.util.Objects;

/**
 * Encodes named sounds and entity sound events.
 */
@UtilityClass
public class SoundPacketFactory {

    public static LevelSoundEventPacket entityEvent(Entity entity, Vector3f position, SoundEvent sound) {
        Objects.requireNonNull(entity, "entity");
        validatePosition(position);
        LevelSoundEventPacket packet = new LevelSoundEventPacket();
        packet.setSound(Objects.requireNonNull(sound, "sound"));
        packet.setPosition(position);
        packet.setIdentifier(entity.getType().getId().toString());
        packet.setEntityUniqueId(entity.getUniqueId());
        packet.setExtraData(-1);
        return packet;
    }

    public static PlaySoundPacket play(SoundPlayback playback, Vector3f position) {
        Objects.requireNonNull(playback, "playback");
        validatePosition(position);

        PlaySoundPacket packet = new PlaySoundPacket();
        packet.setSound(soundName(playback.sound()));
        packet.setPosition(position);
        packet.setVolume(playback.volume());
        packet.setPitch(playback.pitch());
        packet.setLoopCount(playback.repeatCount());
        packet.setBypassListenerRangeCheck(playback.ignoreDistance());
        if (playback.startOffset() > 0) {
            packet.setPlaybackPositionSeconds(playback.startOffset());
        }

        return packet;
    }

    public static StopSoundPacket stop(SoundType sound) {
        StopSoundPacket packet = new StopSoundPacket();
        packet.setSoundName(soundName(sound));
        return packet;
    }

    public static StopSoundPacket stopAll() {
        StopSoundPacket packet = new StopSoundPacket();
        packet.setSoundName("");
        packet.setStoppingAllSound(true);
        return packet;
    }

    private static String soundName(SoundType sound) {
        Identifier id = Objects.requireNonNull(sound, "sound").getId();
        return "minecraft".equals(id.getNamespace()) ? id.getName() : id.toString();
    }

    private static void validatePosition(Vector3f position) {
        Objects.requireNonNull(position, "position");
        if (!Float.isFinite(position.getX()) || !Float.isFinite(position.getY()) || !Float.isFinite(position.getZ())) {
            throw new IllegalArgumentException("Sound position must be finite");
        }
    }
}
