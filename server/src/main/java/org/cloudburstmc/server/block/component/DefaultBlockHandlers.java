package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.level.ExplosionBlockInteraction;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.blockentity.ShulkerBox;
import org.cloudburstmc.api.blockentity.ShulkerBoxAnimationState;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageType;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.block.util.ShulkerBoxGeometry;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.cloudburstmc.server.registry.CloudBlockRegistry;

import java.util.List;

public class DefaultBlockHandlers {

    private static final float PIXEL = 1f / 16f;

    public static final AttackBlockHandler ATTACK = (block, player, direction) -> false;

    public static final EntityInsideBlockHandler CACTUS_ENTITY_INSIDE = (block, entity, precise) ->
            CloudEntity.applyDamage(entity, 1, blockDamageSource(DamageTypes.CACTUS, block));

    public static final BooleanBlockHandler CAN_BE_USED_IN_COMMANDS = (block) -> true;

    public static final BooleanBlockHandler CAN_SPAWN_ON = (block) -> true;

    public static final BlockSupportShapeHandler CHORUS_FLOWER_BLOCK_SUPPORT_SHAPE = (state, context) ->
            CloudVoxelShapes.box(PIXEL, 0, PIXEL, 15 * PIXEL, 15 * PIXEL, 15 * PIXEL);

    public static final BlockSupportShapeHandler EMPTY_BLOCK_SUPPORT_SHAPE = (state, context) -> CloudVoxelShapes.empty();

    public static final BlockSupportShapeHandler FENCE_GATE_BLOCK_SUPPORT_SHAPE = (state, context) -> {
        if (state.ensureTrait(BlockTraits.IS_OPEN)) {
            return CloudVoxelShapes.empty();
        }

        return switch (state.ensureTrait(BlockTraits.CARDINAL_DIRECTION).toDirection().getAxis()) {
            case X -> CloudVoxelShapes.box(6 * PIXEL, 5 * PIXEL, 0, 10 * PIXEL, 24 * PIXEL, 1);
            case Z -> CloudVoxelShapes.box(0, 5 * PIXEL, 6 * PIXEL, 1, 24 * PIXEL, 10 * PIXEL);
            case Y -> throw new IllegalStateException("Fence gate cannot face vertically");
        };
    };

    public static final EntityInsideBlockHandler FIRE_ENTITY_INSIDE = (block, entity, precise) -> {
        if (entity instanceof CloudEntity cloudEntity && cloudEntity.fireProof) {
            return;
        }

        entity.setOnFire(8);
        CloudEntity.applyDamage(entity, 1, blockDamageSource(DamageTypes.IN_FIRE, block));
    };

    public static final BlockSupportShapeHandler FULL_BLOCK_SUPPORT_SHAPE = (state, context) -> CloudVoxelShapes.block();

    public static final VoxelShapeBlockHandler GET_ENTITY_INSIDE_COLLISION_SHAPE = (state, context) -> CloudVoxelShapes.block();

    public static final BlockExperienceHandler GET_EXPERIENCE = (block, context) -> 0;

    public static final BlockLootHandler GET_EXPLOSION_LOOT = (block, context) ->
            block.getLevel().getGameRules().get(GameRules.DO_TILE_DROPS)
                    ? block.getComponents().require(BlockComponents.GET_LOOT).execute(block, context)
                    : List.of();

    public static final BlockLootHandler GET_LOOT = (block, context) -> {
        BlockState state = block.getState();
        return state.getType().asItem()
                .<List<ItemStack>>map(itemType -> List.of(ItemStack.builder()
                        .itemType(itemType)
                        .setData(ItemDataComponents.BLOCK_STATE, state.getType().getDefaultState())
                        .amount(1)
                        .build()))
                .orElseGet(List::of);
    };

    public static final PickBlockHandler GET_PICK_BLOCK = (block) -> {
        BlockState defaultState = block.getState().getType().getDefaultState();
        return defaultState.getType().asItem()
                .map(itemType -> ItemStack.builder()
                        .itemType(itemType)
                        .setData(ItemDataComponents.BLOCK_STATE, defaultState)
                        .amount(1)
                        .build())
                .orElse(ItemStack.EMPTY);
    };

    public static final EntityInsideBlockHandler LAVA_ENTITY_INSIDE = (block, entity, precise) -> {
        entity.setFreezeTicks(0);
        if (entity instanceof CloudEntity cloudEntity && cloudEntity.fireProof) {
            return;
        }

        entity.setOnFire(15);
        CloudEntity.applyDamage(entity, 4, blockDamageSource(DamageTypes.LAVA, block));
    };

    public static final BlockLootHandler NO_LOOT = (block, context) -> List.of();

    public static final BlockAddedHandler ON_ADDED = (block, oldState, movedByPiston) -> {
    };

    public static final BlockDestroyHandler ON_DESTROY = (block, context) -> {
        block.set(BlockStates.AIR);
    };

    public static final EntityInsideBlockHandler ON_ENTITY_INSIDE = (block, entity, precise) -> {
    };

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = (block, explosion) -> explosion.blockInteraction() != ExplosionBlockInteraction.TRIGGER_BLOCK;

    public static final FallOnBlockHandler ON_FALL_ON = (block, entity, fallDistance) -> {
        float reduction = block.requireComponent(BlockComponents.FALL_DISTANCE_REDUCTION);
        if (!Float.isFinite(reduction) || reduction < 0 || reduction > 1) {
            throw new IllegalStateException("Fall distance reduction must be between 0 and 1 for " + block.getState().getType());
        }

        ((CloudEntity) entity).applyFallDamage(fallDistance * (1 - reduction));
    };

