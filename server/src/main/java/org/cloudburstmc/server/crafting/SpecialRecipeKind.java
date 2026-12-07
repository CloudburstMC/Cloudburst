package org.cloudburstmc.server.crafting;

import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.UUID;

/**
 * Identifies supported special recipes by their client recipe UUID.
 */
public enum SpecialRecipeKind {
    FIREWORKS("00000000-0000-0000-0000-000000000002"),
    BANNER_DUPLICATION("b5c5d105-75a2-4076-af2b-923ea2bf4bf0"),
    SHIELD_DECORATION("00000000-0000-0000-0000-0000000000c8"),
    BOOK_CLONING("d1ca6b84-338e-4f2f-9c6b-76cc8b4bd98d"),
    MAP_EXTENDING("d392b075-4ba1-40ae-8789-af868d56f6ce"),
    REPAIR("00000000-0000-0000-0000-000000000001");

    private final UUID uuid;

    SpecialRecipeKind(String uuid) {
        this.uuid = UUID.fromString(uuid);
    }

    public UUID uuid() {
        return this.uuid;
    }

    public static @Nullable SpecialRecipeKind fromUuid(UUID uuid) {
        for (SpecialRecipeKind kind : values()) {
            if (kind.uuid.equals(uuid)) {
                return kind;
            }
        }

        return null;
    }
}
