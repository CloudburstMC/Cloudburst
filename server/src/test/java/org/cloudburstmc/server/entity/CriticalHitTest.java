package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityEventType;
import org.cloudburstmc.protocol.bedrock.packet.AnimatePacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.EntityEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelSoundEventPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CriticalHitTest {

    private static final Vector3f POSITION = Vector3f.from(8.5f, 80, 8.5f);

    private final List<BedrockPacket> packets = new ArrayList<>();
    private TestPlayer viewer;
    private CloudLivingEntity target;

    @BeforeEach
    void spawnTargetAndViewer() {
        CloudLevel level = HeadlessServer.level();
        this.viewer = TestPlayer.join("CriticalHit", level, POSITION, this.packets::add);
        this.target = (CloudLivingEntity) CloudEntityRegistry.get().create(EntityTypes.ZOMBIE,
                Location.from(POSITION.add(1, 0, 0), level));
        assertTrue(this.target.spawn());
        this.target.spawnTo(this.viewer.getPlayer());
        assertTrue(this.target.getViewers().contains(this.viewer.getPlayer()));

        this.flushPackets();
        this.packets.clear();
    }

    @AfterEach
    void removeTargetAndViewer() {
        if (this.target != null) {
            this.target.close();
        }

        if (this.viewer != null) {
            this.viewer.leave();
        }
    }

    @Test
    void sendsTheVanillaCriticalAnimationPayloadOnTheTarget() {
        this.target.broadcastCriticalHit();
        this.flushPackets();

        List<AnimatePacket> animations = this.criticalAnimations();
        assertEquals(1, animations.size());

        AnimatePacket animation = animations.getFirst();
        assertEquals(this.target.getRuntimeId(), animation.getRuntimeEntityId());
        assertEquals(55f, animation.getData());
        assertEquals(AnimatePacket.SwingSource.NONE, animation.getSwingSource());
    }

    @Test
    void doesNotAddASeparateCriticalSoundPacket() {
        this.target.broadcastCriticalHit();
        this.flushPackets();

        assertEquals(1, this.criticalAnimations().size());
        assertFalse(this.packets.stream().anyMatch(packet -> packet instanceof LevelSoundEventPacket sound
                && sound.getSound() == SoundEvent.ATTACK_CRITICAL));
    }

    @Test
    void broadcastsAFallingAttackCriticalAfterTheTargetIsHurt() {
        CloudPlayer attacker = this.viewer.getPlayer();
        attacker.setGameMode(GameMode.SURVIVAL);
        attacker.setSprinting(false);
        attacker.setFallDistance(1);
        assertFalse(attacker.isOnGround());

        assertTrue(attacker.attack(this.target));
        this.flushPackets();

        EntityEventPacket hurt = this.packets.stream()
                .filter(EntityEventPacket.class::isInstance)
                .map(EntityEventPacket.class::cast)
                .filter(packet -> packet.getRuntimeEntityId() == this.target.getRuntimeId()
                        && packet.getType() == EntityEventType.HURT)
                .findFirst().orElseThrow();
        List<AnimatePacket> animations = this.criticalAnimations();
        assertEquals(1, animations.size());
        assertTrue(this.packets.indexOf(hurt) < this.packets.indexOf(animations.getFirst()));
    }

    private List<AnimatePacket> criticalAnimations() {
        return this.packets.stream()
                .filter(AnimatePacket.class::isInstance)
                .map(AnimatePacket.class::cast)
                .filter(packet -> packet.getAction() == AnimatePacket.Action.CRITICAL_HIT)
                .toList();
    }

    private void flushPackets() {
        this.viewer.tickAfterLevels(HeadlessServer.get().getTick() + 1);
    }
}
