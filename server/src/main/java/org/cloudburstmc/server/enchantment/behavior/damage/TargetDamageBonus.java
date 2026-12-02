package org.cloudburstmc.server.enchantment.behavior.damage;

import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.server.enchantment.behavior.EnchantmentBehavior;

import java.util.function.Predicate;

import static java.util.Objects.requireNonNull;

/**
 * Extra attack damage for each level, against the targets chosen when it is registered.
 */
public class TargetDamageBonus extends EnchantmentBehavior {

    private final Predicate<Entity> eligibility;
    private final float damagePerLevel;

    public TargetDamageBonus(Predicate<Entity> eligibility, float damagePerLevel) {
        this.eligibility = requireNonNull(eligibility, "eligibility");
        if (!Float.isFinite(damagePerLevel) || damagePerLevel < 0) {
            throw new IllegalArgumentException("Damage per level must be finite and nonnegative");
        }

        this.damagePerLevel = damagePerLevel;
    }

    @Override
    public float modifyDamage(Enchantment enchantment, Entity target, float damage) {
        return this.eligibility.test(target) ? damage + this.damagePerLevel * enchantment.level() : damage;
    }
}
