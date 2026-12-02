package org.cloudburstmc.server.testutil;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.projectile.Arrow;
import org.cloudburstmc.api.entity.projectile.LingeringPotion;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.server.entity.CloudMob;
import org.cloudburstmc.server.entity.projectile.EntityArrow;
import org.cloudburstmc.server.entity.projectile.EntityLingeringPotion;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.registry.component.CloudComponentMap;

@UtilityClass
public class TestEntities {

    public static final EntityType<TestCreatureEntity> LEGACY_CREATURE_TYPE =
            EntityType.from("test:legacy_creature", TestCreatureEntity.class);

    public static final EntityType<CountingMob> COUNTING_MOB_TYPE =
            EntityType.from("test:counting_mob", CountingMob.class);

    public static final EntityType<LingeringPotion> LINGERING_TYPE =
            EntityType.from("test:lingering", LingeringPotion.class);

    public static final EntityType<Arrow> CONFIGURED_ARROW_TYPE =
            EntityType.from("test:configured_arrow", Arrow.class);


    public static void registerAll(CloudEntityRegistry registry) {
        registry.register(LEGACY_CREATURE_TYPE, TestCreatureEntity::new, 1000, false);
        registry.register(COUNTING_MOB_TYPE, CountingMob::new, 1001, false);
        registry.register(LINGERING_TYPE, EntityLingeringPotion::new, 1000, false);
        registry.register(CONFIGURED_ARROW_TYPE, EntityArrow::new, 1000, false);
        ((CloudComponentMap) registry.getComponents(CONFIGURED_ARROW_TYPE))
                .set(EntityComponents.GET_PROJECTILE_BASE_DAMAGE, entity -> 6f);
    }

    public static class TestCreatureEntity extends CloudMob {

        public TestCreatureEntity(EntityType<?> type, Location location) {
            super(type, location);
        }
    }

    public static class CountingMob extends CloudMob {

        public int absorptionApplications;

        public CountingMob(EntityType<?> type, Location location) {
            super(type, location);
        }

        @Override
        public void setAbsorption(float absorption) {
            absorptionApplications++;
            super.setAbsorption(absorption);
        }
    }
}
