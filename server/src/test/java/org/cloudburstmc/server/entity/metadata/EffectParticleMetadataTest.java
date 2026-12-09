package org.cloudburstmc.server.entity.metadata;

import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EffectParticleMetadataTest {

    @Test
    void freezingUsesTheCapturedVisibleEffectValue() {
        assertEquals(76L, EffectParticleMetadata.encode(List.of(new PotionEffect(EffectTypes.FREEZING, 900, 0))));
    }

    @Test
    void ambientFreezingSetsTheLowBit() {
        assertEquals(77L, EffectParticleMetadata.encode(List.of(new PotionEffect(EffectTypes.FREEZING, 900, 0, true, true))));
    }

    @Test
    void hiddenEffectsDoNotCreateParticles() {
        assertEquals(0L, EffectParticleMetadata.encode(List.of(new PotionEffect(EffectTypes.FREEZING, 900, 0, false, false))));
    }

    @Test
    void removingAllEffectsClearsTheParticleMetadata() {
        assertEquals(0L, EffectParticleMetadata.encode(List.of()));
    }

    @Test
    void multipleEffectsUseStableSevenBitGroups() {
        PotionEffect speed = new PotionEffect(EffectTypes.SPEED, 100, 0);
        PotionEffect freezing = new PotionEffect(EffectTypes.FREEZING, 100, 0);

        assertEquals(2L << 7 | 76, EffectParticleMetadata.encode(List.of(speed, freezing)));
        assertEquals(EffectParticleMetadata.encode(List.of(speed, freezing)), EffectParticleMetadata.encode(List.of(freezing, speed)));
    }

    @Test
    void visibleEffectsAreLimitedToEight() {
        List<PotionEffect> effects = List.of(EffectTypes.SPEED, EffectTypes.SLOWNESS, EffectTypes.HASTE, EffectTypes.MINING_FATIGUE,
                EffectTypes.STRENGTH, EffectTypes.JUMP_BOOST, EffectTypes.NAUSEA, EffectTypes.REGENERATION, EffectTypes.FREEZING)
                .stream().map(type -> new PotionEffect(type, 100, 0)).toList();

        long packed = EffectParticleMetadata.encode(effects);

        assertEquals(0, packed >>> 56);
        assertEquals(20, packed & 127);
    }
}
