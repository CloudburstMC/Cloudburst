package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ThrownItemLifecycleTest {

    @Test
    void throwableItemsRemainHiddenForOneTickAndRevealOnTheSecond() {
        CloudLevel level = HeadlessServer.level();
        level.getChunk(0, 0);
        List<EntityType<?>> types = List.of(
                EntityTypes.EGG, EntityTypes.SNOWBALL, EntityTypes.ENDER_PEARL, EntityTypes.ICE_BALL,
                EntityTypes.THROWN_EXPERIENCE_BOTTLE, EntityTypes.SPLASH_POTION, EntityTypes.LINGERING_POTION);

        for (EntityType<?> type : types) {
            EntityThrowableItemProjectile projectile = (EntityThrowableItemProjectile) CloudEntityRegistry.get().create(type,
                    Location.from(Vector3f.from(2.5f, 120, 2.5f), level));
            try {
                assertTrue(projectile.getData().getFlag(EntityFlag.INVISIBLE), type.toString());

                projectile.tickEntity(level.getServer().getTick() + 1, 1);

                assertTrue(projectile.getData().getFlag(EntityFlag.INVISIBLE), type.toString());
                assertFalse(projectile.getData().getFlag(EntityFlag.MOVING), type.toString());

                projectile.tickEntity(level.getServer().getTick() + 2, 1);

                assertFalse(projectile.getData().getFlag(EntityFlag.INVISIBLE), type.toString());
                assertTrue(projectile.getData().getFlag(EntityFlag.MOVING), type.toString());
                assertFalse(projectile.isClosed(), type.toString());
            } finally {
                projectile.close();
            }
        }
    }

    @Test
    void pearlsUseTheirCapturedGravityWithoutAirOrWaterDrag() {
        CloudLevel level = HeadlessServer.level();
        level.getChunk(0, 0);
        EntityEnderPearl pearl = (EntityEnderPearl) CloudEntityRegistry.get().create(EntityTypes.ENDER_PEARL,
                Location.from(Vector3f.from(2.5f, 120, 2.5f), level));
        try {
            assertEquals(0.025f, pearl.getGravity());
            assertEquals(0f, pearl.getDrag());
            assertEquals(1f, pearl.getWaterInertia());
        } finally {
            pearl.close();
        }
    }
}
