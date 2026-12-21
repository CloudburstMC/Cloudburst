package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CushionBreakTest {

    @Test
    void breakingSendsParticlesRemovalDropAndDeathSoundInOrder() {
        CloudLevel level = HeadlessServer.level();
        Vector3i floor = Vector3i.from(24, 79, 24);
        Vector3f position = floor.toFloat().add(0.5f, 1, 0.5f);
        List<BedrockPacket> packets = new ArrayList<>();
        TestPlayer connection = TestPlayer.join("CushionBreak", level, position.add(0, 0, -2), packets::add);
        BlockState previous = level.getBlockState(floor);
        EntityCushion cushion = (EntityCushion) CloudEntityRegistry.get().create(EntityTypes.CUSHION,
                Location.from(position, level));

        try {
            level.setBlockState(floor, BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            assertTrue(cushion.spawnOnSurface());
            connection.tickAfterLevels(HeadlessServer.get().getTick() + 1);
            packets.clear();

            cushion.kill();
            connection.tickAfterLevels(HeadlessServer.get().getTick() + 2);

            List<BedrockPacket> effects = packets.stream()
                    .filter(packet -> packet instanceof LevelEventPacket effect
                            && effect.getType() == LevelEvent.PARTICLE_DESTROY_BLOCK_NO_SOUND
                            || packet instanceof RemoveEntityPacket removal && removal.getUniqueEntityId() == cushion.getUniqueId()
                            || packet instanceof AddItemEntityPacket
                            || packet instanceof LevelSoundEventPacket sound && sound.getEntityUniqueId() == cushion.getUniqueId())
                    .toList();
            assertEquals(4, effects.size());
            LevelEventPacket particles = assertInstanceOf(LevelEventPacket.class, effects.get(0));
            assertInstanceOf(RemoveEntityPacket.class, effects.get(1));
            AddItemEntityPacket drop = assertInstanceOf(AddItemEntityPacket.class, effects.get(2));
            LevelSoundEventPacket sound = assertInstanceOf(LevelSoundEventPacket.class, effects.get(3));

            assertEquals(position.add(0, cushion.getHeight() / 2, 0), particles.getPosition());
            assertEquals(position.add(0, 0.125f, 0), drop.getPosition());
            assertEquals(1, drop.getItemInHand().getCount());
            assertEquals(0.2f, drop.getMotion().getY(), 0.00001f);
            assertEquals(SoundEvent.DEATH, sound.getSound());
            assertEquals("minecraft:cushion", sound.getIdentifier());
            assertEquals(particles.getPosition(), sound.getPosition());
        } finally {
            for (BedrockPacket packet : packets) {
                if (packet instanceof AddItemEntityPacket item) {
                    Entity dropped = level.getEntityByRuntimeId(item.getRuntimeEntityId());
                    if (dropped != null) {
                        dropped.close();
                    }
                }
            }

            cushion.close();
            connection.leave();
            level.setBlockState(floor, previous, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }
}
