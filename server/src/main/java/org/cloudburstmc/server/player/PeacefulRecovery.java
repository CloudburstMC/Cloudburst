package org.cloudburstmc.server.player;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.entity.RegainReason;
import org.cloudburstmc.api.level.Difficulty;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.Player;

/**
 * Restores health and hunger over time on peaceful difficulty.
 */
@UtilityClass
public class PeacefulRecovery {

    public static void tick(Player player, int age, Difficulty difficulty) {
        if (difficulty != Difficulty.PEACEFUL || !player.getLevel().getGameRules().get(GameRules.NATURAL_REGENERATION)) {
            return;
        }

        Pulse pulse = switch (Math.floorMod(age, 20)) {
            case 0 -> Pulse.FULL;
            case 10 -> Pulse.FOOD;
            default -> Pulse.NONE;
        };

        pulse.apply(player);
    }

    private enum Pulse {

        NONE, FOOD, FULL;

        void apply(Player player) {
            if (this == NONE) {
                return;
            }

            if (this == FULL) {
                if (player.getHealth() < player.getMaxHealth()) {
                    player.heal(1.0f, RegainReason.REGEN);
                }

                if (player.getSaturation() < CloudPlayerFood.MAX_LEVEL) {
                    player.setSaturation(player.getSaturation() + 1.0f);
                }
            }

            if (player.getFoodLevel() < CloudPlayerFood.MAX_LEVEL) {
                player.setFoodLevel(player.getFoodLevel() + 1);
            }
        }
    }
}
