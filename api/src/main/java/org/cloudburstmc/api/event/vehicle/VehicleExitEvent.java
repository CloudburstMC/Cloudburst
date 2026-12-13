package org.cloudburstmc.api.event.vehicle;

import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.vehicle.Vehicle;

import static java.util.Objects.requireNonNull;

/**
 * Called before a living entity leaves a vehicle. Forced exits cannot be canceled.
 */
public class VehicleExitEvent extends CancellableVehicleEvent {
    private final LivingEntity exited;

    /**
     * @param vehicle the vehicle being exited
     * @param exited  the entity attempting to leave
     */
    public VehicleExitEvent(Vehicle vehicle, LivingEntity exited) {
        this(vehicle, exited, true);
    }

    /**
     * @param vehicle     the vehicle being exited
     * @param exited      the entity leaving
     * @param cancellable whether cancellation may prevent the exit
     */
    public VehicleExitEvent(Vehicle vehicle, LivingEntity exited, boolean cancellable) {
        super(vehicle, cancellable);
        this.exited = requireNonNull(exited, "exited");
    }

    /**
     * @return the entity attempting to leave
     */
    public LivingEntity getExited() {
        return this.exited;
    }

    /**
     * @return whether cancellation can keep the entity mounted
     */
    public boolean isCancellable() {
        return this.cancellation().canCancel();
    }
}
