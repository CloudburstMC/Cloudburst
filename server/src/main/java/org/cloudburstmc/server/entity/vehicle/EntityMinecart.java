package org.cloudburstmc.server.entity.vehicle;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.vehicle.Minecart;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.util.data.MinecartType;

public class EntityMinecart extends EntityAbstractMinecart {

    public EntityMinecart(EntityType<Minecart> type, Location location) {
        super(type, location);
    }

    @Override
    public MinecartType getMinecartType() {
        return MinecartType.valueOf(0);
    }

    @Override
    public boolean isRideable() {
        return true;
    }

    @Override
    protected void activate(int x, int y, int z, boolean powered) {
        if (!powered) {
            return;
        }

        this.ejectPassengers();
        if (this.getHurtTime() == 0) {
            this.performHurtAnimation();
            this.setDamage(50);
        }
    }
}
