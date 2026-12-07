package org.cloudburstmc.server.registry;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.dispenser.*;
import org.cloudburstmc.server.item.ShulkerBoxItems;

/**
 * The named dispense behavior lists of vanilla items, and which items use them. An item
 * without a list of its own uses {@link #DEFAULT}, and a dropper uses {@link #DROPPER} for
 * every item.
 */
@UtilityClass
public class VanillaDispenseBehaviors {

    private static final float FIRE_CHARGE_UNCERTAINTY = 6.6666665f;

    public static final DispenseBehaviorList ARMOR_STAND = DispenseBehaviorList.of(PlaceArmorStandDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList BOAT = DispenseBehaviorList.of(PlaceBoatDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList BONE_MEAL = DispenseBehaviorList.of(GrowPlantDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList BRUSH = DispenseBehaviorList.of();
    public static final DispenseBehaviorList CARVED_PUMPKIN = DispenseBehaviorList.of(EquipDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList CHEST = DispenseBehaviorList.of(DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList DEFAULT = DispenseBehaviorList.of(DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList DEFAULT_PROJECTILE = DispenseBehaviorList.of(ShootProjectileDispenseBehavior.DEFAULT);
    public static final DispenseBehaviorList DROPPER = DispenseBehaviorList.of(InsertIntoContainerDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList EMPTY_BUCKET = DispenseBehaviorList.of(FillBucketDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList EQUIPMENT = DispenseBehaviorList.of(EquipDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList FILLED_BUCKET = DispenseBehaviorList.of(EmptyBucketDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList FIRE_CHARGE = DispenseBehaviorList.of(ShootProjectileDispenseBehavior.builder()
            .position(Vector3f.ZERO, 1)
            .uncertainty(FIRE_CHARGE_UNCERTAINTY)
            .power(1)
            .sound(DispenseSound.levelEvent(LevelEvent.SOUND_BLAZE_FIREBALL))
            .build());
    public static final DispenseBehaviorList FIREWORK_ROCKET = DispenseBehaviorList.of(ShootProjectileDispenseBehavior.builder()
            .positionJustOutside()
            .uncertainty(1)
            .power(0.5f)
            .sound(DispenseSound.of(SoundTypes.FIREWORK_SHOOT, 1, 1.2f))
            .build());
    public static final DispenseBehaviorList FLINT_AND_STEEL = DispenseBehaviorList.of(IgniteDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList GLASS_BOTTLE = DispenseBehaviorList.of(FillBottleDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList GLOWSTONE = DispenseBehaviorList.of(ChargeRespawnAnchorDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList HONEYCOMB = DispenseBehaviorList.of(
            new TransformBlockDispenseBehavior(VanillaBlockTransformations.HONEYCOMB), DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList MINECART = DispenseBehaviorList.of(PlaceMinecartDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList POTION = DispenseBehaviorList.of(ConvertToMudDispenseBehavior.INSTANCE, DropItemDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList SHEARS = DispenseBehaviorList.of(ShearDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList SHULKER_BOX = DispenseBehaviorList.of(PlaceBlockDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList SPAWN_EGG = DispenseBehaviorList.of(SpawnMobDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList THROWN_POTION = DispenseBehaviorList.of(ShootProjectileDispenseBehavior.builder()
            .uncertainty(3)
            .power(1.375f)
            .build());
    public static final DispenseBehaviorList TNT = DispenseBehaviorList.of(SpawnTntDispenseBehavior.INSTANCE);
    public static final DispenseBehaviorList WIND_CHARGE = DispenseBehaviorList.of(ShootProjectileDispenseBehavior.builder()
            .position(Vector3f.ZERO, 1)
            .uncertainty(FIRE_CHARGE_UNCERTAINTY)
            .power(1)
            .sound(DispenseSound.soundEvent(SoundEvent.THROW, "minecraft:wind_charge_projectile"))
            .build());
    public static final DispenseBehaviorList WITHER_SKELETON_SKULL = DispenseBehaviorList.of(EquipDispenseBehavior.INSTANCE);

    /**
     * Gives the single items their lists. Item families such as armor, spawn eggs, boats,
     * minecarts and buckets get theirs where the family is configured.
     *
     * @param registry the item registry
     */
    public static void configure(CloudItemRegistry registry) {
        set(registry, ARMOR_STAND, ItemTypes.ARMOR_STAND);
        set(registry, BONE_MEAL, ItemTypes.BONE_MEAL);
        set(registry, BRUSH, ItemTypes.BRUSH);
        set(registry, CARVED_PUMPKIN, ItemTypes.CARVED_PUMPKIN);
        set(registry, CHEST, ItemTypes.CHEST);
        set(registry, DEFAULT_PROJECTILE, ItemTypes.ARROW, ItemTypes.SNOWBALL, ItemTypes.EGG, ItemTypes.BLUE_EGG, ItemTypes.BROWN_EGG);
        set(registry, EMPTY_BUCKET, ItemTypes.BUCKET);
        set(registry, EQUIPMENT, ItemTypes.ELYTRA, ItemTypes.SADDLE, ItemTypes.SKELETON_SKULL, ItemTypes.ZOMBIE_HEAD,
                ItemTypes.PLAYER_HEAD, ItemTypes.CREEPER_HEAD, ItemTypes.DRAGON_HEAD, ItemTypes.PIGLIN_HEAD,
                ItemTypes.LEATHER_HORSE_ARMOR, ItemTypes.IRON_HORSE_ARMOR, ItemTypes.GOLDEN_HORSE_ARMOR, ItemTypes.DIAMOND_HORSE_ARMOR,
                ItemTypes.WOLF_ARMOR);
        set(registry, FIRE_CHARGE, ItemTypes.FIRE_CHARGE);
        set(registry, FIREWORK_ROCKET, ItemTypes.FIREWORK_ROCKET);
        set(registry, FLINT_AND_STEEL, ItemTypes.FLINT_AND_STEEL);
        set(registry, GLASS_BOTTLE, ItemTypes.GLASS_BOTTLE);
        set(registry, GLOWSTONE, ItemTypes.GLOWSTONE);
        set(registry, HONEYCOMB, ItemTypes.HONEYCOMB);
        set(registry, POTION, ItemTypes.POTION);
        set(registry, SHEARS, ItemTypes.SHEARS);
        for (ItemType shulkerBox : ShulkerBoxItems.TYPES) {
            set(registry, SHULKER_BOX, shulkerBox);
        }
        set(registry, THROWN_POTION, ItemTypes.SPLASH_POTION, ItemTypes.LINGERING_POTION, ItemTypes.EXPERIENCE_BOTTLE);
        set(registry, TNT, ItemTypes.TNT);
        set(registry, WIND_CHARGE, ItemTypes.WIND_CHARGE);
        set(registry, WITHER_SKELETON_SKULL, ItemTypes.WITHER_SKELETON_SKULL);
    }

    private static void set(CloudItemRegistry registry, DispenseBehaviorList behaviors, ItemType... types) {
        for (ItemType type : types) {
            registry.configure(type).set(DispenseBehaviorList.COMPONENT, behaviors);
        }
    }
}
