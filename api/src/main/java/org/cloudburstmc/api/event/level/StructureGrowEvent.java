package org.cloudburstmc.api.event.level;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockCapture;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.TreeType;
import org.cloudburstmc.api.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Called before a tree grows naturally or through bone meal.
 * Cancellation prevents natural growth. For bone meal,
 * {@link org.cloudburstmc.api.event.block.BlockFertilizeEvent} receives this event's
 * cancellation state and can override it.
 */
public class StructureGrowEvent extends CancellableLevelEvent {

    private final Location location;
    private final TreeType species;
    private final boolean fromBonemeal;
    private final @Nullable Player player;
    private final List<BlockCapture> blocks;

    /**
     * @param location     the growth origin
     * @param species      the proposed tree form
     * @param fromBonemeal whether bone meal caused growth
     * @param player       the player applying bone meal, or {@code null}
     * @param blocks       the proposed block changes
     */
    public StructureGrowEvent(Location location, TreeType species, boolean fromBonemeal, @Nullable Player player, List<BlockCapture> blocks) {
        super(Objects.requireNonNull(location, "location").getLevel());
        this.location = location;
        this.species = Objects.requireNonNull(species, "species");
        this.fromBonemeal = fromBonemeal;
        this.player = player;
        this.blocks = new ArrayList<>(Objects.requireNonNull(blocks, "blocks"));
    }

    /**
     * @return the growth origin
     */
    public Location getLocation() {
        return this.location;
    }

    /**
     * @return the proposed tree form
     */
    public TreeType getSpecies() {
        return this.species;
    }

    /**
     * @return whether bone meal caused growth
     */
    public boolean isFromBonemeal() {
        return this.fromBonemeal;
    }

    /**
     * @return the player applying bone meal, or {@code null}
     */
    public @Nullable Player getPlayer() {
        return this.player;
    }

    /**
     * Returns the mutable changes to apply when growth is allowed.
     * Each capture's state and block entity contents can also be edited directly.
     * Bone-meal growth passes listener changes on to {@code BlockFertilizeEvent}.
     * Entries may be added, removed or replaced. All entries must belong to this level.
     * Any block entity contents must match the proposed block type.
     * Growth is abandoned if the source or a listed block changes before application.
     *
     * @return the proposed block changes
     */
    public List<BlockCapture> getBlocks() {
        return this.blocks;
    }
}
