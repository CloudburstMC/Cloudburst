package org.cloudburstmc.api.npc.dialogue;

import org.cloudburstmc.api.entity.misc.Npc;
import org.cloudburstmc.api.player.Player;

import java.util.concurrent.CompletionStage;

/**
 * One player's NPC dialogue request. Access on the server thread.
 */
public interface NpcDialogueSession {

    /**
     * Returns the viewer.
     */
    Player getPlayer();

    /**
     * Returns the NPC providing the portrait.
     */
    Npc getNpc();

    /**
     * Returns the immutable scene.
     */
    NpcDialogue getDialogue();

    /**
     * Returns whether the request has ended.
     */
    boolean isClosed();

    /**
     * Returns the final result, completed on the server thread.
     */
    CompletionStage<NpcDialogueResult> result();

    /**
     * Ends the request with {@link NpcDialogueCloseReason#SERVER_CLOSED}.
     * Returns false if it has already ended.
     */
    boolean close();
}
