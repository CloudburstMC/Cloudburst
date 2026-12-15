package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.projectile.IceBall;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.particle.ParticleEmission;
import org.cloudburstmc.api.level.particle.ParticleTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;

public class EntityIceBall extends EntityThrowableItemProjectile implements IceBall {

    public EntityIceBall(EntityType<IceBall> type, Location location) {
        super(type, location);
    }

    @Override
    protected void onImpact() {
        this.getLevel().spawnParticle(new ParticleEmission(ParticleTypes.ICE_BALL_BREAK, 6, Vector3f.ZERO), this.getPosition());
    }

    @Override
    protected SoundEvent getImpactSound() {
        return SoundEvent.LAND;
    }
}
