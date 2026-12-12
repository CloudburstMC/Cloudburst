package org.cloudburstmc.api.event.npc;

import org.cloudburstmc.api.entity.misc.Npc;
import org.cloudburstmc.api.event.Cancellable;
import org.cloudburstmc.api.event.Cancellation;
import org.cloudburstmc.api.event.player.PlayerEvent;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

/**
 * Fired on the server thread before an authorized native editor change is applied.
 * Cancellation prevents applying the proposed edit.
 */
public class NpcEditEvent extends PlayerEvent implements Cancellable {

    private final Npc npc;
    private final NpcDialogue previousDialogue;
    private final int previousSkin;
    private final Cancellation cancellation = new Cancellation();
    private NpcDialogue dialogue;
    private int skin;

    public NpcEditEvent(Player player, Npc npc, NpcDialogue previousDialogue, int previousSkin, NpcDialogue dialogue, int skin) {
        super(player);
        this.npc = npc;
        this.previousDialogue = previousDialogue;
        this.previousSkin = previousSkin;
        this.dialogue = Objects.requireNonNull(dialogue, "dialogue");
        this.skin = skin;
    }

    /**
     * Returns the NPC being edited.
     */
    public Npc getNpc() {
        return this.npc;
    }

    /**
     * Returns the editor snapshot before this change.
     */
    public NpcDialogue getPreviousDialogue() {
        return this.previousDialogue;
    }

    /**
     * Returns the previous skin variant.
     */
    public int getPreviousSkin() {
        return this.previousSkin;
    }

    /**
     * Returns the proposed dialogue.
     */
    public NpcDialogue getDialogue() {
        return this.dialogue;
    }

    /**
     * Replaces the proposed dialogue. Its NPC name also becomes the entity's custom name.
     */
    public void setDialogue(NpcDialogue dialogue) {
        this.dialogue = Objects.requireNonNull(dialogue, "dialogue");
    }

    /**
     * Returns the proposed skin variant.
     */
    public int getSkin() {
        return this.skin;
    }

    /**
     * Replaces the proposed skin with a variant from the vanilla NPC catalog.
     */
    public void setSkin(int skin) {
        this.skin = skin;
    }

    @Override
    public Cancellation cancellation() {
        return this.cancellation;
    }
}
