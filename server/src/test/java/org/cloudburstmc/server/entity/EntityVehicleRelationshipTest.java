package org.cloudburstmc.server.entity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityLinkData;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntityVehicleRelationshipTest {

    private static final Location LOCATION = Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class));

    @Test
    void comparesTheEntireVehicleChain() {
        CloudEntity vehicle = entity();
        CloudEntity passenger = entity();
        CloudEntity nestedPassenger = entity();
        CloudEntity otherPassenger = entity();
        assertTrue(passenger.mount(vehicle));
        assertTrue(nestedPassenger.mount(passenger));
        assertTrue(otherPassenger.mount(vehicle));

        assertTrue(vehicle.sharesRootVehicle(passenger));
        assertTrue(passenger.sharesRootVehicle(vehicle));
        assertTrue(nestedPassenger.sharesRootVehicle(otherPassenger));
        assertFalse(vehicle.sharesRootVehicle(entity()));
        assertTrue(vehicle.sharesRootVehicle(vehicle));
    }

    @Test
    void rejectsSelfMountingAndMountingADescendant() {
        CloudEntity vehicle = entity();
        CloudEntity passenger = entity();
        assertTrue(passenger.mount(vehicle));

        assertFalse(vehicle.mount(vehicle));
        assertFalse(vehicle.mount(passenger));
        assertNull(vehicle.getVehicle());
        assertSame(vehicle, passenger.getVehicle());
    }

    @Test
    void passengerSnapshotsCannotChangeVehicleOwnership() {
        CloudEntity vehicle = entity();
        CloudEntity passenger = entity();
        assertTrue(passenger.mount(vehicle));
        List<Entity> snapshot = vehicle.getPassengers();

        assertSame(passenger, vehicle.getControllingPassenger());
        assertTrue(vehicle.isControlling(passenger));
        assertThrows(UnsupportedOperationException.class, snapshot::clear);

        assertTrue(passenger.dismount(vehicle));

        assertEquals(List.of(passenger), snapshot);
        assertTrue(vehicle.getPassengers().isEmpty());
        assertNull(vehicle.getControllingPassenger());
        assertFalse(vehicle.isControlling(passenger));
    }

    @Test
    void skipsPassengersDetachedDuringAnotherPassengersUpdate() {
        CloudEntity first = entity();
        CloudEntity second = entity();
        ArrayList<Entity> moved = new ArrayList<>();

        CloudEntity vehicle = new TestEntity() {
            @Override
            protected void updatePassengerPosition(Entity passenger) {
                moved.add(passenger);
                second.dismount(this);
            }
        };

        assertTrue(first.mount(vehicle));
        assertTrue(second.mount(vehicle));
        moved.clear();
        vehicle.updatePassengers();

        assertEquals(java.util.List.of(first), moved);
        assertNull(second.getVehicle());
    }

    @Test
    void ejectionBlocksImmediateGameplayBoardingButNotExplicitMountRequests() {
        CloudEntity vehicle = entity();
        CloudEntity passenger = entity();
        assertTrue(passenger.mount(vehicle));

        vehicle.ejectPassengers();
        assertNull(passenger.getVehicle());
        assertTrue(vehicle.getPassengers().isEmpty());
        assertFalse(passenger.tryMount(vehicle));
        assertTrue(passenger.mount(vehicle));
    }

    @Test
    void resolvesTheDismountPositionAfterDetachingThePassenger() {
        Vector3f exit = Vector3f.from(1, 2, 3);
        TestEntity passenger = new TestEntity();
        TestEntity vehicle = new TestEntity() {
            @Override
            protected Vector3f getDismountPosition(Entity rider, @Nullable Vector3f preferredPosition) {
                assertNull(rider.getVehicle());
                assertTrue(this.getPassengers().isEmpty());
                return exit;
            }
        };

        assertTrue(passenger.mount(vehicle));

        assertTrue(passenger.dismount(vehicle));

        assertEquals(exit, passenger.dismountPosition);
        assertEquals(1, passenger.dismountMoves);
    }

    @Test
    void changingSeatsReplacesTheLinkWithoutLeavingTheVehicle() {
        TestEntity passenger = new TestEntity();
        CloudEntity first = entity();
        CloudEntity second = entity();
        assertTrue(passenger.mount(first));

        assertTrue(passenger.mount(second));

        assertSame(second, passenger.getVehicle());
        assertTrue(first.getPassengers().isEmpty());
        assertEquals(List.of(passenger), second.getPassengers());
        assertEquals(0, passenger.dismountMoves);
        assertEquals(List.of(EntityLinkData.Type.RIDER, EntityLinkData.Type.RIDER), passenger.links);

        assertTrue(passenger.dismount(second));
        assertEquals(1, passenger.dismountMoves);
        assertEquals(List.of(EntityLinkData.Type.RIDER, EntityLinkData.Type.RIDER, EntityLinkData.Type.REMOVE),
                passenger.links);
    }

    @Test
    void anInvalidatedDestinationCompletesTheLeaveInsteadOfKeepingAStaleSeat() {
        TestEntity passenger = new TestEntity();
        TestEntity destination = new TestEntity();
        TestEntity first = new TestEntity() {
            @Override
            protected void onDismount(Entity rider, boolean wasControlling) {
                destination.acceptingPassengers = false;
            }
        };

        assertTrue(passenger.mount(first));

        assertFalse(passenger.mount(destination));

        assertNull(passenger.getVehicle());
        assertTrue(first.getPassengers().isEmpty());
        assertTrue(destination.getPassengers().isEmpty());
        assertEquals(1, passenger.dismountMoves);
        assertEquals(List.of(EntityLinkData.Type.RIDER, EntityLinkData.Type.REMOVE), passenger.links);
    }

    private static CloudEntity entity() {
        return new TestEntity();
    }

    private static class TestEntity extends CloudEntity {

        private final List<EntityLinkData.Type> links = new ArrayList<>();

        private boolean acceptingPassengers = true;
        private int dismountMoves;
        private Vector3f dismountPosition;

        private TestEntity() {
            super(EntityTypes.PIG, LOCATION);
        }

        @Override
        protected void onMount(Entity passenger) {
        }

        @Override
        protected boolean canAddPassenger(Entity passenger) {
            return this.acceptingPassengers && super.canAddPassenger(passenger);
        }

        @Override
        protected int getBoardingCooldownAfterDismount() {
            return 60;
        }

        @Override
        protected Vector3f getDismountPosition(Entity passenger, @Nullable Vector3f preferredPosition) {
            return Vector3f.ZERO;
        }

        @Override
        public void dismountTo(Vector3f position) {
            this.dismountPosition = position;
            this.dismountMoves++;
        }

        @Override
        protected void broadcastLinkPacket(Entity target, EntityLinkData.Type type, boolean riderInitiated) {
            this.links.add(type);
        }

        @Override
        public void flushEntityData() {
        }
    }
}
