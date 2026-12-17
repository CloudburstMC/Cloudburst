package org.cloudburstmc.server.level.chunk.system;

/**
 * Fails a chunk whose next step needs a neighbor that failed. Its cause is always the failure that started the
 * cascade, never another neighbor's, and it carries no stack trace of its own.
 */
public class NeighbourFailedException extends RuntimeException {

    private final int neighbourX;
    private final int neighbourZ;

    public NeighbourFailedException(int neighbourX, int neighbourZ, Throwable neighbourFailure) {
        super("Neighbour chunk " + neighbourX + ", " + neighbourZ + " failed", rootOf(neighbourFailure), false, false);
        this.neighbourX = neighbourX;
        this.neighbourZ = neighbourZ;
    }

    public int getNeighbourX() {
        return this.neighbourX;
    }

    public int getNeighbourZ() {
        return this.neighbourZ;
    }

    private static Throwable rootOf(Throwable failure) {
        return failure instanceof NeighbourFailedException cascaded ? cascaded.getCause() : failure;
    }
}
