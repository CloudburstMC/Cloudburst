package org.cloudburstmc.api.inventory.slot;

import org.cloudburstmc.api.util.Identifier;

import static java.util.Objects.requireNonNull;

/**
 * A type-safe key that identifies a specific kind of {@link SlotGroup}.
 *
 * <p>Built-in types are defined in {@link SlotGroupTypes} and can be used with
 * {@link org.cloudburstmc.api.inventory.InventoryView#getSlots(SlotGroupType)}.</p>
 *
 * <p>Types with the same {@link Identifier} compare equal.</p>
 *
 * @param <T> the slot-group interface this type represents
 */
public final class SlotGroupType<T extends SlotGroup> {

    private final Identifier identifier;
    private final Class<T> slotGroupClass;

    private SlotGroupType(Identifier identifier, Class<T> slotGroupClass) {
        this.identifier = identifier;
        this.slotGroupClass = slotGroupClass;
    }

    /**
     * Returns this slot-group type's namespaced identifier.
     */
    public Identifier getIdentifier() {
        return this.identifier;
    }

    /**
     * Returns the interface implemented by groups of this type.
     */
    public Class<T> getSlotGroupClass() {
        return this.slotGroupClass;
    }

    /**
     * Creates a new {@code SlotGroupType} token.
     *
     * @param identifier     the namespaced identifier for this type
     * @param slotGroupClass the slot-group interface class
     * @param <T>            the slot-group type
     * @return a new type token
     */
    public static <T extends SlotGroup> SlotGroupType<T> of(Identifier identifier, Class<T> slotGroupClass) {
        requireNonNull(identifier, "identifier");
        requireNonNull(slotGroupClass, "slotGroupClass");
        return new SlotGroupType<>(identifier, slotGroupClass);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SlotGroupType<?> other)) return false;
        return identifier.equals(other.identifier);
    }

    @Override
    public int hashCode() {
        return identifier.hashCode();
    }

    @Override
    public String toString() {
        return "SlotGroupType[" + identifier + "]";
    }
}
