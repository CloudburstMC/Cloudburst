package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.EntityBlockHandler;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.event.block.BlockFadeEvent;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.level.BlockEffect;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

@UtilityClass
public class BrittleIceBlockHandlers {

    private static final int CRACK_DELAY = 24;

    public static final EntityBlockHandler ON_STEP_ON = (block, entity) -> {
        if (!CloudEntityRegistry.get().requireComponent(entity.getType(), EntityComponents.CAN_BREAK_BRITTLE_ICE).execute(entity)
                || (entity instanceof Player player ? player.isSpectator()
                || block.getLevel() instanceof CloudLevel level && level.isUnderSpawnProtection(block.getPosition(), player)
                : !block.getLevel().getGameRules().get(GameRules.MOB_GRIEFING))
                || block.getLevel().isUpdateScheduled(block.getPosition(), BlockTypes.BRITTLE_ICE)) {
            return;
        }

        if (crack(block, entity)) {
            for (Direction direction : Direction.values()) {
                Block neighbor = block.getLevel().getLoadedBlock(direction.relative(block.getPosition()));
                if (neighbor != null && neighbor.getState().getType() == BlockTypes.BRITTLE_ICE && !crack(neighbor, null)) {
                    schedule(neighbor);
                }
            }
        }

        schedule(block);
    };

    private static boolean crack(Block block, @Nullable Entity entity) {
        BlockState state = block.getState();
        int age = state.ensureTrait(BlockTraits.ICE_AGE);
        boolean breaking = age == BlockTraits.ICE_AGE.getRange().getEnd();
        BlockState replacement = breaking ? BlockStates.AIR : state.withTrait(BlockTraits.ICE_AGE, age + 1);
        if (!breaking && entity != null) {
            EntityChangeBlockEvent change = new EntityChangeBlockEvent(entity, block, replacement);
            block.getLevel().getServer().getEventManager().fire(change);
            if (change.cancellation().isCancelled()) {
                return false;
            }
        }

        BlockFadeEvent fade = new BlockFadeEvent(block, replacement);
        block.getLevel().getServer().getEventManager().fire(fade);
        if (fade.cancellation().isCancelled() || block.getLevel().getBlockState(block.getPosition()) != state
                || !block.getLevel().setBlockState(block.getPosition(), fade.getNewState(),
                breaking ? BlockUpdateFlags.DEFAULT : BlockUpdateFlags.NONE)) {
            return false;
        }

        BlockEffect effect = breaking ? BlockEffect.BREAK : age == 0 ? BlockEffect.CRACK_WITH_PARTICLES : BlockEffect.CRACK;
        block.getLevel().playBlockEffect(block.getPosition(), BlockStates.BRITTLE_ICE, effect);
        block.getLevel().sendGameEvent(breaking ? GameEvents.BLOCK_DESTROY : GameEvents.BLOCK_CHANGE, block.getPosition(), GameEventContext.of(entity, state));
        return breaking && block.getLevel().getBlockState(block.getPosition()).getType() != BlockTypes.BRITTLE_ICE;
    }

    private static void schedule(Block block) {
        block.getLevel().scheduleUpdate(block.getPosition(), BlockTypes.BRITTLE_ICE, CRACK_DELAY);
    }
}
