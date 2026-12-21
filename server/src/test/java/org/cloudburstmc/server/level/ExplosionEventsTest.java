package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.block.BlockExplodeEvent;
import org.cloudburstmc.api.event.entity.EntityExplodeEvent;
import org.cloudburstmc.api.level.ExplosionBlockInteraction;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExplosionEventsTest {

    @Test
    void entityExplosionPreservesItsOriginAfterTheEntityIsGoneAndAllowsBlockFiltering() {
        Entity entity = InterfaceProxy.create(Entity.class);
        Level level = InterfaceProxy.create(Level.class);
        Location origin = Location.from(1, 2, 3, level);
        Block block = InterfaceProxy.create(Block.class);
        List<Block> blocks = new ArrayList<>();
        blocks.add(block);
        EntityExplodeEvent event = new EntityExplodeEvent(entity, origin, blocks, 0.5f, ExplosionBlockInteraction.DESTROY);

        event.blockList().clear();
        event.setYield(2);
        event.cancellation().cancel();

        assertSame(origin, event.getLocation());
        assertSame(entity, event.getEntity());
        assertTrue(blocks.isEmpty());
        assertEquals(2, event.getYield());
        assertTrue(event.cancellation().isCancelled());
    }

    @Test
    void blockExplosionKeepsTheExplodedStateSeparateFromTheCurrentOriginBlock() {
        Block air = InterfaceProxy.create(Block.class);
        Block exploded = InterfaceProxy.create(Block.class);
        BlockExplodeEvent event = new BlockExplodeEvent(air, exploded, new ArrayList<>(), 1,
                ExplosionBlockInteraction.DESTROY_WITH_DECAY);

        assertSame(air, event.getBlock());
        assertSame(exploded, event.getExplodedBlockState());
        assertEquals(ExplosionBlockInteraction.DESTROY_WITH_DECAY, event.getExplosionResult());
    }
}
