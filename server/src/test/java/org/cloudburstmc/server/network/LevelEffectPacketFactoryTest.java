package org.cloudburstmc.server.network;

import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.level.BlockEffect;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelSoundEventPacket;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LevelEffectPacketFactoryTest {

    private static final Vector3i POSITION = Vector3i.from(-71, 99, -47);

    @Test
    void theFirstIceCrackUsesSilentDestructionParticlesAndASeparateCrackSound() {
        BlockTestRegistry.ensureInitialized();
        List<BedrockPacket> packets = LevelEffectPacketFactory.blockEffect(POSITION, BlockStates.BRITTLE_ICE, BlockEffect.CRACK_WITH_PARTICLES);

        assertEquals(2, packets.size());
        LevelEventPacket particles = assertInstanceOf(LevelEventPacket.class, packets.getFirst());
        LevelSoundEventPacket sound = assertInstanceOf(LevelSoundEventPacket.class, packets.getLast());
        int stateId = BlockPalette.INSTANCE.network().getDefinition(BlockStates.BRITTLE_ICE).getRuntimeId();
        assertEquals(-476954495, stateId);
        assertSame(LevelEvent.PARTICLE_DESTROY_BLOCK_NO_SOUND, particles.getType());
        assertEquals(POSITION.toFloat().add(0.5f, 0.5f, 0.5f), particles.getPosition());
        assertEquals(stateId, particles.getData());
        assertSame(SoundEvent.CRACK, sound.getSound());
        assertEquals(POSITION.toFloat(), sound.getPosition());
        assertEquals(stateId, sound.getExtraData());
        assertEquals("", sound.getIdentifier());
        assertEquals(-1, sound.getEntityUniqueId());
    }

    @Test
    void intermediateCracksDoNotEmitParticles() {
        BlockTestRegistry.ensureInitialized();
        List<BedrockPacket> packets = LevelEffectPacketFactory.blockEffect(POSITION, BlockStates.BRITTLE_ICE, BlockEffect.CRACK);

        assertEquals(1, packets.size());
        assertSame(SoundEvent.CRACK, assertInstanceOf(LevelSoundEventPacket.class, packets.getFirst()).getSound());
    }

    @Test
    void breakingUsesTheBlockSoundWithoutDoublingTheParticleSound() {
        BlockTestRegistry.ensureInitialized();
        List<BedrockPacket> packets = LevelEffectPacketFactory.blockEffect(POSITION, BlockStates.BRITTLE_ICE, BlockEffect.BREAK);

        assertEquals(2, packets.size());
        assertSame(LevelEvent.PARTICLE_DESTROY_BLOCK_NO_SOUND,
                assertInstanceOf(LevelEventPacket.class, packets.getFirst()).getType());
        assertSame(SoundEvent.BREAK, assertInstanceOf(LevelSoundEventPacket.class, packets.getLast()).getSound());
    }

    @Test
    void particlesCanBePlayedWithoutAnySound() {
        BlockTestRegistry.ensureInitialized();
        List<BedrockPacket> packets = LevelEffectPacketFactory.blockEffect(POSITION, BlockStates.BRITTLE_ICE, BlockEffect.BREAK_PARTICLES);

        assertEquals(1, packets.size());
        assertSame(LevelEvent.PARTICLE_DESTROY_BLOCK_NO_SOUND,
                assertInstanceOf(LevelEventPacket.class, packets.getFirst()).getType());
    }
}
