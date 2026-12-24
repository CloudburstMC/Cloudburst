package org.cloudburstmc.server.item.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.event.block.BlockFertilizeEvent;
import org.cloudburstmc.api.event.level.StructureGrowEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.component.UseOnHandler;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.block.BlockCaptures;
import org.cloudburstmc.server.block.BlockGrowth;
import org.cloudburstmc.server.block.component.UnderwaterPlantBlockHandlers;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.List;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BoneMealItemHandlers {

    public static final UseOnHandler USE_ON = (item, entity, position, face, click) -> {
        if (!(entity instanceof CloudPlayer player)) {
            return item;
        }

        CloudLevel level = player.getLevel();
        Block block = level.getBlock(position);
        FertilizationResult result = block.requireComponent(BlockComponents.FERTILIZE).execute(block, player, level.getRandom());
        if (!result.succeeded() && BlockSupport.isFaceSturdy(level, position, face)) {
            Block water = level.getLoadedBlock(face.relative(position));
            if (water != null) {
                result = UnderwaterPlantBlockHandlers.spread(water, face, level.getRandom());
                if (result.succeeded()) {
                    block = water;
                }
            }
        }

        if (!applyFertilization(block, player, result)) {
            return item;
        }

        level.addChunkPacket(block.getPosition(), LevelEffectPacketFactory.cropGrowth(block.getPosition()));
        level.playSound(block.getPosition(), SoundTypes.ITEM_BONE_MEAL_USE);
        level.sendGameEvent(player, GameEvents.ITEM_INTERACT_FINISH, player.getPosition());
        return player.isCreative() ? item : item.decreaseCount();
    };

    public static boolean applyFertilization(Block block, @Nullable Player player, FertilizationResult result) {
        if (!result.succeeded()) {
            return false;
        }

        if (result.changes().isEmpty() && result.drops().isEmpty()) {
            return true;
        }

        Level level = block.getLevel();
        List<BlockCapture> changes = result.changes();
        boolean cancelled = false;
        if (result.treeType() != null) {
            StructureGrowEvent growth = BlockGrowth.treeEvent(block, player, true, new TreeGrowthResult(result.treeType(), changes));
            changes = growth.getBlocks();
            cancelled = growth.cancellation().isCancelled();
        }

        BlockFertilizeEvent event = new BlockFertilizeEvent(block, player, changes);
        if (cancelled) {
            event.cancellation().cancel();
        } else {
            event.cancellation().allow();
        }
        level.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled() || !BlockCaptures.apply(block, event.getBlocks())) {
            return false;
        }

        for (ItemStack drop : result.drops()) {
            level.dropItem(block.getPosition().toFloat().add(0.5f, 0.5f, 0.5f), drop);
        }

        return true;
    }
}
