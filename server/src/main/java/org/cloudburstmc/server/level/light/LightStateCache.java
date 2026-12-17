package org.cloudburstmc.server.level.light;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.server.block.CloudBlockState;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;

/**
 * Caches dampening, emission and face shapes per block state. Entries live on the block states themselves, so a
 * lookup is a field read, and every cache over the same registry shares them.
 */
public class LightStateCache {

    private final BlockRegistry registry;
    /**
     * The entry for air, which most reads return, kept here so they need not follow the state.
     */
    private @Nullable Entry air;

    public LightStateCache(BlockRegistry registry) {
        this.registry = registry;
    }

    /**
     * Returns the cached light properties and face classifications for a state.
     */
    public Entry entryFor(BlockState state) {
        return entry(state);
    }

    /**
     * Returns the combined opacity of the two block layers.
     */
    public int opacity(BlockState primary, BlockState secondary) {
        return opacity(entry(primary), entry(secondary));
    }

    /**
     * Returns the combined opacity of the two cached layer entries.
     */
    public int opacity(Entry primary, Entry secondary) {
        return Math.max(primary.dampening(), secondary.dampening());
    }

    /**
     * Returns the greatest light emission of the two block layers.
     */
    public int emission(BlockState primary, BlockState secondary) {
        return emission(entry(primary), entry(secondary));
    }

    /**
     * Returns the greatest emission of the two cached layer entries.
     */
    public int emission(Entry primary, Entry secondary) {
        return Math.max(primary.emission(), secondary.emission());
    }

    /**
     * Returns whether the layers seal the shared face in the source-to-target direction.
     */
    public boolean occludes(BlockState fromPrimary, BlockState fromSecondary, BlockState toPrimary, BlockState toSecondary, Direction direction) {
        return occludes(entry(fromPrimary), entry(fromSecondary), entry(toPrimary), entry(toSecondary), direction);
    }

    /**
     * Tests the shared face using cached source and target entries.
     */
    public boolean occludes(Entry fromPrimary, Entry fromSecondary, Entry toPrimary, Entry toSecondary, Direction direction) {
        Direction opposite = direction.getOpposite();
        FaceKind fromPrimaryFace = fromPrimary.faces()[direction.ordinal()];

        if (fromPrimaryFace == FaceKind.FULL) {
            return true;
        }

        FaceKind fromSecondaryFace = fromSecondary.faces()[direction.ordinal()];
        if (fromSecondaryFace == FaceKind.FULL) {
            return true;
        }

        FaceKind toPrimaryFace = toPrimary.faces()[opposite.ordinal()];
        if (toPrimaryFace == FaceKind.FULL) {
            return true;
        }

        FaceKind toSecondaryFace = toSecondary.faces()[opposite.ordinal()];
        if (toSecondaryFace == FaceKind.FULL) {
            return true;
        }

        if (fromPrimaryFace == FaceKind.EMPTY && fromSecondaryFace == FaceKind.EMPTY && toPrimaryFace == FaceKind.EMPTY && toSecondaryFace == FaceKind.EMPTY) {
            return false;
        }

        return LightOcclusion.occludes(this.registry, fromPrimary.state(), fromSecondary.state(), toPrimary.state(), toSecondary.state(), direction);
    }

    private Entry entry(BlockState state) {
        if (state == BlockStates.AIR) {
            Entry air = this.air;
            if (air == null) {
                air = this.air = this.stateEntry(state);
            }
            return air;
        }

        return this.stateEntry(state);
    }

    private Entry stateEntry(BlockState state) {
        CloudBlockState cloudState = (CloudBlockState) state;
        Entry entry = cloudState.getLightEntry();
        if (entry == null || entry.registry() != this.registry) {
            entry = create(state);
            cloudState.setLightEntry(entry);
        }
        return entry;
    }

    private Entry create(BlockState state) {
        FaceKind[] faces = new FaceKind[Direction.values().length];

        for (Direction direction : Direction.values()) {
            VoxelShape face = LightOcclusion.faceShape(this.registry, state, direction);
            faces[direction.ordinal()] = face.isEmpty() ? FaceKind.EMPTY : face.covers(CloudVoxelShapes.block()) ? FaceKind.FULL : FaceKind.PARTIAL;
        }

        return new Entry(this.registry, state, state.getLightDampening(), state.getLightEmission(), faces);
    }

    /**
     * Coverage of a block state's face for light occlusion.
     */
    public enum FaceKind {
        EMPTY,
        FULL,
        PARTIAL
    }

    /**
     * Cached properties of one block state.
     *
     * @param registry  the registry the face shapes came from
     * @param state     the block state
     * @param dampening the light attenuation
     * @param emission  the emitted light level
     * @param faces     direction-indexed classifications, which callers must not modify
     */
    public record Entry(BlockRegistry registry, BlockState state, int dampening, int emission, FaceKind[] faces) {
    }
}
