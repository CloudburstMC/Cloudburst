package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.FallOnBlockHandler;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.block.BlockFadeEvent;
import org.cloudburstmc.api.event.block.MoistureChangeEvent;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.block.util.BlockShapeTransitions;
import org.cloudburstmc.server.block.util.PhysicalInteractions;
import org.cloudburstmc.server.level.CloudLevel;

@UtilityClass
public class FarmlandBlockHandlers {

    private static final int MAX_MOISTURE = 7;
    private static final int WATER_RANGE = 4;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, _, _, _) -> isSmothered(block) ? BlockStates.DIRT : state;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, _, _) -> {
        if (isSmothered(block)) {
            block.getLevel().scheduleUpdate(block.getPosition(), block.getState().getType(), 1);
        }
    };

    public static final TickBlockHandler ON_TICK = (block, _) -> {
        if (isSmothered(block)) {
            turnToDirt(block);
        }
    };

    public static final TickBlockHandler ON_RANDOM_TICK = (block, _) -> {
        int moisture = block.getState().ensureTrait(BlockTraits.MOISTURIZED_AMOUNT);
        if (isNearWater(block) || block.getLevel().isRainingAt(block.getPosition().add(0, 1, 0))) {
            if (moisture < MAX_MOISTURE) {
                changeMoisture(block, MAX_MOISTURE);
            }
        } else if (moisture > 0) {
            changeMoisture(block, moisture - 1);
        } else if (!block.getRelativeState(0, 1, 0).is(BlockTags.MAINTAINS_FARMLAND)) {
            turnToDirt(block);
        }
    };

    public static final FallOnBlockHandler FALL_ON = (block, entity, fallDistance) -> {
        DefaultBlockHandlers.ON_FALL_ON.execute(block, entity, fallDistance);
        CloudLevel level = (CloudLevel) block.getLevel();
        if (!(entity instanceof LivingEntity) || entity.getWidth() * entity.getWidth() * entity.getHeight() <= 0.512f || level.getRandom().nextFloat() >= fallDistance - 0.5f) {
            return;
        }

        if (entity instanceof Player player) {
            if (player.isSpectator() || level.isUnderSpawnProtection(block.getPosition(), player)) {
                return;
            }

        } else {
            if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
                return;
            }

        }

        if (!PhysicalInteractions.allowed(block, entity)) {
            return;
        }

        EntityChangeBlockEvent change = new EntityChangeBlockEvent(entity, block, BlockStates.DIRT);
        level.getServer().getEventManager().fire(change);
        if (change.cancellation().isCancelled() || !level.getBlockState(block.getPosition()).equals(block.getState())) {
            return;
        }

        BlockShapeTransitions.pushEntitiesUp(level, block.getPosition(), block.getState(), change.getBlockState());
        level.setBlockState(block.getPosition(), change.getBlockState());
        level.sendGameEvent(GameEvents.BLOCK_CHANGE, block.getPosition(), GameEventContext.of(entity, change.getBlockState()));
    };

    private static boolean isSmothered(Block block) {
        BlockState above = block.getRelativeState(0, 1, 0);
        return above.isSolid() && !above.is(BlockTags.MAINTAINS_FARMLAND);
    }

    private static boolean isNearWater(Block block) {
        for (int y = 0; y <= 1; y++) {
            for (int x = -WATER_RANGE; x <= WATER_RANGE; x++) {
                for (int z = -WATER_RANGE; z <= WATER_RANGE; z++) {
                    Block nearby = block.getLevel().getLoadedBlock(block.getPosition().add(x, y, z));
                    if (nearby != null && nearby.getLiquid().getType().isSameFamily(LiquidTypes.WATER)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void changeMoisture(Block block, int moisture) {
        MoistureChangeEvent event = new MoistureChangeEvent(block, block.getState().withTrait(BlockTraits.MOISTURIZED_AMOUNT, moisture));
        block.getLevel().getServer().getEventManager().fire(event);
        if (!event.cancellation().isCancelled() && block.getLevel().getBlockState(block.getPosition()) == block.getState()) {
            block.set(event.getNewState(), BlockUpdateFlags.CLIENTS);
        }
    }

    private static void turnToDirt(Block block) {
        Level level = block.getLevel();
        BlockFadeEvent event = new BlockFadeEvent(block, BlockStates.DIRT);
        level.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled() || level.getBlockState(block.getPosition()) != block.getState()) {
            return;
        }

        BlockShapeTransitions.pushEntitiesUp(level, block.getPosition(), block.getState(), event.getNewState());
        block.set(event.getNewState());
        level.sendGameEvent(GameEvents.BLOCK_CHANGE, block.getPosition(), GameEventContext.of(event.getNewState()));
    }
}
