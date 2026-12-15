package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.Ageable;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.passive.Chicken;
import org.cloudburstmc.api.entity.passive.ChickenVariant;
import org.cloudburstmc.api.entity.projectile.Egg;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.event.entity.ThrownEggHatchEvent;
import org.cloudburstmc.api.event.player.PlayerEggThrowEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.data.CloudEggData;
import org.cloudburstmc.server.network.ParticlePacketFactory;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public class EntityEgg extends EntityThrowableItemProjectile implements Egg {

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

    @Override
    protected void onImpact() {
        ItemStack item = this.getItemStack();
        for (int i = 0; i < 6; i++) {
            this.getLevel().addChunkPacket(this.getPosition(), ParticlePacketFactory.itemBreak(item.getType(), this.getPosition()));
        }

        this.hatch(VARIANTS.get(item.getType()));
    }

    private void updateVariant() {
        ChickenVariant variant = VARIANTS.get(this.getItemStack().getType());
        this.setEnumProperty("minecraft:climate_variant", variant.name().toLowerCase(Locale.ROOT));
    }

    private void hatch(ChickenVariant eggVariant) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        boolean hatching = random.nextInt(8) == 0;
        byte count = 0;
        if (hatching) {
            count = (byte) (random.nextInt(32) == 0 ? 4 : 1);
        }

        EntityType<?> type = EntityTypes.CHICKEN;
        if (this.getShooter() instanceof Player player) {
            PlayerEggThrowEvent event = new PlayerEggThrowEvent(player, this, hatching, count, type);
            this.server.getEventManager().fire(event);
            hatching = event.isHatching();
            count = hatching ? event.getNumHatches() : 0;
            type = event.getHatchingType();
        }

        ThrownEggHatchEvent event = new ThrownEggHatchEvent(this, hatching, count, type);
        this.server.getEventManager().fire(event);
        if (!event.isHatching() || this.isClosed()) {
            return;
        }

        CloudEntityRegistry registry = CloudEntityRegistry.get();
        EntityType<?> hatchingType = event.getHatchingType();
        if (registry.get(hatchingType.getId()).orElse(null) != hatchingType) {
            return;
        }

        Location location = Location.from(this.getPosition(), this.getYaw(), 0, this.getLevel());
        for (int i = 0; i < event.getNumHatches(); i++) {
            CloudEntity offspring = (CloudEntity) registry.create(hatchingType, location);
            if (offspring instanceof Ageable ageable) {
                ageable.setAge(-24_000);
            }

            if (offspring instanceof Chicken chicken) {
                chicken.setVariant(eggVariant);
            }

            if (offspring instanceof LivingEntity living) {
                offspring.spawn(new CreatureSpawnEvent(living, CreatureSpawnReason.EGG));
            } else {
                offspring.spawn();
            }
        }
    }
}
