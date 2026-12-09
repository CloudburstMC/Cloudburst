package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.packet.AddEntityPacket;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EggVariantTest {

    @Test
    void everyEggItemSetsItsCapturedClimateProperty() {
        List<ItemType> types = List.of(ItemTypes.EGG, ItemTypes.BROWN_EGG, ItemTypes.BLUE_EGG);
        for (int variant = 0; variant < types.size(); variant++) {
            InspectableEgg egg = new InspectableEgg();
            egg.setItemStack(ItemStack.from(types.get(variant), 16));

            assertSame(types.get(variant), egg.getItemStack().getType());
            assertEquals(1, egg.getItemStack().getCount());
            assertEquals(variant, egg.spawnPacket().getProperties().getIntProperties().getFirst().getValue());
        }
    }

    @Test
    void carriedEggsSurvivePersistence() {
        for (ItemType type : List.of(ItemTypes.EGG, ItemTypes.BROWN_EGG, ItemTypes.BLUE_EGG)) {
            EntityEgg original = (EntityEgg) PersistenceFixtures.entity(EntityTypes.EGG);
            original.setItemStack(ItemStack.from(type));
            NbtMapBuilder saved = NbtMap.builder();
            original.saveAdditionalData(saved);
            EntityEgg restored = (EntityEgg) PersistenceFixtures.entity(EntityTypes.EGG);

            restored.loadAdditionalData(saved.build());

            assertEquals(original.getItemStack(), restored.getItemStack());
        }
    }

    @Test
    void nonEggItemsAreRejected() {
        InspectableEgg egg = new InspectableEgg();

        assertThrows(IllegalArgumentException.class, () -> egg.setItemStack(ItemStack.EMPTY));
        assertThrows(IllegalArgumentException.class, () -> egg.setItemStack(ItemStack.from(ItemTypes.SNOWBALL)));
    }

    private static class InspectableEgg extends EntityEgg {

        private InspectableEgg() {
            super(EntityTypes.EGG, Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class)));
        }

        private AddEntityPacket spawnPacket() {
            return (AddEntityPacket) this.createAddEntityPacket();
        }
    }
}
