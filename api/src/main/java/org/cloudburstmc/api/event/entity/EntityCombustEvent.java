package org.cloudburstmc.api.event.entity;

import org.cloudburstmc.api.entity.Entity;

public class EntityCombustEvent extends CancellableEntityEvent {

    protected int duration;

    public EntityCombustEvent(Entity combustee, int duration) {
        this.entity = combustee;
        this.duration = duration;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }
}
