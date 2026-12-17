package org.cloudburstmc.server.level.light;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.util.Direction;

import java.util.Arrays;

/**
 * Propagates one light channel, processing decreases before increases.
 *
 * <p>Both queues are primitive arrays that only grow, so draining allocates nothing once they have reached the
 * size the work needs. An increase entry carries the directions still worth checking: light spreading from a
 * neighbor never needs to go back to it. Instances belong to one thread and are empty again once drained.
 */
public class LightPropagation {

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Direction[] HORIZONTAL_DIRECTIONS = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final int ALL_DIRECTIONS = (1 << DIRECTIONS.length) - 1;
    private static final int INITIAL_CAPACITY = 4096;

    private final LightChannel channel;

    private long[] decreasePositions = new long[INITIAL_CAPACITY];
    private byte[] decreaseLevels = new byte[INITIAL_CAPACITY];
    private int decreaseHead;
    private int decreaseTail;

    private long[] increasePositions = new long[INITIAL_CAPACITY];
    private byte[] increaseDirections = new byte[INITIAL_CAPACITY];
    private int increaseHead;
    private int increaseTail;

    /**
     * Edge cells found wrong by {@link #checkChunkEdges}, invalidated only once every edge is checked so fixing one
     * does not change what the next is compared against.
     */
    private long[] edgeChecks = new long[INITIAL_CAPACITY];

    public LightPropagation(LightChannel channel) {
        this.channel = channel;
    }

    /**
     * Invalidates a changed cell and neighboring cells affected by its former light or shape.
     *
     * @param access access to the chunks around the changed cell
     * @param pos    the changed position packed by {@link LightPositions#pack}
     */
    public void invalidate(LightAccess access, long pos) {
        int x = LightPositions.x(pos);
        int y = LightPositions.y(pos);
        int z = LightPositions.z(pos);
        int old = access.light(x, y, z);
        BlockState primary = access.primary(x, y, z);
        BlockState secondary = access.secondary(x, y, z);
        int own = this.channel.ownValue(access.states(), primary, secondary, y, access.maxHeight());

        if (own != old) {
            access.setLight(x, y, z, own);
            this.queueDecrease(pos, old);
        }

        int minHeight = access.minHeight();
        int maxHeight = access.maxHeight();

        for (Direction direction : DIRECTIONS) {
            int nx = x + direction.getStepX();
            int ny = y + direction.getStepY();
            int nz = z + direction.getStepZ();

            if (ny < minHeight || ny >= maxHeight || !access.isLoaded(nx, nz)) {
                continue;
            }

            // Shape changes can remove support even when the former arrival is no longer observable.
            int current = access.light(nx, ny, nz);
            int relaxed = this.channel.recompute(access, nx, ny, nz);

            if (relaxed < current) {
                access.setLight(nx, ny, nz, relaxed);
                this.queueDecrease(LightPositions.pack(nx, ny, nz), current);
            }

            this.queueIncrease(LightPositions.pack(nx, ny, nz), ALL_DIRECTIONS);
        }

        if (own > 0) {
            this.queueIncrease(pos, ALL_DIRECTIONS);
        }
    }

