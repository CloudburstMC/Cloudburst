package org.cloudburstmc.server.dispenser;

import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.item.component.BlockTransformation;
import org.cloudburstmc.server.item.component.BlockTransformationItemHandlers;

/**
 * Transforms the block in front of the block by a rule, such as waxing copper with honeycomb.
 *
 * @param resolver picks the rule for the block in front
 */
public record TransformBlockDispenseBehavior(BlockTransformation.Resolver resolver) implements DispenseBehavior {

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        boolean[] handled = new boolean[1];
        BlockTransformation rule = BlockTransformationItemHandlers.transform(source.level(), source.target(), source.facing().getOpposite(),
                this.resolver, block -> !(handled[0] = DispenseEvents.handled(source, this, block.getPosition(), dispensed)), null);
        if (handled[0]) {
            return DispenseResult.stoppingFailure();
        }

        if (rule == null) {
            return DispenseResult.failure();
        }

        return DispenseResult.success(rule.consumesItem() ? dispensed.decreaseCount() : DispenseBehavior.damage(dispensed, 1));
    }
}
