package org.cloudburstmc.server.level.chunk.system;

import lombok.extern.log4j.Log4j2;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/**
 * Runs chunk tasks on a pool so that no two running tasks touch the same chunks.
 *
 * <p>Each task claims the square of chunks within its radius. A pending task starts, most urgent first, as soon as
 * its square is clear of every running task's square, so separate areas run in parallel. A waiting task also keeps
 * less urgent tasks out of its square, so they cannot hold it back forever. Tasks never wait for each other while
 * running.
 */
@Log4j2
public class AreaTaskQueue {

    /**
     * The radius of a task that claims no chunks and runs alongside every other task.
     */
    public static final int NO_CLAIM = -1;

    private final Executor executor;
    private final int maxRunning;
    private final Object lock = new Object();
    private final TreeSet<Task> pending = new TreeSet<>();
    private final List<Task> running = new ArrayList<>();
    /**
     * Completes once the queue is closed and no task runs anymore.
     */
    private final CompletableFuture<Void> stopped = new CompletableFuture<>();
    private long nextSequence;
    private boolean closed;

    /**
     * @param executor   runs the tasks
     * @param maxRunning how many tasks may run at once, normally the executor's thread count
     */
    public AreaTaskQueue(Executor executor, int maxRunning) {
        this.executor = executor;
        this.maxRunning = Math.max(1, maxRunning);
    }

    /**
     * Queues a task claiming the chunks within {@code radius} of a chunk.
     *
     * @param onFailure receives the failure when the task throws or the pool rejects it
     */
    public Task submit(int chunkX, int chunkZ, int radius, TaskPriority priority, Runnable work, Consumer<Throwable> onFailure) {
        Task task;
        synchronized (this.lock) {
            task = new Task(chunkX, chunkZ, radius, priority, this.nextSequence++, work, onFailure);
            if (this.closed) {
                task.state = Task.CANCELLED;
            } else {
                this.pending.add(task);
            }
        }

        if (task.state == Task.CANCELLED) {
            onFailure.accept(new RejectedExecutionException("Chunk task queue is closed"));
            return task;
        }

        this.pump();
        return task;
    }

    /**
     * Returns how many tasks wait to start.
     */
    public int pendingCount() {
        synchronized (this.lock) {
            return this.pending.size();
        }
    }

    /**
     * Returns how many tasks are running.
     */
    public int runningCount() {
        synchronized (this.lock) {
            return this.running.size();
        }
    }

    /**
     * Cancels every task that has not started and refuses new ones. Running tasks finish.
     *
     * @return completion once no task runs anymore
     */
    public CompletableFuture<Void> close() {
        List<Task> cancelled;
        boolean idle;
        synchronized (this.lock) {
            this.closed = true;
            cancelled = new ArrayList<>(this.pending);
            this.pending.clear();
            cancelled.forEach(task -> task.state = Task.CANCELLED);
            idle = this.running.isEmpty();
        }

        RejectedExecutionException closed = new RejectedExecutionException("Chunk task queue is closed");
        cancelled.forEach(task -> task.onFailure.accept(closed));
        if (idle) {
            this.stopped.complete(null);
        }

        return this.stopped;
    }

    private void pump() {
        List<Task> starting = new ArrayList<>();
        synchronized (this.lock) {
            List<Task> waiting = new ArrayList<>();
            Iterator<Task> iterator = this.pending.iterator();
            while (iterator.hasNext() && this.running.size() < this.maxRunning) {
                Task task = iterator.next();
                if (this.isClear(task, waiting)) {
                    iterator.remove();
                    task.state = Task.RUNNING;
                    this.running.add(task);
                    starting.add(task);
                } else {
                    waiting.add(task);
                }
            }
        }

        for (Task task : starting) {
            try {
                this.executor.execute(() -> this.run(task));
            } catch (RejectedExecutionException rejected) {
                this.finish(task);
                task.onFailure.accept(rejected);
            }
        }
    }

    private boolean isClear(Task task, List<Task> waiting) {
        for (Task other : this.running) {
            if (task.overlaps(other)) {
                return false;
            }
        }

        for (Task other : waiting) {
            if (other.priority.isMoreUrgentThan(task.priority) && task.overlaps(other)) {
                return false;
            }
        }

        return true;
    }

    private void run(Task task) {
        try {
            task.work.run();
        } catch (Throwable failure) {
            try {
                task.onFailure.accept(failure);
            } catch (Throwable handlerFailure) {
                log.error("Chunk task failure handler failed", handlerFailure);
            }
        } finally {
            this.finish(task);
            this.pump();
        }
    }

    private void finish(Task task) {
        boolean stopped;
        synchronized (this.lock) {
            this.running.remove(task);
            task.state = Task.DONE;
            stopped = this.closed && this.running.isEmpty();
        }

        if (stopped) {
            this.stopped.complete(null);
        }
    }

    /**
     * A queued claim on a square of chunks.
     */
    public class Task implements Comparable<Task> {

        private static final int PENDING = 0;
        private static final int RUNNING = 1;
        private static final int DONE = 2;
        private static final int CANCELLED = 3;

        private final int chunkX;
        private final int chunkZ;
        private final int radius;
        private final long sequence;
        private final Runnable work;
        private final Consumer<Throwable> onFailure;
        private TaskPriority priority;
        private int state = PENDING;

        private Task(int chunkX, int chunkZ, int radius, TaskPriority priority, long sequence, Runnable work, Consumer<Throwable> onFailure) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.radius = radius;
            this.priority = priority;
            this.sequence = sequence;
            this.work = work;
            this.onFailure = onFailure;
        }

        /**
         * Moves a task that has not started forward when {@code priority} is more urgent than its own.
         */
        public void raisePriority(TaskPriority priority) {
            boolean raised = false;
            synchronized (AreaTaskQueue.this.lock) {
                if (this.state == PENDING && priority.isMoreUrgentThan(this.priority) && AreaTaskQueue.this.pending.remove(this)) {
                    this.priority = priority;
                    AreaTaskQueue.this.pending.add(this);
                    raised = true;
                }
            }

            if (raised) {
                AreaTaskQueue.this.pump();
            }
        }

        /**
         * Drops the task if it has not started.
         *
         * @return whether the task will not run
         */
        public boolean cancel() {
            synchronized (AreaTaskQueue.this.lock) {
                if (this.state == PENDING && AreaTaskQueue.this.pending.remove(this)) {
                    this.state = CANCELLED;
                }
                return this.state == CANCELLED;
            }
        }

        private boolean overlaps(Task other) {
            if (this.radius == NO_CLAIM || other.radius == NO_CLAIM) {
                return false;
            }

            int reach = this.radius + other.radius;
            return Math.abs(this.chunkX - other.chunkX) <= reach && Math.abs(this.chunkZ - other.chunkZ) <= reach;
        }

        @Override
        public int compareTo(Task other) {
            int byPriority = Integer.compare(this.priority.ordinal(), other.priority.ordinal());
            return byPriority != 0 ? byPriority : Long.compare(this.sequence, other.sequence);
        }
    }
}
