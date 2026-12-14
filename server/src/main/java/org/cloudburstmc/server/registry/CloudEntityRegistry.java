package org.cloudburstmc.server.registry;

import com.google.common.base.CaseFormat;
import com.google.common.collect.BiMap;
import com.google.common.collect.ImmutableBiMap;
import com.google.common.collect.ImmutableSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import lombok.extern.log4j.Log4j2;
import org.cloudburstmc.api.block.LiquidTypes;
import org.cloudburstmc.api.entity.*;
import org.cloudburstmc.api.entity.component.Buoyancy;
import org.cloudburstmc.api.entity.component.InteractEntityHandler;
import org.cloudburstmc.api.entity.component.ZombieConversionProperties;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.entity.misc.Cushion;
import org.cloudburstmc.api.item.*;
import org.cloudburstmc.api.item.component.SpawnEggComponent;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.registry.EntityRegistry;
import org.cloudburstmc.api.registry.RegistryException;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.nbt.NBTInputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.server.ServerJson;
import org.cloudburstmc.server.entity.*;
import org.cloudburstmc.server.entity.component.BucketableEntityHandlers;
import org.cloudburstmc.server.entity.component.PickItemEntityHandlers;
import org.cloudburstmc.server.entity.component.SnowGolemEntityHandlers;
import org.cloudburstmc.server.entity.hostile.*;
import org.cloudburstmc.server.entity.misc.*;
import org.cloudburstmc.server.entity.passive.*;
import org.cloudburstmc.server.entity.projectile.*;
import org.cloudburstmc.server.entity.vehicle.*;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.component.CloudComponentMap;
import tools.jackson.core.type.TypeReference;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static com.google.common.base.Preconditions.checkNotNull;
import static com.google.common.base.Preconditions.checkState;
import static org.cloudburstmc.api.entity.EntityTypes.*;

@Log4j2
public class CloudEntityRegistry extends CloudComponentRegistry<EntityType<?>> implements EntityRegistry {

    private static final CloudEntityRegistry INSTANCE;

    private static final BiMap<String, Identifier> LEGACY_NAMES;
    private static final Map<String, Identifier> CANONICAL_NAMES;
    private static final List<NbtMap> VANILLA_ENTITIES;

    private static final EntityFactory<UnknownEntity> UNKNOWN_ENTITY_FACTORY = UnknownEntity::new;

    static {
        try (InputStream stream = RegistryUtils.getOrAssertResource("legacy/entity_names.json")) {
            Map<String, String> legacyNames = ServerJson.MAPPER.readValue(stream, new TypeReference<>() {
            });

            ImmutableBiMap.Builder<String, Identifier> mapBuilder = ImmutableBiMap.builder();

            legacyNames.forEach((name, identifier) -> mapBuilder.put(name, Identifier.parse(identifier)));
            LEGACY_NAMES = mapBuilder.build();
        } catch (IOException e) {
            throw new AssertionError("Unable to load legacy entity names", e);
        }

        try (InputStream stream = RegistryUtils.getOrAssertResource("data/entity_identifiers.nbt");
             NBTInputStream nbtInputStream = NbtUtils.createGZIPReader(stream)) {
            NbtMap tag = (NbtMap) nbtInputStream.readTag();
            VANILLA_ENTITIES = tag.getList("idlist", NbtType.COMPOUND);
        } catch (IOException e) {
            throw new AssertionError("Unable to load entity identifiers", e);
        }

        Map<String, Identifier> canonicalNames = new HashMap<>();
        for (EntityType<?> type : EntityTypes.values()) {
            Identifier id = type.getId();
            String name = CaseFormat.LOWER_UNDERSCORE.to(CaseFormat.UPPER_CAMEL, id.getName());
            Identifier previous = canonicalNames.putIfAbsent(name, id);
            if (previous != null && !previous.equals(id)) {
                throw new IllegalStateException("Ambiguous canonical entity name: " + name);
            }
        }

        CANONICAL_NAMES = Map.copyOf(canonicalNames);
        INSTANCE = new CloudEntityRegistry();
    }

    private final Map<Identifier, EntityType<?>> identifierTypeMap = new LinkedHashMap<>();
    private final Map<Identifier, EntityType<UnknownEntity>> unknownTypes = new ConcurrentHashMap<>();
    private final AtomicLong entityIdAllocator = new AtomicLong();
    private final Map<EntityType<?>, EntityFactory<?>> factories = new IdentityHashMap<>();
    private final Int2ObjectMap<EntityType<?>> runtimeTypeMap = new Int2ObjectOpenHashMap<>();
    private final Object2IntMap<EntityType<?>> typeToRuntimeMap = new Object2IntLinkedOpenHashMap<>();
    private final int customEntityStart;
    private int runtimeTypeAllocator;
    private volatile boolean closed;
    private NbtMap entityIdentifiersPalette = NbtMap.EMPTY;

