package org.cloudburstmc.server.entity.passive;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.passive.Cow;
import org.cloudburstmc.api.entity.passive.CowVariant;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.entity.data.CloudCowData;

import java.util.Locale;
import java.util.Objects;

public class EntityCow extends EntityAbstractCow implements Cow {

    public EntityCow(EntityType<Cow> type, Location location) {
        super(type, location, new CloudCowData());
    }

    @Override
    protected CloudCowData data() {
        return (CloudCowData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setVariant(switch (FarmAnimalSpawnRules.climateAt(this.level, this.chunk, this.position)) {
            case TEMPERATE -> CowVariant.TEMPERATE;
            case WARM -> CowVariant.WARM;
            case COLD -> CowVariant.COLD;
        });
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        this.setVariant(tag.containsKey(CloudCowData.VARIANT_KEY) ? this.getVariant() : CowVariant.TEMPERATE);
    }

    @Override
    public CowVariant getVariant() {
        return Objects.requireNonNullElse(this.data().getVariant(), CowVariant.TEMPERATE);
    }

    @Override
    public void setVariant(CowVariant variant) {
        Objects.requireNonNull(variant, "variant");
        this.setEnumProperty("minecraft:climate_variant", variant.name().toLowerCase(Locale.ROOT));
        this.data().setVariant(variant == CowVariant.TEMPERATE ? null : variant);
        if (this.isValid()) {
            this.markChunkDirty();
        }
    }

    @Override
    protected String getDefaultName() {
        return "Cow";
    }
}
