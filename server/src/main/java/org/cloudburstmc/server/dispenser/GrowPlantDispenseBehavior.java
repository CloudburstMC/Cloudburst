package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.FertilizationResult;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.component.UnderwaterPlantBlockHandlers;
import org.cloudburstmc.server.item.component.BoneMealItemHandlers;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;

/**
 * Fertilizes the block in front of the block, or grows water plants around it when it is
 * water.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class GrowPlantDispenseBehavior implements DispenseBehavior {

    public static final GrowPlantDispenseBehavior INSTANCE = new GrowPlantDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        CloudLevel level = source.level();
        Vector3i target = source.target();
        if (DispenseEvents.handled(source, this, target, dispensed)) {
            return DispenseResult.stoppingFailure();
        }

        Block block = level.getBlock(target);
        FertilizationResult result = block.requireComponent(BlockComponents.FERTILIZE).execute(block, null, source.random());
        if (!result.succeeded()) {
            result = UnderwaterPlantBlockHandlers.spread(block, source.facing(), source.random());
        }

        if (!BoneMealItemHandlers.applyFertilization(block, null, result)) {
            return DispenseResult.failure();
        }

        level.addChunkPacket(target, LevelEffectPacketFactory.cropGrowth(target));
        level.playSound(target, SoundTypes.ITEM_BONE_MEAL_USE);
        return DispenseResult.success(dispensed.decreaseCount());
    }
}
