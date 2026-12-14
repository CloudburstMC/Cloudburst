package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BeehiveState;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BlockEntitySnapshotTest {

    @Test
    void applyingContentsPreservesExistingInventoryViews() {
        ChestBlockEntity empty = (ChestBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.CHEST, Vector3i.from(0, 64, 0));
        BlockEntitySnapshot snapshot = empty.createSnapshot().orElseThrow();
        ChestBlockEntity target = (ChestBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.CHEST, Vector3i.from(16, 64, 0));
        Inventory inventory = target.getBlockInventory();
        inventory.setItem(3, ItemStack.from(ItemTypes.DIAMOND));

        snapshot.applyTo(target);

        assertSame(inventory, target.getBlockInventory());
        assertTrue(inventory.getItem(3).isEmpty());
        assertEquals(Vector3i.from(16, 64, 0), target.getPosition());
    }

    @Test
    void nestedArraysCannotMutateCapturedContents() {
        int[] coordinates = {1, 2, 3};
        NbtMap tag = NbtMap.builder().putCompound("Extra", NbtMap.builder().putIntArray("values", coordinates).build()).build();
        CloudBlockEntitySnapshot snapshot = new CloudBlockEntitySnapshot(BlockEntityTypes.BEEHIVE, tag);
        coordinates[0] = 10;
        assertEquals(1, snapshot.copyData().getCompound("Extra").getIntArray("values")[0]);
        snapshot.copyData().getCompound("Extra").getIntArray("values")[0] = 20;
        assertEquals(1, snapshot.copyData().getCompound("Extra").getIntArray("values")[0]);
    }

    @Test
    void chestSnapshotsKeepTheDestinationsPairInsteadOfCopyingTheOriginals() {
        ChestBlockEntity original = (ChestBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.CHEST, Vector3i.from(0, 64, 0));
        original.loadAdditionalData(NbtMap.builder().putInt("pairx", 1).putInt("pairz", 0).putBoolean("pairlead", true).build());
        BlockEntitySnapshot snapshot = original.createSnapshot().orElseThrow();
        assertFalse(((CloudBlockEntitySnapshot) snapshot).copyData().containsKey("pairx"));

        ChestBlockEntity target = (ChestBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.CHEST, Vector3i.from(16, 64, 0));
        target.loadAdditionalData(NbtMap.builder().putInt("pairx", 17).putInt("pairz", 0).putBoolean("pairlead", false).build());
        snapshot.applyTo(target);
        assertEquals(17, target.getServerTag().getInt("pairx"));
        assertFalse(target.getServerTag().getBoolean("pairlead"));
    }

    @Test
    void editingACaptureCannotMutateItsSourceOrPreviousSnapshots() {
        PersistenceFixtures.ensureInitialized();
        BlockEntitySnapshot original = BeehiveBlockEntity.generatedSnapshot(new Random(0));
        BeehiveState edited = assertInstanceOf(BeehiveState.class, original.createState());
        int count = edited.getEntityCount();
        edited.setFlower(Vector3i.from(1, 70, 2));
        BlockEntitySnapshot saved = edited.createSnapshot();
        edited.clearEntities();
        edited.setFlower(null);

        BeehiveState untouched = assertInstanceOf(BeehiveState.class, original.createState());
        assertEquals(count, untouched.getEntityCount());
        assertNull(untouched.getFlower());
        BeehiveState captured = assertInstanceOf(BeehiveState.class, saved.createState());
        assertEquals(count, captured.getEntityCount());
        assertEquals(Vector3i.from(1, 70, 2), captured.getFlower());
    }
}
