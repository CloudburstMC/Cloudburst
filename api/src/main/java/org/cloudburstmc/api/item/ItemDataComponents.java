package org.cloudburstmc.api.item;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.CopperGolemPose;
import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentType;
import org.cloudburstmc.api.entity.EntitySnapshot;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.item.data.*;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.api.potion.PotionType;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.api.util.data.BannerType;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.api.util.data.FireworkData;
import org.cloudburstmc.api.util.data.TreeSpecies;

import java.util.List;
import java.util.Map;

/**
 * Standard item stack data component types.
 */
@UtilityClass
public class ItemDataComponents {

    /**
     * The trim applied to an armor item.
     */
    public static final ItemDataComponentType<ArmorTrim> ARMOR_TRIM = value("armor_trim", ArmorTrim.class);

    /**
     * The pattern layers of a banner or shield, from bottom to top.
     */
    public static final ItemDataComponentType<List<BannerPattern>> BANNER_PATTERNS = list("banner_patterns", BannerPattern.class);

    /**
     * The {@link BannerType} of a banner or shield. Plain items leave it off.
     */
    public static final ItemDataComponentType<BannerType> BANNER_TYPE = value("banner_type", BannerType.class);

    /**
     * The base color of a shield's banner design. A banner's own color is its {@link #COLOR}.
     */
    public static final ItemDataComponentType<DyeColor> BASE_COLOR = value("base_color", DyeColor.class);

    /**
     * Persistent block entity contents carried by a block item.
     */
    public static final ItemDataComponentType<BlockEntitySnapshot> BLOCK_ENTITY_DATA = value("block_entity_data", BlockEntitySnapshot.class);

    /**
     * Block state represented by a block item.
     */
    public static final ItemDataComponentType<BlockState> BLOCK_STATE = value("block_state", BlockState.class);

    /**
     * Written-book contents.
     */
    public static final ItemDataComponentType<WrittenBook> BOOK_DATA = value("book_data", WrittenBook.class);

    /**
     * Fluid stored by a bucket item.
     */
    public static final ItemDataComponentType<Bucket> BUCKET_DATA = value("bucket_data", Bucket.class);

    /**
     * Entity state stored by an entity bucket.
     */
    public static final ItemDataComponentType<BucketEntityData> BUCKET_ENTITY_DATA = value("bucket_entity_data", BucketEntityData.class);

    /**
     * Blocks the item may destroy in adventure mode.
     */
    public static final ItemDataComponentType<List<BlockType>> CAN_DESTROY = list("can_destroy", BlockType.class);

    /**
     * Blocks against which the item may be placed in adventure mode.
     */
    public static final ItemDataComponentType<List<BlockType>> CAN_PLACE_ON = list("can_place_on", BlockType.class);

    /**
     * Projectile stored in a charged crossbow.
     */
    public static final ItemDataComponentType<ItemStack> CHARGED_PROJECTILE = value("charged_projectile", ItemStack.class);

    /**
     * Dye color applied to the item.
     */
    public static final ItemDataComponentType<DyeColor> COLOR = value("dye_color", DyeColor.class);

    /**
     * The pose restored when a copper golem statue is placed.
     */
    public static final ItemDataComponentType<CopperGolemPose> COPPER_GOLEM_POSE = value("copper_golem_pose", CopperGolemPose.class);

    /**
     * Custom lore lines.
     */
    public static final ItemDataComponentType<List<String>> CUSTOM_LORE = list("custom_lore", String.class);

    /**
     * Custom display name.
     */
    public static final ItemDataComponentType<String> CUSTOM_NAME = value("custom_name", String.class);

    /**
     * Durability damage already sustained by the item.
     */
    public static final ItemDataComponentType<Integer> DAMAGE = value("damage", Integer.class);

    /**
     * Custom dye applied to equipment as a 24-bit RGB value. Absence preserves its default color.
     */
    public static final ItemDataComponentType<Integer> DYED_COLOR = value("dyed_color", Integer.class);

