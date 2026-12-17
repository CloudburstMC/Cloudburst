package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.CloudLivingEntity;
import org.cloudburstmc.server.entity.vehicle.EntityMinecart;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ArmorStandCollisionTest {

    private static final Vector3f ORIGIN = Vector3f.from(8, 64, 8);

    private final List<CloudEntity> entities = new ArrayList<>();
    private CloudLevel level;

    @BeforeEach
    void setUp() {
        this.level = HeadlessServer.level();
        this.level.getChunk(0, 0);
    }

    @AfterEach
    void closeEntities() {
        this.entities.forEach(CloudEntity::close);
    }

    @Test
    void standsAreExcludedFromOrdinaryLivingEntityPushing() {
        EntityArmorStand stand = this.stand();
        CloudLivingEntity pig = this.pig();

        assertTrue(stand.isAlive());
        assertTrue(pig.isPushable());
        assertFalse(stand.isPushable());
    }

    @Test
    void aStandDoesNotPushAnOverlappingLivingEntity() {
        CloudLivingEntity pig = this.pig();
        Vector3f motion = Vector3f.from(0.1f, 0.2f, 0.3f);
        assertTrue(pig.setMotion(motion));

        this.stand().collidingWith(pig);

        assertEquals(motion, pig.getMotion());
    }

    @Test
    void preventingBodyPushingDoesNotRejectExternallyAppliedMotion() {
        EntityArmorStand stand = this.stand();
        Vector3f motion = Vector3f.from(0.1f, 0.2f, 0.3f);

        assertTrue(stand.setMotion(motion));
        assertEquals(motion, stand.getMotion());
        assertFalse(stand.hasNoPhysics());
    }

    @Test
    void collisionTickOnlyPushesCloseRideableMinecarts() {
        AtomicInteger closeCart = this.cart(0.2f, true);
        AtomicInteger distantCart = this.cart(0.5f, true);
        AtomicInteger nonRideableCart = this.cart(0.2f, false);
        CloudLivingEntity pig = this.pig();
        assertTrue(pig.spawn());
        TestStand stand = this.initialize(new TestStand(this.level), ORIGIN);

        stand.tickCollisions();

        assertEquals(1, closeCart.get());
        assertEquals(0, distantCart.get());
        assertEquals(0, nonRideableCart.get());
        assertEquals(Vector3f.ZERO, pig.getMotion());
        assertEquals(Vector3f.ZERO, stand.getMotion());
    }

    private AtomicInteger cart(float x, boolean rideable) {
        AtomicInteger collisions = new AtomicInteger();
        EntityMinecart cart = new EntityMinecart(EntityTypes.MINECART,
                Location.from(ORIGIN.add(x, 0, 0), this.level)) {
            @Override
            public boolean isRideable() {
                return rideable;
            }

            @Override
            public void onEntityCollision(Entity entity) {
                collisions.incrementAndGet();
            }
        };
        this.initialize(cart, ORIGIN.add(x, 0, 0));
        assertTrue(cart.spawn());
        return collisions;
    }

    private EntityArmorStand stand() {
        return this.initialize(new EntityArmorStand(EntityTypes.ARMOR_STAND, Location.from(ORIGIN, this.level)), ORIGIN);
    }

    private CloudLivingEntity pig() {
        Vector3f position = ORIGIN.add(0.2f, 0, 0);
        return this.initialize(new CloudLivingEntity(EntityTypes.PIG, Location.from(position, this.level)) {}, position);
    }

    private <T extends CloudEntity> T initialize(T entity, Vector3f position) {
        entity.initialize(Location.from(position, this.level));
        this.entities.add(entity);
        assertSame(this.level, entity.getLevel());
        assertEquals(position, entity.getPosition());
        return entity;
    }

    private static final class TestStand extends EntityArmorStand {
        private TestStand(CloudLevel level) {
            super(EntityTypes.ARMOR_STAND, Location.from(ORIGIN, level));
        }

        private void tickCollisions() {
            this.tickLivingCollisions();
        }
    }
}
