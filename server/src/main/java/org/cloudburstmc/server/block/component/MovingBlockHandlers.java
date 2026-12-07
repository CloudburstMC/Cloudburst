package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.server.block.CloudBlock;
import org.cloudburstmc.server.blockentity.MovingBlockEntity;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;

import java.util.List;
import java.util.Optional;

@UtilityClass
public class MovingBlockHandlers {

    public static final CollisionShapeHandler GET_COLLISION_SHAPE = new CollisionShapeHandler() {
        @Override
        public VoxelShape execute(BlockState state, BlockShapeContext context, CollisionContext entity) {
            if (context.isEmpty()) {
                return CloudVoxelShapes.empty();
            }

            return context.level().getBlockEntity(context.position()) instanceof MovingBlockEntity moving && !moving.isClosed() ? moving.getCollisionShape() : CloudVoxelShapes.empty();
        }

        @Override
        public ShapeContextRequirement contextRequirement() {
            return ShapeContextRequirement.BLOCK_ENTITY;
        }
    };

    public static final BlockLootHandler GET_LOOT = (block, context) -> moved(block)
            .map(moved -> moved.requireComponent(BlockComponents.GET_LOOT).execute(moved, context))
            .orElse(List.of());

    public static final BooleanBlockHandler EXPLOSION_LOOT_DECAYS = block -> moved(block)
            .map(moved -> moved.requireComponent(BlockComponents.EXPLOSION_LOOT_DECAYS).execute(moved))
            .orElse(false);

    private static Optional<Block> moved(Block block) {
        if (block.getLevel().getBlockEntity(block.getPosition()) instanceof MovingBlockEntity moving && !moving.isClosed()) {
            return Optional.of(new CloudBlock(block.getLevel(), block.getPosition(), new BlockState[]{moving.getMovedState(), block.getSecondaryState()}));
        }

        return Optional.empty();
    }
}
