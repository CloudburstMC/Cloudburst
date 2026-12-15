package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.BlockHitResult;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IceBallTest {

    @Test
    void freshIceBallsRemainHiddenForOneTickAndRevealOnTheSecond() {
        CloudLevel level = HeadlessServer.level();
        level.getChunk(0, 0);
        EntityIceBall ball = (EntityIceBall) CloudEntityRegistry.get().create(EntityTypes.ICE_BALL,
                Location.from(Vector3f.from(0.5f, 120, 0.5f), level));
        try {
            assertTrue(ball.getData().getFlag(EntityFlag.INVISIBLE));
            assertTrue(ball.getData().getFlag(EntityFlag.HAS_GRAVITY));

            ball.tickEntity(level.getServer().getTick() + 1, 1);

            assertTrue(ball.getData().getFlag(EntityFlag.INVISIBLE));
            assertFalse(ball.getData().getFlag(EntityFlag.MOVING));

            ball.tickEntity(level.getServer().getTick() + 2, 1);

            assertFalse(ball.getData().getFlag(EntityFlag.INVISIBLE));
            assertTrue(ball.getData().getFlag(EntityFlag.MOVING));
            assertFalse(ball.isClosed());
        } finally {
            ball.close();
        }
    }

    @Test
    void impactDamageScalesWithSpeedAndRoundsUp() {
        DamageBall ball = ball();
        ball.setDamage(1.3f);
        ball.setVelocity(1.5f);

        assertEquals(2, ball.getResultDamage());
    }

    @Test
    void stationaryIceBallsDealNoImpactDamage() {
        DamageBall ball = ball();
        ball.setDamage(1.3f);
        ball.setVelocity(0);

        assertEquals(0, ball.getResultDamage());
    }

    @Test
    void inheritedThrowerSpeedIncreasesImpactDamage() {
        DamageBall ball = ball();
        ball.setDamage(1.3f);

        ball.setVelocity(1.5f + 4.317f / 20);
        assertEquals(3, ball.getResultDamage());

        ball.setVelocity(1.5f + 22f / 20);
        assertEquals(4, ball.getResultDamage());

        ball.setVelocity(1.5f + 33.5f / 20);
        assertEquals(5, ball.getResultDamage());
    }

    @Test
    void removedIceBallsIgnoreLateImpacts() {
        EntityIceBall ball = new EntityIceBall(EntityTypes.ICE_BALL,
                Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class))) {
            @Override
            public CloudLevel getLevel() {
                return fail("Removed projectile accessed the world");
            }
        };
        ball.close();

        ball.onCollideWithEntity(InterfaceProxy.create(Entity.class));
        ball.onBlockCollision(hit());

        assertTrue(ball.isClosed());
    }

    @Test
    void rejectsReentrantImpactsAndClosesWhenEffectDeliveryFails() {
        IllegalStateException boundary = new IllegalStateException("effect boundary");
        EntityIceBall ball = new EntityIceBall(EntityTypes.ICE_BALL,
                Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class))) {
            @Override
            public CloudLevel getLevel() {
                assertFalse(this.isClosed());
                this.onBlockCollision(hit());
                throw boundary;
            }
        };

        assertSame(boundary, assertThrows(IllegalStateException.class, () -> ball.onBlockCollision(hit())));
        assertTrue(ball.isClosed());
    }

    private static DamageBall ball() {
        return new DamageBall();
    }

    private static BlockHitResult hit() {
        return new BlockHitResult(Vector3f.ZERO, InterfaceProxy.create(Block.class), Direction.UP, false);
    }

    private static final class DamageBall extends EntityIceBall {

        private DamageBall() {
            super(EntityTypes.ICE_BALL, Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class)));
        }

        private void setVelocity(float speed) {
            this.motion = Vector3f.from(0, 0, speed);
        }
    }
}
