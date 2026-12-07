package org.cloudburstmc.server.level.update;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Queues block events and runs them in insertion order without duplicates. Events queued while
 * the queue runs are run in the same pass.
 */
public final class BlockEventQueue {

    private final ObjectLinkedOpenHashSet<BlockEvent> events = new ObjectLinkedOpenHashSet<>();
    private final List<BlockEvent> toReschedule = new ArrayList<>();

    /**
     * Queues an event unless an equal event is already queued.
     */
    public void add(BlockEvent event) {
        this.events.add(event);
    }

    /**
     * Runs every queued event whose position can be ticked. Events at other positions stay queued.
     *
     * @param canRun whether events at a position can run now
     * @param runner runs one event
     */
    public void run(Predicate<Vector3i> canRun, EventRunner runner) {
        this.toReschedule.clear();
        while (!this.events.isEmpty()) {
            BlockEvent event = this.events.removeFirst();
            if (canRun.test(event.position())) {
                runner.run(event);
            } else {
                this.toReschedule.add(event);
            }
        }

        this.events.addAll(this.toReschedule);
        this.toReschedule.clear();
    }

    /**
     * A queued block event.
     *
     * @param position the block position
     * @param type     the block type that receives the event
     * @param event    the event identifier
     * @param data     the event data
     */
    public record BlockEvent(Vector3i position, BlockType type, int event, int data) {
    }

    /**
     * Runs one block event.
     */
    @FunctionalInterface
    public interface EventRunner {

        void run(BlockEvent event);
    }
}
