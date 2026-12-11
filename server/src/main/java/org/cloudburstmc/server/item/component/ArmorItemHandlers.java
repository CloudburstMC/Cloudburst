package org.cloudburstmc.server.item.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.inventory.slot.ArmorSlotGroup;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.component.UseHandler;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudItemRegistry;

@UtilityClass
public class ArmorItemHandlers {

    private static final PotionEffect TURTLE_HELMET_EFFECT = new PotionEffect(EffectTypes.WATER_BREATHING, 200, 0, false, false);

    public static @Nullable PotionEffect getTurtleHelmetEffect(Player player, boolean eyesInWater) {
        if (eyesInWater || !player.isAlive() || player.getArmor().getHelmet().getType() != ItemTypes.TURTLE_HELMET) {
            return null;
        }

        PotionEffect current = player.getPotionEffect(EffectTypes.WATER_BREATHING);
        if (current != null && (current.getAmplifier() > 0 || !current.isShorterThan(TURTLE_HELMET_EFFECT))) {
            return null;
        }

        return TURTLE_HELMET_EFFECT;
    }

    public static UseHandler equip(EquipmentSlot slot, SoundType equipSound) {
        if (!slot.isArmor()) {
            throw new IllegalArgumentException("slot must be an armor slot");
        }

        return equip(slot.getArmorSlot(), equipSound);
    }

    public static int armorSlot(ItemStack item) {
        if (item.isEmpty()) {
            return -1;
        }

        EquipmentSlot slot = CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.GET_EQUIPMENT_SLOT).execute(item);
        return slot == null || !slot.isArmor() ? -1 : slot.getArmorSlot();
    }

    private static UseHandler equip(int armorSlot, SoundType equipSound) {
        return (itemStack, entity) -> {
            if (!(entity instanceof CloudPlayer player)) {
                return itemStack;
            }

            ArmorSlotGroup armor = player.getArmor();
            ItemStack equipped = armor.getItem(armorSlot);
            if (itemStack.hasSameDataComponents(equipped)) {
                return itemStack;
            }

            ItemStack itemToEquip = itemStack.withCount(1);
            armor.setItem(armorSlot, itemToEquip);
            player.getInventoryRequestQueue().recordServerAuthoritativeArmorUse(armorSlot);
            player.getLevel().playSound(player.getPosition(), equipSound);

            if (itemStack.getCount() == 1) {
                return equipped;
            }

            if (!equipped.isEmpty()) {
                ItemStack[] leftovers = player.getInventoryStorage().addItem(equipped);
                for (ItemStack leftover : leftovers) {
                    player.dropItem(leftover);
                }
            }

            return itemStack.decreaseCount();
        };
    }
}
