package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.event.block.BlockIgniteCause;
import org.cloudburstmc.api.event.block.BlockIgniteEvent;
import org.cloudburstmc.api.event.block.TntPrimeCause;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.server.block.component.FireBlockHandlers;
import org.cloudburstmc.server.block.component.TntBlockHandlers;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.NetherPortals;
import org.cloudburstmc.server.level.PortalFrame;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class IgniteDispenseBehavior implements DispenseBehavior {

    public static final IgniteDispenseBehavior INSTANCE = new IgniteDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        return switch (tryIgnite(source, dispensed)) {
            case IGNITED -> DispenseResult.success(DispenseBehavior.damage(dispensed, 1));
            case HANDLED -> DispenseResult.stoppingFailure();
            case FAILED -> DispenseResult.failure();
        };
    }

    @Override
    public void playSuccessSound(DispenseSource source) {
        source.level().playSound(source.target(), SoundTypes.FIRE_IGNITE);
    }

    private Ignition tryIgnite(DispenseSource source, ItemStack dispensed) {
        CloudLevel level = source.level();
        Block target = level.getBlock(source.target());
        Block dispenser = level.getBlock(source.pos());
        PortalFrame frame = target.getState().getType() == BlockTypes.AIR ? NetherPortals.detect(level, target.getPosition()).orElse(null) : null;
        if (frame != null || canPlaceFire(level, target)) {
            if (DispenseEvents.handled(source, this, target.getPosition(), dispensed)) {
                return Ignition.HANDLED;
            }

            boolean ignited = frame != null ? NetherPortals.ignite(level, frame, null)
                    : !isIgniteCancelled(level, target, dispenser) && level.setBlockState(target.getPosition(), FireBlockHandlers.placementState(target));
            if (!ignited) {
                return Ignition.FAILED;
            }

            level.sendGameEvent(GameEvents.BLOCK_PLACE, target.getPosition(), GameEventContext.EMPTY);
            return Ignition.IGNITED;
        }

        BlockState lit = litState(target);
        if (lit != null) {
            if (DispenseEvents.handled(source, this, target.getPosition(), dispensed)) {
                return Ignition.HANDLED;
            }

            if (isIgniteCancelled(level, target, dispenser)) {
                return Ignition.FAILED;
            }

            level.setBlockState(target.getPosition(), lit);
            level.sendGameEvent(GameEvents.BLOCK_CHANGE, target.getPosition(), GameEventContext.EMPTY);
            return Ignition.IGNITED;
        }

        if (!TntBlockHandlers.isTnt(target)) {
            return Ignition.FAILED;
        }

        if (DispenseEvents.handled(source, this, target.getPosition(), dispensed)) {
            return Ignition.HANDLED;
        }

        return TntBlockHandlers.prime(target, null, dispenser, TntPrimeCause.DISPENSER) ? Ignition.IGNITED : Ignition.FAILED;
    }

    private static boolean canPlaceFire(CloudLevel level, Block target) {
        if (target.getState().getType() != BlockTypes.AIR) {
            return false;
        }

        BlockState fire = FireBlockHandlers.placementState(target);
        return level.getServer().getBlockRegistry()
                .requireComponent(fire.getType(), BlockComponents.CAN_SURVIVE).execute(target);
    }

    private static @Nullable BlockState litState(Block target) {
        return target.getLevel().getServer().getBlockRegistry()
                .requireComponent(target.getState().getType(), BlockComponents.GET_IGNITED_STATE).execute(target);
    }

    private static boolean isIgniteCancelled(CloudLevel level, Block target, Block dispenser) {
        BlockIgniteEvent event = new BlockIgniteEvent(target, BlockIgniteCause.FLINT_AND_STEEL, null, dispenser);
        level.getServer().getEventManager().fire(event);
        return event.cancellation().isCancelled();
    }

    private enum Ignition {
        IGNITED,
        HANDLED,
        FAILED
    }
}
