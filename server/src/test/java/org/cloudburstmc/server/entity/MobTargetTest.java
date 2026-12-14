package org.cloudburstmc.server.entity;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MobTargetTest {

    private static final Location LOCATION = Location.from(Vector3f.ZERO, HeadlessServer.level());

    @Test
    void acceptsLivingTargetsAndCanClearThem() {
        TestMob mob = new TestMob();
        TestMob target = new TestMob();

        assertNull(mob.getTarget());
        mob.setTarget(target);
        assertSame(target, mob.getTarget());
        mob.setTarget(null);
        assertNull(mob.getTarget());
    }

    @Test
    void invalidAssignmentKeepsThePreviousTarget() {
        TestMob mob = new TestMob();
        TestMob target = new TestMob();
        mob.setTarget(target);

        assertThrows(IllegalArgumentException.class, () -> mob.setTarget(mob));
        assertThrows(IllegalArgumentException.class, () -> mob.setTarget(InterfaceProxy.create(LivingEntity.class)));
        assertSame(target, mob.getTarget());
    }

    @Test
    void deadTargetsAreForgottenRatherThanRestoredOnRevival() {
        TestMob mob = new TestMob();
        TestMob target = new TestMob();
        mob.setTarget(target);

        target.alive = false;
        assertNull(mob.getTarget());
        assertThrows(IllegalArgumentException.class, () -> mob.setTarget(target));
        mob.entityBaseTick(1);

        target.alive = true;
        assertNull(mob.getTarget());
    }

    private static class TestMob extends CloudMob {

        private boolean alive = true;

        private TestMob() {
            super(EntityTypes.ZOMBIE, LOCATION);
            this.initialize(LOCATION);
        }

        @Override
        public boolean isAlive() {
            return this.alive;
        }
    }
}