    private CloudEntityRegistry() {
        this.registerVanillaEntityComponents();
        this.registerVanillaEntities();
        this.registerAttackDamageComponents();
        this.registerSpawnEquipment();
        this.registerBoardingCooldowns();
        this.registerBuoyancyComponents();
        this.registerInteractionPromptComponents();
        this.registerPickItemComponents();
        this.registerProjectileDamageComponents();
        this.registerBucketableEntities();
        this.registerPowderSnowProperties();
        this.registerUndeadTypes();
        this.registerArthropodSensitivity();
        this.registerSnowGolemComponents();

        for (NbtMap vanilla : VANILLA_ENTITIES) {
            this.runtimeTypeAllocator = Math.max(this.runtimeTypeAllocator, vanilla.getInt("rid", -1) + 1);
        }

        this.customEntityStart = this.runtimeTypeAllocator;
    }

    public static CloudEntityRegistry get() {
        return INSTANCE;
    }

    public synchronized <T extends Entity> void registerEntityType(EntityType<T> type, EntityFactory<T> factory) {
        this.registerInternal(type, factory, this.runtimeTypeAllocator);
    }

    public synchronized EntityType<InteractionEntity> registerInteraction(InteractionEntityDefinition definition) {
        this.requireOpen();
        Objects.requireNonNull(definition, "definition");

        EntityType<InteractionEntity> type = EntityType.from(definition.id(), InteractionEntity.class);
        EntityFactory<InteractionEntity> factory = (registered, location) -> new CloudInteractionEntity(registered, location, definition);
        this.registerEntityType(type, factory);

        return type;
    }

    @Override
    public CloudComponentMap configure(EntityType<?> type) throws RegistryException {
        this.requireOpen();
        checkNotNull(type, "type");

        CloudComponentMap components = this.getComponentMap(type);
        if (components == null) {
            throw new RegistryException(type.getId() + " is not a registered entity");
        }

        return components;
    }

    @Override
    public Optional<EntityType<?>> get(Identifier identifier) {
        checkNotNull(identifier, "identifier");
        return Optional.ofNullable(this.identifierTypeMap.get(identifier));
    }

    @Override
    public ImmutableSet<EntityType<?>> values() {
        return ImmutableSet.copyOf(this.identifierTypeMap.values());
    }

    public int getRuntimeType(EntityType<?> type) {
        return typeToRuntimeMap.getOrDefault(type, -1);
    }

    public EntityType<?> resolveSavedType(Identifier identifier) {
        checkState(this.closed, "Cannot get entity type during registration");
        checkNotNull(identifier, "identifier");
        EntityType<?> registered = this.identifierTypeMap.get(identifier);
        if (registered != null) {
            return registered;
        }

        return this.unknownTypes.computeIfAbsent(identifier, id -> {
            log.warn("Creating unknown entity type for {}", id);
            return EntityType.from(id, UnknownEntity.class);
        });
    }

    public Identifier getIdentifier(String legacyName) {
        Identifier historical = LEGACY_NAMES.get(legacyName);
        if (historical != null) {
            return historical;
        }

        return CANONICAL_NAMES.get(legacyName);
    }

    public String getLegacyName(Identifier identifier) {
        return LEGACY_NAMES.inverse().get(identifier);
    }

    @Override
    public <T extends Entity> T create(EntityType<T> type, Location location) {
        checkState(this.closed, "Entity registration must be closed before creating entities");
        checkNotNull(type, "type");
        checkNotNull(location, "location");

        EntityFactory<T> factory = this.getFactory(type);
        return this.create(factory, type, location);
    }

    public CloudEntity createFromItem(ItemStack item, EntityType<?> type, Location location) {
        EntitySnapshot snapshot = item.get(ItemDataComponents.ENTITY_DATA);
        if (snapshot == null) {
            return (CloudEntity) this.create(type, location);
        }

        if (!(snapshot instanceof CloudEntitySnapshot stored) || stored.getType() != type) {
            throw new IllegalArgumentException("Item entity data does not match its placement type");
        }

        return stored.createEntity(location);
    }

    public long newEntityId() {
        return this.entityIdAllocator.incrementAndGet();
    }

    public NbtMap getEntityIdentifiersPalette() {
        checkState(this.closed, "Entity registration must be closed before reading the network palette");
        return this.entityIdentifiersPalette;
    }

