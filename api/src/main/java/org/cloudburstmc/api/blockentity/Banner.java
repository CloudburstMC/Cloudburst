package org.cloudburstmc.api.blockentity;

import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.api.util.data.BannerType;
import org.cloudburstmc.api.util.data.DyeColor;

import java.util.List;

/**
 * A placed banner with a base color, a type and ordered pattern layers.
 */
public interface Banner extends BlockEntity {

    /**
     * Returns the color of the banner's cloth, beneath its patterns.
     */
    DyeColor getBaseColor();

    /**
     * Changes the color of the banner's cloth, beneath its patterns.
     */
    void setBaseColor(DyeColor color);

    /**
     * Returns whether the banner is a plain one or the ominous banner.
     */
    BannerType getBannerType();

    /**
     * Makes the banner a plain one or the ominous banner.
     */
    void setBannerType(BannerType type);

    /**
     * Returns the pattern layers from bottom to top.
     */
    List<BannerPattern> getPatterns();

    /**
     * Replaces the pattern layers, given from bottom to top.
     */
    void setPatterns(List<BannerPattern> patterns);
}
