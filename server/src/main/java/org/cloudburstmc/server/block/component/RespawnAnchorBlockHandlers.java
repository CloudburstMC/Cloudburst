package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.ExplosionBlockInteraction;
import org.cloudburstmc.api.level.ExplosionSettings;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.List;

@UtilityClass
public class RespawnAnchorBlockHandlers {

    private static final int MAX_CHARGES = 4;

    private static final List<Vector3i> HORIZONTAL_OFFSETS = List.of(
            Vector3i.from(0, 0, -1), Vector3i.from(-1, 0, 0),
            Vector3i.from(0, 0, 1), Vector3i.from(1, 0, 0),
            Vector3i.from(-1, 0, -1), Vector3i.from(1, 0, -1),
            Vector3i.from(-1, 0, 1), Vector3i.from(1, 0, 1)
    );

    public static final UseBlockHandler RESPAWN_ANCHOR = (block, player, direction, _, item) -> {
        if (!(player instanceof CloudPlayer cloudPlayer)) {
            return UseResult.PASS;
        }

        CloudLevel level = (CloudLevel) block.getLevel();
        Vector3i pos = block.getPosition();
        int currentCharge = block.getState().ensureTrait(BlockTraits.RESPAWN_ANCHOR_CHARGE);

        if (!item.isEmpty() && item.getType() == ItemTypes.GLOWSTONE && currentCharge < MAX_CHARGES) {
            charge(cloudPlayer, level, pos, block.getState());
            if (!cloudPlayer.isCreative()) {
                cloudPlayer.getInventory().setSelectedItem(item.decreaseCount());
            }

            return UseResult.CONSUME;
        }

        if (currentCharge <= 0) {
            return UseResult.PASS;
        }

        if (level.getDimension() != CloudLevel.DIMENSION_NETHER) {
            if (!level.getGameRules().get(GameRules.RESPAWN_BLOCKS_EXPLODE)) {
                return UseResult.CONSUME;
            }

            Block sourceBlock = level.getBlock(pos);
            level.setBlockState(pos.getX(), pos.getY(), pos.getZ(), BlockLayer.PRIMARY, BlockStates.AIR);
            level.explode(Vector3f.from(pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f),
                    new ExplosionSettings(5, ExplosionBlockInteraction.DESTROY_WITH_DECAY, true, null, sourceBlock));
            return UseResult.CONSUME;
        }

        Location anchorLoc = Location.from(pos.toFloat(), 0f, 0f, level);
        boolean changed = cloudPlayer.setSpawnFromAnchor(pos, anchorLoc);
        if (changed) {
            level.addLevelSoundEvent(pos, SoundEvent.RESPAWN_ANCHOR_SET_SPAWN);
        }

        return UseResult.CONSUME;
    };

    public static void charge(@Nullable Entity entity, CloudLevel level, Vector3i pos, BlockState state) {
        BlockState charged = state.withTrait(BlockTraits.RESPAWN_ANCHOR_CHARGE, state.ensureTrait(BlockTraits.RESPAWN_ANCHOR_CHARGE) + 1);
        level.setBlockState(pos.getX(), pos.getY(), pos.getZ(), BlockLayer.PRIMARY, charged);
        level.sendGameEvent(GameEvents.BLOCK_CHANGE, pos, GameEventContext.of(entity, charged));
        level.addLevelSoundEvent(pos, SoundEvent.RESPAWN_ANCHOR_CHARGE);
    }

    public static boolean canCharge(BlockState state) {
        return state.ensureTrait(BlockTraits.RESPAWN_ANCHOR_CHARGE) < MAX_CHARGES;
    }

    public static @Nullable Vector3f findStandUpPosition(CloudLevel level, Vector3i position) {
        Vector3f safePosition = findStandUpPosition(level, position, true);
        return safePosition != null ? safePosition : findStandUpPosition(level, position, false);
    }

    private static @Nullable Vector3f findStandUpPosition(CloudLevel level, Vector3i position, boolean avoidDanger) {
        Vector3f safePosition = findHorizontalStandUpPosition(level, position, 0, avoidDanger);
        if (safePosition != null) {
            return safePosition;
        }

        safePosition = findHorizontalStandUpPosition(level, position, -1, avoidDanger);
        if (safePosition != null) {
            return safePosition;
        }

        safePosition = findHorizontalStandUpPosition(level, position, 1, avoidDanger);
        return safePosition != null ? safePosition : StandUpPosition.find(level, position.add(0, 1, 0), avoidDanger);
    }

    private static @Nullable Vector3f findHorizontalStandUpPosition(CloudLevel level, Vector3i position, int yOffset, boolean avoidDanger) {
        for (Vector3i horizontalOffset : HORIZONTAL_OFFSETS) {
            Vector3i candidate = position.add(horizontalOffset).add(0, yOffset, 0);
            Vector3f safePosition = StandUpPosition.find(level, candidate, avoidDanger);
            if (safePosition != null) {
                return safePosition;
            }
        }

        return null;
    }
}
