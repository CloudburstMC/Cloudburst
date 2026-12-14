package org.cloudburstmc.server.entity.passive;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.passive.*;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.cloudburstmc.api.level.biome.BiomeTypes.*;
import static org.cloudburstmc.server.entity.passive.FarmAnimalClimate.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FarmAnimalClimateTest {

    @Test
    void everyClimateVariantSurvivesPersistence() {
        assertVariants(EntityTypes.CHICKEN, ChickenVariant.values(), Chicken::setVariant, Chicken::getVariant);
        assertVariants(EntityTypes.COW, CowVariant.values(), Cow::setVariant, Cow::getVariant);
        assertVariants(EntityTypes.PIG, PigVariant.values(), Pig::setVariant, Pig::getVariant);
    }

    @Test
    void usesBiomeGroupsRatherThanTemperatureThresholds() {
        assertEquals(WARM, FarmAnimalSpawnRules.climateFor(DESERT));
        assertEquals(WARM, FarmAnimalSpawnRules.climateFor(MANGROVE_SWAMP));

        assertEquals(COLD, FarmAnimalSpawnRules.climateFor(STONY_PEAKS));
        assertEquals(COLD, FarmAnimalSpawnRules.climateFor(THE_END));

        assertEquals(TEMPERATE, FarmAnimalSpawnRules.climateFor(PLAINS));
        assertEquals(TEMPERATE, FarmAnimalSpawnRules.climateFor(null));
    }

    @Test
    void sheepFleeceHasClimateSpecificCommonColorsAndSharedRarePink() {
        assertEquals(DyeColor.WHITE, FarmAnimalSpawnRules.sheepColor(TEMPERATE, 90_000));
        assertEquals(DyeColor.BROWN, FarmAnimalSpawnRules.sheepColor(WARM, 90_000));
        assertEquals(DyeColor.BLACK, FarmAnimalSpawnRules.sheepColor(COLD, 90_000));

        for (FarmAnimalClimate climate : FarmAnimalClimate.values()) {
            assertEquals(DyeColor.PINK, FarmAnimalSpawnRules.sheepColor(climate, 163));
        }
    }

    private static <E extends Entity, V> void assertVariants(
            EntityType<E> type, V[] variants, BiConsumer<E, V> set, Function<E, V> get
    ) {
        for (int index = 0; index < variants.length; index++) {
            V variant = variants[index];
            E animal = PersistenceFixtures.entity(type);
            set.accept(animal, variant);

            NbtMapBuilder saved = NbtMap.builder();
            ((CloudEntity) animal).saveAdditionalData(saved);

            E restored = PersistenceFixtures.entity(type);
            set.accept(restored, variants[(index + 1) % variants.length]);
            ((CloudEntity) restored).loadAdditionalData(saved.build());

            assertEquals(variant, get.apply(restored));
        }
    }
}
