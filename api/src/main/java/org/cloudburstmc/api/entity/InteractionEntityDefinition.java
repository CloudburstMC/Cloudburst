package org.cloudburstmc.api.entity;

import org.cloudburstmc.api.util.Identifier;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Settings shared by all interaction entities of a type. The resource pack supplies the model, texture, and animations.
 *
 * @param id         the matching client entity ID, using lowercase letters, digits, and underscores in both parts.
 *                   The namespace cannot be {@code minecraft}.
 * @param width      hitbox width in blocks, greater than zero and at most 64
 * @param height     hitbox height in blocks, greater than zero and at most 64
 * @param persistent whether the entity is saved and restored with its chunk
 */
public record InteractionEntityDefinition(Identifier id, float width, float height, boolean persistent) {

    private static final Pattern CUSTOM_ID = Pattern.compile("[a-z0-9_]+:[a-z0-9_]+");
    private static final float MAX_HITBOX_SIZE = 64;

    public InteractionEntityDefinition {
        Objects.requireNonNull(id, "id");
        if ("minecraft".equals(id.getNamespace()) || !CUSTOM_ID.matcher(id.toString()).matches()) {
            throw new IllegalArgumentException("Invalid custom entity identifier: " + id);
        }
        validateDimension(width, "width");
        validateDimension(height, "height");
    }

    /**
     * Defines an interaction entity that is not saved with its chunk.
     *
     * @param id     identifier shared with the client entity definition
     * @param width  hitbox width in blocks
     * @param height hitbox height in blocks
     */
    public InteractionEntityDefinition(Identifier id, float width, float height) {
        this(id, width, height, false);
    }

    private static void validateDimension(float size, String name) {
        if (!(size > 0 && size <= MAX_HITBOX_SIZE)) {
            throw new IllegalArgumentException("Entity " + name + " must be greater than 0 and at most " + MAX_HITBOX_SIZE);
        }
    }
}
