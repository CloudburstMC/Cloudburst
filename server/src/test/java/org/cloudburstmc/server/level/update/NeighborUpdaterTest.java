package org.cloudburstmc.server.level.update;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NeighborUpdaterTest {

    @Test
    void nestedNotificationsRunBeforeTheRemainingNeighborsInRequestOrder() {
        Recorder recorder = new Recorder();
        NeighborUpdater updater = new NeighborUpdater(recorder, 100);
        Vector3i first = Vector3i.from(20, 0, 0);
        Vector3i second = Vector3i.from(30, 0, 0);
        recorder.onFirst = () -> {
            updater.neighborChanged(first, null);
            updater.neighborChanged(second, null);
        };

        updater.updateNeighborsAtExceptFromFacing(Vector3i.ZERO, null, Direction.DOWN);

        assertEquals(List.of(Vector3i.from(-1, 0, 0), first, second, Vector3i.from(1, 0, 0),
                Vector3i.from(0, 1, 0), Vector3i.from(0, 0, -1), Vector3i.from(0, 0, 1)), recorder.positions);
    }

    @Test
    void exceptionsClearPendingNotificationsBeforeTheNextChain() {
        Recorder recorder = new Recorder();
        NeighborUpdater updater = new NeighborUpdater(recorder, 100);
        recorder.onFirst = () -> {
            updater.neighborChanged(Vector3i.from(20, 0, 0), null);
            throw new IllegalStateException("Callback failed");
        };

        assertThrows(IllegalStateException.class, () -> updater.neighborChanged(Vector3i.ZERO, null));
        updater.neighborChanged(Vector3i.from(30, 0, 0), null);
        assertEquals(List.of(Vector3i.ZERO, Vector3i.from(30, 0, 0)), recorder.positions);
    }

    private static final class Recorder implements NeighborUpdater.UpdateExecutor {

        private final List<Vector3i> positions = new ArrayList<>();
        private Runnable onFirst = () -> {};

        @Override
        public void neighborChanged(Vector3i position, BlockState state, BlockType source,
                                    Vector3i sourcePosition, boolean movedByPiston) {
            positions.add(position);
            if (positions.size() == 1) {
                onFirst.run();
            }
        }

        @Override
        public void shapeUpdate(Direction direction, BlockState neighborState, Vector3i position,
                                Vector3i neighborPosition, int flags, int limit) {
            fail("Unexpected shape update");
        }
    }
}
