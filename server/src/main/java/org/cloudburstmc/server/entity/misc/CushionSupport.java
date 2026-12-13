package org.cloudburstmc.server.entity.misc;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.VoxelShape;
import org.cloudburstmc.math.GenericMath;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;

@UtilityClass
public class CushionSupport {

    private static final float SLICE = 1f / 64;

    public static boolean canPlace(CloudLevel level, BoundingBox bounds) {
        if (cannotSurvive(level, bounds)) {
            return false;
        }

        BoundingBox slice = new BoundingBox(bounds.getMinX(), bounds.getMinY(), bounds.getMinZ(),
                bounds.getMaxX(), bounds.getMinY() + SLICE, bounds.getMaxZ()).deflate(0.00001f, 0.00001f, 0.00001f);
        VoxelShape exposed = CloudVoxelShapes.box(
                slice.getMinX(), slice.getMinY(), slice.getMinZ(), slice.getMaxX(), slice.getMaxY(), slice.getMaxZ());
        for (VoxelShape collider : level.getBlockCollisions(null, slice)) {
            exposed = CloudVoxelShapes.onlySecond(collider, exposed);
            if (exposed.isEmpty()) {
                return false;
            }
        }

        return true;
    }

    public static boolean cannotSurvive(CloudLevel level, BoundingBox bounds) {
        BoundingBox anchor = new BoundingBox(bounds.getMinX(), bounds.getMinY() - SLICE, bounds.getMinZ(),
                Math.nextDown(bounds.getMaxX()), bounds.getMinY(), Math.nextDown(bounds.getMaxZ()));
        boolean supported = false;
        for (int y = GenericMath.floor(anchor.getMinY() - 0.125f); y <= GenericMath.floor(anchor.getMaxY()); y++) {
            for (int x = GenericMath.floor(anchor.getMinX()); x <= GenericMath.floor(anchor.getMaxX()); x++) {
                for (int z = GenericMath.floor(anchor.getMinZ()); z <= GenericMath.floor(anchor.getMaxZ()); z++) {
                    Block block = level.getLoadedBlock(x, y, z);
                    if (block != null && block.getOutlineShape().overlaps(anchor, x, y, z)) {
                        supported = true;
                    }
                }
            }
        }

        if (!supported) {
            return true;
        }

        for (int y = GenericMath.floor(bounds.getMinY()); y <= GenericMath.floor(Math.nextDown(bounds.getMaxY())); y++) {
            for (int x = GenericMath.floor(bounds.getMinX()); x <= GenericMath.floor(Math.nextDown(bounds.getMaxX())); x++) {
                for (int z = GenericMath.floor(bounds.getMinZ()); z <= GenericMath.floor(Math.nextDown(bounds.getMaxZ())); z++) {
                    Block block = level.getLoadedBlock(x, y, z);
                    if (block != null && !block.requireComponent(BlockComponents.SUFFOCATING).execute(block.getState())) {
                        return false;
                    }
                }
            }
        }

        return true;
    }
}
