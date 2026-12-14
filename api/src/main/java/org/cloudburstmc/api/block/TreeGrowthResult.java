package org.cloudburstmc.api.block;

import org.cloudburstmc.api.level.TreeType;

import java.util.List;
import java.util.Objects;

/**
 * A proposed tree and the block changes needed to grow it.
 * The list is unmodifiable, but each captured block can be edited before application.
 *
 * @param type    the tree form
 * @param changes the proposed changes
 */
public record TreeGrowthResult(TreeType type, List<BlockCapture> changes) {

    public TreeGrowthResult {
        Objects.requireNonNull(type, "type");
        changes = List.copyOf(changes);
    }
}