    @Override
    public synchronized void close() throws RegistryException {
        if (this.closed) {
            return;
        }

        List<NbtMap> entityIdentifiers = new ArrayList<>(VANILLA_ENTITIES);
        List<Int2ObjectMap.Entry<EntityType<?>>> customEntities = this.runtimeTypeMap.int2ObjectEntrySet().stream()
                .filter(entry -> entry.getIntKey() >= this.customEntityStart)
                .sorted(Comparator.comparingInt(Int2ObjectMap.Entry::getIntKey))
                .toList();

        for (Int2ObjectMap.Entry<EntityType<?>> entry : customEntities) {
            entityIdentifiers.add(NbtMap.builder()
                    .putBoolean("summonable", true)
                    .putBoolean("hasSpawnEgg", false)
                    .putBoolean("experimental", false)
                    .putString("id", entry.getValue().getId().toString())
                    .putString("bid", "")
                    .putInt("rid", entry.getIntKey())
                    .build());
        }

        NbtMap palette = NbtMap.builder()
                .putList("idlist", NbtType.COMPOUND, entityIdentifiers)
                .build();

        this.freezeComponentMaps();
        this.entityIdentifiersPalette = palette;
        this.closed = true;
    }

    private void requireOpen() {
        checkState(!this.closed, "Entity registration is closed");
    }

    private <T extends Entity> void registerVanilla(EntityType<T> type, EntityFactory<T> factory, int legacyId) {
        this.registerInternal(type, factory, legacyId);
    }

    private synchronized <T extends Entity> void registerInternal(EntityType<T> type, EntityFactory<T> factory, int runtimeType) throws RegistryException {
        this.requireOpen();
        checkNotNull(type, "type");
        checkNotNull(factory, "factory");

        if (this.identifierTypeMap.containsKey(type.getId())) {
            throw new RegistryException(type.getId() + " is already registered");
        }

        if (runtimeType < 0 || runtimeType == Integer.MAX_VALUE) {
            throw new RegistryException("Invalid entity runtime ID: " + runtimeType);
        }

        EntityType<?> existingType = this.runtimeTypeMap.get(runtimeType);
        if (existingType != null) {
            throw new RegistryException("Entity runtime ID " + runtimeType + " is already registered for " + existingType.getId());
        }

        this.putComponents(type, new CloudComponentMap(this));
        this.factories.put(type, factory);
        this.runtimeTypeMap.put(runtimeType, type);
        this.typeToRuntimeMap.put(type, runtimeType);
        this.identifierTypeMap.put(type.getId(), type);
        this.runtimeTypeAllocator = Math.max(this.runtimeTypeAllocator, runtimeType + 1);
    }

    @SuppressWarnings("unchecked")
    private <T extends Entity> EntityFactory<T> getFactory(EntityType<T> type) {
        EntityFactory<?> factory = this.factories.get(type);
        if (factory != null) {
            return (EntityFactory<T>) factory;
        }

        if (type.getEntityClass() == UnknownEntity.class) {
            return (EntityFactory<T>) UNKNOWN_ENTITY_FACTORY;
        }

        throw new RegistryException(type.getId() + " is not a registered entity");
    }

    private <T extends Entity> T create(EntityFactory<T> factory, EntityType<T> type, Location location) {
        T entity = factory.create(type, location);
        if (!(entity instanceof CloudEntity cloudEntity) || !type.getEntityClass().isInstance(entity)) {
            throw new RegistryException("Entity factory returned an incompatible entity for " + type.getId());
        }

        cloudEntity.initialize(location);
        return entity;
    }

    private void registerVanillaEntityComponents() {
        this.registerComponent(EntityComponents.BOARDING_COOLDOWN, 60);
        this.registerComponent(EntityComponents.BUOYANCY);

        this.registerComponent(EntityComponents.CAN_BE_NAMED, _ -> true);
        this.registerComponent(EntityComponents.CAN_BE_SLOWED_BY_POWDER_SNOW, _ -> true);
        this.registerComponent(EntityComponents.CAN_BREAK_BRITTLE_ICE, entity -> entity instanceof LivingEntity);
        this.registerComponent(EntityComponents.CAN_FREEZE, _ -> true);
        this.registerComponent(EntityComponents.CAN_RECEIVE_FREEZING_EFFECT, _ -> true);
        this.registerComponent(EntityComponents.CAN_WALK_ON_POWDER_SNOW, _ -> false);

        this.registerComponent(EntityComponents.GET_ATTACK_DAMAGE, _ -> 2f);
        this.registerComponent(EntityComponents.GET_FREEZING_DAMAGE_MULTIPLIER, _ -> 1f);
        this.registerComponent(EntityComponents.GET_INTERACTION_PROMPT, (_, _) -> "");
        this.registerComponent(EntityComponents.GET_PICK_ITEM, (_, _) -> ItemStack.EMPTY);
        this.registerComponent(EntityComponents.GET_PROJECTILE_BASE_DAMAGE, _ -> 0f);
        this.registerComponent(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.MOB_PROJECTILE);
        this.registerComponent(EntityComponents.GET_SPAWN_MAIN_HAND_ITEM, (_, _) -> ItemStack.EMPTY);

        this.registerComponent(EntityComponents.IS_UNDEAD, _ -> false);
        this.registerComponent(EntityComponents.ON_INTERACT, (_, _, _, _) -> false);
        this.registerComponent(EntityComponents.ON_TICK);
        this.registerComponent(EntityComponents.POWDER_SNOW_CONVERSION);
        this.registerComponent(EntityComponents.PREVENTS_PLAYER_REST,
                (entity, player) -> entity instanceof org.cloudburstmc.api.entity.hostile.Enemy
                        && (entity.getType() != ZOMBIFIED_PIGLIN || entity instanceof Mob mob && mob.getTarget() == player));
        this.registerComponent(EntityComponents.SENSITIVE_TO_BANE_OF_ARTHROPODS, _ -> false);
    }

