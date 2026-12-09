package org.cloudburstmc.server.network;

import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.EventManager;
import org.cloudburstmc.api.event.level.SoundPlayEvent;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.sound.SoundAttachOptions;
import org.cloudburstmc.protocol.bedrock.packet.PlaySoundPacket;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class SoundDispatcherTest {

    @Test
    void cancellingAMissedSwingSoundPreventsItsPacket() {
        Entity source = InterfaceProxy.create(Entity.class);
        Vector3f position = Vector3f.from(2, 64, 3);
        SoundPlayback playback = new SoundPlayback(SoundTypes.GAME_PLAYER_ATTACK_NODAMAGE, 1, 1);
        List<SoundPlayEvent> events = new ArrayList<>();
        List<PlaySoundPacket> packets = new ArrayList<>();
        Level level = level(event -> {
            events.add(event);
            event.cancellation().cancel();
        });

        SoundDispatcher.play(level, position, source, playback, packets::add);

        assertEquals(1, events.size());
        SoundPlayEvent event = events.getFirst();
        assertSame(level, event.getLevel());
        assertSame(source, event.getSource());
        assertEquals(position, event.getPosition());
        assertEquals(playback, event.getPlayback());
        assertTrue(packets.isEmpty());
    }

    @Test
    void usesTheEventVolumeWithoutChangingOtherPlaybackSettings() {
        SoundPlayback playback = new SoundPlayback(SoundTypes.RANDOM_BREAK, 1, 0.8f, 2, true, 3);
        List<PlaySoundPacket> packets = new ArrayList<>();
        Level level = level(event -> event.setVolume(0.25f));

        SoundDispatcher.play(level, Vector3f.ZERO, null, playback, packets::add);

        assertEquals(1, packets.size());
        PlaySoundPacket packet = packets.getFirst();
        assertEquals("random.break", packet.getSound());
        assertEquals(0.25f, packet.getVolume());
        assertEquals(0.8f, packet.getPitch());
        assertEquals(2, packet.getLoopCount());
        assertTrue(packet.isBypassListenerRangeCheck());
        assertEquals(Float.valueOf(3), packet.getPlaybackPositionSeconds());
    }

    @Test
    void entitySoundsFollowTheirSource() {
        Entity source = InterfaceProxy.create(Entity.class, Map.of("getUniqueId", 42L));
        List<PlaySoundPacket> packets = new ArrayList<>();

        SoundDispatcher.play(level(_ -> {}), Vector3f.ZERO, source,
                new SoundPlayback(SoundTypes.RANDOM_BREAK, 1, 1), packets::add);

        SoundAttachOptions attachment = packets.getFirst().getSoundAttachOptions();
        assertNotNull(attachment);
        assertEquals(42L, attachment.getEntityToAttachToRuntimeId());
    }

    @Test
    void positionalSoundsHaveNoEntityAttachment() {
        List<PlaySoundPacket> packets = new ArrayList<>();

        SoundDispatcher.play(level(_ -> {}), Vector3f.ZERO, null,
                new SoundPlayback(SoundTypes.RANDOM_BREAK, 1, 1), packets::add);

        assertNull(packets.getFirst().getSoundAttachOptions());
    }

    private static Level level(Consumer<SoundPlayEvent> listener) {
        EventManager events = InterfaceProxy.create(EventManager.class, (_, method, arguments) -> {
            if (method.getName().equals("fire")) {
                listener.accept((SoundPlayEvent) arguments[0]);
            }
            return null;
        });
        Server server = InterfaceProxy.create(Server.class, Map.of("getEventManager", events));
        return InterfaceProxy.create(Level.class, Map.of("getServer", server));
    }
}
