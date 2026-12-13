package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpectatorPortalHandlersTest {

    @Test
    void onlyPortalsOptIntoSpectatorUse() {
        for (BlockType type : List.of(BlockTypes.PORTAL, BlockTypes.END_PORTAL, BlockTypes.END_GATEWAY)) {
            assertNotNull(BlockTestRegistry.get().getComponent(type, BlockComponents.SPECTATOR_USE));
        }

        assertNull(BlockTestRegistry.get().getComponent(BlockTypes.STONE, BlockComponents.SPECTATOR_USE));
    }

    @Test
    void spectatorHandlersDoNotHandleOrdinaryPlayers() {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        Player player = InterfaceProxy.create(Player.class);

        for (BlockType type : List.of(BlockTypes.PORTAL, BlockTypes.END_PORTAL, BlockTypes.END_GATEWAY)) {
            world.setState(Vector3i.ZERO, type.getDefaultState());
            UseBlockHandler handler = BlockTestRegistry.get().requireComponent(type, BlockComponents.SPECTATOR_USE);

            assertSame(UseResult.PASS, handler.execute(world.block(Vector3i.ZERO), player,
                    Direction.UP, Vector3f.ZERO, ItemStack.EMPTY));
        }
    }
}
