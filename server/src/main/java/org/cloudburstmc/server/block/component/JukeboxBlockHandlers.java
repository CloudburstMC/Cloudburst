package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.RedstoneSignalHandler;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.server.blockentity.JukeboxBlockEntity;

@UtilityClass
public class JukeboxBlockHandlers {

    public static final UseBlockHandler USE = (block, player, face, _, item) -> {
        if (player == null || player.isSpectator()) {
            return UseResult.PASS;
        }

        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof JukeboxBlockEntity jukebox) || jukebox.isClosed()) {
            return UseResult.PASS;
        }

        if (jukebox.eject()) {
            return UseResult.CONSUME;
        }

        if (JukeboxBlockEntity.songFor(item) == null || !item.equals(player.getInventory().getSelectedItem())) {
            return UseResult.PASS;
        }

        if (!player.isCreative()) {
            player.getInventory().setSelectedItem(item.decreaseCount());
        }

        jukebox.setRecord(item);

        return UseResult.CONSUME;
    };

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, face) ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof JukeboxBlockEntity jukebox && jukebox.isPlaying() ? 15 : 0;
}
