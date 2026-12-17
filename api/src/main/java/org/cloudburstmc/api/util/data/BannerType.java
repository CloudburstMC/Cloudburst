package org.cloudburstmc.api.util.data;

/**
 * Whether a banner or shield design is a plain one or the ominous banner.
 */
public enum BannerType {
    /**
     * A plain banner, whose design is its base color and patterns.
     */
    DEFAULT(0),
    /**
     * The ominous banner, whose design comes from this type instead of its patterns.
     */
    OMINOUS(1);

    private final int id;

    BannerType(int id) {
        this.id = id;
    }

    /**
     * Returns the id this type is saved as.
     */
    public int getId() {
        return this.id;
    }

    /**
     * Returns the type saved as {@code id}, or {@link #DEFAULT} for an unknown id.
     */
    public static BannerType byId(int id) {
        return id == OMINOUS.id ? OMINOUS : DEFAULT;
    }
}
