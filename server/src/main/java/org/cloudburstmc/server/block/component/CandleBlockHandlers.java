package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.level.particle.ParticleTypes;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.block.component.BlockExplosionHandler;
import org.cloudburstmc.api.block.BlockState;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.ReplaceBlockHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.server.block.util.BlockSupport;

@UtilityClass
public class CandleBlockHandlers {

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = DefaultBlockHandlers.whenTriggeredByExplosion(block -> {
        BlockState state = block.getState();
        if (!state.ensureTrait(BlockTraits.IS_LIT)) {
            return;
        }

        block.set(state.withTrait(BlockTraits.IS_LIT, false), BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
        block.getLevel().spawnParticle(ParticleTypes.SMOKE, block.getPosition().toFloat().add(0.5f, 0.5f, 0.5f));
        block.getLevel().playSound(block.getPosition(), SoundTypes.EXTINGUISH_CANDLE);
        block.getLevel().sendGameEvent(null, GameEvents.BLOCK_CHANGE, block.getPosition());
    });

    public static final ReplaceBlockHandler CAN_BE_REPLACED = (block, replacement, context) ->
            block.getState().getType() == replacement.getType() && block.getState().ensureTrait(BlockTraits.CANDLES) < 3;

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) ->
            block.getState().getType() == state.getType() ? block.getState().incrementTrait(BlockTraits.CANDLES)
                    : DefaultPlacementStateHandler.INSTANCE.execute(state, block, player, face, click);

    public static final SurviveBlockHandler CAN_SURVIVE = block ->
            block.getRelativeState(0, -1, 0).getType() != BlockTypes.CAKE
                    && BlockSupport.canSupportCenter(block.getLevel(), block.getPosition().add(0, -1, 0), Direction.UP);
}
