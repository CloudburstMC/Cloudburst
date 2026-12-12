package org.cloudburstmc.server.item.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.event.block.BlockIgniteCause;
import org.cloudburstmc.api.event.block.BlockIgniteEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.component.UseOnHandler;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.server.block.component.FireBlockHandlers;
import org.cloudburstmc.server.block.component.TntBlockHandlers;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.NetherPortals;
import org.cloudburstmc.server.level.PortalFrame;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.function.BiFunction;

@UtilityClass
public class IgnitionItemHandlers {

    public static final UseOnHandler FLINT_AND_STEEL_USE_ON = useOn(
            BlockIgniteCause.FLINT_AND_STEEL, SoundTypes.FIRE_IGNITE,
            (item, player) -> DefaultItemHandlers.ON_DAMAGE.execute(item, 1, player));

    public static final UseOnHandler FIRE_CHARGE_USE_ON = useOn(
            BlockIgniteCause.FIREBALL, SoundTypes.ITEM_FIRECHARGE_USE,
            (item, player) -> item.decreaseCount());

    private static UseOnHandler useOn(BlockIgniteCause cause, SoundType sound, BiFunction<ItemStack, CloudPlayer, ItemStack> consume) {
        return (item, entity, blockPosition, face, clickPosition) -> {
            if (!(entity instanceof CloudPlayer player)) {
                return item;
            }

            CloudLevel level = player.getLevel();
            Block clicked = level.getBlock(blockPosition);
            if (TntBlockHandlers.isTnt(clicked)) {
                return TntBlockHandlers.ignite(clicked, player, item);
            }

            BlockState ignited = level.getServer().getBlockRegistry()
                    .requireComponent(clicked.getState().getType(), BlockComponents.GET_IGNITED_STATE).execute(clicked);
            Block target = ignited == null ? level.getBlock(face.relative(blockPosition)) : clicked;
            if (level.isUnderSpawnProtection(target.getPosition(), player) || ignited == null && target.getState().getType() != BlockTypes.AIR) {
                return item;
            }

            if (!ignite(level, target, ignited, cause, player)) {
                return item;
            }

            level.playSound(target.getPosition(), sound);
            return player.isCreative() ? item : consume.apply(item, player);
        };
    }

    private static boolean ignite(CloudLevel level, Block target, @Nullable BlockState lit, BlockIgniteCause cause, CloudPlayer player) {
        BlockState result = lit;
        if (result == null) {
            PortalFrame frame = NetherPortals.detect(level, target.getPosition()).orElse(null);
            if (frame != null) {
                return NetherPortals.ignite(level, frame, player);
            }

            result = FireBlockHandlers.placementState(target);
            if (!level.getServer().getBlockRegistry().requireComponent(result.getType(), BlockComponents.CAN_SURVIVE).execute(target)) {
                return false;
            }
        }

        BlockIgniteEvent event = new BlockIgniteEvent(target, cause, player, null);
        level.getServer().getEventManager().fire(event);
        return !event.cancellation().isCancelled() && level.setBlockState(target.getPosition(), result);
    }
}
