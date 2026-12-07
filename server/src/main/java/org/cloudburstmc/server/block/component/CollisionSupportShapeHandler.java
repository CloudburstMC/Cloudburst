package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.BlockShapeContext;
import org.cloudburstmc.api.block.component.BlockSupportShapeHandler;
import org.cloudburstmc.api.block.component.CollisionShapeHandler;
import org.cloudburstmc.api.block.component.ShapeContextRequirement;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.VoxelShape;

/**
 * Supports with the collision shape of the block where it stands, for blocks that have no
 * support shape of their own. A block whose collision depends on where it is, such as a moving
 * block, supports its neighbors with that collision.
 */
public class CollisionSupportShapeHandler implements BlockSupportShapeHandler {

    private final BlockRegistry registry;

    public CollisionSupportShapeHandler(BlockRegistry registry) {
        this.registry = registry;
    }

    @Override
    public VoxelShape execute(BlockState state, BlockShapeContext context) {
        return this.collision(state).execute(state, context, CollisionContext.empty());
    }

    /**
     * Returns the strongest context any block may need. Use {@link #contextRequirement(BlockState)}
     * for one state.
     *
     * @return the strongest context requirement
     */
    @Override
    public ShapeContextRequirement contextRequirement() {
        return ShapeContextRequirement.BLOCK_ENTITY;
    }

    /**
     * Returns the context the support shape of a state needs, which is the context its collision
     * shape needs.
     *
     * @param state the block state
     * @return the context requirement of its collision shape
     */
    public ShapeContextRequirement contextRequirement(BlockState state) {
        return this.collision(state).contextRequirement();
    }

    private CollisionShapeHandler collision(BlockState state) {
        return this.registry.requireComponent(state.getType(), BlockComponents.GET_COLLISION_SHAPE);
    }
}
