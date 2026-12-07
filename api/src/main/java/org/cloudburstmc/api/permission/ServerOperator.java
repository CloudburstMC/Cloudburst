package org.cloudburstmc.api.permission;

/**
 * A subject that can hold operator status.
 */
public interface ServerOperator {

    /**
     * {@return whether this subject has operator status, even at level 0}
     */
    boolean isOp();

    /**
     * Grants operator status at the configured default level or removes it.
     *
     * @param value {@code true} to grant status, {@code false} to remove it
     */
    void setOp(boolean value);

    /**
     * {@return the operator level from 0 to 4, or 0 if the subject is not an operator}
     */
    int getOperatorLevel();
}
