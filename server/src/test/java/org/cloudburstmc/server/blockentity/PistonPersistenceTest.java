package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.blockentity.data.CloudPistonData;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PistonPersistenceTest {

    private static final Vector3i POSITION = Vector3i.from(10, 64, -5);
    private static final Set<String> CLIENT_KEYS = Set.of("id", "Progress", "LastProgress", "State", "NewState", "Sticky",
            "AttachedBlocks", "BreakBlocks", "isMovable");

    private static NbtMap pistonTag() {
        return NbtMap.builder()
                .putString("id", "PistonArm")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putBoolean("isMovable", true)
                .putString("CustomName", "Piston")
                .putFloat("Progress", 0.5f)
                .putFloat("LastProgress", 0.25f)
                .putByte("State", (byte) 1)
                .putByte("NewState", (byte) 1)
                .putBoolean("Sticky", true)
                .putList("AttachedBlocks", NbtType.INT, List.of(1, 2, 3, 4, 5, 6))
                .putList("BreakBlocks", NbtType.INT, List.of(7, 8, 9))
                .putInt("Mystery", 7)
                .build();
    }

    @Test
    void roundTripPreservesKeysAndTypes() {
        PistonBlockEntity entity = (PistonBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.PISTON, POSITION);
        NbtMap input = pistonTag();
        entity.loadAdditionalData(input);

        assertEquals(0.5f, entity.getProgress());
        assertEquals(0.25f, entity.getLastProgress());
        assertTrue(entity.isSticky());
        assertTrue(entity.isExtended());

        NbtMap saved = entity.getServerTag();
        Set<String> expectedKeys = new HashSet<>(input.keySet());
        expectedKeys.addAll(Set.of("id", "x", "y", "z"));
        assertEquals(expectedKeys, saved.keySet());
        for (String key : input.keySet()) {
            assertEquals(input.get(key), saved.get(key), "value of " + key);
            assertEquals(NbtType.byClass(input.get(key).getClass()),
                    NbtType.byClass(saved.get(key).getClass()), "type of " + key);
        }

        assertEquals(CLIENT_KEYS, entity.getClientTag().keySet());
    }

    @Test
    void defaultPistonIsRetracted() {
        PistonBlockEntity entity = (PistonBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.PISTON, POSITION);
        entity.loadAdditionalData(NbtMap.builder()
                .putString("id", "PistonArm")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .build());

        assertFalse(entity.isExtended());
        assertEquals(0f, entity.getProgress());
        assertEquals(CLIENT_KEYS, entity.getClientTag().keySet());
    }

    @Test
    void extendingFlattensAttachedBlocks() {
        PistonBlockEntity entity = (PistonBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.PISTON, POSITION);
        entity.startExtending(List.of(Vector3i.from(1, 2, 3), Vector3i.from(4, 5, 6)));

        assertTrue(entity.isExtended());
        assertEquals(List.of(1, 2, 3, 4, 5, 6), entity.getClientTag().getList("AttachedBlocks", NbtType.INT));

        assertFalse(entity.getClientTag().getBoolean("isMovable"));

        assertEquals(0f, entity.getClientTag().getFloat("Progress"));

        entity.setExtended(true);
        NbtMap extended = entity.getClientTag();
        assertEquals((byte) 2, extended.getByte("State"));
        assertEquals(1f, extended.getFloat("Progress"));
        assertEquals(1f, extended.getFloat("LastProgress"));
        assertTrue(extended.getList("AttachedBlocks", NbtType.INT).isEmpty());
        assertFalse(extended.getBoolean("isMovable"));

        entity.setExtended(false);
        assertTrue(entity.getClientTag().getBoolean("isMovable"));
    }

    @Test
    void retractingClientTagDrawsTheArmGoingIn() {
        NbtMap tag = PistonBlockEntity.retractingClientTag(true, List.of(Vector3i.from(1, 2, 3)));

        assertEquals(CLIENT_KEYS, tag.keySet());
        assertEquals("PistonArm", tag.getString("id"));
        assertEquals((byte) 3, tag.getByte("State"));
        assertEquals((byte) 3, tag.getByte("NewState"));
        assertEquals(1f, tag.getFloat("Progress"));
        assertEquals(1f, tag.getFloat("LastProgress"));
        assertTrue(tag.getBoolean("Sticky"));
        assertFalse(tag.getBoolean("isMovable"));
        assertEquals(List.of(1, 2, 3), tag.getList("AttachedBlocks", NbtType.INT));
    }

    @Test
    void pistonBlockEntityKeepsNoDuplicateState() {
        DtoStateChecks.assertKeepsNoDuplicateState(PistonBlockEntity.class, CloudPistonData.class);
    }
}
