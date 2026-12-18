package org.cloudburstmc.server;

import org.cloudburstmc.api.ServerTickManager;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.level.TickThread;

import java.util.concurrent.TimeUnit;

/**
 * Decides once per tick whether the game runs, and paces the {@link ServerTickLoop}.
 */
public class CloudServerTickManager implements ServerTickManager {

    private static final float DEFAULT_TICK_RATE = 20;
    private static final float MIN_TICK_RATE = 1;
    private static final float MAX_TICK_RATE = 10_000;

    private boolean runningNormally = true;
    private boolean frozen;
    private int stepTicks;
    private float tickRate = DEFAULT_TICK_RATE;
    private long nanosPerTick = nanosPerTick(DEFAULT_TICK_RATE);
    private boolean sprinting;
    private long sprintTicks;
    private boolean frozenBeforeSprint;

    /**
     * Decides whether the game runs this tick. Called once at the start of every tick.
     */
    public void tick() {
        this.runningNormally = !this.frozen || this.stepTicks > 0;
        if (this.stepTicks > 0) {
            this.stepTicks--;
        }
    }

    @Override
    public boolean isRunningNormally() {
        return this.runningNormally;
    }

    @Override
    public boolean isFrozen() {
        return this.frozen;
    }

    @Override
    public void setFrozen(boolean frozen) {
        TickThread.ensureTickThread("Freezing the game");
        if (frozen) {
            this.stopSprinting();
            this.stopStepping();
        }
        this.frozen = frozen;
    }

    @Override
    public boolean isStepping() {
        return this.stepTicks > 0;
    }

    @Override
    public boolean stepGameIfFrozen(int ticks) {
        TickThread.ensureTickThread("Stepping the game");
        checkTicks(ticks);
        if (!this.frozen) {
            return false;
        }

        this.stepTicks = ticks;
        return true;
    }

    @Override
    public void stopStepping() {
        TickThread.ensureTickThread("Stopping a step");
        this.stepTicks = 0;
    }

    /**
     * Returns the length of one tick at the current tick rate.
     */
    public long nanosPerTick() {
        return this.nanosPerTick;
    }

    @Override
    public float getTickRate() {
        return this.tickRate;
    }

    @Override
    public void setTickRate(float tickRate) {
        TickThread.ensureTickThread("Changing the tick rate");
        if (!(tickRate >= MIN_TICK_RATE && tickRate <= MAX_TICK_RATE)) {
            throw new IllegalArgumentException("Tick rate must be from " + MIN_TICK_RATE + " to " + MAX_TICK_RATE + ", was " + tickRate);
        }

        this.tickRate = tickRate;
        this.nanosPerTick = nanosPerTick(tickRate);
    }

    /**
     * Returns whether the next tick starts without waiting. A sprint ends here once all of its ticks have run.
     */
    public boolean sprintThisTick() {
        if (!this.sprinting) {
            return false;
        }

        if (this.sprintTicks == 0) {
            this.finishSprint();
            return false;
        }

        this.sprintTicks--;
        return true;
    }

    @Override
    public boolean isSprinting() {
        return this.sprinting;
    }

    @Override
    public void requestGameToSprint(int ticks) {
        TickThread.ensureTickThread("Sprinting the game");
        checkTicks(ticks);
        if (!this.sprinting) {
            this.frozenBeforeSprint = this.frozen;
        }

        this.frozen = false;
        this.stepTicks = 0;
        this.sprinting = true;
        this.sprintTicks = ticks;
    }

    @Override
    public void stopSprinting() {
        TickThread.ensureTickThread("Stopping a sprint");
        if (this.sprinting) {
            this.finishSprint();
        }
    }

    private void finishSprint() {
        this.sprinting = false;
        this.sprintTicks = 0;
        this.frozen = this.frozenBeforeSprint;
    }

    @Override
    public boolean isFrozen(Entity entity) {
        return !this.runningNormally && !(entity instanceof Player) && !carriesPlayer(entity);
    }

    private static boolean carriesPlayer(Entity entity) {
        for (Entity passenger : entity.getPassengers()) {
            if (passenger instanceof Player || carriesPlayer(passenger)) {
                return true;
            }
        }
        return false;
    }

    private static long nanosPerTick(float tickRate) {
        return (long) (TimeUnit.SECONDS.toNanos(1) / (double) tickRate);
    }

    private static void checkTicks(int ticks) {
        if (ticks < 1) {
            throw new IllegalArgumentException("Ticks must be at least 1, was " + ticks);
        }
    }
}
