package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.blockentity.data.CloudMovingBlockData;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MovingBlockPersistenceTest {

    private static final Vector3i POSITION = Vector3i.from(10, 64, -5);
    private static final Vector3i PISTON = Vector3i.from(10, 63, -5);

    private static final BlockState POPPY = BlockTestRegistry.get().getBlock(BlockTypes.POPPY);
    private static final BlockState STONE = BlockTestRegistry.get().getBlock(BlockTypes.STONE);

    private static NbtMap signTag() {
        SignBlockEntity sign = (SignBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.SIGN, POSITION);
        sign.loadAdditionalData(NbtMap.builder()
                .putString("id", "Sign")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putCompound("FrontText", NbtMap.builder()
                        .putString("Text", "one\ntwo\nthree\nfour")
                        .putString("TextOwner", "Steve")
                        .build())
                .build());
        return sign.getServerTag();
    }

    private static NbtMap movingBlockTag() {
        return NbtMap.builder()
                .putString("id", "MovingBlock")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putBoolean("isMovable", true)
                .putString("CustomName", "Moving")
                .putCompound("movingBlock", BlockPalette.INSTANCE.getSerialized(POPPY))
                .putCompound("movingBlockExtra", BlockPalette.INSTANCE.getSerialized(STONE))
                .putCompound("movingEntity", signTag())
                .putBoolean("expanding", true)
                .putBoolean("source", false)
                .putFloat("progress", 0.5f)
                .putInt("facing", Direction.UP.getIndex())
                .putInt("pistonPosX", 10)
                .putInt("pistonPosY", 63)
                .putInt("pistonPosZ", -5)
                .putInt("Mystery", 7)
                .build();
    }

    @Test
    void roundTripPreservesKeysAndTypes() {
        MovingBlockEntity entity = (MovingBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.MOVING_BLOCK, POSITION);
        NbtMap input = movingBlockTag();
        entity.loadAdditionalData(input);

        assertEquals(POPPY, entity.getMovedState());
        assertEquals(PISTON, entity.getPiston());
        assertEquals(Direction.UP, entity.getDirection());
        assertTrue(entity.isExtending());
        assertFalse(entity.isSourcePiston());
        assertEquals(0.5f, entity.getPreviousProgress());
        assertEquals(signTag(), entity.getMovedEntity());

        NbtMap saved = entity.getServerTag();
        Set<String> expectedKeys = new HashSet<>(input.keySet());
        expectedKeys.addAll(Set.of("id", "x", "y", "z"));
        assertEquals(expectedKeys, saved.keySet());
        for (String key : input.keySet()) {
            assertEquals(input.get(key), saved.get(key), "value of " + key);
            assertEquals(NbtType.byClass(input.get(key).getClass()),
                    NbtType.byClass(saved.get(key).getClass()), "type of " + key);
        }

        assertEquals(Set.of("id", "movingBlock", "movingBlockExtra", "movingEntity", "expanding",
                "pistonPosX", "pistonPosY", "pistonPosZ"), entity.getClientTag().keySet());
    }

    @Test
    void airExtraStateRoundTripsAsCompound() {
        BlockState air = BlockTestRegistry.get().getBlock(BlockTypes.AIR);
        NbtMap input = NbtMap.builder()
                .putString("id", "MovingBlock")
                .putInt("x", 10)
                .putInt("y", 64)
                .putInt("z", -5)
                .putCompound("movingBlock", BlockPalette.INSTANCE.getSerialized(POPPY))
                .putCompound("movingBlockExtra", BlockPalette.INSTANCE.getSerialized(air))
                .putInt("pistonPosX", 10)
                .putInt("pistonPosY", 63)
                .putInt("pistonPosZ", -5)
                .build();

        MovingBlockEntity entity = (MovingBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.MOVING_BLOCK, POSITION);
        entity.loadAdditionalData(input);

        NbtMap saved = entity.getServerTag();
        assertEquals(input.getCompound("movingBlockExtra"), saved.getCompound("movingBlockExtra"));
        assertEquals(NbtType.COMPOUND, NbtType.byClass(saved.get("movingBlockExtra").getClass()));
    }

    @Test
    void startedMovingBlockOmitsMissingEntity() {
        MovingBlockEntity entity = (MovingBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.MOVING_BLOCK, POSITION);
        entity.start(POPPY, null, Direction.UP, true, false, PISTON);

        assertNull(entity.getMovedEntity());

        NbtMap saved = entity.getServerTag();
        assertEquals(Set.of("id", "x", "y", "z", "isMovable", "movingBlock", "movingBlockExtra", "expanding", "source",
                "progress", "facing", "pistonPosX", "pistonPosY", "pistonPosZ"), saved.keySet());
        assertEquals(10, saved.getInt("pistonPosX"));
        assertEquals(Direction.UP.getIndex(), saved.getInt("facing"));

        assertFalse(entity.getClientTag().containsKey("movingEntity"));
    }

    @Test
    void startedMovingBlockCarriesEntity() {
        MovingBlockEntity entity = (MovingBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.MOVING_BLOCK, POSITION);
        entity.start(POPPY, signTag(), Direction.UP, true, false, PISTON);

        assertEquals(signTag(), entity.getServerTag().getCompound("movingEntity"));
        assertEquals(signTag(), entity.getClientTag().getCompound("movingEntity"));
    }

    @Test
    void movedBlocksShowThemselvesAsMovingBlocks() {
        MovingBlockEntity entity = (MovingBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.MOVING_BLOCK, POSITION);
        entity.start(POPPY, null, Direction.UP, true, false, PISTON);

        assertNull(entity.getClientBlockState());
        assertTrue(entity.isSpawnable());
        assertEquals("MovingBlock", entity.createUpdatePacket().getData().getString("id"));
    }

    @Test
    void extendingHeadShowsAPlainHead() {
        BlockState head = BlockTestRegistry.get().getBlock(BlockTypes.PISTON_ARM_COLLISION);
        MovingBlockEntity entity = (MovingBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.MOVING_BLOCK, POSITION);
        entity.start(head, null, Direction.UP, true, true, PISTON);

        assertSame(head, entity.getClientBlockState());
        assertFalse(entity.isSpawnable());
    }

    @Test
    void retractingBaseShowsThePistonWithItsArmGoingIn() {
        BlockState base = BlockTestRegistry.get().getBlock(BlockTypes.STICKY_PISTON);
        MovingBlockEntity entity = (MovingBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.MOVING_BLOCK, PISTON);
        entity.start(base, null, Direction.UP, false, true, PISTON);
        entity.setPulledBlocks(List.of(POSITION.add(0, 1, 0)));

        assertSame(base, entity.getClientBlockState());
        assertTrue(entity.isSpawnable());
        NbtMap tag = entity.createUpdatePacket().getData();
        assertEquals("PistonArm", tag.getString("id"));
        assertEquals((byte) 3, tag.getByte("State"));
        assertTrue(tag.getBoolean("Sticky"));
        assertEquals(List.of(10, 65, -5), tag.getList("AttachedBlocks", NbtType.INT));
    }

    @Test
    void movingBlockBlockEntityKeepsNoDuplicateState() {
        DtoStateChecks.assertKeepsNoDuplicateState(MovingBlockEntity.class, CloudMovingBlockData.class);
    }
}
