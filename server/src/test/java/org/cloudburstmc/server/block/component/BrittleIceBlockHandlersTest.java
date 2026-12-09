package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.block.BlockFadeEvent;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.level.BlockEffect;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BrittleIceBlockHandlersTest {

    private static final Vector3i POSITION = Vector3i.from(4, 64, 4);

    @Test
    void eligibleEntitiesAdvanceTheCrackingStage() {
        BlockTestWorld world = world(0);

        stand(world, EntityTypes.ZOMBIE);

        assertEquals(1, world.state(POSITION).ensureTrait(BlockTraits.ICE_AGE));
    }

    @Test
    void repeatedContactsRespectTheTwentyFourTickDelay() {
        BlockTestWorld world = world(0);

        stand(world, EntityTypes.ZOMBIE);
        stand(world, EntityTypes.ZOMBIE);

        assertEquals(1, world.state(POSITION).ensureTrait(BlockTraits.ICE_AGE));
        assertEquals(24, world.getScheduledUpdates().get(POSITION));
    }

    @Test
    void particlesAppearOnTheFirstCrackButNotIntermediateCracks() {
        for (int age = 0; age < 3; age++) {
            BlockTestWorld world = world(age);

            stand(world, EntityTypes.ZOMBIE);

            assertEquals(age == 0 ? BlockEffect.CRACK_WITH_PARTICLES : BlockEffect.CRACK,
                    world.getBlockEffects().getFirst().effect());
            assertSame(BlockStates.BRITTLE_ICE, world.getBlockEffects().getFirst().state());
        }
    }

    @Test
    void coldAdaptedMobsDoNotCrackTheIce() {
        for (EntityType<?> type : new EntityType<?>[]{EntityTypes.STRAY, EntityTypes.FROSTBITE}) {
            BlockTestWorld world = world(0);

            stand(world, type);

            assertSame(BlockStates.BRITTLE_ICE, world.state(POSITION));
        }
    }

    @Test
    void disabledMobGriefingPreventsCrackingByMobs() {
        BlockTestWorld world = world(0);
        world.block(POSITION).getLevel().getGameRules().set(GameRules.MOB_GRIEFING, false);

        stand(world, EntityTypes.ZOMBIE);

        assertSame(BlockStates.BRITTLE_ICE, world.state(POSITION));
    }

    @Test
    void cancellingTheEntityChangeKeepsTheOriginalState() {
        BlockTestWorld world = world(0);
        world.onEvent(EntityChangeBlockEvent.class, event -> event.cancellation().cancel());

        stand(world, EntityTypes.ZOMBIE);

        assertSame(BlockStates.BRITTLE_ICE, world.state(POSITION));
    }

    @Test
    void cancellingTheFadePreventsTheFinalBreak() {
        BlockTestWorld world = world(3);
        BlockState original = world.state(POSITION);
        world.onEvent(BlockFadeEvent.class, event -> event.cancellation().cancel());

        stand(world, EntityTypes.ZOMBIE);

        assertSame(original, world.state(POSITION));
    }

    @Test
    void theFinalCrackBreaksTheBlockWithoutDrops() {
        BlockTestWorld world = world(3);

        stand(world, EntityTypes.ZOMBIE);

        assertSame(BlockStates.AIR, world.state(POSITION));
        assertTrue(world.getDrops().isEmpty());
    }

    @Test
    void breakingAnIceBlockCracksItsLoadedNeighborsOnce() {
        BlockTestWorld world = world(3);
        Vector3i neighbor = POSITION.add(1, 0, 0);
        world.setState(neighbor, BlockStates.BRITTLE_ICE);

        stand(world, EntityTypes.ZOMBIE);

        assertEquals(1, world.state(neighbor).ensureTrait(BlockTraits.ICE_AGE));
        assertEquals(24, world.getScheduledUpdates().get(neighbor));
    }

    private static BlockTestWorld world(int age) {
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.block(POSITION).getLevel().getGameRules().set(GameRules.MOB_GRIEFING, true);
        world.setState(POSITION, BlockStates.BRITTLE_ICE.withTrait(BlockTraits.ICE_AGE, age));
        return world;
    }

    private static void stand(BlockTestWorld world, EntityType<?> type) {
        Entity entity = InterfaceProxy.create(LivingEntity.class, Map.of("getType", type));
        BrittleIceBlockHandlers.ON_STEP_ON.execute(world.block(POSITION), entity);
    }
}
