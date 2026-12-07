package org.cloudburstmc.server.dispenser;

import org.cloudburstmc.api.item.ItemStack;

/**
 * The outcome of one dispense behavior. A success or a stopping failure ends the dispense, and a
 * failure lets the next behavior try.
 */
public sealed interface DispenseResult {

    static DispenseResult success(ItemStack remaining) {
        return new Success(remaining);
    }

    static DispenseResult failure() {
        return Failure.INSTANCE;
    }

    static DispenseResult stoppingFailure() {
        return StoppingFailure.INSTANCE;
    }

    boolean shouldStop();

    record Success(ItemStack remaining) implements DispenseResult {

        @Override
        public boolean shouldStop() {
            return true;
        }
    }

    enum Failure implements DispenseResult {
        INSTANCE;

        @Override
        public boolean shouldStop() {
            return false;
        }
    }

    enum StoppingFailure implements DispenseResult {
        INSTANCE;

        @Override
        public boolean shouldStop() {
            return true;
        }
    }
}
