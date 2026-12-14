package org.cloudburstmc.server.item.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.blockentity.Chest;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.component.UseOnHandler;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.level.particle.ParticleTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.BlockShearing;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

@UtilityClass
public class BlockTransformationItemHandlers {

    public static UseOnHandler useOn(BlockTransformation.Resolver resolver) {
        return useOn(resolver, _ -> true);
    }

    public static UseOnHandler useOn(BlockTransformation.Resolver resolver, Predicate<Block> canApply) {
        return useOn(resolver, canApply, false);
    }

    public static UseOnHandler shearOn(BlockTransformation.Resolver resolver, Predicate<Block> canApply) {
        return useOn(resolver, canApply, true);
    }

    public static @Nullable BlockTransformation transform(CloudLevel level, Vector3i position, Direction face, BlockTransformation.Resolver resolver, Predicate<Block> canApply, @Nullable Entity entity) {
        return applyTransform(level, position, face, resolver, canApply, entity, null);
    }

    private static UseOnHandler useOn(BlockTransformation.Resolver resolver, Predicate<Block> canApply, boolean shearing) {
        return (item, entity, position, face, click) -> {
            if (!(entity instanceof CloudPlayer player)) {
                return item;
            }

            Direction effectiveFace = shearing && face.getAxis().isVertical() ? player.getHorizontalDirection().getOpposite() : face;
            BlockTransformation rule = applyTransform(player.getLevel(), position, effectiveFace, resolver, canApply, player, shearing ? item : null);
            if (rule == null || player.isCreative()) {
                return item;
            }

            return rule.consumesItem() ? item.decreaseCount() : CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.ON_DAMAGE).execute(item, 1, player);
        };
    }

    private static @Nullable BlockTransformation applyTransform(CloudLevel level, Vector3i position, Direction face, BlockTransformation.Resolver resolver, Predicate<Block> canApply, @Nullable Entity entity, @Nullable ItemStack shears) {
        Block block = level.getBlock(position);
        boolean airAbove = level.getBlockState(position.add(0, 1, 0)).getType() == BlockTypes.AIR;
        BlockTransformation rule = resolver.resolve(block.getState(), face, airAbove);
        if (rule == null || !canApply.test(block)) {
            return null;
        }

        List<BlockCapture> changes = relatedChanges(level, block, rule.state());
        List<ItemStack> drops = rule.drops();

        if (shears != null && entity instanceof CloudPlayer player) {
            drops = BlockShearing.prepare(block, player, shears, drops);
            if (drops == null) {
                return null;
            }
        } else if (entity != null) {
            for (BlockCapture change : changes) {
                EntityChangeBlockEvent event = new EntityChangeBlockEvent(entity, change.getBlock(), change.getState());
                level.getServer().getEventManager().fire(event);

                if (event.cancellation().isCancelled()) {
                    return null;
                }
            }
        }

        for (BlockCapture change : changes) {
            if (level.isOutsideBuildHeight(change.getBlock().getPosition().getY()) || !level.getBlockState(change.getBlock().getPosition()).equals(change.getBlock().getState())) {
                return null;
            }
        }

        boolean stillAirAbove = level.getBlockState(position.add(0, 1, 0)).getType() == BlockTypes.AIR;
        if (entity != null && entity.getLevel() != level || !canApply.test(block) || !rule.equals(resolver.resolve(block.getState(), face, stillAirAbove))) {
            return null;
        }

        level.batchBlockUpdates(() -> {
            for (BlockCapture change : changes) {
                level.setBlockState(change.getBlock().getPosition(), change.getState());
            }
        });

        playEffects(level, rule, changes);

        if (level.getGameRules().get(GameRules.DO_TILE_DROPS)) {
            Vector3f offset = rule.dropOffset() == null ? Vector3f.from(0.5f, 0.5f, 0.5f).add(face.relative(Vector3i.ZERO).toFloat().mul(0.65f)) : rule.dropOffset();
            Vector3f dropPosition = position.toFloat().add(offset);

            for (ItemStack drop : drops) {
                if (!drop.isEmpty()) {
                    Vector3f motion = rule.dropMotion();
                    if (motion != null && rule.dropMotionSpread() > 0) {
                        motion = motion.add(
                                level.getRandom().nextFloat() * rule.dropMotionSpread(), 0,
                                level.getRandom().nextFloat() * rule.dropMotionSpread()
                        );
                    }

                    level.dropItem(dropPosition, drop, motion, false, 10);
                }
            }
        }

        if (rule.gameEvent() != null) {
            level.sendGameEvent(entity, rule.gameEvent(), position);
        }

        return rule;
    }

    private static List<BlockCapture> relatedChanges(CloudLevel level, Block block, BlockState replacement) {
        List<BlockCapture> changes = new ArrayList<>();
        changes.add(new BlockCapture(block, replacement));

        if (block.getState().getTraits().containsKey(BlockTraits.IS_UPPER_BLOCK)) {
            Vector3i partnerPosition = block.getPosition().add(0, block.getState().ensureTrait(BlockTraits.IS_UPPER_BLOCK) ? -1 : 1, 0);
            Block partner = level.getBlock(partnerPosition);
            if (partner.getState().getType() == block.getState().getType() && partner.getState().ensureTrait(BlockTraits.IS_UPPER_BLOCK) != block.getState().ensureTrait(BlockTraits.IS_UPPER_BLOCK)) {
                changes.add(new BlockCapture(partner, replacement.getType().getDefaultState().copyTraits(partner.getState())));
            }
        } else if (level.getLoadedBlockEntity(block.getPosition()) instanceof Chest chest) {
            Chest partner = chest.getPair();
            if (partner != null && partner.getBlockState().getType() == block.getState().getType()) {
                changes.add(new BlockCapture(level.getBlock(partner.getPosition()), replacement.getType().getDefaultState().copyTraits(partner.getBlockState())));
            }
        }

        return changes;
    }

    private static void playEffects(CloudLevel level, BlockTransformation rule, List<BlockCapture> changes) {
        BlockCapture clicked = changes.getFirst();
        if (rule.soundOverride() != null) {
            level.playSound(clicked.getBlock().getPosition(), rule.soundOverride());
        } else {
            int soundData = rule.sound() == SoundEvent.ITEM_USE_ON ? BlockPalette.INSTANCE.network().getDefinition(clicked.getState()).getRuntimeId() : -1;
            level.addLevelSoundEvent(clicked.getBlock().getPosition(), rule.sound(), soundData);
        }

        for (BlockCapture change : changes) {
            Vector3f center = change.getBlock().getPosition().toFloat().add(0.5f, 0.5f, 0.5f);
            if (rule.particle() != null) {
                level.addLevelEvent(center, rule.particle(), 0);
            }

            if (rule.sound() == SoundEvent.EXTINGUISH_FIRE) {
                for (int i = 0; i < 10; i++) {
                    level.spawnParticle(ParticleTypes.SMOKE, center);
                }
            }
        }
    }
}
