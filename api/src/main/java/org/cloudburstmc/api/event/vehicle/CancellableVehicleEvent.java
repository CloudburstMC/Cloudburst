package org.cloudburstmc.api.event.vehicle;

import org.cloudburstmc.api.entity.vehicle.Vehicle;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;

/**
 * A vehicle event that listeners can cancel.
 */
public abstract class CancellableVehicleEvent extends VehicleEvent implements Cancellable {

    private final Cancellation cancellation;

    protected CancellableVehicleEvent(Vehicle vehicle) {
        this(vehicle, true);
    }

    protected CancellableVehicleEvent(Vehicle vehicle, boolean canCancel) {
        super(vehicle);
        this.cancellation = new Cancellation(canCancel);
    }

    @Override
    public final Cancellation cancellation() {
        return this.cancellation;
    }
}
