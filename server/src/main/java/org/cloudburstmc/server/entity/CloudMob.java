package org.cloudburstmc.server.entity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.Mob;
import org.cloudburstmc.api.event.entity.EntityTargetLivingEntityEvent;
import org.cloudburstmc.api.event.entity.EntityTargetReason;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.entity.data.CloudMobData;

/**
 * Base for non-human living creatures with a transient behavior target.
 */
public abstract class CloudMob extends CloudEquippedLivingEntity implements Mob {

    private @Nullable CloudLivingEntity target;
    private boolean changingTarget;

    public CloudMob(EntityType<?> type, Location location) {
        this(type, location, new CloudMobData());
    }

    protected CloudMob(EntityType<?> type, Location location, CloudMobData state) {
        super(type, location, state);
    }

    @Override
    protected CloudMobData data() {
        return (CloudMobData) super.data();
    }

    @Override
    public final @Nullable LivingEntity getTarget() {
        return this.isInvalidTarget(this.target) ? null : this.target;
    }

    @Override
    public final void setTarget(@Nullable LivingEntity target) {
        if (target != null && (!(target instanceof CloudLivingEntity living) || this.isInvalidTarget(living))) {
            throw new IllegalArgumentException("Target must be an eligible living entity in the same level");
        }

        this.changeTarget(target, EntityTargetReason.CUSTOM);
    }

    public void changeTarget(@Nullable LivingEntity target, EntityTargetReason reason) {
        if (this.changingTarget || this.target == target) {
            return;
        }

        CloudLivingEntity previous = this.target;
        EntityTargetLivingEntityEvent event = new EntityTargetLivingEntityEvent(this, target, reason);

        this.changingTarget = true;
        try {
            this.getServer().getEventManager().fire(event);
        } finally {
            this.changingTarget = false;
        }

        if (event.cancellation().isCancelled() || this.target != previous || this.isClosed()) {
            return;
        }

        LivingEntity chosen = event.getTarget();
        this.target = chosen instanceof CloudLivingEntity living && !this.isInvalidTarget(living) ? living : null;
    }

    @Override
    public boolean entityBaseTick(int tickDiff) {
        boolean updated = super.entityBaseTick(tickDiff);
        this.clearInvalidTarget();
        return updated;
    }

    private void clearInvalidTarget() {
        CloudLivingEntity current = this.target;
        if (current != null && this.isInvalidTarget(current)) {
            EntityTargetReason reason = !current.isAlive() ? EntityTargetReason.TARGET_DIED : current.getLevel() != this.getLevel() ? EntityTargetReason.TARGET_OTHER_LEVEL : EntityTargetReason.TARGET_INVALID;
            this.changeTarget(null, reason);
        }
    }

    private boolean isInvalidTarget(@Nullable CloudLivingEntity target) {
        return target == null || target == this || this.isClosed() || !this.isAlive()
                || target.isClosed() || !target.isAlive() || target.getLevel() != this.getLevel()
                || (target instanceof Player player && (player.isCreative() || player.isSpectator()));
    }
}
