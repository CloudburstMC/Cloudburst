package org.cloudburstmc.api.event.npc.dialogue;

import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueResult;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueSession;

/**
 * Fired on the server thread when an accepted dialogue request ends.
 * The session's result stage completes after this event.
 */
public class NpcDialogueCloseEvent extends PlayerEvent {

    private final NpcDialogueSession session;
    private final NpcDialogueResult result;

    public NpcDialogueCloseEvent(NpcDialogueSession session, NpcDialogueResult result) {
        super(session.getPlayer());
        this.session = session;
        this.result = result;
    }

    /**
     * Returns the ended session.
     */
    public NpcDialogueSession getSession() {
        return this.session;
    }

    /**
     * Returns the final outcome.
     */
    public NpcDialogueResult getResult() {
        return this.result;
    }
}
