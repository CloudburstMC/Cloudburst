package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.cloudburstmc.server.testutil.TestEntities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectileDefaultsTest {

    @Test
    void vanillaProjectileInitializationUsesRegisteredDamageProfiles() {
        assertDamage(EntityTypes.ARROW, 2);
        assertDamage(EntityTypes.LLAMA_SPIT, 1);
        assertDamage(EntityTypes.SHULKER_BULLET, 4);
        assertDamage(EntityTypes.THROWN_TRIDENT, 8);
        assertDamage(EntityTypes.EGG, 0);
        assertDamage(EntityTypes.SNOWBALL, 0);
        assertDamage(EntityTypes.ICE_BALL, 1.3f);
        assertDamage(EntityTypes.SPLASH_POTION, 0);
    }

    @Test
    void customTypesConfigureDamageWithoutSubclassOverrides() {
        EntityProjectile projectile = (EntityProjectile) PersistenceFixtures.entity(TestEntities.CONFIGURED_ARROW_TYPE);
        assertEquals(6, projectile.getDamage());
        projectile.loadAdditionalData(NbtMap.builder().putFloat("damage", 3.25f).build());
        assertEquals(3.25f, projectile.getDamage());
        projectile.setDamage(9);
        assertEquals(9, projectile.getDamage());
    }

    private static void assertDamage(EntityType<?> type, float expected) {
        EntityProjectile projectile = (EntityProjectile) PersistenceFixtures.entity(type);
        assertEquals(expected, projectile.getDamage(), type.getId().toString());
    }
}
