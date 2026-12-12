package org.cloudburstmc.api.npc.dialogue;

import java.util.List;
import java.util.Objects;

/**
 * A selectable NPC action. Selecting a button closes its dialogue.
 *
 * @param id       a nonblank action identifier, unique within its scene
 * @param text     the displayed label
 * @param commands commands executed at the NPC when selected, in order, or an empty list for event handling only
 */
public record NpcDialogueButton(String id, String text, List<String> commands) {

    public NpcDialogueButton {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(text, "text");
        commands = NpcDialogue.validateCommands(commands);

        if (id.isBlank()) {
            throw new IllegalArgumentException("Button ID must not be blank");
        }
    }
}
