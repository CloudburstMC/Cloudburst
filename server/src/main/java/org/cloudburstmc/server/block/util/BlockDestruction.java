package org.cloudburstmc.server.block.util;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.level.BlockEffect;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;

@UtilityClass
public class BlockDestruction {

    /**
     * Removes a block and its validated partner without resolving a second set of drops.
     * The caller handles the initiating block's break effect.
     */
    public static void removePair(Block block, @Nullable Block partner) {
        if (partner == null) {
            block.set(BlockStates.AIR);
            return;
        }

        BlockState blockState = block.getState();
        BlockState partnerState = partner.getState();
        block.set(BlockStates.AIR, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE);
        partner.set(BlockStates.AIR, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE);

        Level level = block.getLevel();
        level.playBlockEffect(partner.getPosition(), partnerState, BlockEffect.BREAK);
        level.updateNeighborsAt(block.getPosition(), blockState.getType());
        level.updateNeighborsAt(partner.getPosition(), partnerState.getType());
    }
}
