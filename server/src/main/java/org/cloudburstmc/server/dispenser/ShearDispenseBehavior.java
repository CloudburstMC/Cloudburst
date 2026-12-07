package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.Shearable;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * Shears the first entity in front of the block that is ready for it, and wears the shears
 * down.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ShearDispenseBehavior implements DispenseBehavior {

    public static final ShearDispenseBehavior INSTANCE = new ShearDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        DispenseOutcome outcome = DispenseEvents.fire(source, this, DispenseEvents.event(source, dispensed, Vector3f.ZERO));
        if (outcome == DispenseOutcome.CANCELLED) {
            return DispenseResult.stoppingFailure();
        }

        if (outcome == DispenseOutcome.REROUTED) {
            return DispenseResult.success(dispensed);
        }

        for (Entity entity : source.level().getNearbyEntities(source.targetBox(), entity -> !(entity instanceof Player player && player.isSpectator()))) {
            if (entity.isAlive() && entity instanceof Shearable shearable && shearable.readyForShearing() && shearable.shear()) {
                source.level().sendGameEvent(GameEvents.SHEAR, source.target(), GameEventContext.EMPTY);
                return DispenseResult.success(DispenseBehavior.damage(dispensed, 1));
            }
        }

        return DispenseResult.failure();
    }
}
