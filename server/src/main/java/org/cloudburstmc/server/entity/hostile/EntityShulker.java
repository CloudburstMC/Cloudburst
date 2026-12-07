package org.cloudburstmc.server.entity.hostile;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.hostile.Shulker;
import org.cloudburstmc.api.level.Location;

public class EntityShulker extends EntityHostile implements Shulker {

    public EntityShulker(EntityType<Shulker> type, Location location) {
        super(type, location);
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(30);
    }

    @Override
    public float getWidth() {
        return 1f;
    }

    @Override
    public float getHeight() {
        return 1f;
    }

    @Override
    protected String getDefaultName() {
        return "Shulker";
    }

    @Override
    protected boolean emitsMovementEvents() {
        return false;
    }
}
