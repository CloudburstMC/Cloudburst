package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.ShapeUpdateHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.NetherPortals;
import org.cloudburstmc.server.level.PortalFrame;

import java.util.Optional;

@UtilityClass
public class PortalBlockHandlers {

    public static final ShapeUpdateHandler UPDATE_SHAPE = (block, direction, neighbor) -> {
        Direction.Axis changedAxis = direction.getAxis();
        Direction.Axis portalAxis = block.getState().ensureTrait(BlockTraits.PORTAL_AXIS);
        if (changedAxis != portalAxis && changedAxis.isHorizontal() || neighbor.getState().getType() == BlockTypes.PORTAL) {
            return block.getState();
        }

        CloudLevel level = (CloudLevel) block.getLevel();
        Optional<PortalFrame> frame = NetherPortals.detect(level, block.getPosition());
        return frame.isPresent() && frame.get().isFull(level) ? block.getState() : BlockStates.AIR;
    };

    public static final TickBlockHandler ON_RANDOM_TICK = (block, random) -> {
        CloudLevel level = (CloudLevel) block.getLevel();
        NetherPortals.onPortalRandomTick(level, block.getPosition(), random);
    };
}