    public static final ComplexBlockHandler ON_LIGHTNING_HIT = (block) -> {
    };

    public static final ProjectileHitBlockHandler ON_PROJECTILE_HIT = (_, _) -> {
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> {
    };

    public static final EntityBlockHandler ON_STAND_ON = (block, entity) -> {
    };

    public static final EntityBlockHandler ON_STEP_OFF = (block, entity) -> {
    };

    public static final EntityBlockHandler ON_STEP_ON = (block, entity) -> {
    };

    public static final BlockSupportShapeHandler OUTLINE_BLOCK_SUPPORT_SHAPE = (state, context) -> state.getOutlineShape();

    public static final BlockSupportShapeHandler SHULKER_BOX_BLOCK_SUPPORT_SHAPE = new BlockSupportShapeHandler() {
        @Override
        public VoxelShape execute(BlockState state, BlockShapeContext context) {
            if (context.isEmpty()
                    || !(context.level().getBlockEntity(context.position()) instanceof ShulkerBox shulkerBox)
                    || shulkerBox.getAnimationState() == ShulkerBoxAnimationState.CLOSED) {
                return CloudVoxelShapes.block();
            }

            return shulkerOpenSupportShape(shulkerBox.getFacing().getOpposite());
        }

        @Override
        public ShapeContextRequirement contextRequirement() {
            return ShapeContextRequirement.BLOCK_ENTITY;
        }
    };

    public static final CollisionShapeHandler SHULKER_BOX_COLLISION_SHAPE = new CollisionShapeHandler() {
        @Override
        public VoxelShape execute(BlockState state, BlockShapeContext blockContext, CollisionContext collisionContext) {
            return shulkerBoxShape(blockContext, state.getCollisionShape());
        }

        @Override
        public ShapeContextRequirement contextRequirement() {
            return ShapeContextRequirement.BLOCK_ENTITY;
        }
    };

    public static final BlockShapeHandler SHULKER_BOX_OUTLINE_SHAPE = new BlockShapeHandler() {
        @Override
        public VoxelShape execute(BlockState state, BlockShapeContext context) {
            return shulkerBoxShape(context, state.getOutlineShape());
        }

        @Override
        public ShapeContextRequirement contextRequirement() {
            return ShapeContextRequirement.BLOCK_ENTITY;
        }
    };

    public static final BlockSupportShapeHandler SNOW_LAYER_BLOCK_SUPPORT_SHAPE = (state, context) ->
            CloudVoxelShapes.box(0, 0, 0, 1, (state.ensureTrait(BlockTraits.HEIGHT) + 1) * 2 * PIXEL, 1);

    public static final BooleanBlockStateHandler SUFFOCATING = (state) -> {
        if (state.is(BlockTags.TRANSPARENT)) {
            return false;
        }

        return BlockSupport.blocksMotion(state) && BlockSupport.isCollisionShapeFullBlock(state);
    };

    public static final EntityInsideBlockHandler WEB_ENTITY_INSIDE = (block, entity, precise) -> {
        if (entity instanceof CloudEntity target) {
            target.makeStuckInBlock(Vector3f.from(0.25f, 0.05f, 0.25f));
        }
    };

    public static BlockExplosionHandler whenTriggeredByExplosion(ComplexBlockHandler handler) {
        return (block, explosion) -> {
            if (explosion.blockInteraction() != ExplosionBlockInteraction.TRIGGER_BLOCK) {
                return true;
            }

            Entity source = explosion.sourceEntity();
            if (source == null || source.getType() != EntityTypes.BREEZE_WIND_CHARGE || block.getLevel().getGameRules().get(GameRules.MOB_GRIEFING)) {
                handler.execute(block);
            }

            return false;
        };
    }

    public static BlockAddedHandler whenPlaced(ComplexBlockHandler handler) {
        return (block, oldState, movedByPiston) -> {
            if (!CloudBlockRegistry.get().sameBlock(oldState.getType(), block.getState().getType())) {
                handler.execute(block);
            }
        };
    }

    private static DamageSource blockDamageSource(DamageType damageType, Block block) {
        return DamageSource.builder(damageType).block(block).build();
    }

    private static VoxelShape shulkerBoxShape(BlockShapeContext context, VoxelShape fallback) {
        if (context.isEmpty() || !(context.level().getBlockEntity(context.position()) instanceof ShulkerBox shulkerBox)) {
            return fallback;
        }

        return ShulkerBoxGeometry.shape(shulkerBox.getFacing(), shulkerBox.getOpenProgress());
    }

    private static VoxelShape shulkerOpenSupportShape(Direction face) {
        return switch (face) {
            case DOWN -> CloudVoxelShapes.box(0, 0, 0, 1, PIXEL, 1);
            case UP -> CloudVoxelShapes.box(0, 15 * PIXEL, 0, 1, 1, 1);
            case NORTH -> CloudVoxelShapes.box(0, 0, 0, 1, 1, PIXEL);
            case SOUTH -> CloudVoxelShapes.box(0, 0, 15 * PIXEL, 1, 1, 1);
            case WEST -> CloudVoxelShapes.box(0, 0, 0, PIXEL, 1, 1);
            case EAST -> CloudVoxelShapes.box(15 * PIXEL, 0, 0, 1, 1, 1);
        };
    }
}