    private void registerVanillaEntities() {
        registerVanilla(CHICKEN, EntityChicken::new, 10);
        registerVanilla(COW, EntityCow::new, 11);
        registerVanilla(PIG, EntityPig::new, 12);
        registerVanilla(SHEEP, EntitySheep::new, 13);
        registerVanilla(WOLF, EntityWolf::new, 14);
        registerVanilla(DEPRECATED_VILLAGER, EntityDeprecatedVillager::new, 15);
        registerVanilla(MOOSHROOM, EntityMooshroom::new, 16);
        registerVanilla(SQUID, EntitySquid::new, 17);
        registerVanilla(RABBIT, EntityRabbit::new, 18);
        registerVanilla(BAT, EntityBat::new, 19);
        registerVanilla(IRON_GOLEM, EntityIronGolem::new, 20);
        registerVanilla(SNOW_GOLEM, EntitySnowGolem::new, 21);
        registerVanilla(OCELOT, EntityOcelot::new, 22);
        registerVanilla(HORSE, EntityHorse::new, 23);
        registerVanilla(DONKEY, EntityDonkey::new, 24);
        registerVanilla(MULE, EntityMule::new, 25);
        registerVanilla(SKELETON_HORSE, EntitySkeletonHorse::new, 26);
        registerVanilla(ZOMBIE_HORSE, EntityZombieHorse::new, 27);
        registerVanilla(POLAR_BEAR, EntityPolarBear::new, 28);
        registerVanilla(LLAMA, EntityLlama::new, 29);
        registerVanilla(PARROT, EntityParrot::new, 30);
        registerVanilla(DOLPHIN, EntityDolphin::new, 31);
        registerVanilla(ZOMBIE, EntityZombie::new, 32);
        registerVanilla(CREEPER, EntityCreeper::new, 33);
        registerVanilla(SKELETON, EntitySkeleton::new, 34);
        registerVanilla(SPIDER, EntitySpider::new, 35);
        registerVanilla(ZOMBIFIED_PIGLIN, EntityZombifiedPiglin::new, 36);
        registerVanilla(SLIME, EntitySlime::new, 37);
        registerVanilla(ENDERMAN, EntityEnderman::new, 38);
        registerVanilla(SILVERFISH, EntitySilverfish::new, 39);
        registerVanilla(CAVE_SPIDER, EntityCaveSpider::new, 40);
        registerVanilla(GHAST, EntityGhast::new, 41);
        registerVanilla(MAGMA_CUBE, EntityMagmaCube::new, 42);
        registerVanilla(BLAZE, EntityBlaze::new, 43);
        registerVanilla(DEPRECATED_ZOMBIE_VILLAGER, EntityDeprecatedZombieVillager::new, 44);
        registerVanilla(WITCH, EntityWitch::new, 45);
        registerVanilla(STRAY, EntityStray::new, 46);
        registerVanilla(HUSK, EntityHusk::new, 47);
        registerVanilla(WITHER_SKELETON, EntityWitherSkeleton::new, 48);
        registerVanilla(GUARDIAN, EntityGuardian::new, 49);
        registerVanilla(ELDER_GUARDIAN, EntityElderGuardian::new, 50);
        registerVanilla(NPC, EntityNpc::new, 51);
        registerVanilla(WITHER, EntityWither::new, 52);
        registerVanilla(ENDER_DRAGON, EntityEnderDragon::new, 53);
        registerVanilla(SHULKER, EntityShulker::new, 54);
        registerVanilla(ENDERMITE, EntityEndermite::new, 55);
        registerVanilla(AGENT, EntityAgent::new, 56);
        registerVanilla(VINDICATOR, EntityVindicator::new, 57);
        registerVanilla(PHANTOM, EntityPhantom::new, 58);
        registerVanilla(RAVAGER, EntityRavager::new, 59);
        registerVanilla(ARMOR_STAND, EntityArmorStand::new, 61);
        registerVanilla(TRIPOD_CAMERA, EntityTripodCamera::new, 62);
        registerVanilla(ITEM, EntityDroppedItem::new, 64);
        registerVanilla(TNT, EntityPrimedTnt::new, 65);
        registerVanilla(FALLING_BLOCK, EntityFallingBlock::new, 66);
        registerVanilla(THROWN_EXPERIENCE_BOTTLE, EntityThrownExperienceBottle::new, 68);
        registerVanilla(XP_ORB, EntityExperienceOrb::new, 69);
        registerVanilla(EYE_OF_ENDER_SIGNAL, EntityEyeOfEnderSignal::new, 70);
        registerVanilla(ENDER_CRYSTAL, EntityEnderCrystal::new, 71);
        registerVanilla(FIREWORK_ROCKET, EntityFireworkRocket::new, 72);
        registerVanilla(THROWN_TRIDENT, EntityThrownTrident::new, 73);
        registerVanilla(TURTLE, EntityTurtle::new, 74);
        registerVanilla(CAT, EntityCat::new, 75);
        registerVanilla(SHULKER_BULLET, EntityShulkerBullet::new, 76);
        registerVanilla(FISHING_HOOK, EntityFishingHook::new, 77);
        registerVanilla(DRAGON_FIREBALL, EntityDragonFireball::new, 79);
        registerVanilla(ARROW, EntityArrow::new, 80);
        registerVanilla(SNOWBALL, EntitySnowball::new, 81);
        registerVanilla(EGG, EntityEgg::new, 82);
        registerVanilla(PAINTING, EntityPainting::new, 83);
        registerVanilla(MINECART, EntityMinecart::new, 84);
        registerVanilla(LARGE_FIREBALL, EntityLargeFireball::new, 85);
        registerVanilla(SPLASH_POTION, EntitySplashPotion::new, 86);
        registerVanilla(ENDER_PEARL, EntityEnderPearl::new, 87);
        registerVanilla(LEASH_KNOT, EntityLeashKnot::new, 88);
        registerVanilla(WITHER_SKULL, EntityWitherSkull::new, 89);
        registerVanilla(BOAT, EntityBoat::new, 90);
        registerVanilla(WITHER_SKULL_DANGEROUS, EntityWitherSkullDangerous::new, 91);
        registerVanilla(LIGHTNING_BOLT, EntityLightningBolt::new, 93);
        registerVanilla(SMALL_FIREBALL, EntitySmallFireball::new, 94);
        registerVanilla(AREA_EFFECT_CLOUD, EntityAreaEffectCloud::new, 95);
        registerVanilla(HOPPER_MINECART, EntityHopperMinecart::new, 96);
        registerVanilla(TNT_MINECART, EntityTntMinecart::new, 97);
        registerVanilla(CHEST_MINECART, EntityChestMinecart::new, 98);
        registerVanilla(COMMAND_BLOCK_MINECART, EntityCommandBlockMinecart::new, 100);
        registerVanilla(LINGERING_POTION, EntityLingeringPotion::new, 101);
        registerVanilla(LLAMA_SPIT, EntityLlamaSpit::new, 102);
        registerVanilla(EVOKER_FANGS, EntityEvokerFangs::new, 103);
        registerVanilla(EVOKER, EntityEvoker::new, 104);
        registerVanilla(VEX, EntityVex::new, 105);
        registerVanilla(ICE_BOMB, EntityIceBomb::new, 106);
        registerVanilla(BALLOON, EntityBalloon::new, 107);
        registerVanilla(PUFFERFISH, EntityPufferfish::new, 108);
        registerVanilla(SALMON, EntitySalmon::new, 109);
        registerVanilla(DROWNED, EntityDrowned::new, 110);
        registerVanilla(TROPICAL_FISH, EntityTropicalFish::new, 111);
        registerVanilla(COD, EntityCod::new, 112);
        registerVanilla(PANDA, EntityPanda::new, 113);
        registerVanilla(PILLAGER, EntityPillager::new, 114);
        registerVanilla(VILLAGER, EntityVillager::new, 115);
        registerVanilla(ZOMBIE_VILLAGER, EntityZombieVillager::new, 116);
        registerVanilla(WANDERING_TRADER, EntityWanderingTrader::new, 118);
        registerVanilla(ELDER_GUARDIAN_GHOST, EntityElderGuardianGhost::new, 120);
        registerVanilla(FOX, EntityFox::new, 121);
        registerVanilla(BEE, EntityBee::new, 122);
        registerVanilla(PIGLIN, EntityPiglin::new, 123);
        registerVanilla(HOGLIN, EntityHoglin::new, 124);
        registerVanilla(STRIDER, EntityStrider::new, 125);
        registerVanilla(ZOGLIN, EntityZoglin::new, 126);
        registerVanilla(PIGLIN_BRUTE, EntityPiglinBrute::new, 127);
        registerVanilla(GOAT, EntityGoat::new, 128);
        registerVanilla(GLOW_SQUID, EntityGlowSquid::new, 129);
        registerVanilla(AXOLOTL, EntityAxolotl::new, 130);
        registerVanilla(WARDEN, EntityWarden::new, 131);
        registerVanilla(FROG, EntityFrog::new, 132);
        registerVanilla(TADPOLE, EntityTadpole::new, 133);
        registerVanilla(ALLAY, EntityAllay::new, 134);
        registerVanilla(CAMEL, EntityCamel::new, 138);
        registerVanilla(SNIFFER, EntitySniffer::new, 139);
        registerVanilla(BREEZE, EntityBreeze::new, 140);
        registerVanilla(BREEZE_WIND_CHARGE, EntityBreezeWindCharge::new, 141);
        registerVanilla(ARMADILLO, EntityArmadillo::new, 142);
        registerVanilla(WIND_CHARGE, EntityWindCharge::new, 143);
        registerVanilla(BOGGED, EntityBogged::new, 144);
        registerVanilla(OMINOUS_ITEM_SPAWNER, EntityOminousItemSpawner::new, 145);
        registerVanilla(CREAKING, EntityCreaking::new, 146);
        registerVanilla(HAPPY_GHAST, EntityHappyGhast::new, 147);
        registerVanilla(COPPER_GOLEM, EntityCopperGolem::new, 148);
        registerVanilla(NAUTILUS, EntityNautilus::new, 149);
        registerVanilla(ZOMBIE_NAUTILUS, EntityZombieNautilus::new, 150);
        registerVanilla(PARCHED, EntityParched::new, 151);
        registerVanilla(CAMEL_HUSK, EntityCamelHusk::new, 152);
        registerVanilla(SULFUR_CUBE, EntitySulfurCube::new, 153);
        registerVanilla(CUSHION, EntityCushion::new, 154);
        registerVanilla(FROSTBITE, EntityFrostbite::new, 155);
        registerVanilla(ICE_BALL, EntityIceBall::new, 156);
        registerVanilla(TRADER_LLAMA, EntityTraderLlama::new, 157);
        registerVanilla(CHEST_BOAT, EntityChestBoat::new, 218);
        registerVanilla(PLAYER, CloudHumanEntity::new, 257);
    }

