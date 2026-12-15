package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.projectile.Snowball;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.particle.ParticleEmission;
import org.cloudburstmc.api.level.particle.ParticleTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.entity.CloudEntity;

public class EntitySnowball extends EntityThrowableItemProjectile implements Snowball {

    public EntitySnowball(EntityType<Snowball> type, Location location) {
        super(type, location);
    }

    @Override
    protected boolean damageEntity(Entity entity) {
        return CloudEntity.applyDamage(entity, entity.getType() == EntityTypes.BLAZE ? 3 : 0, this.createProjectileDamageSource());
    }

    @Override
    protected void onImpact() {
        this.getLevel().spawnParticle(new ParticleEmission(ParticleTypes.SNOWBALL_POOF, 6, Vector3f.ZERO), this.getPosition());
    }
}
