package org.cloudburstmc.server.level.chunk.system;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;

class AreaTaskQueueTest {

    private final ManualExecutor executor = new ManualExecutor();
    private final List<String> ran = new ArrayList<>();
    private final List<Throwable> failures = new ArrayList<>();

    @Test
    void separateAreasRunTogether() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 4);

        this.submit(queue, "a", 0, 0, 1, TaskPriority.NORMAL);
        this.submit(queue, "b", 10, 0, 1, TaskPriority.NORMAL);

        assertEquals(2, this.executor.started());
        assertEquals(2, queue.runningCount());
    }

    @Test
    void overlappingAreasWaitForEachOther() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 4);

        this.submit(queue, "a", 0, 0, 1, TaskPriority.NORMAL);
        this.submit(queue, "b", 2, 0, 1, TaskPriority.NORMAL);

        assertEquals(1, this.executor.started());
        assertEquals(1, queue.pendingCount());

        this.executor.runNext();

        assertEquals(1, this.executor.started());
        this.executor.runNext();
        assertEquals(List.of("a", "b"), this.ran);
    }

    @Test
    void tasksThreeChunksApartDoNotOverlap() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 4);

        this.submit(queue, "a", 0, 0, 1, TaskPriority.NORMAL);
        this.submit(queue, "b", 3, 3, 1, TaskPriority.NORMAL);

        assertEquals(2, this.executor.started());
    }

    @Test
    void tasksWithoutAClaimNeverWait() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 4);

        this.submit(queue, "a", 0, 0, 1, TaskPriority.NORMAL);
        this.submit(queue, "b", 0, 0, AreaTaskQueue.NO_CLAIM, TaskPriority.NORMAL);

        assertEquals(2, this.executor.started());
    }

    @Test
    void runningTasksNeverExceedTheLimit() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 2);

        this.submit(queue, "a", 0, 0, 0, TaskPriority.NORMAL);
        this.submit(queue, "b", 10, 0, 0, TaskPriority.NORMAL);
        this.submit(queue, "c", 20, 0, 0, TaskPriority.NORMAL);

        assertEquals(2, this.executor.started());
        this.executor.runNext();
        assertEquals(2, this.executor.started());
    }

    @Test
    void moreUrgentTasksStartFirst() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 1);

        this.submit(queue, "running", 0, 0, 0, TaskPriority.NORMAL);
        this.submit(queue, "low", 10, 0, 0, TaskPriority.LOW);
        this.submit(queue, "blocking", 20, 0, 0, TaskPriority.BLOCKING);
        this.executor.runAll();

        assertEquals(List.of("running", "blocking", "low"), this.ran);
    }

    @Test
    void equallyUrgentTasksStartInOrder() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 1);

        this.submit(queue, "first", 0, 0, 0, TaskPriority.NORMAL);
        this.submit(queue, "second", 10, 0, 0, TaskPriority.NORMAL);
        this.submit(queue, "third", 20, 0, 0, TaskPriority.NORMAL);
        this.executor.runAll();

        assertEquals(List.of("first", "second", "third"), this.ran);
    }

    @Test
    void aWaitingUrgentTaskKeepsLessUrgentOnesOutOfItsArea() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 4);

        this.submit(queue, "running", 0, 0, 1, TaskPriority.NORMAL);
        this.submit(queue, "urgent", 2, 0, 1, TaskPriority.HIGH);
        this.submit(queue, "later", 4, 0, 1, TaskPriority.LOW);

        assertEquals(1, this.executor.started(), "The low task would overlap the waiting high one");
        this.executor.runAll();
        assertEquals(List.of("running", "urgent", "later"), this.ran);
    }

    @Test
    void raisingThePriorityMovesAWaitingTaskForward() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 1);

        this.submit(queue, "running", 0, 0, 0, TaskPriority.NORMAL);
        this.submit(queue, "normal", 10, 0, 0, TaskPriority.NORMAL);
        AreaTaskQueue.Task raised = this.submit(queue, "raised", 20, 0, 0, TaskPriority.LOW);
        raised.raisePriority(TaskPriority.BLOCKING);
        this.executor.runAll();

        assertEquals(List.of("running", "raised", "normal"), this.ran);
    }

    @Test
    void cancellingDropsOnlyWaitingTasks() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 1);

        AreaTaskQueue.Task running = this.submit(queue, "running", 0, 0, 0, TaskPriority.NORMAL);
        AreaTaskQueue.Task waiting = this.submit(queue, "waiting", 10, 0, 0, TaskPriority.NORMAL);

        assertFalse(running.cancel());
        assertTrue(waiting.cancel());
        this.executor.runAll();

        assertEquals(List.of("running"), this.ran);
        assertEquals(0, queue.pendingCount());
    }

    @Test
    void aFailingTaskReportsItsFailureAndFreesItsArea() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 4);
        IllegalStateException failure = new IllegalStateException("Broken step");

        queue.submit(0, 0, 1, TaskPriority.NORMAL, () -> {
            throw failure;
        }, this.failures::add);
        this.submit(queue, "after", 1, 0, 1, TaskPriority.NORMAL);
        this.executor.runAll();

        assertEquals(List.of(failure), this.failures);
        assertEquals(List.of("after"), this.ran);
        assertEquals(0, queue.runningCount());
    }

    @Test
    void closingRejectsWaitingAndNewTasks() {
        AreaTaskQueue queue = new AreaTaskQueue(this.executor, 1);

        this.submit(queue, "running", 0, 0, 0, TaskPriority.NORMAL);
        this.submit(queue, "waiting", 10, 0, 0, TaskPriority.NORMAL);
        queue.close();
        this.submit(queue, "late", 20, 0, 0, TaskPriority.NORMAL);
        this.executor.runAll();

        assertEquals(List.of("running"), this.ran);
        assertEquals(2, this.failures.size());
        this.failures.forEach(failure -> assertInstanceOf(RejectedExecutionException.class, failure));
    }

    @Test
    void aRefusedTaskReportsTheRefusal() {
        AreaTaskQueue queue = new AreaTaskQueue(command -> {
            throw new RejectedExecutionException("Pool stopped");
        }, 1);

        this.submit(queue, "refused", 0, 0, 0, TaskPriority.NORMAL);

        assertTrue(this.ran.isEmpty());
        assertEquals(1, this.failures.size());
        assertEquals(0, queue.runningCount());
    }

    private AreaTaskQueue.Task submit(AreaTaskQueue queue, String name, int chunkX, int chunkZ, int radius,
                                      TaskPriority priority) {
        return queue.submit(chunkX, chunkZ, radius, priority, () -> this.ran.add(name), this.failures::add);
    }

    private static class ManualExecutor implements Executor {
        private final Deque<Runnable> queued = new ArrayDeque<>();

        @Override
        public void execute(Runnable command) {
            this.queued.add(command);
        }

        private int started() {
            return this.queued.size();
        }

        private void runNext() {
            Runnable next = this.queued.poll();
            assertNotNull(next, "No task was started");
            next.run();
        }

        private void runAll() {
            while (!this.queued.isEmpty()) {
                this.runNext();
            }
        }
    }
}
