package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.server.block.component.RespawnAnchorBlockHandlers;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ChargeRespawnAnchorDispenseBehavior implements DispenseBehavior {

    public static final ChargeRespawnAnchorDispenseBehavior INSTANCE = new ChargeRespawnAnchorDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        BlockState state = source.level().getBlockState(source.target());
        if (state.getType() != BlockTypes.RESPAWN_ANCHOR) {
            return DispenseResult.failure();
        }

        if (!RespawnAnchorBlockHandlers.canCharge(state)) {
            return DispenseResult.stoppingFailure();
        }

        if (DispenseEvents.handled(source, this, source.target(), dispensed)) {
            return DispenseResult.stoppingFailure();
        }

        RespawnAnchorBlockHandlers.charge(null, source.level(), source.target(), state);
        return DispenseResult.success(dispensed.decreaseCount());
    }
}
