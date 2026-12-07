package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.PlacementStateHandler;

@UtilityClass
public class GlazedTerracottaBlockHandlers {

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, _, player, _, _) -> player == null
            ? state
            : state.withTrait(BlockTraits.FACING_DIRECTION, player.getHorizontalDirection().getOpposite());
}