    private void registerAttackDamageComponents() {
        this.configure(GUARDIAN).set(EntityComponents.GET_ATTACK_DAMAGE, _ -> 6f);
        this.configure(ELDER_GUARDIAN).set(EntityComponents.GET_ATTACK_DAMAGE, _ -> 8f);
        this.configure(FROSTBITE).set(EntityComponents.GET_ATTACK_DAMAGE, _ -> 3f);
    }

    private void registerSpawnEquipment() {
        this.configure(FROSTBITE).set(EntityComponents.GET_SPAWN_MAIN_HAND_ITEM, (mob, reason) -> switch (reason) {
            case COMMAND, CUSTOM, DEFAULT, DISPENSE_EGG, NATURAL, SPAWNER, SPAWNER_EGG ->
                    ((CloudLevel) mob.getLevel()).getRandom().nextFloat() > 0.75f
                            ? ItemStack.from(ItemTypes.ICE_BALL) : ItemStack.EMPTY;
            default -> ItemStack.EMPTY;
        });
    }

    private void registerBoardingCooldowns() {
        this.configure(PLAYER).set(EntityComponents.BOARDING_COOLDOWN, 0);
    }

    private void registerBuoyancyComponents() {
        Buoyancy boat = new Buoyancy(true, 1, 0.03f, 10, 0, true, false, List.of(LiquidTypes.WATER, LiquidTypes.FLOWING_WATER));
        this.configure(BOAT).set(EntityComponents.BUOYANCY, boat);
        this.configure(CHEST_BOAT).set(EntityComponents.BUOYANCY, boat);
    }