    /**
     * Checks the light on both sides of a chunk's four edges against the light its neighbors give it, and
     * invalidates every cell that differs. Used for a chunk read with stored light, which is correct inside but was
     * saved beside neighbors whose light may have changed since. Sections lit evenly at the same level on both sides
     * are skipped, since neither side can then raise nor hold up the other. {@link #drain} then settles the changes.
     *
     * @param access the light of the task's area
     * @param area   the chunks of the task's area
     */
    public void checkChunkEdges(LightAccess access, LightArea area, int chunkX, int chunkZ) {
        SectionLight[] lights = area.light(this.channel);
        int minHeight = access.minHeight();
        int checks = 0;

        for (Direction direction : HORIZONTAL_DIRECTIONS) {
            int stepX = direction.getStepX();
            int stepZ = direction.getStepZ();
            if (area.chunk(chunkX + stepX, chunkZ + stepZ) == null) {
                continue;
            }

            // The first cell of the edge inside the chunk, and the step along it.
            int startX = (chunkX << 4) + (stepX > 0 ? 15 : 0);
            int startZ = (chunkZ << 4) + (stepZ > 0 ? 15 : 0);
            int alongX = stepX == 0 ? 1 : 0;
            int alongZ = stepZ == 0 ? 1 : 0;

            for (int sectionY = 0; sectionY < area.sectionCount(); sectionY++) {
                int level = lights[area.slot(chunkX, chunkZ, sectionY)].uniformLevel();
                if (level >= 0 && level == lights[area.slot(chunkX + stepX, chunkZ + stepZ, sectionY)].uniformLevel()) {
                    continue;
                }

                int baseY = minHeight + (sectionY << 4);
                for (int y = baseY; y < baseY + 16; y++) {
                    for (int i = 0; i < 16; i++) {
                        int x = startX + alongX * i;
                        int z = startZ + alongZ * i;
                        if (this.channel.recompute(access, x, y, z) != access.light(x, y, z)) {
                            checks = this.addEdgeCheck(checks, LightPositions.pack(x, y, z));
                        }

                        int nx = x + stepX;
                        int nz = z + stepZ;
                        if (this.channel.recompute(access, nx, y, nz) != access.light(nx, y, nz)) {
                            checks = this.addEdgeCheck(checks, LightPositions.pack(nx, y, nz));
                        }
                    }
                }
            }
        }

        for (int i = 0; i < checks; i++) {
            this.invalidate(access, this.edgeChecks[i]);
        }
    }

    /**
     * Queues an already-lit position to spread its current light.
     */
    public void source(long pos) {
        this.queueIncrease(pos, ALL_DIRECTIONS);
    }

    /**
     * Propagates every queued change until both queues are empty.
     */
    public void drain(LightAccess access) {
        while (true) {
            if (this.decreaseHead < this.decreaseTail) {
                int index = this.decreaseHead++;
                this.decrease(access, this.decreasePositions[index], this.decreaseLevels[index]);
            } else if (this.increaseHead < this.increaseTail) {
                int index = this.increaseHead++;
                this.increase(access, this.increasePositions[index], this.increaseDirections[index]);
            } else {
                break;
            }
        }

        this.decreaseHead = 0;
        this.decreaseTail = 0;
        this.increaseHead = 0;
        this.increaseTail = 0;
    }

    private void decrease(LightAccess access, long position, int oldLevel) {
        int x = LightPositions.x(position);
        int y = LightPositions.y(position);
        int z = LightPositions.z(position);
        LightStateCache states = access.states();
        LightStateCache.Entry fromPrimary = states.entryFor(access.primary(x, y, z));
        LightStateCache.Entry fromSecondary = states.entryFor(access.secondary(x, y, z));
        int minHeight = access.minHeight();
        int maxHeight = access.maxHeight();

        for (Direction direction : DIRECTIONS) {
            int nx = x + direction.getStepX();
            int ny = y + direction.getStepY();
            int nz = z + direction.getStepZ();

            if (ny < minHeight || ny >= maxHeight || (direction.getStepY() == 0 && !access.isLoaded(nx, nz))) {
                continue;
            }

            int current = access.light(nx, ny, nz);
            if (current <= 0) {
                continue;
            }

            BlockState toPrimary = access.primary(nx, ny, nz);
            BlockState toSecondary = access.secondary(nx, ny, nz);

            // Arrivals never exceed the spread level, so a neighbor already
            // above it keeps its light and only needs a fresh increase visit.
            if (current <= oldLevel && current <= this.channel.arrive(states, fromPrimary, fromSecondary, states.entryFor(toPrimary), states.entryFor(toSecondary), direction, oldLevel)) {
                int own = this.channel.ownValue(states, toPrimary, toSecondary, ny, maxHeight);

                // Unchanged emitters must not repeatedly withdraw each other's support.
                if (own != current) {
                    access.setLight(nx, ny, nz, own);
                    this.queueDecrease(LightPositions.pack(nx, ny, nz), current);
                }

                if (own > 0) {
                    this.queueIncrease(LightPositions.pack(nx, ny, nz), ALL_DIRECTIONS);
                }
            } else {
                this.queueIncrease(LightPositions.pack(nx, ny, nz), ALL_DIRECTIONS);
            }
        }
    }

