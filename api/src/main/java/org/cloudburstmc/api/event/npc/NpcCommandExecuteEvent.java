package org.cloudburstmc.api.event.npc;

import org.cloudburstmc.api.entity.misc.Npc;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.player.Player;

/**
 * Fired on the server thread before a server-stored NPC command runs.
 * The NPC is the executor and the player is the initiator. Cancellation skips this command.
 */
public class NpcCommandExecuteEvent extends PlayerEvent implements Cancellable {

    private final Npc npc;
    private final String command;
    private final Cancellation cancellation = new Cancellation();

    public NpcCommandExecuteEvent(Player player, Npc npc, String command) {
        super(player);
        this.npc = npc;
        this.command = command;
    }

    /**
     * Returns the NPC executing the command.
     */
    public Npc getNpc() {
        return this.npc;
    }

    /**
     * Returns the stored command line.
     */
    public String getCommand() {
        return this.command;
    }

    @Override
    public Cancellation cancellation() {
        return this.cancellation;
    }
}
