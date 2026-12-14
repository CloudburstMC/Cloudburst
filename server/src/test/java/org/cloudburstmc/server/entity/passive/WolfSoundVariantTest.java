package org.cloudburstmc.server.entity.passive;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.passive.WolfSoundVariant;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WolfSoundVariantTest {

    @Test
    void allSoundVariantsMapToClientPropertiesAndSurvivePersistence() {
        for (WolfSoundVariant variant : WolfSoundVariant.values()) {
            EntityWolf wolf = (EntityWolf) PersistenceFixtures.entity(EntityTypes.WOLF);
            wolf.setSoundVariant(variant);

            NbtMapBuilder tag = NbtMap.builder();
            wolf.saveAdditionalData(tag);

            EntityWolf restored = (EntityWolf) PersistenceFixtures.entity(EntityTypes.WOLF);
            restored.loadAdditionalData(tag.build());

            assertEquals(variant, restored.getSoundVariant());
        }
    }
}
