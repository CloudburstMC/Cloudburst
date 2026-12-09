package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.item.component.PotionItemHandlers;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes.VISIBLE_MOB_EFFECTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class FreezingPotionCreativeTest {

    @Test
    void splashFreezingAffectsCreativePlayersAndSurvivesSwitchingToSurvival() {
        CloudLevel level = HeadlessServer.level();
        TestPlayer testPlayer = TestPlayer.join("FreezeSplash", level, Vector3f.from(8.5f, 80, 8.5f));
        EntitySplashPotion potion = null;
        try {
            CloudPlayer player = testPlayer.getPlayer();
            assertEquals(GameMode.CREATIVE, player.getGameMode());
            potion = (EntitySplashPotion) CloudEntityRegistry.get().create(EntityTypes.SPLASH_POTION,
                    Location.from(player.getPosition().add(0, 1, 0), level));
            potion.setPotionType(PotionTypes.LONG_FREEZING);

            potion.applyPotionImpact(player);

            PotionEffect effect = player.getPotionEffect(EffectTypes.FREEZING);
            assertNotNull(effect);
            assertEquals(1800, effect.getDuration());
            assertEquals(76L, player.getData().require(VISIBLE_MOB_EFFECTS).longValue());

            player.setGameMode(GameMode.SURVIVAL);

            assertEquals(effect, player.getPotionEffect(EffectTypes.FREEZING));
        } finally {
            if (potion != null) {
                potion.close();
            }
            testPlayer.leave();
        }
    }

    @Test
    void drinkingFreezingInCreativeAppliesItsFullDuration() {
        CloudLevel level = HeadlessServer.level();
        TestPlayer testPlayer = TestPlayer.join("FreezeDrink", level, Vector3f.from(8.5f, 80, 8.5f));
        try {
            CloudPlayer player = testPlayer.getPlayer();
            assertEquals(GameMode.CREATIVE, player.getGameMode());
            ItemStack potion = ItemStack.builder(ItemTypes.POTION)
                    .setData(ItemDataComponents.POTION_TYPE, PotionTypes.LONG_FREEZING).build();

            PotionItemHandlers.FINISH_DRINK.execute(potion, player);

            PotionEffect effect = player.getPotionEffect(EffectTypes.FREEZING);
            assertNotNull(effect);
            assertEquals(1800, effect.getDuration());
        } finally {
            testPlayer.leave();
        }
    }
}
