package org.cloudburstmc.server.level.light.oracle;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.LightOcclusionShapeHandler;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@UtilityClass
public class OracleLightOcclusion {

    private static final ConcurrentMap<BlockState, Faces> CACHE = new ConcurrentHashMap<>();

    public static boolean occludes(BlockRegistry registry, OracleLightAccess.Sample from, OracleLightAccess.Sample to, Direction direction) {
        Faces fromPrimary = faces(registry, from.primary());
        Faces fromSecondary = faces(registry, from.secondary());
        Faces toPrimary = faces(registry, to.primary());
        Faces toSecondary = faces(registry, to.secondary());
        int outgoing = direction.ordinal();
        int incoming = direction.getOpposite().ordinal();

        if (fromPrimary.full()[outgoing] || fromSecondary.full()[outgoing]
                || toPrimary.full()[incoming] || toSecondary.full()[incoming]) {
            return true;
        }

        if (fromPrimary.shapes()[outgoing].isEmpty() && fromSecondary.shapes()[outgoing].isEmpty()
                && toPrimary.shapes()[incoming].isEmpty() && toSecondary.shapes()[incoming].isEmpty()) {
            return false;
        }

        VoxelShape remaining = CloudVoxelShapes.block();
        remaining = subtractFace(registry, from.primary(), direction, remaining);
        remaining = subtractFace(registry, from.secondary(), direction, remaining);
        remaining = subtractFace(registry, to.primary(), direction.getOpposite(), remaining);
        remaining = subtractFace(registry, to.secondary(), direction.getOpposite(), remaining);
        return remaining.isEmpty();
    }

    private static VoxelShape subtractFace(BlockRegistry registry, BlockState state, Direction direction, VoxelShape remaining) {
        if (remaining.isEmpty()) {
            return remaining;
        }

        VoxelShape face = faces(registry, state).shapes()[direction.ordinal()];
        return face.isEmpty() ? remaining : CloudVoxelShapes.onlySecond(face, remaining);
    }

    private static Faces faces(BlockRegistry registry, BlockState state) {
        LightOcclusionShapeHandler handler = registry.requireComponent(state.getType(), BlockComponents.GET_LIGHT_OCCLUSION_SHAPE);
        Faces cached = CACHE.get(state);

        if (cached != null && cached.handler() == handler) {
            return cached;
        }

        Faces created = createFaces(state, handler);
        CACHE.put(state, created);
        return created;
    }

    private static Faces createFaces(BlockState state, LightOcclusionShapeHandler handler) {
        VoxelShape shape = handler.execute(state);
        VoxelShape[] faces = new VoxelShape[Direction.values().length];
        boolean[] full = new boolean[faces.length];

        for (Direction direction : Direction.values()) {
            VoxelShape face = shape.getFaceShape(direction);
            faces[direction.ordinal()] = face;
            full[direction.ordinal()] = !face.isEmpty() && CloudVoxelShapes.onlySecond(face, CloudVoxelShapes.block()).isEmpty();
        }

        return new Faces(handler, faces, full);
    }

    private record Faces(LightOcclusionShapeHandler handler, VoxelShape[] shapes, boolean[] full) {
    }
}
