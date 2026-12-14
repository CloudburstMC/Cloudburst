package org.cloudburstmc.server.entity.passive;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.passive.Pig;
import org.cloudburstmc.api.entity.passive.PigVariant;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.entity.data.CloudPigData;

import java.util.Locale;
import java.util.Objects;

public class EntityPig extends EntityBreedableAnimal implements Pig {

    public EntityPig(EntityType<Pig> type, Location location) {
        super(type, location, new CloudPigData());
    }

    @Override
    protected CloudPigData data() {
        return (CloudPigData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(10);
        this.setVariant(switch (FarmAnimalSpawnRules.climateAt(this.level, this.chunk, this.position)) {
            case TEMPERATE -> PigVariant.TEMPERATE;
            case WARM -> PigVariant.WARM;
            case COLD -> PigVariant.COLD;
        });
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        this.setVariant(tag.containsKey(CloudPigData.VARIANT_KEY) ? this.getVariant() : PigVariant.TEMPERATE);
    }

    @Override
    public PigVariant getVariant() {
        return Objects.requireNonNullElse(this.data().getVariant(), PigVariant.TEMPERATE);
    }

    @Override
    public void setVariant(PigVariant variant) {
        Objects.requireNonNull(variant, "variant");
        this.setEnumProperty("minecraft:climate_variant", variant.name().toLowerCase(Locale.ROOT));
        this.data().setVariant(variant == PigVariant.TEMPERATE ? null : variant);
        if (this.isValid()) {
            this.markChunkDirty();
        }
    }

    @Override
    public float getWidth() {
        if (this.isBaby()) {
            return 0.45f;
        }
        return 0.9f;
    }

    @Override
    public float getHeight() {
        if (this.isBaby()) {
            return 0.45f;
        }
        return 0.9f;
    }

    @Override
    protected String getDefaultName() {
        return "Pig";
    }

    @Override
    public ItemStack[] getDrops() {
        return new ItemStack[]{ItemStack.builder().itemType(ItemTypes.PORKCHOP).build()};
    }

    @Override
    public boolean isBreedingItem(ItemStack item) {
        ItemType itemType = item.getType();
        return itemType == ItemTypes.CARROT || itemType == ItemTypes.POTATO || itemType == ItemTypes.BEETROOT;
    }
}