    private void registerInteractionPromptComponents() {
        for (EntityType<?> type : List.of(BOAT, CHEST_BOAT)) {
            this.configure(type).set(EntityComponents.GET_INTERACTION_PROMPT,
                    (entity, player) -> !player.isSneaking()
                            && entity.getPassengers().size() < ((EntityBoat) entity).getMaxPassengers()
                            ? "action.interact.ride.boat" : "");
        }

        this.configure(MINECART).set(EntityComponents.GET_INTERACTION_PROMPT,
                (entity, player) -> !player.isSneaking() && entity.getPassengers().isEmpty()
                        ? "action.interact.ride.minecart" : "");

        for (EntityType<?> type : List.of(CHEST_MINECART, HOPPER_MINECART)) {
            this.configure(type).set(EntityComponents.GET_INTERACTION_PROMPT,
                    (entity, player) -> entity.isValid() ? "action.interact.opencontainer" : "");
        }

        this.configure(CUSHION).set(EntityComponents.GET_INTERACTION_PROMPT,
                (entity, player) -> !player.isSneaking() && entity.getPassengers().isEmpty()
                        ? "action.interact.ride.cushion" : "");
    }

    private void registerPickItemComponents() {
        CloudItemRegistry items = CloudItemRegistry.get();
        for (ItemType item : items.values()) {
            SpawnEggComponent egg = items.getComponent(item, ItemBehaviors.SPAWN_EGG);
            if (egg != null && this.factories.containsKey(egg.entityType())) {
                this.registerPickItem(egg.entityType(), item);
            }
        }

        this.registerPickItem(ARMOR_STAND, ItemTypes.ARMOR_STAND);
        this.registerPickItem(PAINTING, ItemTypes.PAINTING);
        this.configure(CUSHION).set(EntityComponents.GET_PICK_ITEM,
                (entity, _) -> ItemStack.from(VanillaCushions.ITEMS.get(((Cushion) entity).getColor())));
        this.registerPickItem(LEASH_KNOT, ItemTypes.LEAD);
        this.registerPickItem(ENDER_CRYSTAL, ItemTypes.END_CRYSTAL);
        this.registerPickItem(MINECART, ItemTypes.MINECART);
        this.registerPickItem(CHEST_MINECART, ItemTypes.CHEST_MINECART);
        this.registerPickItem(HOPPER_MINECART, ItemTypes.HOPPER_MINECART);
        this.registerPickItem(TNT_MINECART, ItemTypes.TNT_MINECART);
        this.registerPickItem(COMMAND_BLOCK_MINECART, ItemTypes.COMMAND_BLOCK_MINECART);
        this.configure(BOAT).set(EntityComponents.GET_PICK_ITEM, PickItemEntityHandlers.BOAT);
        this.configure(CHEST_BOAT).set(EntityComponents.GET_PICK_ITEM, PickItemEntityHandlers.BOAT);
    }

