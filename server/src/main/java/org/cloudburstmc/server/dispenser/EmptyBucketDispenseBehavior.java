package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.server.item.BucketContents;
import org.cloudburstmc.server.item.component.BucketItemHandlers;
import org.cloudburstmc.server.registry.CloudItemRegistry;

/**
 * Empties what a filled bucket holds in front of the block and keeps the empty bucket.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class EmptyBucketDispenseBehavior implements DispenseBehavior {

    public static final EmptyBucketDispenseBehavior INSTANCE = new EmptyBucketDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        BucketContents contents = CloudItemRegistry.get().getComponent(dispensed.getType(), BucketContents.COMPONENT);
        if (contents == null) {
            return DispenseResult.failure();
        }

        ItemStack bucket = dispensed;
        if (BucketItemHandlers.canEmptyContents(source.level(), source.target(), contents)) {
            DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed, source.target().toFloat());
            if (fired.outcome().isHandled()) {
                return DispenseResult.success(dispensed);
            }

            BucketContents changed = CloudItemRegistry.get().getComponent(fired.event().getItem().getType(), BucketContents.COMPONENT);
            if (changed != null) {
                bucket = fired.event().getItem();
                contents = changed;
            }
        }

        if (!BucketItemHandlers.emptyContents(source.level(), source.target(), contents, bucket)) {
            return DispenseResult.failure();
        }

        return DispenseBehavior.consumeWithRemainder(source, dispensed, ItemStack.from(ItemTypes.BUCKET));
    }
}
