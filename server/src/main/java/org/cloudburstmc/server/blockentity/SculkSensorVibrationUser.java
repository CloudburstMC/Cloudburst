package org.cloudburstmc.server.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.component.SculkSensorHandlers;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.gameevent.BlockPositionSource;
import org.cloudburstmc.server.level.gameevent.PositionSource;
import org.cloudburstmc.server.level.gameevent.vibration.VibrationSystem;
import org.cloudburstmc.server.level.gameevent.vibration.VibrationUser;

public class SculkSensorVibrationUser implements VibrationUser {

    private final SculkSensorBlockEntity sensor;
    private final Vector3i position;
    private final PositionSource positionSource;

    public SculkSensorVibrationUser(SculkSensorBlockEntity sensor) {
        this.sensor = sensor;
        this.position = sensor.getPosition();
        this.positionSource = new BlockPositionSource(this.position);
    }

    @Override
    public int getListenerRadius() {
        Integer range = this.sensor.getListenerRangeOverride();
        if (range != null) {
            return range;
        }

        SculkSensorHandlers behavior = this.sensor.getBehavior();
        return behavior == null ? 0 : behavior.listenerRadius();
    }

    @Override
    public PositionSource getPositionSource() {
        return this.positionSource;
    }

    @Override
    public boolean canReceiveVibration(CloudLevel level, Vector3i position, GameEvent event, GameEventContext context) {
        SculkSensorHandlers behavior = this.sensor.getBehavior();
        if (behavior == null) {
            return false;
        }

        BlockState state = this.sensor.getBlockState();
        if (behavior.calibrated()) {
            int filter = behavior.backSignal(level, this.position, state);
            if (filter != 0 && event.getVibrationLevel() != filter) {
                return false;
            }
        }

        if (position.equals(this.position) && (event == GameEvents.BLOCK_DESTROY || event == GameEvents.BLOCK_PLACE)) {
            return false;
        }

        return event.getVibrationLevel() != GameEvent.NO_VIBRATION_LEVEL && SculkSensorHandlers.canActivate(state);
    }

    @Override
    public void onReceiveVibration(CloudLevel level, Vector3i position, GameEvent event, @Nullable Entity sourceEntity,
                                   @Nullable Entity projectileOwner, float receivingDistance) {
        SculkSensorHandlers behavior = this.sensor.getBehavior();
        BlockState state = this.sensor.getBlockState();
        if (behavior == null || !SculkSensorHandlers.canActivate(state)) {
            return;
        }

        int frequency = event.getVibrationLevel();
        this.sensor.setLastVibrationFrequency(frequency);
        int power = VibrationSystem.getRedstoneStrengthForDistance(receivingDistance, this.getListenerRadius());
        behavior.activate(sourceEntity, level, this.position, state, power, frequency);
    }

    @Override
    public void onDataChanged() {
        this.sensor.setDirty();
    }

    @Override
    public boolean requiresAdjacentChunksToBeTicking() {
        return true;
    }
}