    private void registerPickItem(EntityType<?> type, ItemType item) {
        this.configure(type).set(EntityComponents.GET_PICK_ITEM, (_, _) -> ItemStack.from(item));
    }

    private void registerProjectileDamageComponents() {
        this.configure(ARROW).set(EntityComponents.GET_PROJECTILE_BASE_DAMAGE, _ -> 2f);
        this.configure(ICE_BALL).set(EntityComponents.GET_PROJECTILE_BASE_DAMAGE, _ -> 1.3f);
        this.configure(LLAMA_SPIT).set(EntityComponents.GET_PROJECTILE_BASE_DAMAGE, _ -> 1f);
        this.configure(SHULKER_BULLET).set(EntityComponents.GET_PROJECTILE_BASE_DAMAGE, _ -> 4f);
        this.configure(THROWN_TRIDENT).set(EntityComponents.GET_PROJECTILE_BASE_DAMAGE, _ -> 8f);

        this.configure(ARROW).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.ARROW);
        this.configure(BREEZE_WIND_CHARGE).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.WIND_CHARGE);
        this.configure(DRAGON_FIREBALL).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.DRAGON_BREATH);
        this.configure(EGG).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.THROWN);
        this.configure(ICE_BALL).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.THROWN);
        this.configure(LARGE_FIREBALL).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, entity -> entity.getOwner() == null ? DamageTypes.UNATTRIBUTED_FIREBALL : DamageTypes.FIREBALL);
        this.configure(LINGERING_POTION).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.INDIRECT_MAGIC);
        this.configure(LLAMA_SPIT).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.SPIT);
        this.configure(SMALL_FIREBALL).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, entity -> entity.getOwner() == null ? DamageTypes.UNATTRIBUTED_FIREBALL : DamageTypes.FIREBALL);
        this.configure(SNOWBALL).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.THROWN);
        this.configure(SPLASH_POTION).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.INDIRECT_MAGIC);
        this.configure(THROWN_TRIDENT).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.TRIDENT);
        this.configure(WIND_CHARGE).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.WIND_CHARGE);
        this.configure(WITHER_SKULL).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.WITHER_SKULL);
        this.configure(WITHER_SKULL_DANGEROUS).set(EntityComponents.GET_PROJECTILE_DAMAGE_TYPE, _ -> DamageTypes.WITHER_SKULL);
    }

    private void registerBucketableEntities() {
        InteractEntityHandler waterBucket = BucketableEntityHandlers.capture(ItemTypes.WATER_BUCKET);
        this.configure(AXOLOTL).set(EntityComponents.ON_INTERACT, waterBucket);
        this.configure(COD).set(EntityComponents.ON_INTERACT, waterBucket);
        this.configure(PUFFERFISH).set(EntityComponents.ON_INTERACT, waterBucket);
        this.configure(SALMON).set(EntityComponents.ON_INTERACT, waterBucket);
        this.configure(TADPOLE).set(EntityComponents.ON_INTERACT, waterBucket);
        this.configure(TROPICAL_FISH).set(EntityComponents.ON_INTERACT, waterBucket);
        this.configure(SULFUR_CUBE).set(EntityComponents.ON_INTERACT, BucketableEntityHandlers.capture(ItemTypes.BUCKET));
    }

    private void registerPowderSnowProperties() {
        this.configure(ZOMBIE).set(EntityComponents.POWDER_SNOW_CONVERSION,
                new ZombieConversionProperties(
                        FROSTBITE, 140, 300, SoundTypes.MOB_ZOMBIE_CONVERTED_TO_FROSTBITE
                ));
        this.configure(HUSK).set(EntityComponents.POWDER_SNOW_CONVERSION,
                new ZombieConversionProperties(
                        ZOMBIE, 140, 300, SoundTypes.MOB_HUSK_CONVERT_TO_ZOMBIE
                ));
        this.configure(DROWNED).set(EntityComponents.POWDER_SNOW_CONVERSION,
                new ZombieConversionProperties(
                        ZOMBIE, 140, 300, SoundTypes.MOB_DROWNED_CONVERTED_TO_ZOMBIE
                ));

        this.configure(FROSTBITE).set(EntityComponents.CAN_BE_SLOWED_BY_POWDER_SNOW, _ -> false);

        for (EntityType<?> type : List.of(STRAY, FROSTBITE)) {
            this.configure(type).set(EntityComponents.CAN_BREAK_BRITTLE_ICE, _ -> false);
        }

        for (EntityType<?> type : List.of(RABBIT, ENDERMITE, SILVERFISH, FOX, FROSTBITE)) {
            this.configure(type).set(EntityComponents.CAN_WALK_ON_POWDER_SNOW, _ -> true);
        }

        for (EntityType<?> type : List.of(STRAY, POLAR_BEAR, SNOW_GOLEM, WITHER, FROSTBITE)) {
            this.configure(type).set(EntityComponents.CAN_FREEZE, _ -> false);
            this.configure(type).set(EntityComponents.CAN_RECEIVE_FREEZING_EFFECT, _ -> false);
        }

        for (EntityType<?> type : List.of(STRIDER, BLAZE, MAGMA_CUBE)) {
            this.configure(type).set(EntityComponents.GET_FREEZING_DAMAGE_MULTIPLIER, _ -> 5f);
        }
    }

    private void registerUndeadTypes() {
        for (EntityType<?> type : List.of(BOGGED, CAMEL_HUSK, DEPRECATED_ZOMBIE_VILLAGER, DROWNED, FROSTBITE,
                HUSK, PARCHED, PHANTOM, SKELETON, SKELETON_HORSE, STRAY, WITHER, WITHER_SKELETON,
                ZOGLIN, ZOMBIE, ZOMBIE_HORSE, ZOMBIE_NAUTILUS, ZOMBIE_VILLAGER, ZOMBIFIED_PIGLIN)) {
            this.configure(type).set(EntityComponents.IS_UNDEAD, _ -> true);
            this.configure(type).set(EntityComponents.CAN_FREEZE, _ -> false);
            this.configure(type).set(EntityComponents.CAN_RECEIVE_FREEZING_EFFECT, _ -> false);
        }
    }

    private void registerArthropodSensitivity() {
        for (EntityType<?> type : List.of(BEE, CAVE_SPIDER, ENDERMITE, SILVERFISH, SPIDER)) {
            this.configure(type).set(EntityComponents.SENSITIVE_TO_BANE_OF_ARTHROPODS, _ -> true);
        }
    }

    private void registerSnowGolemComponents() {
        this.configure(SNOW_GOLEM).set(EntityComponents.ON_TICK, SnowGolemEntityHandlers.ON_TICK);
    }
}
