package org.cloudburstmc.server.entity.passive;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.passive.Wolf;
import org.cloudburstmc.api.entity.passive.WolfSoundVariant;
import org.cloudburstmc.api.event.entity.EntitySpawnEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.entity.data.CloudWolfData;

import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;

public class EntityWolf extends EntityTameable implements Wolf {

    public EntityWolf(EntityType<Wolf> type, Location location) {
        super(type, location, new CloudWolfData());
    }

    @Override
    protected CloudWolfData data() {
        return (CloudWolfData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(8);
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        if (!tag.containsKey(CloudWolfData.SOUND_VARIANT_KEY)) {
            this.data().setSoundVariant(null);
        }
        this.syncSoundVariant(this.getSoundVariant());
    }

    @Override
    protected boolean spawn(EntitySpawnEvent event, BooleanSupplier prepareSpawn) {
        if (this.data().getSoundVariant() == null) {
            WolfSoundVariant[] variants = WolfSoundVariant.values();
            this.setSoundVariant(variants[ThreadLocalRandom.current().nextInt(variants.length)]);
        }

        return super.spawn(event, prepareSpawn);
    }

    @Override
    public WolfSoundVariant getSoundVariant() {
        WolfSoundVariant variant = this.data().getSoundVariant();
        return variant == null ? WolfSoundVariant.CLASSIC : variant;
    }

    @Override
    public void setSoundVariant(WolfSoundVariant variant) {
        Objects.requireNonNull(variant, "variant");
        this.syncSoundVariant(variant);
        this.data().setSoundVariant(variant);
        if (this.isValid()) {
            this.markChunkDirty();
        }
    }

    @Override
    public float getWidth() {
        return 0.6f;
    }

    @Override
    public float getHeight() {
        return 0.85f;
    }

    @Override
    protected String getDefaultName() {
        return "Wolf";
    }

    @Override
    public boolean isBreedingItem(ItemStack item) {
        return false;
    }

    private void syncSoundVariant(WolfSoundVariant variant) {
        String value = switch (variant) {
            case CLASSIC -> "default";
            case ANGRY -> "mad";
            default -> variant.name().toLowerCase(Locale.ROOT);
        };
        this.setEnumProperty("minecraft:sound_variant", value);
    }
}