    /**
     * Enchantments indexed by type.
     */
    public static final ItemDataComponentType<Map<EnchantmentType, Enchantment>> ENCHANTMENTS = ItemDataComponentType.registerMap(Identifier.parse("enchantments"), EnchantmentType.class, Enchantment.class);

    /**
     * Persistent entity state to restore when an entity-placement item is used.
     */
    public static final ItemDataComponentType<EntitySnapshot> ENTITY_DATA = value("entity_data", EntitySnapshot.class);

    /**
     * Firework rocket or star data.
     */
    public static final ItemDataComponentType<FireworkData> FIREWORK_DATA = value("firework_data", FireworkData.class);

    /**
     * Inventory lock mode.
     */
    public static final ItemDataComponentType<ItemLockMode> ITEM_LOCK = value("item_lock", ItemLockMode.class);

    /**
     * Whether the item remains in its owner's inventory after death.
     */
    public static final ItemDataComponentType<Boolean> KEEP_ON_DEATH = booleanValue("keep_on_death");

    /**
     * Identifier of a map stored by the server.
     */
    public static final ItemDataComponentType<Long> MAP_ID = value("map_id", Long.class);

    /**
     * Whether a map displays player positions. On an empty map, enables tracking when used.
     */
    public static final ItemDataComponentType<Boolean> MAP_TRACKING_POSITION = booleanValue("map_tracking_position");

    /**
     * Zero-based Bad Omen level stored by an ominous bottle.
     */
    public static final ItemDataComponentType<Integer> OMINOUS_BOTTLE_AMPLIFIER = value("ominous_bottle_amplifier", Integer.class);

    /**
     * The item shown on each side of a decorated pot.
     */
    public static final ItemDataComponentType<PotDecorations> POT_DECORATIONS = value("pot_decorations", PotDecorations.class);

    /**
     * Potion contained in a drinkable potion, thrown potion, or tipped arrow.
     */
    public static final ItemDataComponentType<PotionType> POTION_TYPE = value("potion_type", PotionType.class);

    /**
     * Additional anvil cost accumulated by prior operations.
     */
    public static final ItemDataComponentType<Integer> REPAIR_COST = value("repair_cost", Integer.class);

    /**
     * Items carried by a portable shulker box.
     */
    public static final ItemDataComponentType<ShulkerBoxContents> SHULKER_BOX_CONTENTS = value("shulker_box_contents", ShulkerBoxContents.class);

    /**
     * Entity type represented by a spawn egg.
     */
    public static final ItemDataComponentType<EntityType<?>> SPAWN_EGG_TYPE = value("spawn_egg_type", EntityType.class);

    /**
     * Effects applied when suspicious stew is consumed. An empty list produces no effects.
     */
    public static final ItemDataComponentType<List<PotionEffect>> SUSPICIOUS_STEW_EFFECTS = list("suspicious_stew_effects", PotionEffect.class);

    /**
     * Tree species encoded by a legacy item variant.
     */
    public static final ItemDataComponentType<TreeSpecies> TREE_SPECIES = value("tree_species", TreeSpecies.class);

    /**
     * Whether durability damage is disabled for the item.
     */
    public static final ItemDataComponentType<Boolean> UNBREAKABLE = booleanValue("unbreakable");

    private static ItemDataComponentType<Boolean> booleanValue(String id) {
        return ItemDataComponentType.builtInBooleanValue(Identifier.parse(id));
    }

    private static <E> ItemDataComponentType<List<E>> list(String id, Class<E> elementType) {
        return ItemDataComponentType.builtInList(Identifier.parse(id), elementType);
    }

    private static <T> ItemDataComponentType<T> value(String id, Class<? super T> valueType) {
        return ItemDataComponentType.builtInValue(Identifier.parse(id), valueType);
    }
}
