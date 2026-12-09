package org.cloudburstmc.server.potion;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.api.potion.PotionType;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.entity.CloudLivingEntity;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FreezingPotionApplicationTest {

    @Test
    void drinkingAppliesTheFullRegularOrExtendedDuration() {
        assertEquals(900, duration(PotionTypes.FREEZING, 1, PotionEffectCause.POTION_DRINK));
        assertEquals(1800, duration(PotionTypes.LONG_FREEZING, 1, PotionEffectCause.POTION_DRINK));
    }

    @Test
    void directSplashHitsApplyTheFullDuration() {
        assertEquals(900, duration(PotionTypes.FREEZING, 1, PotionEffectCause.POTION_SPLASH));
        assertEquals(1800, duration(PotionTypes.LONG_FREEZING, 1, PotionEffectCause.POTION_SPLASH));
    }

    @Test
    void splashIntensityReducesBothDurations() {
        assertEquals(450, duration(PotionTypes.FREEZING, 0.5, PotionEffectCause.POTION_SPLASH));
        assertEquals(900, duration(PotionTypes.LONG_FREEZING, 0.5, PotionEffectCause.POTION_SPLASH));
    }

    private static int duration(PotionType potion, double intensity, PotionEffectCause cause) {
        RecordingTarget target = new RecordingTarget();
        new CloudPotion(potion).apply(target, intensity, 1, DamageSource.of(DamageTypes.MAGIC), null, cause);

        assertEquals(1, target.effects.size());
        return target.effects.getFirst().getDuration();
    }

    private static class RecordingTarget extends CloudLivingEntity {

        private final List<PotionEffect> effects = new ArrayList<>();

        private RecordingTarget() {
            super(EntityTypes.PIG, Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class)));
        }

        @Override
        public boolean addPotionEffect(PotionEffect effect, @Nullable Entity source, PotionEffectCause cause) {
            this.effects.add(effect);
            return true;
        }
    }
}
