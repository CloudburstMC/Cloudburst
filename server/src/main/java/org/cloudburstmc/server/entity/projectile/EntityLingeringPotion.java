package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.projectile.LingeringPotion;
import org.cloudburstmc.api.event.entity.LingeringPotionSplashEvent;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.server.entity.misc.EntityAreaEffectCloud;

public class EntityLingeringPotion extends EntityAbstractThrownPotion implements LingeringPotion {

    public EntityLingeringPotion(EntityType<LingeringPotion> type, Location location) {
        super(type, location);
    }

    @Override
    protected void applyPotionImpact(Entity collidedWith) {
        EntityAreaEffectCloud entity = EntityAreaEffectCloud.lingeringPotionCloud(
                this.getLocation(), this.getPotionType(), this.getOwner());

        LingeringPotionSplashEvent event = new LingeringPotionSplashEvent(this, entity);
        this.server.getEventManager().fire(event);
        if (!event.cancellation().isCancelled()) {
            entity.spawn();
        }
    }
}
