package org.cloudburstmc.server.blockentity;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.SculkSensor;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.block.component.SculkSensorHandlers;
import org.cloudburstmc.server.level.gameevent.GameEventListenerRegistry;
import org.cloudburstmc.server.level.gameevent.vibration.*;

import java.util.Set;

public class SculkSensorBlockEntity extends BaseBlockEntity implements SculkSensor, VibrationSystem {

    private static final String TAG_LAST_VIBRATION_FREQUENCY = "last_vibration_frequency";
    private static final String TAG_POWER = "power";
    private static final String TAG_LISTENER_RANGE = "ListenerRange";

    @Getter
    private final VibrationListener listener = new VibrationListener(this);
    private final VibrationUser vibrationUser;
    private VibrationData vibrationData = new VibrationData();
    private int lastVibrationFrequency;
    private int power;
    private @Nullable Integer listenerRange;

    public SculkSensorBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        super(type, chunk, position);
        this.vibrationUser = new SculkSensorVibrationUser(this);
        if (this.getChunk() != null) {
            this.getChunk().getOrCreateGameEventListeners(position.getY() >> 4).register(this.listener);
        }
    }

    @Override
    public int getListenerRange() {
        return this.vibrationUser.getListenerRadius();
    }

    @Override
    public void setListenerRange(int range) {
        if (range <= 0) {
            throw new IllegalArgumentException("Listener range must be greater than 0: " + range);
        }

        SculkSensorHandlers behavior = this.getBehavior();
        this.listenerRange = behavior != null && behavior.listenerRadius() == range ? null : range;
        this.setDirty();
    }

    public @Nullable Integer getListenerRangeOverride() {
        return this.listenerRange;
    }

    @Override
    public VibrationData getVibrationData() {
        return this.vibrationData;
    }

    @Override
    public VibrationUser getVibrationUser() {
        return this.vibrationUser;
    }

    @Override
    public int getLastVibrationFrequency() {
        return this.lastVibrationFrequency;
    }

    @Override
    public void setLastVibrationFrequency(int lastVibrationFrequency) {
        if (lastVibrationFrequency < 0 || lastVibrationFrequency > 15) {
            throw new IllegalArgumentException("Vibration frequency must be between 0 and 15: " + lastVibrationFrequency);
        }

        if (this.lastVibrationFrequency != lastVibrationFrequency) {
            this.lastVibrationFrequency = lastVibrationFrequency;
            this.setDirty();
        }
    }

    @Override
    public int getPower() {
        return this.power;
    }

    public void setPower(int power) {
        if (this.power != power) {
            this.power = power;
            this.setDirty();
        }
    }

    public @Nullable SculkSensorHandlers getBehavior() {
        return this.isClosed() ? null : this.getBlock().getComponent(SculkSensorHandlers.COMPONENT);
    }

    @Override
    public boolean onUpdate() {
        super.onUpdate();
        if (this.isClosed()) {
            return false;
        }

        VibrationTicker.tick(this.getLevel(), this.vibrationData, this.vibrationUser);
        return true;
    }

    @Override
    public void close() {
        GameEventListenerRegistry listeners = this.isClosed() || this.getChunk() == null
                ? null
                : this.getChunk().getGameEventListeners(this.getPosition().getY() >> 4);
        if (listeners != null) {
            listeners.unregister(this.listener);
        }

        super.close();
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        this.lastVibrationFrequency = tag.getInt(TAG_LAST_VIBRATION_FREQUENCY, 0);
        this.power = tag.getInt(TAG_POWER, 0);
        this.vibrationData = VibrationDataNbt.load(tag);
        this.listenerRange = tag.containsKey(TAG_LISTENER_RANGE, NbtType.INT) ? tag.getInt(TAG_LISTENER_RANGE) : null;
    }

    @Override
    protected void saveCustom(NbtMapBuilder tag) {
        tag.putInt(TAG_LAST_VIBRATION_FREQUENCY, this.lastVibrationFrequency);
        tag.putInt(TAG_POWER, this.power);
        VibrationDataNbt.save(this.vibrationData, tag);
        if (this.listenerRange != null) {
            tag.putInt(TAG_LISTENER_RANGE, this.listenerRange);
        } else {
            tag.remove(TAG_LISTENER_RANGE);
        }
    }

    @Override
    protected Set<String> customKeys() {
        return Set.of(TAG_LAST_VIBRATION_FREQUENCY, TAG_POWER, TAG_LISTENER_RANGE, VibrationDataNbt.TAG_VIBRATION_LISTENER);
    }
}