    private void increase(LightAccess access, long position, int directions) {
        int x = LightPositions.x(position);
        int y = LightPositions.y(position);
        int z = LightPositions.z(position);

        if (y < access.minHeight() || y >= access.maxHeight() || !access.isLoaded(x, z)) {
            return;
        }

        // Light at 1 or below reaches no neighbor.
        int level = access.light(x, y, z);
        if (level <= 1) {
            return;
        }

        LightStateCache states = access.states();
        LightStateCache.Entry fromPrimary = states.entryFor(access.primary(x, y, z));
        LightStateCache.Entry fromSecondary = states.entryFor(access.secondary(x, y, z));
        int minHeight = access.minHeight();
        int maxHeight = access.maxHeight();

        for (int remaining = directions; remaining != 0; remaining &= remaining - 1) {
            Direction direction = DIRECTIONS[Integer.numberOfTrailingZeros(remaining)];
            int nx = x + direction.getStepX();
            int ny = y + direction.getStepY();
            int nz = z + direction.getStepZ();

            // Up and down stay in the column already checked.
            if (ny < minHeight || ny >= maxHeight || (direction.getStepY() == 0 && !access.isLoaded(nx, nz))) {
                continue;
            }

            // Arrivals lose at least one level, except full skylight going straight down, so a neighbor already at
            // the most this step could give cannot rise from here.
            int current = access.light(nx, ny, nz);
            if (current >= this.ceiling(direction, level)) {
                continue;
            }

            int arrival = this.channel.arrive(states, fromPrimary, fromSecondary,
                    states.entryFor(access.primary(nx, ny, nz)), states.entryFor(access.secondary(nx, ny, nz)),
                    direction, level);

            if (arrival > current) {
                access.setLight(nx, ny, nz, arrival);
                if (arrival > 1) {
                    this.queueIncrease(LightPositions.pack(nx, ny, nz), ALL_DIRECTIONS & ~(1 << direction.getOpposite().ordinal()));
                }
            }
        }
    }

    /**
     * Returns the most light one step in this direction can deliver from {@code level}.
     */
    private int ceiling(Direction direction, int level) {
        return this.channel == LightChannel.SKY && direction == Direction.DOWN && level == 15 ? 15 : level - 1;
    }

    private int addEdgeCheck(int checks, long position) {
        if (checks == this.edgeChecks.length) {
            this.edgeChecks = Arrays.copyOf(this.edgeChecks, grownCapacity(checks));
        }
        this.edgeChecks[checks] = position;
        return checks + 1;
    }

    private void queueDecrease(long position, int oldLevel) {
        if (this.decreaseTail == this.decreasePositions.length) {
            int live = this.decreaseTail - this.decreaseHead;
            if (live <= this.decreasePositions.length >> 1) {
                System.arraycopy(this.decreasePositions, this.decreaseHead, this.decreasePositions, 0, live);
                System.arraycopy(this.decreaseLevels, this.decreaseHead, this.decreaseLevels, 0, live);
            } else {
                int capacity = grownCapacity(this.decreasePositions.length);
                this.decreasePositions = Arrays.copyOfRange(this.decreasePositions, this.decreaseHead, this.decreaseHead + capacity);
                this.decreaseLevels = Arrays.copyOfRange(this.decreaseLevels, this.decreaseHead, this.decreaseHead + capacity);
            }

            this.decreaseHead = 0;
            this.decreaseTail = live;
        }

        this.decreasePositions[this.decreaseTail] = position;
        this.decreaseLevels[this.decreaseTail] = (byte) oldLevel;
        this.decreaseTail++;
    }

    private void queueIncrease(long position, int directions) {
        if (this.increaseTail == this.increasePositions.length) {
            int live = this.increaseTail - this.increaseHead;
            if (live <= this.increasePositions.length >> 1) {
                System.arraycopy(this.increasePositions, this.increaseHead, this.increasePositions, 0, live);
                System.arraycopy(this.increaseDirections, this.increaseHead, this.increaseDirections, 0, live);
            } else {
                int capacity = grownCapacity(this.increasePositions.length);
                this.increasePositions = Arrays.copyOfRange(this.increasePositions, this.increaseHead, this.increaseHead + capacity);
                this.increaseDirections = Arrays.copyOfRange(this.increaseDirections, this.increaseHead, this.increaseHead + capacity);
            }

            this.increaseHead = 0;
            this.increaseTail = live;
        }

        this.increasePositions[this.increaseTail] = position;
        this.increaseDirections[this.increaseTail] = (byte) directions;
        this.increaseTail++;
    }

    private static int grownCapacity(int capacity) {
        return capacity + (capacity >> 1);
    }
}
