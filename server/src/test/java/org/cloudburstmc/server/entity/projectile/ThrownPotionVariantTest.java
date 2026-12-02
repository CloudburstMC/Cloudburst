package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.cloudburstmc.server.testutil.TestEntities;
import org.junit.jupiter.api.Test;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.LINGERING;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThrownPotionVariantTest {

    @Test
    void customLingeringEntityTypesKeepTheirVisualVariant() {
        PersistenceFixtures.entity(EntityTypes.LINGERING_POTION);
        EntityLingeringPotion custom = new EntityLingeringPotion(
                TestEntities.LINGERING_TYPE,
                Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class)));
        custom.initEntity();
        assertTrue(custom.getData().getFlag(LINGERING));
    }

    @Test
    void initializedThrownVariantsAdvertiseTheCorrectLingeringFlag() {
        CloudEntity lingering = (CloudEntity) PersistenceFixtures.entity(EntityTypes.LINGERING_POTION);
        CloudEntity splash = (CloudEntity) PersistenceFixtures.entity(EntityTypes.SPLASH_POTION);
        assertTrue(lingering.getData().getFlag(LINGERING));
        assertFalse(splash.getData().getFlag(LINGERING));
    }

    @Test
    void changingPotionContentsDoesNotChangeTheProjectileVariant() {
        EntityLingeringPotion lingering = (EntityLingeringPotion) PersistenceFixtures.entity(EntityTypes.LINGERING_POTION);
        EntitySplashPotion splash = (EntitySplashPotion) PersistenceFixtures.entity(EntityTypes.SPLASH_POTION);
        lingering.setPotionType(PotionTypes.POISON);
        splash.setPotionType(PotionTypes.POISON);
        assertTrue(lingering.getData().getFlag(LINGERING));
        assertFalse(splash.getData().getFlag(LINGERING));
    }
}
