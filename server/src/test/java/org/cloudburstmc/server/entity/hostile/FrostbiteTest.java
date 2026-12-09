package org.cloudburstmc.server.entity.hostile;

import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrostbiteTest {

    @Test
    void initializesWithTwentyFourHealth() {
        EntityFrostbite frostbite = frostbite();

        assertEquals(24, frostbite.getMaxHealth());
        assertEquals(24, frostbite.getHealth());
    }

    @Test
    void usesTheCapturedRuntimeType() {
        frostbite();

        assertEquals(155, CloudEntityRegistry.get().getRuntimeType(EntityTypes.FROSTBITE));
        assertEquals(156, CloudEntityRegistry.get().getRuntimeType(EntityTypes.ICE_BALL));
    }

    @Test
    void hasColdAdaptedUndeadProperties() {
        EntityFrostbite frostbite = frostbite();
        CloudEntityRegistry registry = CloudEntityRegistry.get();

        assertTrue(frostbite.isUndead());
        assertFalse(registry.requireComponent(EntityTypes.FROSTBITE, EntityComponents.CAN_FREEZE).execute(frostbite));
        assertFalse(registry.requireComponent(EntityTypes.FROSTBITE, EntityComponents.CAN_BE_SLOWED_BY_POWDER_SNOW).execute(frostbite));
        assertFalse(registry.requireComponent(EntityTypes.FROSTBITE, EntityComponents.CAN_BREAK_BRITTLE_ICE).execute(frostbite));
        assertTrue(registry.requireComponent(EntityTypes.FROSTBITE, EntityComponents.CAN_WALK_ON_POWDER_SNOW).execute(frostbite));
    }

    @Test
    void keepsUnderwaterConversionProgressAcrossSaves() {
        EntityFrostbite frostbite = frostbite();
        frostbite.loadAdditionalData(NbtMap.builder()
                .putInt("InWaterTime", 600)
                .putInt("DrownedConversionTime", 125)
                .build());
        NbtMapBuilder saved = NbtMap.builder();

        frostbite.saveAdditionalData(saved);

        NbtMap tag = saved.build();
        assertEquals(600, tag.getInt("InWaterTime"));
        assertEquals(125, tag.getInt("DrownedConversionTime"));
    }

    @Test
    void keepsItsRangedEquipmentAcrossSaves() {
        EntityFrostbite original = frostbite();
        original.getOffhand().setOffhandItem(ItemStack.from(ItemTypes.ICE_BALL));
        NbtMapBuilder saved = NbtMap.builder();
        original.saveAdditionalData(saved);
        EntityFrostbite loaded = frostbite();

        loaded.loadAdditionalData(saved.build());

        assertSame(ItemTypes.ICE_BALL, loaded.getOffhand().getOffhandItem().getType());
    }

    @Test
    void freezingConversionProgressSurvivesZombieSaves() {
        EntityZombie zombie = (EntityZombie) PersistenceFixtures.entity(EntityTypes.ZOMBIE);
        zombie.loadAdditionalData(NbtMap.builder()
                .putInt("FreezingTime", 140)
                .putInt("FrostbiteConversionTime", 75)
                .build());
        NbtMapBuilder saved = NbtMap.builder();

        zombie.saveAdditionalData(saved);

        NbtMap tag = saved.build();
        assertEquals(140, tag.getInt("FreezingTime"));
        assertEquals(75, tag.getInt("FrostbiteConversionTime"));
    }

    @Test
    void powderSnowStartsConversionAfterSevenSeconds() {
        EntityZombie zombie = (EntityZombie) PersistenceFixtures.entity(EntityTypes.ZOMBIE);

        zombie.onPowderSnowExposure(true, 140);
        NbtMapBuilder saved = NbtMap.builder();
        zombie.saveAdditionalData(saved);

        assertEquals(300, saved.build().getInt("FrostbiteConversionTime"));
    }

    @Test
    void leavingPowderSnowCancelsAnOngoingConversion() {
        EntityZombie zombie = (EntityZombie) PersistenceFixtures.entity(EntityTypes.ZOMBIE);
        zombie.onPowderSnowExposure(true, 140);

        zombie.onPowderSnowExposure(false, 1);
        NbtMapBuilder saved = NbtMap.builder();
        zombie.saveAdditionalData(saved);

        assertEquals(-1, saved.build().getInt("FrostbiteConversionTime"));
        assertEquals(0, saved.build().getInt("FreezingTime"));
    }

    @Test
    void leatherArmorPreventsPowderSnowConversion() {
        EntityZombie zombie = (EntityZombie) PersistenceFixtures.entity(EntityTypes.ZOMBIE);
        zombie.getArmor().setBoots(ItemStack.from(ItemTypes.LEATHER_BOOTS));

        zombie.onPowderSnowExposure(true, 140);
        NbtMapBuilder saved = NbtMap.builder();
        zombie.saveAdditionalData(saved);

        assertEquals(-1, saved.build().getInt("FrostbiteConversionTime"));
        assertEquals(0, saved.build().getInt("FreezingTime"));
    }

    @Test
    void excludedZombieVariantsDoNotStartFreezingConversions() {
        for (EntityType<?> type : List.of(EntityTypes.FROSTBITE, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.ZOMBIFIED_PIGLIN)) {
            EntityZombie zombie = (EntityZombie) PersistenceFixtures.entity(type);

            zombie.onPowderSnowExposure(true, 140);
            NbtMapBuilder saved = NbtMap.builder();
            zombie.saveAdditionalData(saved);

            assertEquals(-1, saved.build().getInt("FrostbiteConversionTime"));
        }
    }

    private static EntityFrostbite frostbite() {
        return (EntityFrostbite) PersistenceFixtures.entity(EntityTypes.FROSTBITE);
    }
}
