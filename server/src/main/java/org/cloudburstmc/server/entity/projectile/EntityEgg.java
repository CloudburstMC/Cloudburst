package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.passive.ChickenVariant;
import org.cloudburstmc.api.entity.projectile.Egg;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.entity.data.CloudEggData;
import org.cloudburstmc.server.entity.passive.EntityChicken;
import org.cloudburstmc.server.network.ParticlePacketFactory;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public class EntityEgg extends EntityAbstractThrownItem implements Egg {

    private static final Map<ItemType, ChickenVariant> VARIANTS = Map.of(
            ItemTypes.EGG, ChickenVariant.TEMPERATE,
            ItemTypes.BROWN_EGG, ChickenVariant.WARM,
            ItemTypes.BLUE_EGG, ChickenVariant.COLD
    );

    public EntityEgg(EntityType<Egg> type, Location location) {
        super(type, location, new CloudEggData());
    }

    @Override
    protected CloudEggData data() {
        return (CloudEggData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.updateVariant();
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        if (this.data().getItem() != null) {
            this.setItemStack(this.data().getItem());
        }
        this.updateVariant();
    }

    @Override
    public ItemStack getItemStack() {
        ItemStack item = this.data().getItem();
        return item == null ? ItemStack.from(ItemTypes.EGG) : item;
    }

    @Override
    public void setItemStack(ItemStack item) {
        Objects.requireNonNull(item, "item");
        if (item.isEmpty() || !VARIANTS.containsKey(item.getType())) {
            throw new IllegalArgumentException("Egg projectiles must carry a white, brown or blue egg");
        }

        this.data().setItem(item.withCount(1));
        this.updateVariant();
    }

    private void updateVariant() {
        ChickenVariant variant = VARIANTS.get(this.getItemStack().getType());
        this.setEnumProperty("minecraft:climate_variant", variant.name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected void onImpact() {
        ItemStack item = this.getItemStack();
        for (int i = 0; i < 6; i++) {
            this.getLevel().addChunkPacket(this.getPosition(), ParticlePacketFactory.itemBreak(item.getType(), this.getPosition()));
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(8) == 0) {
            int count = random.nextInt(32) == 0 ? 4 : 1;
            for (int i = 0; i < count; i++) {
                EntityChicken chicken = (EntityChicken) CloudEntityRegistry.get().create(EntityTypes.CHICKEN, Location.from(this.getPosition(), this.getLevel()));
                chicken.setBaby(true);
                chicken.setVariant(VARIANTS.get(item.getType()));
                chicken.spawn(new CreatureSpawnEvent(chicken, CreatureSpawnReason.EGG));
            }
        }
    }
}
