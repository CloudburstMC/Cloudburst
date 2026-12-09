package org.cloudburstmc.server.entity.passive;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.passive.ChickenVariant;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChickenVariantTest {

    @Test
    void everyClimateVariantSurvivesPersistence() {
        for (ChickenVariant variant : ChickenVariant.values()) {
            EntityChicken chicken = (EntityChicken) PersistenceFixtures.entity(EntityTypes.CHICKEN);
            chicken.setVariant(variant);
            NbtMapBuilder saved = NbtMap.builder();
            chicken.saveAdditionalData(saved);
            EntityChicken restored = (EntityChicken) PersistenceFixtures.entity(EntityTypes.CHICKEN);

            restored.loadAdditionalData(saved.build());

            assertEquals(variant, restored.getVariant());
        }
    }
}
