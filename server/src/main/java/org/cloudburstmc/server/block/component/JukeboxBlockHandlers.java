package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.RedstoneSignalHandler;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.server.blockentity.JukeboxBlockEntity;

@UtilityClass
public class JukeboxBlockHandlers {

    public static final UseBlockHandler USE = (block, player, face, _, item) -> {
        if (player == null || player.isSpectator()) {
            return false;
        }

        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof JukeboxBlockEntity jukebox) || jukebox.isClosed()) {
            return false;
        }

        if (jukebox.eject()) {
            return true;
        }

        if (JukeboxBlockEntity.songFor(item) == null || !item.equals(player.getInventory().getSelectedItem())) {
            return false;
        }

        if (!player.isCreative()) {
            player.getInventory().setSelectedItem(item.decreaseCount());
        }

        jukebox.setRecord(item);

        return true;
    };

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, face) ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof JukeboxBlockEntity jukebox && jukebox.isPlaying() ? 15 : 0;
}
