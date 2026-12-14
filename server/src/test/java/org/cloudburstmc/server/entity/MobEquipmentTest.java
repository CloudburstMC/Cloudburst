package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.Mob;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.MobEquipmentPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MobEquipmentTest {

    @Test
    void viewersReceiveTheInitialHeldItemAndLaterChanges() {
        CloudLevel level = HeadlessServer.level();
        Vector3f position = Vector3f.from(8.5f, 80, 8.5f);
        List<BedrockPacket> packets = new ArrayList<>();
        TestPlayer connection = TestPlayer.join("MobEquipment", level, position, packets::add);
        CloudMob mob = (CloudMob) CloudEntityRegistry.get().create(EntityTypes.ZOMBIE, Location.from(position, level));
        try {
            packets.clear();
            mob.setMainHandItem(ItemStack.from(ItemTypes.IRON_SWORD));

            assertTrue(mob.spawn());
            connection.tickAfterLevels(HeadlessServer.get().getTick() + 1);

            assertHeldItem(packets, mob, "minecraft:iron_sword");
            packets.clear();

            mob.setMainHandItem(ItemStack.from(ItemTypes.BOW));
            connection.tickAfterLevels(HeadlessServer.get().getTick() + 2);

            assertHeldItem(packets, mob, "minecraft:bow");
        } finally {
            mob.close();
            connection.leave();
        }
    }

    @Test
    void handsAreIndependentAndPersistForDifferentMobFamilies() {
        for (EntityType<? extends Mob> type : List.<EntityType<? extends Mob>>of(EntityTypes.COW, EntityTypes.ZOMBIE)) {
            CloudMob original = (CloudMob) PersistenceFixtures.entity(type);
            CloudMob restored = (CloudMob) PersistenceFixtures.entity(type);
            try {
                original.setMainHandItem(ItemStack.from(ItemTypes.IRON_SWORD));
                original.getOffhand().setOffhandItem(ItemStack.from(ItemTypes.SHIELD));
                NbtMapBuilder saved = NbtMap.builder();

                original.saveAdditionalData(saved);
                restored.loadAdditionalData(saved.build());

                assertSame(ItemTypes.IRON_SWORD, restored.getMainHandItem().getType());
                assertSame(ItemTypes.SHIELD, restored.getOffhand().getOffhandItem().getType());

                restored.setMainHandItem(ItemStack.EMPTY);

                assertTrue(restored.getMainHandItem().isEmpty());
                assertSame(ItemTypes.SHIELD, restored.getOffhand().getOffhandItem().getType());
            } finally {
                original.close();
                restored.close();
            }
        }
    }

    @Test
    void emptyMainHandsDoNotAddAnEmptySavedContainer() {
        CloudMob mob = (CloudMob) PersistenceFixtures.entity(EntityTypes.ZOMBIE);
        try {
            NbtMapBuilder saved = NbtMap.builder();

            mob.saveAdditionalData(saved);

            assertFalse(saved.build().containsKey("Mainhand"));
        } finally {
            mob.close();
        }
    }

    private static void assertHeldItem(List<BedrockPacket> packets, CloudMob mob, String identifier) {
        MobEquipmentPacket equipment = packets.stream()
                .filter(MobEquipmentPacket.class::isInstance)
                .map(MobEquipmentPacket.class::cast)
                .filter(packet -> packet.getRuntimeEntityId() == mob.getRuntimeId()
                        && packet.getContainerId() == ContainerId.INVENTORY)
                .findFirst()
                .orElseThrow();

        assertEquals(identifier, equipment.getItem().getDefinition().getIdentifier());
        assertEquals(0, equipment.getInventorySlot());
        assertEquals(0, equipment.getHotbarSlot());
    }
}
