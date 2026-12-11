package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.HumanEntity;
import org.cloudburstmc.api.inventory.slot.ArmorSlotGroup;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.entity.misc.EntityArmorStand;
import org.cloudburstmc.server.registry.CloudItemRegistry;

/**
 * Puts one item into the empty equipment slot it belongs in, on an entity in front of the
 * block. Armor stands and players take worn items. Mobs never do, since none of them picks up
 * loot.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class EquipDispenseBehavior implements DispenseBehavior {

    public static final EquipDispenseBehavior INSTANCE = new EquipDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        EquipmentSlot slot = CloudItemRegistry.get().requireComponent(dispensed.getType(), ItemBehaviors.GET_EQUIPMENT_SLOT).execute(dispensed);
        if (slot == null) {
            return DispenseResult.failure();
        }

        for (Entity entity : source.level().getNearbyEntities(source.targetBox(), entity -> canEquip(entity, slot))) {
            DispenseEvents.Fired fired = DispenseEvents.fireArmor(source, this, dispensed, entity);
            switch (fired.outcome()) {
                case CANCELLED -> {
                    return DispenseResult.failure();
                }
                case REROUTED -> {
                    return DispenseResult.success(dispensed);
                }
                case ITEM_CHANGED -> {
                    set(entity, slot, fired.event().getItem());
                    return DispenseResult.success(dispensed);
                }
                default -> {
                    set(entity, slot, fired.event().getItem());
                    return DispenseResult.success(dispensed.decreaseCount());
                }
            }
        }

        return DispenseResult.failure();
    }

    private static boolean canEquip(Entity entity, EquipmentSlot slot) {
        if (!entity.isAlive() || entity instanceof Player player && player.isSpectator()) {
            return false;
        }

        ItemStack current = get(entity, slot);
        return current != null && current.isEmpty();
    }

    private static @Nullable ItemStack get(Entity entity, EquipmentSlot slot) {
        if (entity instanceof EntityArmorStand stand) {
            return stand.getEquipment(slot);
        }

        if (entity instanceof HumanEntity human && slot.getArmorSlot() >= 0) {
            ArmorSlotGroup armor = human.getArmor();
            return switch (slot) {
                case HEAD -> armor.getHelmet();
                case CHEST -> armor.getChestplate();
                case LEGS -> armor.getLeggings();
                default -> armor.getBoots();
            };
        }

        return null;
    }

    private static void set(Entity entity, EquipmentSlot slot, ItemStack item) {
        if (entity instanceof EntityArmorStand stand) {
            stand.setEquipment(slot, item);
            return;
        }

        ArmorSlotGroup armor = ((HumanEntity) entity).getArmor();
        switch (slot) {
            case HEAD -> armor.setHelmet(item);
            case CHEST -> armor.setChestplate(item);
            case LEGS -> armor.setLeggings(item);
            default -> armor.setBoots(item);
        }
    }
}
