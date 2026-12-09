package org.cloudburstmc.server.entity.hostile;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.hostile.Zombie;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.entity.EntityTransformEvent;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.entity.data.CloudZombieData;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.SHAKING;

public class EntityZombie extends EntityHostile implements Zombie {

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
        if (!this.isAlive() || this.isClosed() || !this.convertsWhenFreezing()) {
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
                EntityType<? extends Zombie> result = this.getType() == EntityTypes.DROWNED || this.getType() == EntityTypes.HUSK ? EntityTypes.ZOMBIE : EntityTypes.FROSTBITE;
                SoundType sound = result == EntityTypes.FROSTBITE ? SoundTypes.MOB_ZOMBIE_CONVERTED_TO_FROSTBITE
                        : this.getType() == EntityTypes.HUSK ? SoundTypes.MOB_HUSK_CONVERT_TO_ZOMBIE
                        : SoundTypes.MOB_DROWNED_CONVERTED_TO_ZOMBIE;
                if (this.convertTo(result, CreatureSpawnReason.FROZEN, sound)) {
                    return;
                }

                this.data().setFrostbiteConversionTime(-1);
                this.data().setFreezingTime(0);
                this.data.setFlag(SHAKING, false);
            }
        } else {
            int time = Math.min(140, this.data().getFreezingTime() + tickDiff);
            this.data().setFreezingTime(time);
            if (time == 140) {
                this.data().setFrostbiteConversionTime(300);
                this.data.setFlag(SHAKING, true);
            }
        }
    }

    protected boolean convertsWhenFreezing() {
        return true;
    }

    protected final boolean convertTo(EntityType<? extends Zombie> type, CreatureSpawnReason reason, SoundType sound) {
        EntityZombie replacement = (EntityZombie) CloudEntityRegistry.get().create(type, this.getLocation());
        NbtMapBuilder saved = NbtMap.builder();
        this.saveAdditionalData(saved);
        saved.putString("identifier", type.getId().toString());
        saved.remove("InWaterTime");
        saved.remove("DrownedConversionTime");
        saved.remove("FreezingTime");
        saved.remove("FrostbiteConversionTime");
        replacement.loadAdditionalData(saved.build());
        replacement.setHealth(Math.min(this.getHealth(), replacement.getMaxHealth()));

        EntityTransformEvent event = new EntityTransformEvent(this, replacement);
        this.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled() || !this.isAlive() || this.isClosed() || !replacement.spawn(new CreatureSpawnEvent(replacement, reason))) {
            replacement.remove(EntityRemoveCause.DISCARD);
            return false;
        }

        this.getLevel().playSound(this.getPosition(), sound);
        this.remove(EntityRemoveCause.TRANSFORMATION);
        return true;
    }
}
