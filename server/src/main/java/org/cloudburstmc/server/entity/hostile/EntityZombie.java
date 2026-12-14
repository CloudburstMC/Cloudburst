package org.cloudburstmc.server.entity.hostile;

import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.component.ZombieConversionProperties;
import org.cloudburstmc.api.entity.hostile.Zombie;
import org.cloudburstmc.api.event.entity.*;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.server.entity.data.CloudZombieData;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.List;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.SHAKING;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.SILENT;

public class EntityZombie extends EntityHostile implements Zombie {

    private boolean converting;

    public EntityZombie(EntityType<? extends Zombie> entityType, Location location) {
        this(entityType, location, new CloudZombieData());
    }

    protected EntityZombie(EntityType<? extends Zombie> entityType, Location location, CloudZombieData state) {
        super(entityType, location, state);
    }

    @Override
    protected CloudZombieData data() {
        return (CloudZombieData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(20);
    }

    @Override
    public float getWidth() {
        return 0.6f;
    }

    @Override
    public float getHeight() {
        return 1.95f;
    }

    @Override
    protected String getDefaultName() {
        return "Zombie";
    }

    @Override
    protected void onPowderSnowExposure(boolean exposed, int tickDiff) {
        ZombieConversionProperties properties = CloudEntityRegistry.get().getComponent(this.getType(), EntityComponents.POWDER_SNOW_CONVERSION);
        if (!this.isAlive() || this.isClosed() || properties == null) {
            return;
        }

        if (!exposed || this.isWearingFreezeImmuneWearables()) {
            this.data().setFreezingTime(0);
            this.data().setFrostbiteConversionTime(-1);
            this.data.setFlag(SHAKING, false);
            return;
        }

        int conversion = this.data().getFrostbiteConversionTime();
        if (conversion >= 0) {
            this.data.setFlag(SHAKING, true);
            this.data().setFrostbiteConversionTime(Math.max(0, conversion - tickDiff));
            if (this.data().getFrostbiteConversionTime() == 0) {
                if (this.convertTo(properties.resultType(), EntityTransformReason.FROZEN, CreatureSpawnReason.FROZEN, properties.sound())) {
                    return;
                }

                this.data().setFrostbiteConversionTime(-1);
                this.data().setFreezingTime(0);
                this.data.setFlag(SHAKING, false);
            }
        } else {
            int time = (int) Math.min(properties.exposureTicks(), (long) this.data().getFreezingTime() + tickDiff);
            this.data().setFreezingTime(time);
            if (time == properties.exposureTicks()) {
                this.data().setFrostbiteConversionTime(properties.conversionTicks());
                this.data.setFlag(SHAKING, true);
            }
        }
    }

    protected final boolean convertTo(EntityType<? extends Zombie> type, EntityTransformReason transformReason, CreatureSpawnReason spawnReason, SoundType sound) {
        if (this.converting || !this.isAlive() || this.isClosed()) {
            return false;
        }

        this.converting = true;
        EntityZombie replacement = null;
        boolean completed = false;
        try {
            Location origin = this.getLocation();
            replacement = (EntityZombie) CloudEntityRegistry.get().create(type, origin);
            this.copyConversionStateTo(replacement);

            if (!this.isAlive() || this.isClosed() || this.getLevel() != origin.getLevel() || replacement.isClosed()) {
                return false;
            }

            EntityTransformEvent event = new EntityTransformEvent(this, List.of(replacement), transformReason);
            this.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled() || !this.isAlive() || this.isClosed() || this.getLevel() != origin.getLevel() || !replacement.spawn(new CreatureSpawnEvent(replacement, spawnReason))) {
                return false;
            }

            if (!this.isAlive() || this.isClosed() || this.getLevel() != origin.getLevel()) {
                return false;
            }

            if (!replacement.getData().getFlag(SILENT)) {
                replacement.getLevel().playSound(replacement.getPosition(), sound);
            }

            this.remove(EntityRemoveCause.TRANSFORMATION);
            completed = true;
            return true;
        } finally {
            if (!completed && replacement != null && !replacement.isClosed()) {
                replacement.remove(EntityRemoveCause.DISCARD);
            }
            this.converting = false;
        }
    }
}
