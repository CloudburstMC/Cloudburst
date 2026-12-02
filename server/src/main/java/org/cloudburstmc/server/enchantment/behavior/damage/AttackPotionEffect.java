package org.cloudburstmc.server.enchantment.behavior.damage;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.server.entity.CloudEntity;

import java.util.random.RandomGenerator;

/**
 * An effect an enchanted attack gives its target. The duration is rolled when the effect is applied.
 */
public record AttackPotionEffect(EffectType type, int amplifier, int minimumTicks, int randomTicksPerLevel, PotionEffectCause cause) {

    public void apply(CloudEntity recipient, Entity attacker, int level, RandomGenerator random) {
        int span = this.randomTicksPerLevel * level;
        int duration = (int) random.nextLong(this.minimumTicks, (long) this.minimumTicks + span);
        PotionEffect effect = new PotionEffect(this.type, duration, this.amplifier);
        recipient.addPotionEffect(effect, attacker, this.cause);
    }
}
