package org.cloudburstmc.api.inventory;

import org.cloudburstmc.api.util.Identifier;

import java.util.Objects;

/**
 * A type-safe key that identifies a specific kind of {@link InventoryView}.
 *
 * <p>Built-in types are defined in {@link InventoryTypes} and can be used with
 * {@link org.cloudburstmc.api.player.Player#getOpenInventory(InventoryType)}.</p>
 *
 * <p>Types with the same {@link Identifier} compare equal.</p>
 *
 * @param <T> the view interface this type represents
 */
public class InventoryType<T extends InventoryView> {

    private final Identifier identifier;
    private final Class<T> viewClass;

    private InventoryType(Identifier identifier, Class<T> viewClass) {
        this.identifier = identifier;
        this.viewClass = viewClass;
    }

    /**
     * Returns this inventory type's namespaced identifier.
     */
    public Identifier getIdentifier() {
        return this.identifier;
    }

    /**
     * Returns the interface implemented by views of this type.
     */
    public Class<T> getViewClass() {
        return this.viewClass;
    }

    /**
     * Creates a new {@code InventoryType} token.
     *
     * @param identifier the namespaced identifier for this type
     * @param viewClass  the view interface class
     * @param <T>        the view type
     * @return a new type token
     */
    public static <T extends InventoryView> InventoryType<T> of(Identifier identifier, Class<T> viewClass) {
        Objects.requireNonNull(identifier, "identifier");
        Objects.requireNonNull(viewClass, "viewClass");
        return new InventoryType<>(identifier, viewClass);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof InventoryType<?> other)) return false;
        return identifier.equals(other.identifier);
    }

    @Override
    public int hashCode() {
        return identifier.hashCode();
    }

    @Override
    public String toString() {
        return "InventoryType[" + identifier + "]";
    }
}
