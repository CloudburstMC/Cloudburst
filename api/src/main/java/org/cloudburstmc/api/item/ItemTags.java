package org.cloudburstmc.api.item;

import lombok.experimental.UtilityClass;

/**
 * Registry keys for built-in item tags.
 */
@UtilityClass
public class ItemTags {

    /**
     * Axes of all tool materials.
     */
    public static final ItemTagKey AXES = tag("axes");

    /**
     * Items accepted as beacon payments.
     */
    public static final ItemTagKey BEACON_PAYMENT_ITEMS = tag("beacon_payment_items");

    /**
     * Copper golem statue items at every oxidation stage, including waxed statues.
     */
    public static final ItemTagKey COPPER_GOLEM_STATUES = tag("copper_golem_statues");

    /**
     * Items that repair copper-tier tools.
     */
    public static final ItemTagKey COPPER_TOOL_MATERIALS = tag("copper_tool_materials");

    /**
     * Items whose dropped item entities make no vibrations.
     */
    public static final ItemTagKey DAMPENS_VIBRATIONS = tag("dampens_vibrations");

    /**
     * Items that repair diamond-tier tools.
     */
    public static final ItemTagKey DIAMOND_TOOL_MATERIALS = tag("diamond_tool_materials");

    /**
     * Items that repair gold-tier tools.
     */
    public static final ItemTagKey GOLD_TOOL_MATERIALS = tag("gold_tool_materials");

    /**
     * Items that repair iron-tier tools.
     */
    public static final ItemTagKey IRON_TOOL_MATERIALS = tag("iron_tool_materials");

    /**
     * Logs and wood that can be smelted into charcoal.
     */
    public static final ItemTagKey LOGS_THAT_BURN = tag("logs_that_burn");

    /**
     * Head equipment that conceals a player from locator maps unless they carry a copy.
     */
    public static final ItemTagKey MAP_INVISIBILITY_EQUIPMENT = tag("map_invisibility_equipment");

    /**
     * Mushrooms accepted by mushroom stew recipes.
     */
    public static final ItemTagKey MUSHROOMS_FOR_STEW = tag("mushrooms_for_stew");

    /**
     * Items that repair netherite-tier tools.
     */
    public static final ItemTagKey NETHERITE_TOOL_MATERIALS = tag("netherite_tool_materials");

    /**
     * Items that repair chain armor.
     */
    public static final ItemTagKey REPAIRS_CHAIN_ARMOR = tag("repairs_chain_armor");

    /**
     * Items that repair copper armor.
     */
    public static final ItemTagKey REPAIRS_COPPER_ARMOR = tag("repairs_copper_armor");

    /**
     * Items that repair diamond armor.
     */
    public static final ItemTagKey REPAIRS_DIAMOND_ARMOR = tag("repairs_diamond_armor");

    /**
     * Items that repair gold armor.
     */
    public static final ItemTagKey REPAIRS_GOLD_ARMOR = tag("repairs_gold_armor");

    /**
     * Items that repair iron armor.
     */
    public static final ItemTagKey REPAIRS_IRON_ARMOR = tag("repairs_iron_armor");

    /**
     * Items that repair leather armor.
     */
    public static final ItemTagKey REPAIRS_LEATHER_ARMOR = tag("repairs_leather_armor");

    /**
     * Items that repair netherite armor.
     */
    public static final ItemTagKey REPAIRS_NETHERITE_ARMOR = tag("repairs_netherite_armor");

    /**
     * Items that repair turtle helmets.
     */
    public static final ItemTagKey REPAIRS_TURTLE_HELMET = tag("repairs_turtle_helmet");

    /**
     * Items that repair wolf armor.
     */
    public static final ItemTagKey REPAIRS_WOLF_ARMOR = tag("repairs_wolf_armor");

    /**
     * Items that repair stone-tier tools.
     */
    public static final ItemTagKey STONE_TOOL_MATERIALS = tag("stone_tool_materials");

    /**
     * Armor items that can receive a trim at a smithing table.
     */
    public static final ItemTagKey TRIMMABLE_ARMORS = tag("trimmable_armors");

    /**
     * Items that repair wooden-tier tools.
     */
    public static final ItemTagKey WOODEN_TOOL_MATERIALS = tag("wooden_tool_materials");

    private static ItemTagKey tag(String path) {
        return ItemTagKey.of("minecraft:" + path);
    }
}
