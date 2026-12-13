package org.cloudburstmc.server.registry;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.BedProperties;
import org.cloudburstmc.api.level.sound.SoundTypes;

@UtilityClass
public class VanillaBedProperties {

    public static final BedProperties REUSABLE = new BedProperties(true, false, true, null);
    public static final BedProperties SINGLE_USE = new BedProperties(false, true, false, SoundTypes.BLOCK_STRAW_BED_BREAK_LEAVE);
}
