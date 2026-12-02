package org.cloudburstmc.server.enchantment.behavior.damage;

import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.CloudLivingEntity;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

class ArthropodAttackEffectTest {

    @BeforeAll
    static void initializeComponents() {
        PersistenceFixtures.entity(EntityTypes.SPIDER);
    }

    @Test
    void samplesBothDurationBoundariesAndPreservesEffectContext() {
        Entity attacker = InterfaceProxy.create(Entity.class);
        for (int level : new int[]{1, 2, 5, 255}) {
            for (boolean upper : new boolean[]{false, true}) {
                RecordingTarget target = new RecordingTarget(EntityTypes.SPIDER);
                BoundaryRandom random = new BoundaryRandom(upper);
                EnchantmentDamageArthropods behavior = new EnchantmentDamageArthropods(() -> random);
                behavior.onPostAttack(enchantment(level), attacker, target);
                assertEquals(20L, random.origin);
                assertEquals(20L + 10L * level, random.bound);
                assertEquals(upper ? 20 + 10 * level - 1 : 20, target.effect.getDuration());
                assertSame(EffectTypes.SLOWNESS, target.effect.getType());
                assertEquals(3, target.effect.getAmplifier());
                assertFalse(target.effect.isAmbient());
                assertTrue(target.effect.hasParticles());
                assertSame(attacker, target.source);
                assertSame(PotionEffectCause.ATTACK, target.cause);
            }
        }
    }

    @Test
    void insensitiveAndUnsupportedTargetsDoNotSampleOrApplyEffects() {
        EnchantmentDamageArthropods behavior = new EnchantmentDamageArthropods(() -> {
            throw new AssertionError("An ineligible target must not consume random state");
        });
        RecordingTarget zombie = new RecordingTarget(EntityTypes.ZOMBIE);
        Entity nonLiving = new CloudEntity(EntityTypes.SPIDER, location()) { };
        LivingEntity external = InterfaceProxy.create(LivingEntity.class, Map.of("getType", EntityTypes.SPIDER));
        for (Entity target : new Entity[]{zombie, nonLiving, external}) {
            behavior.onPostAttack(enchantment(5), null, target);
        }

        assertNull(zombie.effect);
    }

    @Test
    void damageBonusStillUsesSensitivityAndEnchantmentLevel() {
        EnchantmentDamageArthropods behavior = new EnchantmentDamageArthropods();
        assertEquals(17.5F, behavior.modifyDamage(enchantment(5), new RecordingTarget(EntityTypes.SPIDER), 5));
        assertEquals(5, behavior.modifyDamage(enchantment(5), new RecordingTarget(EntityTypes.ZOMBIE), 5));
    }

    @Test
    void failedApplicationDoesNotRetryOrLoseNullableAttacker() {
        RecordingTarget target = new RecordingTarget(EntityTypes.SPIDER);
        target.accept = false;
        EnchantmentDamageArthropods behavior = new EnchantmentDamageArthropods(() -> new BoundaryRandom(false));
        behavior.onPostAttack(enchantment(1), null, target);
        assertEquals(1, target.applications);
        assertNull(target.source);
        assertSame(PotionEffectCause.ATTACK, target.cause);
    }

    private static Enchantment enchantment(int level) {
        return new Enchantment(EnchantmentTypes.BANE_OF_ARTHROPODS, level);
    }

    private static Location location() {
        return Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class));
    }

    private static final class RecordingTarget extends CloudLivingEntity {

        private PotionEffect effect;
        private Entity source;
        private PotionEffectCause cause;
        private boolean accept = true;
        private int applications;

        RecordingTarget(EntityType<?> type) {
            super(type, location());
        }

        @Override
        public boolean addPotionEffect(PotionEffect effect, Entity source, PotionEffectCause cause) {
            this.effect = effect;
            this.source = source;
            this.cause = cause;
            this.applications++;
            return this.accept;
        }
    }

    private static final class BoundaryRandom implements RandomGenerator {

        private final boolean upper;
        private long origin;
        private long bound;

        BoundaryRandom(boolean upper) {
            this.upper = upper;
        }

        @Override
        public long nextLong(long origin, long bound) {
            this.origin = origin;
            this.bound = bound;
            assertTrue(origin < bound);
            return this.upper ? bound - 1 : origin;
        }

        @Override
        public long nextLong() {
            throw new AssertionError("A bounded duration sample is required");
        }
    }
}
