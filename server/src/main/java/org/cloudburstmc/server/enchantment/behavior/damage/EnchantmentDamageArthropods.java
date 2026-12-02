package org.cloudburstmc.server.enchantment.behavior.damage;

import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.server.enchantment.behavior.EnchantmentBehavior;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

import static java.util.Objects.requireNonNull;

public final class EnchantmentDamageArthropods extends EnchantmentBehavior {
    private static final TargetDamageBonus DAMAGE = new TargetDamageBonus(EnchantmentDamageArthropods::isSensitive, 2.5f);
    private static final AttackPotionEffect SLOWNESS = new AttackPotionEffect(
            EffectTypes.SLOWNESS, 3, 20, 10, PotionEffectCause.ATTACK);

    private final Supplier<? extends RandomGenerator> random;

    public EnchantmentDamageArthropods() {
        this(ThreadLocalRandom::current);
    }

    EnchantmentDamageArthropods(Supplier<? extends RandomGenerator> random) {
        this.random = requireNonNull(random, "random");
    }

    @Override
    public float modifyDamage(Enchantment enchantment, Entity target, float damage) {
        return DAMAGE.modifyDamage(enchantment, target, damage);
    }

    @Override
    public void onPostAttack(Enchantment enchantment, Entity attacker, Entity target) {
        if (!(target instanceof CloudEntity recipient) || !(target instanceof LivingEntity) || !isSensitive(target)) {
            return;
        }
        SLOWNESS.apply(recipient, attacker, enchantment.level(), this.random.get());
    }

    private static boolean isSensitive(Entity target) {
        return CloudEntityRegistry.get()
                .requireComponent(target.getType(), EntityComponents.SENSITIVE_TO_BANE_OF_ARTHROPODS)
                .execute(target);
    }
}
