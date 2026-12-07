package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.BlockShapeContext;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.block.util.Pistons;
import org.cloudburstmc.server.blockentity.PistonBlockEntity;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PistonBlockHandlersTest {

    private static final Vector3i POSITION = Vector3i.from(10, 64, -5);
    private static final BoundingBox FULL = new BoundingBox(0, 0, 0, 1, 1, 1);

    @Test
    void retractedBaseIsAFullBlock() {
        BlockShapeContext context = context((byte) 0);
        for (Direction direction : Direction.values()) {
            BlockState base = Pistons.withPushDirection(BlockTypes.PISTON.getDefaultState(), direction);
            assertEquals(FULL, PistonBlockHandlers.GET_OUTLINE_SHAPE.execute(base, context).bounds());
            assertEquals(FULL, PistonBlockHandlers.GET_COLLISION_SHAPE.execute(base, context, CollisionContext.empty()).bounds());
        }
    }

    @Test
    void contextFreeBaseIsAFullBlock() {
        BlockState base = Pistons.withPushDirection(BlockTypes.PISTON.getDefaultState(), Direction.UP);
        assertEquals(FULL, PistonBlockHandlers.GET_OUTLINE_SHAPE.execute(base, BlockShapeContext.empty()).bounds());
    }

    @Test
    void extendedBaseLeavesRoomForTheHeadOnItsPushingSide() {
        Map<Direction, BoundingBox> expected = Map.of(
                Direction.DOWN, new BoundingBox(0, 0.25f, 0, 1, 1, 1),
                Direction.UP, new BoundingBox(0, 0, 0, 1, 0.75f, 1),
                Direction.NORTH, new BoundingBox(0, 0, 0.25f, 1, 1, 1),
                Direction.SOUTH, new BoundingBox(0, 0, 0, 1, 1, 0.75f),
                Direction.WEST, new BoundingBox(0.25f, 0, 0, 1, 1, 1),
                Direction.EAST, new BoundingBox(0, 0, 0, 0.75f, 1, 1));
        for (byte state : new byte[]{1, 2}) {
            BlockShapeContext context = context(state);
            for (Direction direction : Direction.values()) {
                BlockState base = Pistons.withPushDirection(BlockTypes.STICKY_PISTON.getDefaultState(), direction);
                assertEquals(expected.get(direction), PistonBlockHandlers.GET_OUTLINE_SHAPE.execute(base, context).bounds(),
                        direction + " in state " + state);
                assertEquals(expected.get(direction), PistonBlockHandlers.GET_COLLISION_SHAPE
                        .execute(base, context, CollisionContext.empty()).bounds(), direction + " in state " + state);
            }
        }
    }

    private static BlockShapeContext context(byte state) {
        PistonBlockEntity arm = (PistonBlockEntity) PersistenceFixtures.blockEntity(BlockEntityTypes.PISTON, POSITION);
        arm.loadAdditionalData(NbtMap.builder()
                .putString("id", "PistonArm")
                .putInt("x", POSITION.getX())
                .putInt("y", POSITION.getY())
                .putInt("z", POSITION.getZ())
                .putByte("State", state)
                .putByte("NewState", state)
                .build());
        Level level = InterfaceProxy.create(Level.class, Map.of("getBlockEntity", arm));
        return BlockShapeContext.at(level, POSITION);
    }
}
