package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;

/**
 * Places the item's block in front of the block, facing away from it or up when the block in
 * front has nothing under it.
 */
@Log4j2
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PlaceBlockDispenseBehavior implements DispenseBehavior {

    public static final PlaceBlockDispenseBehavior INSTANCE = new PlaceBlockDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        CloudLevel level = source.level();
        Direction facing = source.facing();
        Vector3i target = source.target();
        Direction clickedFace = level.getBlockState(Direction.DOWN.relative(target)).getType() == BlockTypes.AIR ? facing : Direction.UP;
        DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed, target.toFloat());
        if (fired.outcome().isHandled()) {
            return DispenseResult.success(dispensed);
        }

        try {
            Block block = level.getBlock(target);
            Vector3f click = Vector3f.from(0.5f, 0.5f, 0.5f);
            if (level.tryPlaceBlock(block, block, clickedFace, click, fired.event().getItem(), null, true) != null) {
                return DispenseResult.success(dispensed.decreaseCount());
            }
        } catch (Exception exception) {
            log.error("Error trying to place block at {}", target, exception);
        }

        return DispenseResult.failure();
    }
}
