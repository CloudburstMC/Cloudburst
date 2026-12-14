package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.item.data.serializer.BlockEntitySnapshotSerializer;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BeehivePersistenceTest {

    private static final Vector3i POSITION = Vector3i.from(10, 64, -5);

    @Test
    void nativeOccupantsAndUnknownEntityDataSurviveSaving() {
        BeehiveBlockEntity hive = hive();
        NbtMap bee = NbtMap.builder()
                .putString("FutureOccupantKey", "preserved")
                .putString("ActorIdentifier", "minecraft:bee<>")
                .putInt("TicksLeftToStay", 2400)
                .putInt("Cloudburst.TicksInHive", 10)
                .putCompound("SaveData", NbtMap.builder().putInt("Age", -100)
                        .putString("UnrecognizedBeeKey", "preserved")
                        .putCompound("properties", NbtMap.builder().putBoolean("minecraft:has_nectar", true).build()).build())
                .build();
        hive.loadAdditionalData(NbtMap.builder().putString("UnknownHiveKey", "preserved")
                .putList("Occupants", NbtType.COMPOUND, List.of(bee)).build());

        assertEquals(1, hive.getEntityCount());
        assertEquals(3, hive.getMaxEntities());
        assertFalse(hive.isFull());
        assertEquals(bee, hive.getServerTag().getList("Occupants", NbtType.COMPOUND).getFirst());
        assertEquals("preserved", hive.getServerTag().getString("UnknownHiveKey"));
        assertFalse(hive.getClientTag().containsKey("Occupants"));
    }

    @Test
    void generatedNestsContainTwoOrThreeBeesWithStaggeredDeparture() {
        BeehiveBlockEntity hive = hive();
        for (int seed = 0; seed < 32; seed++) {
            BeehiveBlockEntity.generatedSnapshot(new Random(seed)).applyTo(hive);
            assertTrue(hive.getEntityCount() >= 2 && hive.getEntityCount() <= 3);
            for (NbtMap bee : hive.getServerTag().getList("Occupants", NbtType.COMPOUND)) {
                assertEquals("minecraft:bee<>", bee.getString("ActorIdentifier"));
                assertTrue(bee.getInt("Cloudburst.TicksInHive") >= 0 && bee.getInt("Cloudburst.TicksInHive") < 599);
                assertEquals(600, bee.getInt("TicksLeftToStay") + bee.getInt("Cloudburst.TicksInHive"));
            }
        }
    }

    @Test
    void snapshotContentsAreIndependentAndDoNotMoveTheDestination() {
        BeehiveBlockEntity original = hive();
        BeehiveBlockEntity.generatedSnapshot(new Random(3)).applyTo(original);
        original.setFlower(Vector3i.from(2, 70, 3));
        original.setMaxEntities(8);
        BlockEntitySnapshot snapshot = original.createSnapshot().orElseThrow();
        int count = original.getEntityCount();
        original.clearEntities();

        Vector3i destination = Vector3i.from(31, 90, 15);
        BeehiveBlockEntity copy = (BeehiveBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.BEEHIVE, destination);
        snapshot.applyTo(copy);
        assertEquals(count, copy.getEntityCount());
        assertEquals(8, copy.getMaxEntities());
        assertEquals(Vector3i.from(2, 70, 3), copy.getFlower());
        assertEquals(destination, copy.getPosition());
        assertEquals(0, original.getEntityCount());
        assertThrows(IllegalArgumentException.class, () -> snapshot.applyTo(PersistenceFixtures.blockEntity(BlockEntityTypes.CAMPFIRE, POSITION)));
    }

    @Test
    void reducingCapacityDoesNotDeleteOccupants() {
        BeehiveBlockEntity hive = hive();
        BeehiveBlockEntity.generatedSnapshot(new Random(0)).applyTo(hive);
        int count = hive.getEntityCount();
        hive.setMaxEntities(1);
        assertTrue(hive.isFull());
        assertEquals(count, hive.getEntityCount());
        assertThrows(IllegalArgumentException.class, () -> hive.setMaxEntities(0));
        hive.clearEntities();
        assertEquals(0, hive.getEntityCount());
    }

    @Test
    void applyingAnEmptySnapshotClearsAbsentOptionalProperties() {
        BlockEntitySnapshot empty = hive().createSnapshot().orElseThrow();
        BeehiveBlockEntity occupied = hive();
        BeehiveBlockEntity.generatedSnapshot(new Random(1)).applyTo(occupied);
        occupied.setCustomName("Occupied");
        occupied.setFlower(Vector3i.from(1, 2, 3));
        empty.applyTo(occupied);
        assertEquals(0, occupied.getEntityCount());
        assertNull(occupied.getCustomName());
        assertNull(occupied.getFlower());
    }

    @Test
    void blockItemsRoundTripTheirContentsThroughNativeBlockEntityTags() {
        BeehiveBlockEntity hive = hive();
        BeehiveBlockEntity.generatedSnapshot(new Random(4)).applyTo(hive);
        BlockEntitySnapshot snapshot = hive.createSnapshot().orElseThrow();
        ItemStack item = ItemStack.builder(ItemTypes.BEE_NEST).setData(ItemDataComponents.BLOCK_ENTITY_DATA, snapshot).build();
        BlockEntitySnapshotSerializer codec = new BlockEntitySnapshotSerializer();
        NbtMapBuilder tag = NbtMap.builder();
        codec.serialize(item, tag, snapshot);
        assertEquals("Beehive", tag.build().getCompound("BlockEntityTag").getString("id"));
        assertFalse(tag.build().getCompound("BlockEntityTag").containsKey("x"));
        BlockEntitySnapshot restored = codec.deserialize(Identifier.parse("minecraft:bee_nest"), tag.build());
        assertEquals(snapshot, restored);
    }

    private static BeehiveBlockEntity hive() {
        return (BeehiveBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.BEEHIVE, POSITION);
    }
}
