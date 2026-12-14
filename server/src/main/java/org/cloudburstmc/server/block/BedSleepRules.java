package org.cloudburstmc.server.block;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.bed.BedEnterAction;
import org.cloudburstmc.api.block.bed.BedEnterProblem;
import org.cloudburstmc.api.block.bed.BedRuleResult;
import org.cloudburstmc.api.block.component.BedProperties;
import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.event.player.PlayerBedFailEnterEvent;
import org.cloudburstmc.api.level.ExplosionBlockInteraction;
import org.cloudburstmc.api.level.ExplosionSettings;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.component.BedBlockHandlers;
import org.cloudburstmc.server.level.CloudLevel;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class BedSleepRules {

    public static BedEnterAction evaluate(Player player, Block bed, BedProperties properties) {
        CloudLevel level = (CloudLevel) bed.getLevel();
        boolean available = level.getDimension() == CloudLevel.DIMENSION_OVERWORLD;
        BedRuleResult sleep = !available ? BedRuleResult.NEVER : level.isNightTime() || level.isThundering() ? BedRuleResult.ALLOWED : BedRuleResult.TOO_MUCH_LIGHT;
        BedRuleResult spawn = available && properties.setsRespawn() ? BedRuleResult.ALLOWED : BedRuleResult.NEVER;
        Vector3i head = bed.getPosition();
        Vector3i foot = BedBlockHandlers.getFacing(bed.getState()).getOpposite().relative(head);
        BedEnterProblem problem = null;
        Component message = null;

        if (!player.isAlive() || player.isSleeping() || player.isSpectator()) {
            problem = BedEnterProblem.OTHER;
        } else if (!available && properties.explodesWhenUnavailable()) {
            problem = BedEnterProblem.EXPLOSION;
        } else if (isOutOfRange(player, head) && isOutOfRange(player, foot)) {
            problem = BedEnterProblem.TOO_FAR_AWAY;
            message = Component.translatable("tile.bed.tooFar");
        } else if (isObstructedAbove(player, bed, head) || isObstructedAbove(player, bed, foot)) {
            problem = BedEnterProblem.OBSTRUCTED;
            message = Component.translatable("tile.bed.obstructed");
        } else if (bed.getState().ensureTrait(BlockTraits.IS_OCCUPIED)) {
            problem = BedEnterProblem.OCCUPIED;
            message = Component.translatable("tile.bed.occupied");
        } else if (!player.isCreative() && !level.getNearbyEntities(
                new BoundingBox(head.getX() - 7.5f, head.getY() - 5, head.getZ() - 7.5f,
                        head.getX() + 8.5f, head.getY() + 5, head.getZ() + 8.5f),
                entity -> entity.isAlive() && level.getServer().getEntityRegistry()
                        .requireComponent(entity.getType(), EntityComponents.PREVENTS_PLAYER_REST).execute(entity, player)
        ).isEmpty()) {
            problem = BedEnterProblem.NOT_SAFE;
            message = Component.translatable("tile.bed.notSafe");
        } else if (sleep == BedRuleResult.TOO_MUCH_LIGHT) {
            message = Component.translatable("tile.bed.noSleep");
        }

        return new BedEnterAction(sleep, spawn, problem, message == null ? null : message.color(NamedTextColor.GRAY));
    }

    public static void handleFailure(Player player, Block bed, BedProperties properties, BedEnterAction action) {
        PlayerBedFailEnterEvent event = new PlayerBedFailEnterEvent(player, bed, action, action.problem() == BedEnterProblem.EXPLOSION);
        bed.getLevel().getServer().getEventManager().fire(event);

        if (event.cancellation().isCancelled() || player.getLevel() != bed.getLevel() || bed.refresh().getState() != bed.getState()) {
            return;
        }

        if (event.getMessage() != null) {
            player.sendMessage(event.getMessage());
        }

        CloudLevel level = (CloudLevel) bed.getLevel();
        if (event.willExplode()) {
            BedBlockHandlers.consume(bed);
            level.explode(bed.getPosition().toFloat().add(0.5f, 0.5f, 0.5f), new ExplosionSettings(5, ExplosionBlockInteraction.DESTROY_WITH_DECAY, true, null, bed));
        } else if (level.getDimension() != CloudLevel.DIMENSION_OVERWORLD && properties.consumedOnLeave()) {
            BedBlockHandlers.consume(bed);
        }
    }

    private static boolean isOutOfRange(Player player, Vector3i position) {
        return !(Math.abs(player.getPosition().getX() - position.getX() - 0.5) <= 3
                && Math.abs(player.getPosition().getY() - position.getY()) <= 2
                && Math.abs(player.getPosition().getZ() - position.getZ() - 0.5) <= 3);
    }

    private static boolean isObstructedAbove(Player player, Block bed, Vector3i position) {
        Block above = bed.getLevel().getLoadedBlock(position.add(0, 1, 0));
        return above == null || !above.getCollisionShape(CollisionContext.of(player)).isEmpty();
    }
}
