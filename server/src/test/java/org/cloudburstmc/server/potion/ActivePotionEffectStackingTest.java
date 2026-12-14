package org.cloudburstmc.server.potion;

import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.network.NetworkUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ActivePotionEffectStackingTest {

    @Test
    void copiesIncludeIndependentSuppressedEffects() {
        ActivePotionEffect original = effect(100, 0);
        original.update(new PotionEffect(EffectTypes.SPEED, 40, 1));

        ActivePotionEffect copy = original.copy();

        assertNotSame(original, copy);
        assertEquals(original.save(), copy.save());

        copy.decreaseDuration(40);

        assertEquals(0, copy.getAmplifier());
        assertEquals(60, copy.getDuration());
        assertEquals(1, original.getAmplifier());
        assertEquals(40, original.getDuration());
    }

    @Test
    void weakerLongerEffectResumesWithItsRemainingDuration() {
        ActivePotionEffect effect = effect(200, 0);
        assertTrue(effect.update(new PotionEffect(EffectTypes.SPEED, 40, 1)));

        for (int tick = 0; tick < 39; tick++) {
            assertFalse(effect.decreaseDuration(1));
        }

        assertEquals(1, effect.getAmplifier());
        assertTrue(effect.decreaseDuration(1));
        assertEquals(0, effect.getAmplifier());
        assertEquals(160, effect.getDuration());
    }

    @Test
    void weakerEffectCanBeAppliedWhileStrongerEffectIsActive() {
        ActivePotionEffect effect = effect(40, 2);
        assertFalse(effect.update(new PotionEffect(EffectTypes.SPEED, 100, 1)));

        assertTrue(effect.decreaseDuration(40));
        assertEquals(1, effect.getAmplifier());
        assertEquals(60, effect.getDuration());
    }

    @Test
    void expiredSuppressedEffectsDoNotResume() {
        ActivePotionEffect effect = effect(20, 0);
        effect.update(new PotionEffect(EffectTypes.SPEED, 40, 1));

        assertFalse(effect.decreaseDuration(40));
        assertEquals(0, effect.getDuration());
        assertEquals(1, effect.getAmplifier());
    }

    @Test
    void infiniteSuppressedEffectResumesWithoutLosingDuration() {
        ActivePotionEffect effect = effect(PotionEffect.INFINITE_DURATION, 0);
        effect.update(new PotionEffect(EffectTypes.SPEED, 40, 1));

        assertTrue(effect.decreaseDuration(40));
        assertTrue(effect.isInfinite());
        assertEquals(0, effect.getAmplifier());
    }

    @Test
    void trialUpdateDoesNotMutateTheOriginalChain() {
        ActivePotionEffect effect = effect(200, 0);
        effect.update(new PotionEffect(EffectTypes.SPEED, 40, 1));
        ActivePotionEffect trial = effect.copy();
        trial.update(new PotionEffect(EffectTypes.SPEED, 10, 2));
        trial.decreaseDuration(10);

        assertEquals(40, effect.getDuration());
        assertEquals(1, effect.getAmplifier());
        assertTrue(effect.decreaseDuration(40));
        assertEquals(160, effect.getDuration());
    }

    @Test
    void persistenceKeepsTheSuppressedChain() {
        ActivePotionEffect effect = effect(200, 0);
        effect.update(new PotionEffect(EffectTypes.SPEED, 40, 1));

        ActivePotionEffect restored = ActivePotionEffect.load(effect.save());
        assertEquals(effect.snapshot(), restored.snapshot());
        assertTrue(restored.decreaseDuration(40));
        assertEquals(0, restored.getAmplifier());
        assertEquals(160, restored.getDuration());
    }

    @Test
    void numericTagWidthsAreAcceptedThroughoutTheSuppressedChain() {
        byte id = NetworkUtils.effectToNetwork(EffectTypes.SPEED);
        NbtMap hidden = NbtMap.builder()
                .putLong("Id", id)
                .putInt("Amplifier", 0)
                .putShort("Duration", (short) 200)
                .build();
        NbtMap input = NbtMap.builder()
                .putShort("Id", id)
                .putInt("Amplifier", 1)
                .putShort("Duration", (short) 40)
                .putCompound("CloudburstHiddenEffect", hidden)
                .build();

        ActivePotionEffect restored = ActivePotionEffect.load(input);

        assertEquals(1, restored.getAmplifier());
        assertTrue(restored.decreaseDuration(40));
        assertEquals(0, restored.getAmplifier());
        assertEquals(160, restored.getDuration());
    }

    private static ActivePotionEffect effect(int duration, int amplifier) {
        return ActivePotionEffect.from(new PotionEffect(EffectTypes.SPEED, duration, amplifier));
    }
}
