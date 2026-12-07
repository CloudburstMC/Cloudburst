package org.cloudburstmc.api.permission;

/**
 * Defines who receives a permission when no attachment overrides it.
 */
public enum PermissionDefault {
    /**
     * Grants the permission to every subject.
     */
    EVERYONE,
    /**
     * Denies the permission to every subject.
     */
    NONE,
    /**
     * Grants the permission at level 0, including to subjects without operator status.
     */
    NON_OPERATORS,
    /**
     * Grants the permission to operators of level 1 or higher.
     */
    OPERATORS,
    /**
     * Grants the permission to operators of level 2 or higher.
     */
    GAMEPLAY,
    /**
     * Grants the permission to operators of level 3 or higher.
     */
    PLAYER_MANAGEMENT,
    /**
     * Grants the permission to operators of level 4.
     */
    SERVER_ADMINISTRATION;

    /**
     * {@return whether this policy grants the permission at the given level}
     *
     * @param operatorLevel the operator level from 0 to 4
     */
    public boolean grants(int operatorLevel) {
        return switch (this) {
            case EVERYONE -> true;
            case NONE -> false;
            case NON_OPERATORS -> operatorLevel == 0;
            case OPERATORS -> operatorLevel >= 1;
            case GAMEPLAY -> operatorLevel >= 2;
            case PLAYER_MANAGEMENT -> operatorLevel >= 3;
            case SERVER_ADMINISTRATION -> operatorLevel >= 4;
        };
    }
}
