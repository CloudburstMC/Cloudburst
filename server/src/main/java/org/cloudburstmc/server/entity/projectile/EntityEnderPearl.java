package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.entity.projectile.EnderPearl;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.level.Difficulty;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.hostile.EntityEndermite;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.concurrent.ThreadLocalRandom;

public class EntityEnderPearl extends EntityThrowableItemProjectile implements EnderPearl {

    public EntityEnderPearl(EntityType<EnderPearl> type, Location location) {
        super(type, location);
    }

    @Override
    public float getGravity() {
        return 0.025f;
    }

    @Override
    public float getDrag() {
        return 0;
    }

    @Override
    protected float getWaterInertia() {
        return 1;
    }

    @Override
    protected void onImpact() {
        this.level.addLevelEvent(this.getPosition(), LevelEvent.PARTICLE_TELEPORT, 0);

        Entity owner = this.getOwner();
        if (owner == null || !owner.isAlive() || owner instanceof CloudPlayer player && player.isSleeping()) {
            return;
        }

        Vector3f ownerPosition = owner.getPosition();
        Location destination = Location.from(this.getPreviousFlightPosition(), owner.getYaw(), owner.getPitch(), this.level);
        if (this.isOnPortalCooldown() && owner instanceof CloudEntity cloudOwner) {
            cloudOwner.resetPortalCooldown();
        }

        if (owner.teleport(destination, TeleportCause.ENDER_PEARL)) {
            owner.resetFallDistance();
            owner.setMotion(Vector3f.ZERO);
            this.level.addLevelEvent(ownerPosition.add(0, owner.getEyeHeight(), 0), LevelEvent.SOUND_TELEPORT_ENDERPEARL, 0);
            this.level.addLevelEvent(owner.getPosition().add(0, owner.getEyeHeight(), 0), LevelEvent.SOUND_TELEPORT_ENDERPEARL, 0);
            if (owner instanceof CloudPlayer) {
                spawnEndermite(ownerPosition);
                DamageSource source = DamageSource.builder(DamageTypes.ENDER_PEARL).directEntity(this).causingEntity(owner).build();
                CloudEntity.applyDamage(owner, 5f, source);
            }
        }
    }

    private void spawnEndermite(Vector3f position) {
        if (ThreadLocalRandom.current().nextFloat() >= 0.05f || !this.level.getGameRules().get(GameRules.DO_MOB_SPAWNING) || this.level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }

        EntityEndermite endermite = (EntityEndermite) CloudEntityRegistry.get().create(EntityTypes.ENDERMITE, Location.from(position, this.level));
        endermite.spawn(new CreatureSpawnEvent(endermite, CreatureSpawnReason.ENDER_PEARL));
    }
}
