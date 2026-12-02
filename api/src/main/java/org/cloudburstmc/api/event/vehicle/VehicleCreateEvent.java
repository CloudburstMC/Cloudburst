package org.cloudburstmc.api.event.vehicle;

import org.cloudburstmc.api.entity.vehicle.Vehicle;

/**
 * Called when a vehicle is spawned. Cancellation removes the new vehicle.
 */
public class VehicleCreateEvent extends CancellableVehicleEvent {

    /**
     * @param vehicle the newly spawned vehicle
     */
    public VehicleCreateEvent(Vehicle vehicle) {
        super(vehicle);
    }
}
