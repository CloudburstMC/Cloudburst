package org.cloudburstmc.server.level.update;

import static org.junit.jupiter.api.Assertions.*;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockLayers;
import org.cloudburstmc.server.block.CloudBlock;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

class LevelBlockUpdatesTest {

    @Test
    void aSecondaryLayerChangeDuringCallbacksStopsStaleNeighborNotifications() {
        Fixture fixture = new Fixture();
        BlockState dirt = BlockTypes.DIRT.getDefaultState();
        fixture.onChanged = () -> fixture.layers = new BlockLayers(dirt, BlockStates.WATER);

        assertTrue(
                fixture.updates.setBlockState(
                        Vector3i.ZERO,
                        new BlockLayers(dirt, BlockStates.AIR),
                        BlockUpdateFlags.DEFAULT
                                | BlockUpdateFlags.KNOWN_SHAPE
                                | BlockUpdateFlags.SKIP_ON_PLACE,
                        512));

        assertSame(BlockStates.WATER, fixture.layers.secondary());
        assertEquals(0, fixture.neighborReads);
        assertEquals(1, fixture.changes);
    }

    @Test
    void secondaryOnlyWritesStillValidateTheHostBlockEntity() {
        Fixture fixture = new Fixture();
        BlockState stone = fixture.layers.primary();

        assertTrue(
                fixture.updates.setBlockState(
                        Vector3i.ZERO,
                        new BlockLayers(stone, BlockStates.WATER),
                        BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS,
                        512));

        assertEquals(1, fixture.blockEntityChecks);
        assertEquals(1, fixture.changes);
    }

    @Test
    void wireShapeSuppressionDoesNotReadTheSourceChunkOrRunTheShapeHandler() {
        Fixture fixture = new Fixture();
        fixture.layers =
                new BlockLayers(BlockTypes.REDSTONE_WIRE.getDefaultState(), BlockStates.AIR);

        fixture.updates.shapeUpdate(
                Direction.WEST,
                BlockTypes.STONE.getDefaultState(),
                Vector3i.ZERO,
                Vector3i.from(-1, 0, 0),
                BlockUpdateFlags.SKIP_SHAPE_UPDATE_ON_WIRE,
                512);

        assertEquals(0, fixture.neighborReads);
        assertEquals(0, fixture.changes);
    }

    @Test
    void cancelledDestructionDoesNotStoreOrPublishTheReplacement() {
        Fixture fixture = new Fixture();
        BlockLayers original = fixture.layers;

        assertFalse(fixture.updates.destroyBlock(Vector3i.ZERO, true, 512));
        assertSame(original, fixture.layers);
        assertEquals(0, fixture.changes);
    }

    @Test
    void successfulDestructionNotifiesWithTheOriginalStateAfterStorage() {
        Fixture fixture = new Fixture();
        fixture.allowDestruction = true;
        fixture.expectShapeCheck = true;
        BlockState original = fixture.layers.primary();

        assertTrue(fixture.updates.destroyBlock(Vector3i.ZERO, false, 512));
        assertSame(original, fixture.destructionContext.affectedState());
        assertSame(BlockStates.AIR, fixture.stateWhenNotified);
    }

    @Test
    void aReplacementInterruptedByARemovalCallbackDoesNotNotifyDestruction() {
        Fixture fixture = new Fixture();
        fixture.allowDestruction = true;
        fixture.onRemoval =
                () ->
                        fixture.layers =
                                new BlockLayers(BlockTypes.DIRT.getDefaultState(), BlockStates.AIR);

        assertFalse(fixture.updates.destroyBlock(Vector3i.ZERO, false, 512));
        assertNull(fixture.destructionContext);
        assertSame(BlockTypes.DIRT.getDefaultState(), fixture.layers.primary());
    }

    private static final class Fixture implements LevelBlockUpdates.Storage {

        private BlockLayers layers;
        private final LevelBlockUpdates updates;
        private Runnable onChanged = () -> {};
        private Runnable onRemoval = () -> {};
        private boolean allowDestruction;
        private boolean expectShapeCheck;
        private GameEventContext destructionContext;
        private BlockState stateWhenNotified;
        private int changes;
        private int blockEntityChecks;
        private int neighborReads;

        private Fixture() {
            HeadlessServer.get();
            layers = new BlockLayers(BlockTypes.STONE.getDefaultState(), BlockStates.AIR);
            Level level =
                    (Level)
                            Proxy.newProxyInstance(
                                    Level.class.getClassLoader(),
                                    new Class<?>[] {Level.class},
                                    (proxy, method, args) ->
                                            switch (method.getName()) {
                                                case "getServer" -> HeadlessServer.get();
                                                case "sendGameEvent" -> {
                                                    assertSame(GameEvents.BLOCK_DESTROY, args[0]);
                                                    assertEquals(Vector3i.ZERO, args[1]);
                                                    destructionContext = (GameEventContext) args[2];
                                                    stateWhenNotified = layers.primary();
                                                    yield null;
                                                }
                                                case "isOutsideBuildHeight" -> false;
                                                case "getBlockState" ->
                                                        args.length == 1
                                                                        || args[1]
                                                                                == BlockLayer
                                                                                        .PRIMARY
                                                                ? layers.primary()
                                                                : layers.secondary();
                                                case "getLoadedBlock" -> {
                                                    Vector3i position = (Vector3i) args[0];
                                                    if (!position.equals(Vector3i.ZERO)) {
                                                        neighborReads++;
                                                        yield null;
                                                    }
                                                    yield new CloudBlock(
                                                            (Level) proxy,
                                                            position,
                                                            new org.cloudburstmc.api.block
                                                                            .BlockState[] {
                                                                layers.primary(), layers.secondary()
                                                            });
                                                }
                                                default ->
                                                        throw new AssertionError(
                                                                "Unexpected level call: " + method);
                                            });
            updates = new LevelBlockUpdates(level, this, 1000);
        }

        @Override
        public void store(Vector3i position, BlockLayers oldLayers, BlockLayers newLayers) {
            layers = newLayers;
        }

        @Override
        public void removeBlockEntity(Vector3i position, boolean sideEffects) {
            onRemoval.run();
        }

        @Override
        public void createBlockEntity(Vector3i position) {
            blockEntityChecks++;
        }

        @Override
        public void changed(
                Vector3i position, BlockLayers oldLayers, BlockLayers newLayers, int flags) {
            changes++;
            onChanged.run();
        }

        @Override
        public boolean destroyed(Block block, BlockLayers replacement, boolean drops) {
            return allowDestruction;
        }

        @Override
        public boolean allowNeighborUpdate(Block block, Vector3i sourcePosition) {
            return true;
        }

        @Override
        public boolean allowShapeUpdates(Block block) {
            assertTrue(expectShapeCheck, "Shape updates were suppressed");
            return false;
        }
    }
}
