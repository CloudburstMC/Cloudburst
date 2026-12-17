package org.cloudburstmc.server.level.light;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Runs submitted light tasks one at a time on the test thread, in the order they were submitted.
 */
public class LightTestTasks implements LevelLightEngine.AreaExecutor {

    private final BlockingQueue<Submission> pending = new LinkedBlockingQueue<>();

    @Override
    public CompletableFuture<Void> submit(int chunkX, int chunkZ, int radius, Runnable task) {
        CompletableFuture<Void> completion = new CompletableFuture<>();
        this.pending.add(new Submission(task, completion));
        return completion;
    }

    /**
     * Returns how many submitted tasks have not run yet.
     */
    public int pendingCount() {
        return this.pending.size();
    }

    public void runNext() {
        Submission next;

        try {
            next = this.pending.poll(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted waiting for a light task", interrupted);
        }

        if (next == null) {
            throw new AssertionError("No light task was submitted");
        }

        try {
            next.task.run();
            next.completion.complete(null);
        } catch (Throwable error) {
            next.completion.completeExceptionally(error);
        }
    }

    /**
     * Runs tasks until the engine is idle, then rethrows any task failure.
     */
    public void drain(LevelLightEngine engine) {
        for (int task = 0; task < 100_000; task++) {
            if (engine.isIdle()) {
                engine.checkFailure();
                return;
            }

            this.runNext();
        }

        throw new AssertionError("Lighting did not drain within the task budget");
    }

    private record Submission(Runnable task, CompletableFuture<Void> completion) {
    }
}
