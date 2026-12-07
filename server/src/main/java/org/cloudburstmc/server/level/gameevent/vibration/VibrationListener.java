package org.cloudburstmc.server.level.gameevent.vibration;

import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.event.block.BlockReceiveGameEvent;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.gameevent.GameEventListener;
import org.cloudburstmc.server.level.gameevent.PositionSource;

import java.util.Optional;

/**
 * Turns the game events a vibration system hears into vibration candidates.
 */
public class VibrationListener implements GameEventListener {

    private static final double OCCLUSION_NUDGE = 1.0E-5F;
    private static final double LINE_EXTENSION = 1.0E-7;

    private final VibrationSystem system;

    public VibrationListener(VibrationSystem system) {
        this.system = system;
    }

    @Override
    public PositionSource getListenerSource() {
        return this.system.getVibrationUser().getPositionSource();
    }

    @Override
    public int getListenerRadius() {
        return this.system.getVibrationUser().getListenerRadius();
    }

    @Override
    public void handleGameEvent(CloudLevel level, GameEvent event, GameEventContext context, Vector3f sourcePosition) {
        VibrationData data = this.system.getVibrationData();
        VibrationUser user = this.system.getVibrationUser();
        if (data.getCurrentVibration() != null || !user.isValidVibration(event, context)) {
            return;
        }

        Optional<Vector3f> listenerPosition = user.getPositionSource().getPosition(level);
        if (listenerPosition.isEmpty()) {
            return;
        }

        Vector3f destination = listenerPosition.get();
        BlockReceiveGameEvent receive = new BlockReceiveGameEvent(event, level.getBlock(VibrationSystem.blockPosition(destination)), context.sourceEntity());
        if (!user.canReceiveVibration(level, VibrationSystem.blockPosition(sourcePosition), event, context)) {
            receive.cancellation().cancel();
        }
        level.getServer().getEventManager().fire(receive);
        if (receive.cancellation().isCancelled() || isOccluded(level, sourcePosition, destination)) {
            return;
        }

        this.scheduleVibration(level, data, event, context, sourcePosition, destination);
    }

    /**
     * Offers a vibration without checking whether the listener can hear it.
     *
     * @param level   the level of the listener
     * @param event   the game event that caused it
     * @param context what caused the event
     * @param origin  where the vibration started
     */
    public void forceScheduleVibration(CloudLevel level, GameEvent event, GameEventContext context, Vector3f origin) {
        this.system.getVibrationUser().getPositionSource().getPosition(level).ifPresent(destination ->
                this.scheduleVibration(level, this.system.getVibrationData(), event, context, origin, destination));
    }

    /**
     * Returns the straight distance between two blocks.
     *
     * @param origin      the first block
     * @param destination the second block
     * @return the distance in blocks
     */
    public static float distanceBetweenInBlocks(Vector3i origin, Vector3i destination) {
        return (float) Math.sqrt(origin.distanceSquared(destination));
    }

    private void scheduleVibration(CloudLevel level, VibrationData data, GameEvent event, GameEventContext context, Vector3f origin, Vector3f destination) {
        VibrationInfo vibration = new VibrationInfo(event, distance(origin, destination), origin, context.sourceEntity());
        data.getSelectionStrategy().addCandidate(vibration, level.getGameTime());
    }

    private static float distance(Vector3f from, Vector3f to) {
        double dx = (double) from.getX() - to.getX();
        double dy = (double) from.getY() - to.getY();
        double dz = (double) from.getZ() - to.getZ();
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Checks whether blocks that occlude vibrations stand between two blocks. The line is tested
     * from slightly off the source center in every direction and only counts as occluded when all
     * of them are.
     */
    private static boolean isOccluded(CloudLevel level, Vector3f origin, Vector3f destination) {
        double fromX = origin.getFloorX() + 0.5;
        double fromY = origin.getFloorY() + 0.5;
        double fromZ = origin.getFloorZ() + 0.5;
        double toX = destination.getFloorX() + 0.5;
        double toY = destination.getFloorY() + 0.5;
        double toZ = destination.getFloorZ() + 0.5;

        for (Direction direction : Direction.values()) {
            Vector3i step = direction.getUnitVector();
            if (!occludingBlockInLine(level,
                    fromX + step.getX() * OCCLUSION_NUDGE,
                    fromY + step.getY() * OCCLUSION_NUDGE,
                    fromZ + step.getZ() * OCCLUSION_NUDGE,
                    toX, toY, toZ)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Walks the blocks a line passes through, starting just inside its start and stopping just
     * short of its end, and checks whether any of them occludes vibrations.
     */
    private static boolean occludingBlockInLine(CloudLevel level, double startX, double startY, double startZ, double endX, double endY, double endZ) {
        if (startX == endX && startY == endY && startZ == endZ) {
            return false;
        }

        double toX = extend(endX, startX);
        double toY = extend(endY, startY);
        double toZ = extend(endZ, startZ);
        double fromX = extend(startX, endX);
        double fromY = extend(startY, endY);
        double fromZ = extend(startZ, endZ);
        int x = (int) Math.floor(fromX);
        int y = (int) Math.floor(fromY);
        int z = (int) Math.floor(fromZ);
        if (occludes(level, x, y, z)) {
            return true;
        }

        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        int signX = (int) Math.signum(dx);
        int signY = (int) Math.signum(dy);
        int signZ = (int) Math.signum(dz);
        double deltaX = signX == 0 ? Double.MAX_VALUE : signX / dx;
        double deltaY = signY == 0 ? Double.MAX_VALUE : signY / dy;
        double deltaZ = signZ == 0 ? Double.MAX_VALUE : signZ / dz;
        double tX = deltaX * (signX > 0 ? 1.0 - frac(fromX) : frac(fromX));
        double tY = deltaY * (signY > 0 ? 1.0 - frac(fromY) : frac(fromY));
        double tZ = deltaZ * (signZ > 0 ? 1.0 - frac(fromZ) : frac(fromZ));

        while (tX <= 1.0 || tY <= 1.0 || tZ <= 1.0) {
            if (tX < tY) {
                if (tX < tZ) {
                    x += signX;
                    tX += deltaX;
                } else {
                    z += signZ;
                    tZ += deltaZ;
                }
            } else if (tY < tZ) {
                y += signY;
                tY += deltaY;
            } else {
                z += signZ;
                tZ += deltaZ;
            }

            if (occludes(level, x, y, z)) {
                return true;
            }
        }

        return false;
    }

    private static boolean occludes(CloudLevel level, int x, int y, int z) {
        return level.getBlockState(x, y, z).is(BlockTags.OCCLUDES_VIBRATION_SIGNALS);
    }

    private static double extend(double point, double other) {
        return point + LINE_EXTENSION * (point - other);
    }

    private static double frac(double value) {
        return value - Math.floor(value);
    }
}
