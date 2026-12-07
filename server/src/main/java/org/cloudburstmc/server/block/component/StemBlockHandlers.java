package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.PlacementStateHandler;

@UtilityClass
public class StemBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, _, _, _, _) -> state;
}
