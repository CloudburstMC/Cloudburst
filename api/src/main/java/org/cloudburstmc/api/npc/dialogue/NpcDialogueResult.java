package org.cloudburstmc.api.npc.dialogue;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.Objects;

/**
 * The final outcome of an NPC dialogue request.
 *
 * @param reason why the request ended
 * @param button the selected button, present only for {@link NpcDialogueCloseReason#SELECTED}
 */
public record NpcDialogueResult(NpcDialogueCloseReason reason, @Nullable NpcDialogueButton button) {

    public NpcDialogueResult {
        Objects.requireNonNull(reason, "reason");

        if (reason == NpcDialogueCloseReason.SELECTED) {
            if (button == null) {
                throw new IllegalArgumentException("Selected results must have a button");
            }
        } else if (button != null) {
            throw new IllegalArgumentException("Only selected results may have a button");
        }
    }
}
