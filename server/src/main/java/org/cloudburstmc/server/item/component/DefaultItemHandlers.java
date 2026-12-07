package org.cloudburstmc.server.item.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.Tool;
import org.cloudburstmc.api.item.component.*;
import org.cloudburstmc.api.level.particle.ItemParticleOptions;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.item.ToolUtils;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@UtilityClass
public class DefaultItemHandlers {

    public static final DamageChanceHandler GET_DAMAGE_CHANCE = unbreakingLevel -> 100f / (unbreakingLevel + 1.0f);

    public static final MineBlockHandler MINE_BLOCK = (itemStack, block, owner) -> {
        if (block.getState().getHardness() != 0) {
            Tool tool = ToolUtils.getTool(itemStack);
            if (tool == null || tool.damagePerBlock() == 0) {
                return itemStack;
            }

            return CloudItemRegistry.get().requireComponent(itemStack.getType(), ItemBehaviors.ON_DAMAGE)
                    .execute(itemStack, tool.damagePerBlock(), owner);
        }

        return itemStack;
    };

    public static final DamageItemHandler ON_DAMAGE = (itemStack, damage, owner) -> {
        if (damage <= 0 || itemStack.isEmpty() || owner != null && !owner.isAlive() || itemStack.isUnbreakable()
                || owner instanceof Player player && player.isCreative()) {
            return itemStack;
        }

        IntItemHandler getMaxDamage = CloudItemRegistry.get().requireComponent(itemStack.getType(), ItemBehaviors.GET_MAX_DAMAGE);
        int maxDamage = getMaxDamage.execute(itemStack);

        if (maxDamage <= 0) {
            return itemStack;
        }

        Enchantment enchantment = itemStack.getOrDefault(ItemDataComponents.ENCHANTMENTS, Map.of()).get(EnchantmentTypes.UNBREAKING);
        int enchantmentLevel = enchantment == null ? 0 : enchantment.level();

        DamageChanceHandler getDamageChance = CloudItemRegistry.get().requireComponent(itemStack.getType(), ItemBehaviors.GET_DAMAGE_CHANCE);
        float damageChance = getDamageChance.execute(enchantmentLevel);

        if (!Float.isFinite(damageChance)) {
            throw new IllegalArgumentException("Durability damage chance must be finite");
        }

        damageChance = Math.clamp(damageChance, 0, 100);
        if (damageChance == 0) {
            return itemStack;
        }

        int remainingDurability = Math.max(1, maxDamage - itemStack.getDamage());
        int appliedDamage = sampleDurabilityDamage(damage, remainingDurability, damageChance / 100.0);
        if (appliedDamage == 0) {
            return itemStack;
        }

        long damageValue = (long) itemStack.getDamage() + appliedDamage;
        if (damageValue >= maxDamage) {
            if (owner != null) {
                CloudItemRegistry.get().requireComponent(itemStack.getType(), ItemBehaviors.ON_BREAK).execute(itemStack, owner);
            }

            return ItemStack.EMPTY;
        }

        return itemStack.withDamage((int) damageValue);
    };

    public static final UseOnHandler USE_ON = (itemStack, entity, blockPosition, face, clickPosition) -> itemStack;

    /**
     * Allows placement only on blocks explicitly listed in the item's {@code CAN_PLACE_ON} data.
     * Items with an empty or absent list cannot be placed on any block.
     */
    public static final CanBePlacedOnHandler CAN_BE_PLACED_ON = (item, block) -> {
        List<BlockType> whitelist = item.getOrDefault(ItemDataComponents.CAN_PLACE_ON, List.of());
        return !whitelist.isEmpty() && whitelist.contains(block.getState().getType());
    };

    /**
     * Allows breaking only blocks explicitly listed in the item's {@code CAN_DESTROY} data.
     * Items with an empty or absent list cannot break any block.
     */
    public static final CanDestroyHandler CAN_DESTROY = (item, block) -> {
        List<BlockType> whitelist = item.getOrDefault(ItemDataComponents.CAN_DESTROY, List.of());
        return !whitelist.isEmpty() && whitelist.contains(block.getState().getType());
    };

    public static ItemBreakHandler breakEffects(SoundType sound) {
        return (item, owner) -> {
            if (owner.getLevel() instanceof CloudLevel level) {
                level.playSound(owner.getPosition(), sound);
                for (int i = 0; i < 5; i++) {
                    level.spawnParticle(new ItemParticleOptions(item), owner.getPosition().add(0, owner.getEyeHeight(), 0));
                }
            }
        };
    }

    private static int sampleDurabilityDamage(int attempts, int limit, double probability) {
        if (probability >= 1) {
            return Math.min(attempts, limit);
        }

        double logFailure = Math.log1p(-probability);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int applied = 0;
        while (attempts > 0 && applied < limit) {
            double gap = Math.floor(Math.log1p(-random.nextDouble()) / logFailure) + 1;
            if (gap > attempts) {
                break;
            }
            attempts -= (int) gap;
            applied++;
        }

        return applied;
    }
}
