package org.cloudburstmc.api.event.npc.dialogue;

import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueButton;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueSession;

/**
 * Fired on the server thread after a valid button selection ends its session.
 * Stored commands are handled before this event.
 * A listener may open another scene.
 */
public class NpcDialogueActionEvent extends PlayerEvent {

    private final NpcDialogueSession session;
    private final NpcDialogueButton button;

    public NpcDialogueActionEvent(NpcDialogueSession session, NpcDialogueButton button) {
        super(session.getPlayer());
        this.session = session;
        this.button = button;
    }

    /**
     * Returns the ended session.
     */
    public NpcDialogueSession getSession() {
        return this.session;
    }

    /**
     * Returns the selected server-defined action.
     */
    public NpcDialogueButton getButton() {
        return this.button;
    }
}
