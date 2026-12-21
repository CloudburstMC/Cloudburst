package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.entity.CloudEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * The position, size, and orientation of a Nether portal frame.
 */
public record PortalFrame(Vector3i bottomLeft, int width, int height, Direction.Axis axis) {

    /**
     * Returns whether the entire interior contains portal blocks.
     */
    public boolean isFull(CloudLevel level) {
        int dx = axis == Direction.Axis.X ? 1 : 0;
        int dz = axis == Direction.Axis.Z ? 1 : 0;
        int bx = bottomLeft.getX();
        int by = bottomLeft.getY();
        int bz = bottomLeft.getZ();
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < height; j++) {
                if (level.getBlockState(bx + dx * i, by + j, bz + dz * i).getType() != BlockTypes.PORTAL) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Returns whether the frame and interior can still hold a portal.
     */
    public boolean isFrameIntact(CloudLevel level) {
        return NetherPortals.validateFrame(
                level, axis,
                bottomLeft.getX(), bottomLeft.getZ(), bottomLeft.getY(),
                width, height
        );
    }

    public List<Vector3i> interiorPositions() {
        List<Vector3i> positions = new ArrayList<>(width * height);
        int dx = axis == Direction.Axis.X ? 1 : 0;
        int dz = axis == Direction.Axis.Z ? 1 : 0;
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < height; j++) {
                positions.add(bottomLeft.add(dx * i, j, dz * i));
            }
        }
        return positions;
    }

    public BlockState portalState() {
        return BlockTypes.PORTAL.getDefaultState().withTrait(BlockTraits.PORTAL_AXIS, axis);
    }

    public void fill(CloudLevel level) {
        BlockState portalState = this.portalState();
        for (Vector3i position : this.interiorPositions()) {
            level.setBlockState(position, BlockLayer.PRIMARY, portalState, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE);
        }
    }

    /**
     * Compute the entity's relative position within a portal cluster at the
     * given entry block.
     *
     * <p>Returns a {@code float[3]} where:
     * <ul>
     *   <li>[0] {@code relX}               - position along the portal's horizontal axis</li>
     *   <li>[1] {@code relY}               - position along the portal's vertical axis</li>
     *   <li>[2] {@code perpendicularOffset} - signed depth offset from the portal mid-plane along the
     *                                         axis perpendicular to the portal face</li>
     * </ul>
     *
     * <p>Falls back to {@code [0.5, 0.0, 0.0]} if the entry block is unknown.
     *
     * @param entity the entity entering the portal
     * @param axis   the axis of the source portal
     */
    static float[] computeRelativePositionFor(CloudEntity entity, Direction.Axis axis) {
        Vector3i entry = entity.portalEntryBlock;
        if (entry == null) {
            return new float[]{0.5f, 0.0f, 0.0f};
        }

        CloudLevel level = entity.getLevel();
        NetherPortals.PortalExtents extents = NetherPortals.findPortalExtents(level, entry.getX(), entry.getY(), entry.getZ(), axis);
        int leftX = extents.leftX();
        int leftZ = extents.leftZ();
        int width = extents.width();
        int height = extents.height();

        int bottomY = entry.getY();
        while (bottomY > level.getMinHeight() && level.getBlockState(entry.getX(), bottomY - 1, entry.getZ()).getType() == BlockTypes.PORTAL) {
            bottomY--;
        }

        if (width <= 0) {
            return new float[]{0.5f, 0.0f, 0.0f};
        }

        float entityWidth = entity.getWidth();
        float entityHeight = entity.getHeight();

        float portalAxisPos = axis == Direction.Axis.X ? entity.getPosition().getX() : entity.getPosition().getZ();
        float leftEdge = axis == Direction.Axis.X ? leftX : leftZ;
        float relX;
        float axisRange = width - entityWidth;
        if (axisRange > 0) {
            float centerOffset = portalAxisPos - (leftEdge + entityWidth / 2f);
            relX = Math.clamp(centerOffset / axisRange, 0f, 1f);
        } else {
            relX = 0.5f;
        }

        float relY;
        float yRange = height - entityHeight;
        if (yRange > 0) {
            float heightOffset = entity.getPosition().getY() - bottomY;
            relY = Math.clamp(heightOffset / yRange, 0f, 1f);
        } else {
            relY = 0.0f;
        }

        float perpPos = axis == Direction.Axis.X ? entity.getPosition().getZ() : entity.getPosition().getX();
        float leftPerpEdge = axis == Direction.Axis.X ? leftZ : leftX;
        float perpendicularOffset = perpPos - (leftPerpEdge + 0.5f);

        return new float[]{relX, relY, perpendicularOffset};
    }
}
