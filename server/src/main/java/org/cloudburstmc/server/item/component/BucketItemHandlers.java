package org.cloudburstmc.server.item.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.entity.Bucketable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.Mob;
import org.cloudburstmc.api.entity.passive.SulfurCube;
import org.cloudburstmc.api.event.player.PlayerBucketEmptyEvent;
import org.cloudburstmc.api.event.player.PlayerBucketFillEvent;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.component.UseHandler;
import org.cloudburstmc.api.item.component.UseOnHandler;
import org.cloudburstmc.api.item.data.BucketEntityData;
import org.cloudburstmc.api.level.BlockShapeMode;
import org.cloudburstmc.api.level.FluidCollisionMode;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.RayTraceContext;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.util.BlockHitResult;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockLayerRules;
import org.cloudburstmc.server.block.component.LiquidBlockHandlers;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.item.BucketContents;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.Objects;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BucketItemHandlers {

    public static final UseHandler PICK_UP = BucketItemHandlers::pickUp;

    public static final UseOnHandler PICK_UP_ON_BLOCK = (item, entity, position, face, click) -> pickUp(item, entity);

    /**
     * Creates the use of a filled bucket that empties what it holds where the player clicks.
     *
     * @param contents what the bucket holds
     * @return the use handler
     */
    public static UseOnHandler place(BucketContents contents) {
        if (contents.block().getType() == BlockTypes.AIR) {
            return placeEntity(Objects.requireNonNull(contents.entity(), "entity"));
        }

        return contents.block().getType().isLiquid() ? place(contents.block(), contents.entity()) : placePowderSnow(contents.block());
    }

    /**
     * Returns whether a dispenser could empty a bucket of liquid or powder snow into a block,
     * without changing anything.
     *
     * @param level    the level
     * @param target   the block to empty into
     * @param contents what the bucket holds
     * @return whether the bucket would place its contents
     */
    public static boolean canEmptyContents(CloudLevel level, Vector3i target, BucketContents contents) {
        BlockState block = contents.block();
        if (block.getType() == BlockTypes.AIR) {
            return false;
        }

        if (!block.getType().isLiquid()) {
            return level.getBlockState(target).getType() == BlockTypes.AIR;
        }

        return level.canSetLiquidState(target, block.getLiquidState());
    }

    /**
     * Empties a bucket into a block without a user, the way a dispenser does.
     *
     * @param level    the level
     * @param target   the block to empty into
     * @param contents what the bucket holds
     * @param bucket   the filled bucket
     * @return whether the bucket was emptied
     */
    public static boolean emptyContents(CloudLevel level, Vector3i target, BucketContents contents, ItemStack bucket) {
        BlockState block = contents.block();
        if (block.getType() == BlockTypes.AIR) {
            level.playSound(target, SoundTypes.BUCKET_EMPTY_FISH);
        } else if (!block.getType().isLiquid()) {
            if (level.getBlockState(target).getType() != BlockTypes.AIR) {
                return false;
            }

            level.setBlockState(target, block);
            level.sendGameEvent(GameEvents.BLOCK_PLACE, target, GameEventContext.of(block));
            level.playSound(target, SoundTypes.BUCKET_EMPTY_POWDER_SNOW);
        } else {
            LiquidState liquid = block.getLiquidState();
            if (!level.canSetLiquidState(target, liquid)) {
                return false;
            }

            if (isWater(liquid) && level.getDimension() == CloudLevel.DIMENSION_NETHER) {
                level.playSound(target, SoundTypes.RANDOM_FIZZ, 0.5f, 2.6f);
            } else {
                if (!level.setLiquidState(target, liquid)) {
                    return false;
                }

                level.playSound(target, contents.entity() != null ? SoundTypes.BUCKET_EMPTY_FISH
                        : isWater(liquid) ? SoundTypes.BUCKET_EMPTY_WATER : SoundTypes.BUCKET_EMPTY_LAVA);
            }
        }

        if (contents.entity() != null) {
            spawnBucketEntity(level, target, contents.entity(), bucket);
            level.sendGameEvent(GameEvents.ENTITY_PLACE, target, GameEventContext.EMPTY);
        }

        return true;
    }

    /**
     * Takes what a block holds into a bucket without a user, the way a dispenser does.
     *
     * @param level    the level
     * @param position the block to take from
     * @return the filled bucket, or an empty stack when nothing could be taken
     */
    public static ItemStack pickUpContents(CloudLevel level, Vector3i position) {
        Block block = level.getBlock(position);
        ItemStack blockBucket = block.requireComponent(BlockComponents.BUCKET_PICKUP).execute(block, null);
        if (!blockBucket.isEmpty()) {
            block.set(BlockStates.AIR);
            level.playSound(position, SoundTypes.BUCKET_FILL_POWDER_SNOW);
            return blockBucket;
        }

        LiquidState liquid = block.getLiquid();
        if (!liquid.isSource() || block.getLiquidLayer() == BlockLayer.SECONDARY && !BlockLayerRules.canCoexist(block.getState(), BlockStates.AIR)
                || !level.removeLiquid(position)) {
            return ItemStack.EMPTY;
        }

        level.playSound(position, isWater(liquid) ? SoundTypes.BUCKET_FILL_WATER : SoundTypes.BUCKET_FILL_LAVA);
        return ItemStack.from(isWater(liquid) ? ItemTypes.WATER_BUCKET : ItemTypes.LAVA_BUCKET);
    }

    /**
     * Returns whether a dispenser could take what a block holds into a bucket, without changing
     * anything.
     *
     * @param level    the level
     * @param position the block to take from
     * @return whether something could be taken
     */
    public static boolean canPickUpContents(CloudLevel level, Vector3i position) {
        Block block = level.getBlock(position);
        if (!block.requireComponent(BlockComponents.BUCKET_PICKUP).execute(block, null).isEmpty()) {
            return true;
        }

        LiquidState liquid = block.getLiquid();
        return liquid.isSource() && (block.getLiquidLayer() != BlockLayer.SECONDARY || BlockLayerRules.canCoexist(block.getState(), BlockStates.AIR));
    }

    private static <T extends Entity> UseOnHandler placeEntity(EntityType<T> entityType) {
        Objects.requireNonNull(entityType, "entityType");
        return (item, entity, position, face, click) -> {
            if (!(entity instanceof CloudPlayer player)) {
                return item;
            }

            CloudLevel level = player.getLevel();
            Block clicked = level.getBlock(position);
            Vector3i target = clicked.getState().isReplaceable() ? position : face.relative(position);
            if (level.isUnderSpawnProtection(target, player) || !level.getBlockState(target).isReplaceable()) {
                return item;
            }

            ItemStack result = player.isCreative() ? item : ItemStack.from(ItemTypes.BUCKET);
            Block affected = level.getBlock(target);
            PlayerBucketEmptyEvent event = new PlayerBucketEmptyEvent(player, affected, clicked, face, item, result);
            level.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                return item;
            }

            spawnBucketEntity(level, target, entityType, item);
            level.playSound(target, SoundTypes.BUCKET_EMPTY_FISH);
            return event.getItemStack();
        };
    }

    private static UseOnHandler placePowderSnow(BlockState state) {
        Objects.requireNonNull(state, "state");
        return (item, entity, position, face, click) -> {
            if (!(entity instanceof CloudPlayer player)) {
                return item;
            }

            CloudLevel level = player.getLevel();
            Block clicked = level.getBlock(position);
            Block side = clicked.getSide(face);
            Block target = clicked.getState().isReplaceable() && clicked.getState().getType() != state.getType()
                    ? clicked : side;

            ItemStack result = player.isCreative() ? item : ItemStack.from(ItemTypes.BUCKET);
            PlayerBucketEmptyEvent event = new PlayerBucketEmptyEvent(player, target, clicked, face, item, result);
            level.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                return item;
            }

            if (level.tryPlaceBlock(clicked, side, face, click, item, player, false) == null) {
                return item;
            }

            level.playSound(target.getPosition(), SoundTypes.BUCKET_EMPTY_POWDER_SNOW);
            return event.getItemStack();
        };
    }

    private static ItemStack pickUp(ItemStack item, Entity entity) {
        if (!(entity instanceof CloudPlayer player) || player.isSpectator()) {
            return item;
        }

        CloudLevel level = player.getLevel();
        Vector3f eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vector3f end = eye.add(player.getDirectionVector().mul(5));
        if (!(level.rayTraceBlocks(new RayTraceContext(eye, end, BlockShapeMode.OUTLINE,
                FluidCollisionMode.SOURCE_ONLY, CollisionContext.of(player))) instanceof BlockHitResult hit)
                || !player.canInteractWithBlock(hit.block().getPosition())) {
            return item;
        }

        Block clicked = hit.block();
        Vector3i position = clicked.getPosition();
        Direction face = hit.face() == null ? Direction.UP : hit.face();
        if (level.isUnderSpawnProtection(position, player)) {
            return item;
        }

        ItemStack blockBucket = clicked.requireComponent(BlockComponents.BUCKET_PICKUP).execute(clicked, player);
        if (!blockBucket.isEmpty()) {
            ItemStack result = player.isCreative() ? item : blockBucket;
            PlayerBucketFillEvent event = new PlayerBucketFillEvent(player, clicked, clicked, face, item, result);
            level.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                return item;
            }

            clicked.set(BlockStates.AIR);
            addCreativeFilledBucket(player, blockBucket);
            level.playSound(position, SoundTypes.BUCKET_FILL_POWDER_SNOW);
            return event.getItemStack();
        }

        LiquidState liquid = clicked.getLiquid();
        if (!liquid.isSource() || clicked.getLiquidLayer() == BlockLayer.SECONDARY && !BlockLayerRules.canCoexist(clicked.getState(), BlockStates.AIR)) {
            return item;
        }

        ItemType filled = isWater(liquid) ? ItemTypes.WATER_BUCKET : ItemTypes.LAVA_BUCKET;
        ItemStack filledBucket = ItemStack.from(filled);
        ItemStack result = player.isCreative() ? item : filledBucket;
        PlayerBucketFillEvent event = new PlayerBucketFillEvent(player, clicked, clicked, face, item, result);
        level.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return item;
        }

        if (!level.removeLiquid(position)) {
            return item;
        }

        addCreativeFilledBucket(player, filledBucket);
        level.playSound(position, isWater(liquid) ? SoundTypes.BUCKET_FILL_WATER : SoundTypes.BUCKET_FILL_LAVA);
        return event.getItemStack();
    }

    private static UseOnHandler place(BlockState state, EntityType<?> entityType) {
        Objects.requireNonNull(state, "state");
        if (!state.getType().isLiquid()) {
            throw new IllegalArgumentException("Block state is not liquid: " + state);
        }

        return (item, entity, position, face, click) -> {
            if (!(entity instanceof CloudPlayer player)) {
                return item;
            }

            LiquidState liquid = state.getLiquidState();
            CloudLevel level = player.getLevel();
            Block clicked = level.getBlock(position);
            Vector3i target = LiquidBlockHandlers.canOccupySecondaryLayer(liquid)
                    && clicked.getState().canContainLiquidSource() ? position : face.relative(position);
            if (level.isUnderSpawnProtection(target, player) || !level.canSetLiquidState(target, liquid)) {
                return item;
            }

            return emptyLiquidBucket(item, player, level, clicked, target, face, liquid, entityType);
        };
    }

    private static ItemStack emptyLiquidBucket(ItemStack item, CloudPlayer player, CloudLevel level, Block clicked,
                                               Vector3i target, Direction face, LiquidState liquid,
                                               @Nullable EntityType<?> entityType) {
        ItemStack result = player.isCreative() ? item : ItemStack.from(ItemTypes.BUCKET);
        Block affected = level.getBlock(target);
        PlayerBucketEmptyEvent event = new PlayerBucketEmptyEvent(player, affected, clicked, face, item, result);
        level.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return item;
        }

        if (isWater(liquid) && level.getDimension() == CloudLevel.DIMENSION_NETHER) {
            if (entityType != null) {
                spawnBucketEntity(level, target, entityType, item);
            }

            level.playSound(target, SoundTypes.RANDOM_FIZZ, 0.5f, 2.6f);
            return event.getItemStack();
        }

        if (!level.setLiquidState(target, liquid)) {
            return item;
        }

        if (entityType != null) {
            spawnBucketEntity(level, target, entityType, item);
        }

        level.playSound(target, entityType != null ? SoundTypes.BUCKET_EMPTY_FISH
                : isWater(liquid) ? SoundTypes.BUCKET_EMPTY_WATER : SoundTypes.BUCKET_EMPTY_LAVA);
        return event.getItemStack();
    }

    private static <T extends Entity> void spawnBucketEntity(CloudLevel level, Vector3i position, EntityType<T> type, ItemStack bucket) {
        T spawned = CloudEntityRegistry.get().create(type, Location.from(position.toFloat().add(0.5f, 0.5f, 0.5f), level));
        if (spawned instanceof Bucketable bucketable) {
            bucketable.setFromBucket(true);
        }

        BucketEntityData data = bucket.get(ItemDataComponents.BUCKET_ENTITY_DATA);
        if (data != null) {
            if (spawned instanceof SulfurCube sulfurCube) {
                sulfurCube.setSize(data.baby() ? 1 : 2);
            }

            if (spawned instanceof CloudEntity cloudEntity) {
                cloudEntity.setHealth(data.health());
                cloudEntity.setInvulnerable(data.invulnerable());
            }

            if (spawned instanceof Mob mob) {
                mob.setAI(data.hasAI());
            }
        }

        String customName = bucket.get(ItemDataComponents.CUSTOM_NAME);
        if (customName != null) {
            spawned.customName(Component.text(customName));
        }

        spawned.spawn();
    }

    private static void addCreativeFilledBucket(CloudPlayer player, ItemStack filledBucket) {
        if (player.isCreative() && !player.getInventory().contains(filledBucket)) {
            player.getInventory().addItem(filledBucket);
        }
    }

    private static boolean isWater(LiquidState state) {
        return state.getType().isSameFamily(LiquidTypes.WATER);
    }
}
