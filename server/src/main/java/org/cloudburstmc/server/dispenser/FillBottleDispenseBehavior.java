package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.LiquidTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.level.CloudLevel;

/**
 * Fills a glass bottle from the water in front of the block.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class FillBottleDispenseBehavior implements DispenseBehavior {

    public static final FillBottleDispenseBehavior INSTANCE = new FillBottleDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        CloudLevel level = source.level();
        if (!level.getBlock(source.target()).getLiquid().getType().isSameFamily(LiquidTypes.WATER)) {
            return DispenseResult.failure();
        }

        if (DispenseEvents.handled(source, this, source.target(), dispensed)) {
            return DispenseResult.success(dispensed);
        }

        level.sendGameEvent(GameEvents.FLUID_PICKUP, source.pos(), GameEventContext.EMPTY);
        return DispenseBehavior.consumeWithRemainder(source, dispensed, ItemStack.from(ItemTypes.POTION));
    }

    @Override
    public void playSuccessSound(DispenseSource source) {
        Direction direction = source.facing();
        source.level().playSound(source.center().add(direction.getStepX() * 0.5f, direction.getStepY() * 0.5f, direction.getStepZ() * 0.5f), SoundTypes.BOTTLE_FILL);
    }
}
