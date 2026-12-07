package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.BlockLootHandler;
import org.cloudburstmc.api.block.component.RedstoneSignalHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.level.WorldClock;
import org.cloudburstmc.server.block.BlockVariants;
import org.cloudburstmc.server.event.RedstoneEvents;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.math.PeriodicKeyframeTrack;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.List;

@UtilityClass
public class DaylightDetectorBlockHandlers {

    public static final int UPDATE_PERIOD = 20;

    private static final float SUN_EASE_FACTOR = 0.2f;

    public static final BlockLootHandler GET_LOOT = (_, _) -> List.of(ItemStack.from(BlockStates.DAYLIGHT_DETECTOR));

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, _) ->
            block.getState().ensureTrait(BlockTraits.REDSTONE_SIGNAL);

    public static TickBlockHandler updateSignalStrength(PeriodicKeyframeTrack sunAngle) {
        return (block, _) -> updateSignalStrength(block, block.getState(), sunAngle);
    }

    public static UseBlockHandler use(PeriodicKeyframeTrack sunAngle) {
        return (block, player, _, _, _) -> {
            if (player == null || !player.isSurvival() && !player.isCreative()) {
                return UseResult.PASS;
            }

            setInverted(block, !isInverted(block.getState()));
            updateSignalStrength(block, block.getLevel().getBlockState(block.getPosition()), sunAngle);
            return UseResult.CONSUME;
        };
    }

    public static void setInverted(Block block, boolean inverted) {
        BlockState state = block.getState();
        BlockVariants variants = CloudBlockRegistry.get().requireVariants(state.getType());
        if (inverted != variants.isOn(state)) {
            block.set(variants.with(state, inverted), BlockUpdateFlags.NONE);
        }
    }

    public static boolean isInverted(BlockState state) {
        return CloudBlockRegistry.get().requireVariants(state.getType()).isOn(state);
    }

    private static void updateSignalStrength(Block block, BlockState state, PeriodicKeyframeTrack sunAngle) {
        if (!(block.getLevel() instanceof CloudLevel level)) {
            return;
        }

        int target = level.getEffectiveSkyBrightness(block.getPosition());
        if (isInverted(state)) {
            target = SignalGetter.MAX_SIGNAL - target;
        } else if (target > 0) {
            WorldClock clock = level.getDefaultClock();
            float angle = clock == null ? 0f : (float) Math.toRadians(sunAngle.sample(clock.getTotalTicks()));
            float offset = angle < (float) Math.PI ? 0f : (float) (Math.PI * 2);
            angle += (offset - angle) * SUN_EASE_FACTOR;
            target = Math.round(target * (float) Math.cos(angle));
        }

        target = Math.clamp(target, 0, SignalGetter.MAX_SIGNAL);
        if (state.ensureTrait(BlockTraits.REDSTONE_SIGNAL) != target) {
            target = RedstoneEvents.callRedstoneChange(block, state.ensureTrait(BlockTraits.REDSTONE_SIGNAL), target).getNewCurrent();
            level.setBlockState(block.getPosition(), state.withTrait(BlockTraits.REDSTONE_SIGNAL, target), BlockUpdateFlags.DEFAULT);
        }
    }
}
