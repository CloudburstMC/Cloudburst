package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.entity.misc.EntityArmorStand;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

/**
 * Places an armor stand in front of the block, turned the way the block faces. The dispense
 * succeeds even when the stand cannot spawn, keeping the item.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PlaceArmorStandDispenseBehavior implements DispenseBehavior {

    public static final PlaceArmorStandDispenseBehavior INSTANCE = new PlaceArmorStandDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed, Vector3f.ZERO);
        if (fired.outcome().isHandled()) {
            return DispenseResult.success(dispensed);
        }

        Vector3i target = source.target();
        Location location = Location.from(target.toFloat().add(0.5f, 0, 0.5f), DispenseBehavior.yaw(source.facing()), 0, source.level());
        EntityArmorStand stand = (EntityArmorStand) CloudEntityRegistry.get().createFromItem(fired.event().getItem(), EntityTypes.ARMOR_STAND, location);
        if (!stand.spawn()) {
            return DispenseResult.success(dispensed);
        }

        stand.playPlacementSound();
        return DispenseResult.success(fired.outcome() == DispenseOutcome.ITEM_CHANGED ? dispensed : dispensed.decreaseCount());
    }
}
