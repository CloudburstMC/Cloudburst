package org.cloudburstmc.api.event.npc.dialogue;

import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueSession;

/**
 * Fired on the server thread before an NPC dialogue request is sent. Cancellation ends the request.
 */
public class NpcDialogueOpenEvent extends PlayerEvent implements Cancellable {

    private final NpcDialogueSession session;
    private final Cancellation cancellation = new Cancellation();

    public NpcDialogueOpenEvent(NpcDialogueSession session) {
        super(session.getPlayer());
        this.session = session;
    }

    /**
     * Returns the requested session.
     */
    public NpcDialogueSession getSession() {
        return this.session;
    }

    @Override
    public Cancellation cancellation() {
        return this.cancellation;
    }
}
