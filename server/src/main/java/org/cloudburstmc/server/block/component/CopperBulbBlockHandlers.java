package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.ComplexBlockHandler;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class CopperBulbBlockHandlers {

    public static final ComplexBlockHandler ON_PLACED = CopperBulbBlockHandlers::checkAndFlip;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> checkAndFlip(block);

    private static void checkAndFlip(Block block) {
        BlockState state = block.getState();
        boolean signal = block.getLevel().hasNeighborSignal(block.getPosition());
        boolean powered = state.ensureTrait(BlockTraits.IS_POWERED);
        if (signal == powered || !RedstoneEvents.callBinaryRedstoneChange(block, signal)) {
            return;
        }

        BlockState updated = state;
        if (!powered) {
            updated = updated.withTrait(BlockTraits.IS_LIT, !state.ensureTrait(BlockTraits.IS_LIT));
            playSound(block, updated);
        }

        block.getLevel().setBlockState(block.getPosition(), updated.withTrait(BlockTraits.IS_POWERED, signal), BlockUpdateFlags.DEFAULT);
    }

    private static void playSound(Block block, BlockState state) {
        if (block.getLevel() instanceof CloudLevel level) {
            SoundEvent sound = state.ensureTrait(BlockTraits.IS_LIT) ? SoundEvent.COPPER_BULB_ON : SoundEvent.COPPER_BULB_OFF;
            level.addLevelSoundEvent(block.getPosition(), sound, BlockPalette.INSTANCE.network().getDefinition(state).getRuntimeId());
        }
    }
}
