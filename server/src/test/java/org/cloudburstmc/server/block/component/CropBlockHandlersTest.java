package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.block.BlockGrowEvent;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.BlockTestWorld;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

class CropBlockHandlersTest {

    private static final Vector3i POSITION = Vector3i.from(0, 64, 0);
    private static final Vector3i BELOW = POSITION.sub(0, 1, 0);
    private static final Vector3i ABOVE = POSITION.add(0, 1, 0);

    /** Passes every growth chance and picks the lowest value of every range. */
    private static final RandomGenerator LOWEST = () -> 0L;

    private BlockTestWorld world;

    @BeforeEach
    void setUp() {
        this.world = new BlockTestWorld(BlockTestRegistry.get());
        this.world.setBlockLight(15);
        this.world.setState(BELOW, BlockTypes.FARMLAND.getDefaultState());
    }

    @Test
    void farmlandCropsGrowOneStageWhenLit() {
        for (BlockType type : List.of(BlockTypes.WHEAT, BlockTypes.CARROTS, BlockTypes.POTATOES)) {
            this.world.setState(POSITION, type.getDefaultState());
            this.world.setBlockLight(8);
            this.randomTick(POSITION);

            assertSame(type.getDefaultState(), this.world.state(POSITION));

            this.world.setBlockLight(9);
            this.randomTick(POSITION);

            assertSame(grown(type, 1), this.world.state(POSITION));
        }

        assertEquals(3, this.world.getEvents(BlockGrowEvent.class).size());
    }

    @Test
    void skyLightAloneLetsCropsGrow() {
        this.world.setBlockLight(0);
        this.world.setSkyLight(15);
        this.world.setState(POSITION, BlockTypes.WHEAT.getDefaultState());

        this.randomTick(POSITION);

        assertSame(grown(BlockTypes.WHEAT, 1), this.world.state(POSITION));
    }

    @Test
    void cancelingGrowthKeepsTheCrop() {
        this.world.onEvent(BlockGrowEvent.class, event -> event.cancellation().cancel());
        this.world.setState(POSITION, BlockTypes.WHEAT.getDefaultState());

        this.randomTick(POSITION);

        assertSame(BlockTypes.WHEAT.getDefaultState(), this.world.state(POSITION));
    }

    @Test
    void boneMealProposesSeveralStagesAndFiresAGrowEvent() {
        this.world.setState(POSITION, BlockTypes.CARROTS.getDefaultState());

        FertilizationResult result = this.fertilize(POSITION);

        assertSame(grown(BlockTypes.CARROTS, 2), result.changes().getFirst().getState());
        assertSame(BlockTypes.CARROTS.getDefaultState(), this.world.state(POSITION));
        assertEquals(1, this.world.getEvents(BlockGrowEvent.class).size());
    }

    @Test
    void canceledBoneMealGrowthIsStillAccepted() {
        this.world.onEvent(BlockGrowEvent.class, event -> event.cancellation().cancel());
        this.world.setState(POSITION, BlockTypes.CARROTS.getDefaultState());

        FertilizationResult result = this.fertilize(POSITION);

        assertTrue(result.succeeded());
        assertTrue(result.changes().isEmpty());
    }

    @Test
    void matureCropsNeitherGrowNorAcceptBoneMeal() {
        this.world.setState(POSITION, grown(BlockTypes.WHEAT, 7));

        this.randomTick(POSITION);

        assertFalse(this.fertilize(POSITION).succeeded());
        assertTrue(this.world.getEvents(BlockGrowEvent.class).isEmpty());
    }

    @Test
    void beetrootSkipsUnusedAges() {
        this.world.setState(POSITION, BlockTypes.BEETROOT.getDefaultState());
        for (int age : new int[]{3, 4, 7}) {
            this.randomTick(POSITION);

            assertSame(grown(BlockTypes.BEETROOT, age), this.world.state(POSITION));
        }
    }

    @Test
    void torchflowerCropBecomesAFlower() {
        this.world.setState(POSITION, BlockTypes.TORCHFLOWER_CROP.getDefaultState());

        this.randomTick(POSITION);
        this.randomTick(POSITION);

        assertSame(BlockTypes.TORCHFLOWER.getDefaultState(), this.world.state(POSITION));
    }

    @Test
    void netherWartGrowsInTheDarkWithoutBoneMeal() {
        this.world.setBlockLight(0);
        this.world.setState(BELOW, BlockTypes.SOUL_SAND.getDefaultState());
        this.world.setState(POSITION, BlockTypes.NETHER_WART.getDefaultState());

        this.randomTick(POSITION);

        assertEquals(1, this.world.state(POSITION).ensureTrait(BlockTraits.AGE_3));
        assertFalse(this.fertilize(POSITION).succeeded());
    }

    @Test
    void cropsBreakWithoutFarmland() {
        this.world.setState(POSITION, BlockTypes.WHEAT.getDefaultState());
        this.neighborChanged(POSITION);

        assertSame(BlockTypes.WHEAT.getDefaultState(), this.world.state(POSITION));

        this.world.setState(BELOW, BlockStates.DIRT);
        this.neighborChanged(POSITION);

        assertSame(BlockStates.AIR, this.world.state(POSITION));
    }

    @Test
    void onlyMatureWheatDropsProduce() {
        this.world.setState(POSITION, BlockTypes.WHEAT.getDefaultState());

        assertEquals(List.of(ItemStack.from(ItemTypes.WHEAT_SEEDS)), this.loot(POSITION));

        this.world.setState(POSITION, grown(BlockTypes.WHEAT, 7));

        assertEquals(List.of(ItemStack.from(ItemTypes.WHEAT), ItemStack.from(ItemTypes.WHEAT_SEEDS, 3)), this.loot(POSITION));
    }

