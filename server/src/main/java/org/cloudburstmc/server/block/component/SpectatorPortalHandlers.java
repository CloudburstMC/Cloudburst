package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.server.level.EnumLevel;
import org.cloudburstmc.server.level.NetherPortals;
import org.cloudburstmc.server.player.CloudPlayer;

@UtilityClass
public class SpectatorPortalHandlers {

    public static final UseBlockHandler END = (block, player, _, _, _) -> {
        if (player instanceof CloudPlayer spectator && spectator.isSpectator()) {
            spectator.enterEndPortal(block.getPosition());
            return UseResult.CONSUME;
        }

        return UseResult.PASS;
    };

    public static final UseBlockHandler END_GATEWAY = (block, player, _, _, _) -> {
        if (player instanceof CloudPlayer spectator && spectator.isSpectator()) {
            spectator.enterEndGateway(block.getPosition());
            return UseResult.CONSUME;
        }

        return UseResult.PASS;
    };

    public static final UseBlockHandler NETHER = (block, player, _, _, _) -> {
        if (!(player instanceof CloudPlayer spectator) || !spectator.isSpectator()) {
            return UseResult.PASS;
        }

        if (spectator.isOnPortalCooldown() || spectator.pendingPortalTransfer || spectator.getVehicle() != null || !spectator.enterNetherPortal(block.getPosition())) {
            return UseResult.CONSUME;
        }

        Location destination = EnumLevel.moveToNether(spectator.getX(), spectator.getY(), spectator.getZ(), spectator.getYaw(), spectator.getPitch(), spectator.getLevel());
        if (destination != null) {
            spectator.portalEntryBlock = block.getPosition();
            spectator.resetPortalCooldown();
            NetherPortals.handlePortalTransfer(spectator, destination);
        }

        return UseResult.CONSUME;
    };
}
