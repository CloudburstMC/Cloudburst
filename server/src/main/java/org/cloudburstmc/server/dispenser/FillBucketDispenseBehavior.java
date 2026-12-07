package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.item.component.BucketItemHandlers;

/**
 * Takes the liquid or block in front of the block into an empty bucket.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class FillBucketDispenseBehavior implements DispenseBehavior {

    public static final FillBucketDispenseBehavior INSTANCE = new FillBucketDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        Vector3i target = source.target();
        if (!BucketItemHandlers.canPickUpContents(source.level(), target)) {
            return DispenseResult.failure();
        }

        if (DispenseEvents.handled(source, this, target, dispensed)) {
            return DispenseResult.success(dispensed);
        }

        ItemStack filled = BucketItemHandlers.pickUpContents(source.level(), target);
        if (filled.isEmpty()) {
            return DispenseResult.failure();
        }

        source.level().sendGameEvent(GameEvents.FLUID_PICKUP, target, GameEventContext.EMPTY);
        return DispenseBehavior.consumeWithRemainder(source, dispensed, ItemStack.from(filled.getType()));
    }
}
