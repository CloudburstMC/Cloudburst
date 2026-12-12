package org.cloudburstmc.api.npc.dialogue;

import java.util.*;

/**
 * An immutable NPC scene that can be shown independently to multiple players.
 * Stored commands run with server command permissions at the NPC's location.
 * The NPC is {@code @s} and the viewer is {@code @initiator}.
 * Commands require a live NPC and a connected viewer in the same level.
 * <p>
 * Each action accepts up to 64 nonblank, single-line commands of at most 32767 characters.
 *
 * @param sceneName       the scene's name
 * @param npcName         the name displayed beside the NPC portrait
 * @param text            the dialogue body
 * @param buttons         up to six buttons in display order, with distinct IDs
 * @param openingCommands commands executed when the client acknowledges opening
 * @param closingCommands commands executed when a shown session ends
 */
public record NpcDialogue(String sceneName, String npcName, String text, List<NpcDialogueButton> buttons, List<String> openingCommands, List<String> closingCommands) {

    public NpcDialogue {
        Objects.requireNonNull(sceneName, "sceneName");
        Objects.requireNonNull(npcName, "npcName");
        Objects.requireNonNull(text, "text");
        buttons = List.copyOf(buttons);
        openingCommands = validateCommands(openingCommands);
        closingCommands = validateCommands(closingCommands);

        if (sceneName.isBlank()) {
            throw new IllegalArgumentException("Scene name must not be blank");
        }

        if (buttons.size() > 6) {
            throw new IllegalArgumentException("NPC dialogues support at most six buttons");
        }

        Set<String> ids = new HashSet<>();
        for (NpcDialogueButton button : buttons) {
            if (!ids.add(button.id())) {
                throw new IllegalArgumentException("Duplicate button ID: " + button.id());
            }
        }
    }

    /**
     * Creates a scene builder with empty text, no buttons and no commands.
     */
    public static Builder builder(String sceneName, String npcName) {
        return new Builder(sceneName, npcName);
    }

    static List<String> validateCommands(List<String> commands) {
        List<String> copy = List.copyOf(commands);
        if (copy.size() > 64) {
            throw new IllegalArgumentException("An NPC action supports at most 64 commands");
        }

        for (String command : copy) {
            if (command.isBlank() || command.length() > 32767 || command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0 || command.indexOf('\0') >= 0) {
                throw new IllegalArgumentException("NPC commands must be nonempty, single-line and at most 32767 characters");
            }
        }

        return copy;
    }

    /**
     * Collects the text and buttons for one scene.
     */
    public static final class Builder {

        private final String sceneName;
        private final String npcName;
        private final List<NpcDialogueButton> buttons = new ArrayList<>();
        private String text = "";
        private List<String> openingCommands = List.of();
        private List<String> closingCommands = List.of();

        private Builder(String sceneName, String npcName) {
            this.sceneName = Objects.requireNonNull(sceneName, "sceneName");
            this.npcName = Objects.requireNonNull(npcName, "npcName");
        }

        /**
         * Replaces the dialogue body.
         */
        public Builder text(String text) {
            this.text = Objects.requireNonNull(text, "text");
            return this;
        }

        /**
         * Appends a button with a plugin-defined action ID and no stored commands.
         */
        public Builder button(String id, String text) {
            this.buttons.add(new NpcDialogueButton(id, text, List.of()));
            return this;
        }

        /**
         * Appends a button that executes server-stored commands and fires an action event.
         */
        public Builder commandButton(String id, String text, List<String> commands) {
            this.buttons.add(new NpcDialogueButton(id, text, commands));
            return this;
        }

        /**
         * Replaces the commands run when the client acknowledges opening.
         */
        public Builder openingCommands(List<String> commands) {
            this.openingCommands = validateCommands(commands);
            return this;
        }

        /**
         * Replaces the commands run when a shown session ends.
         */
        public Builder closingCommands(List<String> commands) {
            this.closingCommands = validateCommands(commands);
            return this;
        }

        /**
         * Returns an immutable scene unaffected by later builder changes.
         */
        public NpcDialogue build() {
            return new NpcDialogue(this.sceneName, this.npcName, this.text, this.buttons, this.openingCommands, this.closingCommands);
        }
    }
}
