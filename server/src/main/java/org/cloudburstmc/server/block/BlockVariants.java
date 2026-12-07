package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

/**
 * Two block types that are one block in an off and an on variant, such as an unlit and a lit
 * redstone torch. A change between the variants keeps the block, its scheduled ticks and its
 * block entity.
 *
 * @param off      the type of the off variant, which represents the block
 * @param on       the type of the on variant
 * @param property what the on variant means
 */
public record BlockVariants(BlockType off, BlockType on, BlockVariantProperty property) {

    public BlockVariants {
        checkNotNull(off, "off");
        checkNotNull(on, "on");
        checkNotNull(property, "property");
        checkArgument(off != on, "Variants of %s must be different types", off.getId());
    }

    /**
     * Checks whether a state is the on variant.
     *
     * @param state a state of either variant
     * @return whether the state is the on variant
     */
    public boolean isOn(BlockState state) {
        return state.getType() == this.on;
    }

    /**
     * Returns a state as the given variant, keeping every trait both variants share.
     *
     * @param state a state of either variant
     * @param on    whether to return the on variant
     * @return the state as the requested variant
     */
    public BlockState with(BlockState state, boolean on) {
        BlockType type = on ? this.on : this.off;
        return state.getType() == type ? state : type.getDefaultState().copyTraits(state);
    }
}
