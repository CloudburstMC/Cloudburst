package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class AreaEffectCloudUseTest {

    @Test
    void wrappedNegativeAgeStaysInWaitingPhaseWithoutSubtractionOverflow() throws ReflectiveOperationException {
        RecordingCloud cloud = newCloud();
        cloud.setRadius(3);
        cloud.setWaitTime(10);
        cloud.setDuration(100);
        cloud.setRadiusPerTick(-0.1F);
        Method tick = EntityAreaEffectCloud.class.getDeclaredMethod("tickCloud", int.class);
        tick.setAccessible(true);

        assertEquals(true, tick.invoke(cloud, Integer.MIN_VALUE));
        assertNull(cloud.removalCause);
        assertEquals(3, cloud.getRadius());
        assertEquals(true, tick.invoke(cloud, Integer.MIN_VALUE + 5));
        assertNull(cloud.removalCause);
        assertEquals(3, cloud.getRadius());
    }

    @Test
    void waitsThenAccountsForElapsedCloudTicks() throws ReflectiveOperationException {
        RecordingCloud cloud = newCloud();
        cloud.setRadius(3);
        cloud.setWaitTime(10);
        cloud.setDuration(100);
        cloud.setRadiusPerTick(-0.1F);
        Method tick = EntityAreaEffectCloud.class.getDeclaredMethod("tickCloud", int.class);
        tick.setAccessible(true);

        tick.invoke(cloud, 9);
        assertEquals(3, cloud.getRadius());
        tick.invoke(cloud, 10);
        assertEquals(2.9F, cloud.getRadius(), 0.00001F);
        tick.invoke(cloud, 15);
        assertEquals(2.4F, cloud.getRadius(), 0.00001F);
        tick.invoke(cloud, 110);
        assertEquals(EntityRemoveCause.DESPAWN, cloud.removalCause);
        assertEquals(2.4F, cloud.getRadius(), 0.00001F);
    }

    @Test
    void exhaustedRadiusStopsBeforeChargingDuration() throws ReflectiveOperationException {
        RecordingCloud cloud = newCloud();
        cloud.setRadius(0.5F);
        cloud.setRadiusOnUse(-0.1F);
        cloud.setDuration(100);
        cloud.setDurationOnUse(-10);

        assertFalse(consume(cloud));
        assertEquals(EntityRemoveCause.DESPAWN, cloud.removalCause);
        assertEquals(100, cloud.getDuration());
    }

    @Test
    void exhaustedLifetimeStillChargesRadiusFirst() throws ReflectiveOperationException {
        RecordingCloud cloud = newCloud();
        cloud.setRadius(3);
        cloud.setRadiusOnUse(-0.5F);
        cloud.setDuration(10);
        cloud.setDurationOnUse(-10);

        assertFalse(consume(cloud));
        assertEquals(EntityRemoveCause.DESPAWN, cloud.removalCause);
        assertEquals(2.5F, cloud.getRadius());
    }

    @Test
    void eachRecipientConsumesRadiusAndFiniteDuration() throws ReflectiveOperationException {
        EntityAreaEffectCloud cloud = newCloud();
        cloud.setRadius(3);
        cloud.setRadiusOnUse(-0.5F);
        cloud.setDuration(100);
        cloud.setDurationOnUse(-10);

        assertTrue(consume(cloud));
        assertEquals(2.5F, cloud.getRadius());
        assertEquals(90, cloud.getDuration());
        assertTrue(consume(cloud));
        assertEquals(2, cloud.getRadius());
        assertEquals(80, cloud.getDuration());
    }

    @Test
    void infiniteLifetimeStillConsumesRadius() throws ReflectiveOperationException {
        EntityAreaEffectCloud cloud = newCloud();
        cloud.setRadius(3);
        cloud.setRadiusOnUse(-0.5F);
        cloud.setDuration(PotionEffect.INFINITE_DURATION);
        cloud.setDurationOnUse(-1000);

        assertTrue(consume(cloud));
        assertEquals(2.5F, cloud.getRadius());
        assertEquals(PotionEffect.INFINITE_DURATION, cloud.getDuration());
    }

    @Test
    void growingCloudClampsRadiusAndExtendsLifetime() throws ReflectiveOperationException {
        EntityAreaEffectCloud cloud = newCloud();
        cloud.setRadius(31);
        cloud.setRadiusOnUse(5);
        cloud.setDuration(100);
        cloud.setDurationOnUse(10);

        assertTrue(consume(cloud));
        assertEquals(32, cloud.getRadius());
        assertEquals(110, cloud.getDuration());
    }

    private static boolean consume(EntityAreaEffectCloud cloud) throws ReflectiveOperationException {
        Method method = EntityAreaEffectCloud.class.getDeclaredMethod("consumeCloudUse");
        method.setAccessible(true);
        return (boolean) method.invoke(cloud);
    }

    private static RecordingCloud newCloud() {
        return new RecordingCloud();
    }

    private static class RecordingCloud extends EntityAreaEffectCloud {

        private EntityRemoveCause removalCause;

        private RecordingCloud() {
            super(EntityTypes.AREA_EFFECT_CLOUD,
                    Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class)));
        }

        @Override
        public void remove(EntityRemoveCause cause) {
            this.removalCause = cause;
        }
    }
}
