package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.misc.ArmorStand;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.entity.CloudLivingEntity;
import org.cloudburstmc.server.level.collision.CollisionEngine;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.HAS_COLLISION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AreaEffectCloudCollisionTest {

    @Test
    void nonphysicalCloudDoesNotAskTheWorldForPhysicalContacts() {
        EntityAreaEffectCloud cloud = new EntityAreaEffectCloud(EntityTypes.AREA_EFFECT_CLOUD, location());
        assertFalse(cloud.canCollide());
        assertFalse(cloud.getData().getFlag(HAS_COLLISION));
        CollisionEngine collision = new CollisionEngine(null);
        BoundingBox bounds = new BoundingBox(-3, 0, -3, 3, 0.5F, 3);
        assertEquals(List.of(), collision.getEntityCollisions(cloud, bounds));
        assertFalse(collision.hasEntityCollision(cloud, bounds));
        assertEquals(6, cloud.getWidth());
        assertEquals(0.5F, cloud.getHeight());
    }

    @Test
    void nonphysicalCloudStillSelectsLivingRecipientsWithoutPhysicalContact() throws ReflectiveOperationException {
        EntityAreaEffectCloud cloud = new EntityAreaEffectCloud(EntityTypes.AREA_EFFECT_CLOUD, location());
        Target valid = new Target(Vector3f.ZERO, true);
        Target onBoundary = new Target(Vector3f.from(3, 0, 0), true);
        Target outside = new Target(Vector3f.from(3.01, 0, 0), true);
        Target dead = new Target(Vector3f.ZERO, false);
        Target cooling = new Target(Vector3f.ZERO, true);
        Field exposure = EntityAreaEffectCloud.class.getDeclaredField("exposure");
        exposure.setAccessible(true);
        ((EntityAreaEffectCloud.ExposureSchedule) exposure.get(cloud)).record(cooling.getUniqueId(), 20);
        Player spectator = InterfaceProxy.create(Player.class, Map.of("isAlive", true, "isSpectator", true));
        ArmorStand armorStand = InterfaceProxy.create(ArmorStand.class, Map.of("isAlive", true));
        Entity other = InterfaceProxy.create(Entity.class);

        List<Entity> candidates = List.of(valid, onBoundary, outside, dead, cooling, spectator, armorStand, other);
        List<LivingEntity> selected = cloud.selectRecipients(candidates);
        assertEquals(List.of(valid, onBoundary), selected);
    }

    @Test
    void persistenceKeepsCloudShapeButCannotRestorePhysicalCollision() {
        EntityAreaEffectCloud cloud = (EntityAreaEffectCloud) PersistenceFixtures.entity(EntityTypes.AREA_EFFECT_CLOUD);
        cloud.setRadius(4.5F);
        cloud.getData().setFlag(HAS_COLLISION, true);
        NbtMapBuilder tag = NbtMap.builder();
        cloud.saveAdditionalData(tag);
        cloud.loadAdditionalData(tag.build());
        assertEquals(9, cloud.getWidth());
        assertEquals(9, cloud.getLength());
        assertFalse(cloud.canCollide());
        assertFalse(cloud.getData().getFlag(HAS_COLLISION));
        EntityAreaEffectCloud restored = (EntityAreaEffectCloud) PersistenceFixtures.entity(EntityTypes.AREA_EFFECT_CLOUD);
        restored.loadAdditionalData(tag.build());
        assertEquals(4.5F, restored.getRadius());
        assertFalse(restored.canCollide());
        assertFalse(restored.getData().getFlag(HAS_COLLISION));
    }

    private static Location location() {
        return Location.from(Vector3f.ZERO, InterfaceProxy.create(Level.class));
    }

    private static class Target extends CloudLivingEntity {

        Target(Vector3f position, boolean alive) {
            super(EntityTypes.SPIDER, location());
            this.position = position;
            this.health = alive ? 20 : 0;
        }
    }
}
