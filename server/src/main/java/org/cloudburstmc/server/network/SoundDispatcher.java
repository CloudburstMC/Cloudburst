package org.cloudburstmc.server.network;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.level.SoundPlayEvent;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.sound.SoundAttachOptions;
import org.cloudburstmc.protocol.bedrock.packet.PlaySoundPacket;

import java.util.function.Consumer;

@UtilityClass
public class SoundDispatcher {

    public static void play(Level level, Vector3f position, @Nullable Entity source, SoundPlayback playback, Consumer<PlaySoundPacket> send) {
        SoundPlayEvent event = new SoundPlayEvent(level, position, source, playback);
        level.getServer().getEventManager().fire(event);
        if (!event.cancellation().isCancelled()) {
            PlaySoundPacket packet = SoundPacketFactory.play(event.getPlayback(), position);
            if (source != null) {
                packet.setSoundAttachOptions(new SoundAttachOptions(source.getUniqueId()));
            }
            send.accept(packet);
        }
    }
}
