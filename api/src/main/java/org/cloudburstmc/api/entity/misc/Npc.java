package org.cloudburstmc.api.entity.misc;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;

/**
 * A scripted non-player character, distinct from a standalone human.
 */
public interface Npc extends Entity {

    /**
     * Returns whether operators may edit this NPC in Creative mode. Disabled by default.
     */
    boolean isEditable();

    /**
     * Enables or disables operator editing, including stored commands.
     * The policy and native edits persist with this entity. Call on the server thread.
     */
    void setEditable(boolean editable);

    /**
     * Returns the vanilla skin variant.
     */
    int getSkin();

    /**
     * Sets the vanilla skin variant. Call on the server thread.
     *
     * @throws IllegalArgumentException if the skin is absent from the vanilla NPC catalog
     */
    void setSkin(int skin);

    /**
     * Returns the scene opened by interaction, or null if no scene is assigned.
     */
    @Nullable
    NpcDialogue getDialogue();

    /**
     * Sets the default interaction scene. Passing null removes the default dialogue.
     * Existing sessions keep their original scene. Call on the server thread.
     *
     * @throws IllegalArgumentException if the encoded scene exceeds 1 MiB
     */
    void setDialogue(@Nullable NpcDialogue dialogue);
}