    @Test
    void matureStemBearsAFruitAndDetachesWhenItIsGone() {
        Vector3i north = Direction.NORTH.relative(POSITION);
        BlockState mature = grown(BlockTypes.MELON_STEM, 7).withTrait(BlockTraits.FACING_DIRECTION, Direction.DOWN);
        this.world.setState(POSITION, mature);
        this.world.setState(north.sub(0, 1, 0), BlockStates.GRASS_BLOCK);

        this.randomTick(POSITION);

        assertSame(BlockTypes.MELON_BLOCK.getDefaultState(), this.world.state(north));
        assertSame(mature.withTrait(BlockTraits.FACING_DIRECTION, Direction.NORTH), this.world.state(POSITION));

        this.world.setState(north, BlockStates.AIR);
        Block stem = this.world.block(POSITION);
        BlockState detached = stem.requireComponent(BlockComponents.UPDATE_SHAPE).execute(stem, Direction.NORTH, this.world.block(north));

        assertSame(mature, detached);
    }

    @Test
    void cocoaGrowsOnlyWhileItHangsOnJungleWood() {
        BlockState pod = BlockTypes.COCOA.getDefaultState().withTrait(BlockTraits.DIRECTION, Direction.EAST);
        Vector3i log = Direction.WEST.relative(POSITION);
        this.world.setState(log, BlockTypes.JUNGLE_LOG.getDefaultState());
        this.world.setState(POSITION, pod);

        this.randomTick(POSITION);

        assertSame(pod.withTrait(BlockTraits.AGE_2, 1), this.world.state(POSITION));

        this.world.setState(log, BlockStates.AIR);
        Block block = this.world.block(POSITION);

        assertSame(BlockStates.AIR, block.requireComponent(BlockComponents.UPDATE_SHAPE).execute(block, Direction.WEST, this.world.block(log)));
    }

    @Test
    void pitcherCropGainsAnUpperHalf() {
        BlockState shortCrop = grown(BlockTypes.PITCHER_CROP, 2);
        this.world.setState(POSITION, shortCrop);

        this.randomTick(POSITION);

        BlockState tall = grown(BlockTypes.PITCHER_CROP, 3);
        assertSame(tall, this.world.state(POSITION));
        assertSame(tall.withTrait(BlockTraits.IS_UPPER_BLOCK, true), this.world.state(ABOVE));
    }

    @Test
    void blockedPitcherCropStaysShort() {
        BlockState shortCrop = grown(BlockTypes.PITCHER_CROP, 2);
        this.world.setState(POSITION, shortCrop);
        this.world.setState(ABOVE, BlockStates.STONE);

        this.randomTick(POSITION);

        assertSame(shortCrop, this.world.state(POSITION));
        assertFalse(this.fertilize(POSITION).succeeded());
    }

    @Test
    void ravagersTrampleCropsOnlyWithMobGriefing() {
        this.world.setState(POSITION, BlockTypes.WHEAT.getDefaultState());
        this.setMobGriefing(false);
        this.enter(EntityTypes.RAVAGER);

        assertSame(BlockTypes.WHEAT.getDefaultState(), this.world.state(POSITION));

        this.setMobGriefing(true);
        this.enter(EntityTypes.ZOMBIE);

        assertSame(BlockTypes.WHEAT.getDefaultState(), this.world.state(POSITION));

        this.enter(EntityTypes.RAVAGER);

        assertSame(BlockStates.AIR, this.world.state(POSITION));
        assertEquals(1, this.world.getEvents(EntityChangeBlockEvent.class).size());
    }

    @Test
    void cancelingTheEntityChangePreventsTrampling() {
        this.world.setState(POSITION, BlockTypes.WHEAT.getDefaultState());
        this.setMobGriefing(true);
        this.world.onEvent(EntityChangeBlockEvent.class, event -> event.cancellation().cancel());

        this.enter(EntityTypes.RAVAGER);

        assertSame(BlockTypes.WHEAT.getDefaultState(), this.world.state(POSITION));
    }

    private void setMobGriefing(boolean enabled) {
        this.world.block(POSITION).getLevel().getGameRules().set(GameRules.MOB_GRIEFING, enabled);
    }

    private void enter(EntityType<?> type) {
        Block block = this.world.block(POSITION);
        Entity entity = InterfaceProxy.create(Entity.class, Map.of("getType", type));
        block.requireComponent(BlockComponents.ON_ENTITY_INSIDE).execute(block, entity, true);
    }

    private void randomTick(Vector3i position) {
        Block block = this.world.block(position);
        block.requireComponent(BlockComponents.ON_RANDOM_TICK).execute(block, LOWEST);
    }

    private FertilizationResult fertilize(Vector3i position) {
        Block block = this.world.block(position);
        return block.requireComponent(BlockComponents.FERTILIZE).execute(block, null, LOWEST);
    }

    private void neighborChanged(Vector3i position) {
        Block block = this.world.block(position);
        block.requireComponent(BlockComponents.ON_NEIGHBOUR_CHANGED).execute(block, BlockTypes.FARMLAND, false);
    }

    private List<ItemStack> loot(Vector3i position) {
        Block block = this.world.block(position);
        return block.requireComponent(BlockComponents.GET_LOOT).execute(block, new BlockLootContext(ItemStack.EMPTY, null, LOWEST));
    }

    private static BlockState grown(BlockType type, int age) {
        return type.getDefaultState().withTrait(BlockTraits.GROWTH, age);
    }
}
