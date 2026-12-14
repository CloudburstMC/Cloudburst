package org.cloudburstmc.server.entity.passive;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.passive.Bee;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.server.entity.data.CloudBeeData;

import java.util.function.BooleanSupplier;

public class EntityBee extends EntityAgeableAnimal implements Bee {

    public EntityBee(EntityType<Bee> type, Location location) {
        super(type, location, new CloudBeeData(), true);
    }

    @Override
    protected CloudBeeData data() {
        return (CloudBeeData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(10);
        this.data.setFlag(EntityFlag.CAN_FLY, true);
        this.setNectar(this.hasNectar());
        this.setStung(this.hasStung());
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        this.setNectar(this.hasNectar());
        this.setStung(this.hasStung());
        this.setCannotEnterHiveTicks(this.getCannotEnterHiveTicks());
    }

    @Override
    public float getWidth() {
        return this.isBaby() ? 0.275f : 0.55f;
    }

    @Override
    public float getHeight() {
        return this.isBaby() ? 0.25f : 0.5f;
    }

    @Override
    public float getGravity() {
        return 0;
    }

    @Override
    protected String getDefaultName() {
        return "Bee";
    }

    @Override
    public boolean hasNectar() {
        return this.data().getProperties().isNectar();
    }

    @Override
    public void setNectar(boolean nectar) {
        this.data().getProperties().setNectar(nectar);
        this.setBooleanProperty("minecraft:has_nectar", nectar);
        this.markChunkDirty();
    }

    @Override
    public boolean hasStung() {
        return this.data().isStung();
    }

    @Override
    public void setStung(boolean stung) {
        this.data().setStung(stung);
        this.data.set(EntityDataTypes.MARK_VARIANT, stung ? 1 : 0);
        this.markChunkDirty();
    }

    @Override
    public @Nullable Vector3i getFlower() {
        return this.data().getFlower();
    }

    @Override
    public void setFlower(@Nullable Vector3i position) {
        this.data().setFlower(position);
        this.markChunkDirty();
    }

    @Override
    public @Nullable Vector3i getHive() {
        return this.data().getHive();
    }

    @Override
    public void setHive(@Nullable Vector3i position) {
        this.data().setHive(position);
        this.markChunkDirty();
    }

    public int getCannotEnterHiveTicks() {
        return this.data().getCannotEnterHiveTicks();
    }

    public void setCannotEnterHiveTicks(int ticks) {
        this.data().setCannotEnterHiveTicks(Math.max(0, ticks));
        this.markChunkDirty();
    }

    public boolean spawnFromHive(BooleanSupplier stillStored) {
        return this.spawn(new CreatureSpawnEvent(this, CreatureSpawnReason.BEEHIVE), stillStored);
    }

    @Override
    public boolean entityBaseTick(int elapsedTicks) {
        boolean changed = super.entityBaseTick(elapsedTicks);

        if (this.getCannotEnterHiveTicks() > 0) {
            this.setCannotEnterHiveTicks(Math.max(0, this.getCannotEnterHiveTicks() - elapsedTicks));
            changed = true;
        }

        return changed;
    }
}
