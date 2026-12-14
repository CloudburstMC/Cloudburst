package org.cloudburstmc.server.entity.hostile;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.event.entity.EntityTransformReason;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.persistence.PersistentDataType;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EntityConversionTest {

    @Test
    void conversionKeepsSharedStateWithoutCopyingSourceTypeOverrides() {
        EntityZombie original = (EntityZombie) PersistenceFixtures.entity(EntityTypes.ZOMBIE);
        CloudLevel level = original.getLevel();
        Set<Entity> previous = level.getEntities();
        Identifier pluginKey = Identifier.parse("test:conversion");
        original.setMaxHealth(100);
        original.setHealth(3);
        original.setMainHandItem(ItemStack.from(ItemTypes.IRON_SWORD));
        original.getArmor().setBoots(ItemStack.from(ItemTypes.IRON_BOOTS));
        original.addScoreboardTag("converted");
        original.getPersistentDataContainer().set(pluginKey, PersistentDataType.INTEGER, 42);
        original.addPotionEffect(new PotionEffect(EffectTypes.SPEED, 200, 0));
        CloudEntity replacement = null;
        try {
            assertTrue(original.convertTo(EntityTypes.FROSTBITE, EntityTransformReason.FROZEN,
                    CreatureSpawnReason.FROZEN, SoundTypes.MOB_ZOMBIE_CONVERTED_TO_FROSTBITE));
            replacement = (CloudEntity) level.getEntities().stream()
                    .filter(entity -> !previous.contains(entity) && entity.getType() == EntityTypes.FROSTBITE)
                    .findFirst()
                    .orElseThrow();

            assertTrue(original.isClosed());
            assertEquals(24, replacement.getMaxHealth());
            assertEquals(24, replacement.getHealth());
            EntityFrostbite converted = assertInstanceOf(EntityFrostbite.class, replacement);
            assertSame(ItemTypes.IRON_SWORD, converted.getMainHandItem().getType());
            assertSame(ItemTypes.IRON_BOOTS, converted.getArmor().getBoots().getType());
            assertTrue(converted.hasScoreboardTag("converted"));
            assertTrue(converted.hasPotionEffect(EffectTypes.SPEED));
            assertEquals(42, converted.getPersistentDataContainer()
                    .get(pluginKey, PersistentDataType.INTEGER).orElseThrow().intValue());
        } finally {
            original.close();
            if (replacement != null) {
                replacement.close();
            }
        }
    }
}
