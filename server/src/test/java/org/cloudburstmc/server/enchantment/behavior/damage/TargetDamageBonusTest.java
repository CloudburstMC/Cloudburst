package org.cloudburstmc.server.enchantment.behavior.damage;

import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TargetDamageBonusTest {

    private static final Entity UNDEAD = InterfaceProxy.create(Entity.class, Map.of("isUndead", true));
    private static final Entity OTHER = InterfaceProxy.create(Entity.class, Map.of("isUndead", false));

    @Test
    void smiteAppliesPerLevelBonusOnlyToUndeadIncludingCustomLevels() {
        TargetDamageBonus bonus = new TargetDamageBonus(Entity::isUndead, 2.5f);
        for (int level : new int[]{1, 2, 5, 10}) {
            Enchantment enchantment = new Enchantment(EnchantmentTypes.SMITE, level);
            assertEquals(8 + level * 2.5f, bonus.modifyDamage(enchantment, UNDEAD, 8));
            assertEquals(8, bonus.modifyDamage(enchantment, OTHER, 8));
            assertEquals(Float.floatToRawIntBits(-0f),
                    Float.floatToRawIntBits(bonus.modifyDamage(enchantment, OTHER, -0f)));
        }
    }

    @Test
    void separateRegistrationsSupplyTheirOwnEligibilityAndScale() {
        TargetDamageBonus bonus = new TargetDamageBonus(entity -> entity == OTHER, 1.25f);
        Enchantment enchantment = new Enchantment(EnchantmentTypes.SMITE, 2);
        assertEquals(10.5f, bonus.modifyDamage(enchantment, OTHER, 8));
        assertEquals(8, bonus.modifyDamage(enchantment, UNDEAD, 8));
    }

    @Test
    void rejectsInvalidDamageEffectConfiguration() {
        assertThrows(NullPointerException.class, () -> new TargetDamageBonus(null, 1));
        for (float amount : new float[]{-1, Float.NaN, Float.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new TargetDamageBonus(entity -> true, amount));
        }
    }
}
