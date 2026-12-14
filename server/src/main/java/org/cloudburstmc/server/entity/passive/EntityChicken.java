package org.cloudburstmc.server.entity.passive;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.passive.Chicken;
import org.cloudburstmc.api.entity.passive.ChickenVariant;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.entity.data.CloudChickenData;

import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public class EntityChicken extends EntityBreedableAnimal implements Chicken {

    public EntityChicken(EntityType<Chicken> type, Location location) {
        super(type, location, new CloudChickenData());
    }

    @Override
    protected CloudChickenData data() {
        return (CloudChickenData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(4);
        this.setEnumProperty("minecraft:sound_variant", "default");
        this.setVariant(switch (FarmAnimalSpawnRules.climateAt(this.level, this.chunk, this.position)) {
            case TEMPERATE -> ChickenVariant.TEMPERATE;
            case WARM -> ChickenVariant.WARM;
            case COLD -> ChickenVariant.COLD;
        });
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        this.setVariant(tag.containsKey(CloudChickenData.VARIANT_KEY) ? this.getVariant() : ChickenVariant.TEMPERATE);
    }

    @Override
    public ChickenVariant getVariant() {
        return Objects.requireNonNullElse(this.data().getVariant(), ChickenVariant.TEMPERATE);
    }

    @Override
    public void setVariant(ChickenVariant variant) {
        Objects.requireNonNull(variant, "variant");
        this.setEnumProperty("minecraft:climate_variant", variant.name().toLowerCase(Locale.ROOT));
        this.data().setVariant(variant == ChickenVariant.TEMPERATE ? null : variant);
        if (this.isValid()) {
            this.markChunkDirty();
        }
    }

    @Override
    public float getWidth() {
        if (this.isBaby()) {
            return 0.2f;
        }
        return 0.4f;
    }

    @Override
    public float getHeight() {
        if (this.isBaby()) {
            return 0.35f;
        }
        return 0.7f;
    }

    @Override
    protected String getDefaultName() {
        return "Chicken";
    }

    @Override
    public ItemStack[] getDrops() {
        if (this.isBaby()) {
            return new ItemStack[0];
        }
        return new ItemStack[]{ItemStack.from(ItemTypes.CHICKEN), ItemStack.from(ItemTypes.FEATHER)};
    }

    @Override
    public boolean isBreedingItem(ItemStack item) {
        ItemType itemType = item.getType();

        return itemType == ItemTypes.WHEAT_SEEDS || itemType == ItemTypes.MELON_SEEDS
                || itemType == ItemTypes.PUMPKIN_SEEDS || itemType == ItemTypes.BEETROOT_SEEDS
                || itemType == ItemTypes.TORCHFLOWER_SEEDS || itemType == ItemTypes.PITCHER_POD;
    }

    @Override
    public boolean entityBaseTick(int elapsedTicks) {
        boolean updated = super.entityBaseTick(elapsedTicks);
        if (!this.isValid() || this.isBaby() || elapsedTicks <= 0) {
            return updated;
        }

        Integer remaining = this.data().getEggLayTime();
        if (remaining == null) {
            this.resetEggTimer();
        } else if (remaining > elapsedTicks) {
            this.data().setEggLayTime(remaining - elapsedTicks);
        } else {
            this.resetEggTimer();
            this.layEgg();
        }

        return true;
    }

    private void resetEggTimer() {
        this.data().setEggLayTime(ThreadLocalRandom.current().nextInt(6_000, 12_000));
        this.markChunkDirty();
    }

    private void layEgg() {
        if (!this.level.getGameRules().get(GameRules.DO_MOB_LOOT)) {
            return;
        }

        ItemType egg = switch (this.getVariant()) {
            case TEMPERATE -> ItemTypes.EGG;
            case WARM -> ItemTypes.BROWN_EGG;
            case COLD -> ItemTypes.BLUE_EGG;
        };

        if (this.spawnItemDrop(ItemStack.from(egg))) {
            this.level.playSound(this.getPosition(), SoundTypes.MOB_CHICKEN_PLOP);
        }
    }
}
