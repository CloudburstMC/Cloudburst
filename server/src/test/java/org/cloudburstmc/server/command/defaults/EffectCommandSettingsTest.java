package org.cloudburstmc.server.command.defaults;

import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EffectCommandSettingsTest {

    @Test
    void omittedDurationRemainsFifteenSecondsEvenForInstantEffects() {
        for (EffectType type : new EffectType[]{EffectTypes.SPEED, EffectTypes.INSTANT_HEALTH, EffectTypes.INSTANT_DAMAGE}) {
            PotionEffect effect = EffectCommand.commandEffect(type, null, null, true);
            assertSame(type, effect.getType());
            assertEquals(300, effect.getDuration());
            assertEquals(0, effect.getAmplifier());
            assertFalse(effect.isAmbient());
            assertTrue(effect.hasParticles());
        }
    }

    @Test
    void explicitDurationConvertsSecondsOnlyForOngoingEffects() {
        assertEquals(140, EffectCommand.commandEffect(EffectTypes.SPEED, 7, 0, true).getDuration());
        assertEquals(7, EffectCommand.commandEffect(EffectTypes.INSTANT_HEALTH, 7, 0, true).getDuration());
        assertEquals(7, EffectCommand.commandEffect(EffectTypes.INSTANT_DAMAGE, 7, 0, true).getDuration());
        assertEquals(20_000_000, EffectCommand.commandEffect(EffectTypes.SPEED, 1_000_000, 255, false).getDuration());
    }

    @Test
    void zeroDurationRetainsRemovalSentinelAndOptionalSettings() {
        for (EffectType type : new EffectType[]{EffectTypes.SPEED, EffectTypes.INSTANT_HEALTH}) {
            PotionEffect effect = EffectCommand.commandEffect(type, 0, 255, false);
            assertEquals(0, effect.getDuration());
            assertEquals(255, effect.getAmplifier());
            assertFalse(effect.hasParticles());
        }
    }
}
