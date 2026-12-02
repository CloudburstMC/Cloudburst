package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AreaEffectCloudScheduleTest {

    @Test
    void forcedRenewalsKeepOneQueuedDeadlinePerRecipient() throws ReflectiveOperationException {
        EntityAreaEffectCloud.ExposureSchedule schedule = new EntityAreaEffectCloud.ExposureSchedule();
        schedule.record(41, 200_000);
        for (int age = 0; age < 10_000; age++) {
            schedule.record(42, 100_000 + age);
        }

        Field releases = EntityAreaEffectCloud.ExposureSchedule.class.getDeclaredField("releases");
        releases.setAccessible(true);
        assertEquals(2, ((Collection<?>) releases.get(schedule)).size());
        assertTrue(schedule.scanAt(109_998));
        assertTrue(schedule.isCoolingDown(42));
        assertTrue(schedule.scanAt(110_003));
        assertFalse(schedule.isCoolingDown(42));
        assertTrue(schedule.isCoolingDown(41));
        assertEquals(1, ((Collection<?>) releases.get(schedule)).size());
    }

    @Test
    void replacingRecipientDeadlineDoesNotReleaseItAtTheOldDeadline() {
        EntityAreaEffectCloud.ExposureSchedule schedule = new EntityAreaEffectCloud.ExposureSchedule();
        schedule.record(42, 20);
        schedule.record(42, 40);
        assertTrue(schedule.scanAt(20));
        assertTrue(schedule.isCoolingDown(42));
        assertTrue(schedule.scanAt(40));
        assertFalse(schedule.isCoolingDown(42));
    }

    @Test
    void scansEveryFiveTicksAndExpiresRecipientsAtTheirExactBoundary() {
        EntityAreaEffectCloud.ExposureSchedule schedule = new EntityAreaEffectCloud.ExposureSchedule();
        schedule.restart(10);
        assertEquals(0, schedule.advanceTo(10));
        assertTrue(schedule.scanAt(10));
        schedule.record(42, 30);
        assertTrue(schedule.isCoolingDown(42));
        assertFalse(schedule.scanAt(14));
        assertTrue(schedule.scanAt(15));
        assertTrue(schedule.isCoolingDown(42));
        assertTrue(schedule.scanAt(29));
        assertTrue(schedule.isCoolingDown(42));
        assertFalse(schedule.scanAt(30));
        assertTrue(schedule.scanAt(34));
        assertFalse(schedule.isCoolingDown(42));
    }

    @Test
    void reloadRestartsClockAndDropsTransientRecipientHistory() {
        EntityAreaEffectCloud.ExposureSchedule schedule = new EntityAreaEffectCloud.ExposureSchedule();
        schedule.record(42, 100);
        schedule.restart(45);
        assertFalse(schedule.isCoolingDown(42));
        assertEquals(0, schedule.advanceTo(45));
        assertEquals(5, schedule.advanceTo(50));
        assertTrue(schedule.scanAt(50));
    }

    @Test
    void lingeringPresetPersistsItsGeometryAndQuarterStrengthEffects() throws ReflectiveOperationException {
        EntityAreaEffectCloud cloud = (EntityAreaEffectCloud) PersistenceFixtures.entity(EntityTypes.AREA_EFFECT_CLOUD);
        cloud.setPotionType(PotionTypes.POISON);
        cloud.addCustomEffect(new PotionEffect(EffectTypes.SPEED, 100, 0), false);
        EntityAreaEffectCloud.lingeringPotionSettings(cloud);
        assertEquals(3, cloud.getRadius());
        assertEquals(600, cloud.getDuration());
        assertEquals(-0.005F, cloud.getRadiusPerTick());
        assertEquals(-0.5F, cloud.getRadiusOnUse());
        assertEquals(10, cloud.getWaitTime());
        assertEquals(20, cloud.getReapplicationDelay());

        NbtMapBuilder saved = NbtMap.builder();
        cloud.saveAdditionalData(saved);
        EntityAreaEffectCloud restored = (EntityAreaEffectCloud) PersistenceFixtures.entity(EntityTypes.AREA_EFFECT_CLOUD);
        restored.loadAdditionalData(saved.build());
        assertEquals(PotionTypes.POISON, restored.getPotionType());
        Method effects = EntityAreaEffectCloud.class.getDeclaredMethod("getApplicationEffects");
        effects.setAccessible(true);
        @SuppressWarnings("unchecked") List<PotionEffect> application = (List<PotionEffect>) effects.invoke(restored);
        PotionEffect speed = application.stream()
                .filter(effect -> effect.getType() == EffectTypes.SPEED)
                .findFirst()
                .orElseThrow();
        assertEquals(25, speed.getDuration());
    }

    @Test
    void colorComponentsPreserveArgbAndRejectInvalidChannels() {
        EntityAreaEffectCloud cloud = (EntityAreaEffectCloud) PersistenceFixtures.entity(EntityTypes.AREA_EFFECT_CLOUD);
        cloud.setPotionColor(0x12, 0x34, 0x56, 0x78);
        assertEquals(0x12345678, cloud.getPotionColor());
        assertThrows(IllegalArgumentException.class, () -> cloud.setPotionColor(-1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> cloud.setPotionColor(0, 256, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> cloud.setPotionColor(0, 0, 256, 0));
        assertThrows(IllegalArgumentException.class, () -> cloud.setPotionColor(0, 0, 0, 256));
    }
}
