package org.cloudburstmc.server.level;

import static org.junit.jupiter.api.Assertions.*;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.Listener;
import org.cloudburstmc.api.event.block.*;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.EntityExplodeEvent;
import org.cloudburstmc.api.event.level.GenericGameEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.*;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.plugin.PluginDescription;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.LeverDirection;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.block.BlockPlacementResult;
import org.cloudburstmc.server.entity.projectile.EntityWindCharge;
import org.cloudburstmc.server.plugin.CloudPluginManager;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.*;

class BlockLifecycleRegressionTest {

    @Test
    void cancelledPumpkinPlacementCannotSpawnAGolemOrConsumeItsSnow() throws Exception {
        try (Fixture fixture = new Fixture()) {
            fixture.cancelPlace = true;
            Vector3i head = fixture.snowman();
            assertNull(fixture.place(head, GameMode.CREATIVE));
            assertSame(BlockStates.AIR, fixture.level.getBlockState(head));
            assertSame(BlockStates.SNOW, fixture.level.getBlockState(head.add(0, -1, 0)));
            assertSame(BlockStates.SNOW, fixture.level.getBlockState(head.add(0, -2, 0)));
            assertEquals(List.of("place"), fixture.order);
            assertEquals(0, fixture.newGolems());
        }
    }

    @Test
    void approvedPumpkinPlacementSpawnsOnlyAfterThePlacementEvent() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i head = fixture.snowman();
            assertNotNull(fixture.place(head, GameMode.CREATIVE));
            assertEquals(List.of("place", "spawn"), fixture.order);
            assertEquals(1, fixture.newGolems());
            for (int y = 0; y < 3; y++) {
                assertSame(BlockStates.AIR, fixture.level.getBlockState(head.add(0, -y, 0)));
            }
        }
    }

    @Test
    void adventurePlacementDenialHasNoSpawnSideEffects() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i head = fixture.snowman();
            assertNull(fixture.place(head, GameMode.ADVENTURE));
            assertEquals(List.of("place"), fixture.order);
            assertSame(BlockStates.SNOW, fixture.level.getBlockState(head.add(0, -1, 0)));
            assertEquals(0, fixture.newGolems());
        }
    }

    @Test
    void destructionNotifiesGameListenersOnlyAfterASuccessfulChange() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i position = fixture.put(0, BlockStates.STONE);
            fixture.cancelDestroy = true;
            fixture.level.destroyBlock(position, false);
            assertSame(BlockStates.STONE, fixture.level.getBlockState(position));
            assertEquals(0, fixture.destroyEvents);

            fixture.cancelDestroy = false;
            fixture.level.destroyBlock(position, false);
            assertSame(BlockStates.AIR, fixture.level.getBlockState(position));
            assertEquals(1, fixture.destroyEvents);
            assertTrue(fixture.destroyObservedAir);
            fixture.level.destroyBlock(position, false);
            assertEquals(1, fixture.destroyEvents);
        }
    }

    @Test
    void triggerExplosionActivatesControlsWithoutDestroyingBlocksOrSpawningMobs() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i lever =
                    fixture.put(
                            0,
                            BlockTypes.LEVER
                                    .getDefaultState()
                                    .withTrait(
                                            BlockTraits.LEVER_DIRECTION,
                                            LeverDirection.forDirection(
                                                    Direction.UP, Direction.NORTH)));
            Vector3i button =
                    fixture.put(
                            1,
                            BlockTypes.STONE_BUTTON
                                    .getDefaultState()
                                    .withTrait(BlockTraits.FACING_DIRECTION, Direction.UP));
            Vector3i candle =
                    fixture.put(
                            2,
                            BlockTypes.CANDLE
                                    .getDefaultState()
                                    .withTrait(BlockTraits.IS_LIT, true));
            Vector3i tnt = fixture.put(3, BlockTypes.TNT.getDefaultState());
            Vector3i infested = fixture.put(4, BlockStates.INFESTED_STONE);
            Vector3i stone = fixture.put(5, BlockStates.STONE);
            Vector3i door =
                    fixture.put(
                            6,
                            BlockTypes.OAK_DOOR
                                    .getDefaultState()
                                    .withTrait(BlockTraits.IS_UPPER_BLOCK, false));
            fixture.set(
                    door.add(0, 1, 0),
                    fixture.level.getBlockState(door).withTrait(BlockTraits.IS_UPPER_BLOCK, true));
            Vector3i iron = fixture.put(7, BlockTypes.IRON_TRAPDOOR.getDefaultState());
            Vector3i gate = fixture.put(8, BlockTypes.OAK_FENCE_GATE.getDefaultState());
            Vector3i trapdoor = fixture.put(9, BlockTypes.OAK_TRAPDOOR.getDefaultState());
            Vector3i bell = fixture.put(10, BlockTypes.BELL.getDefaultState());
            fixture.explosionBlocks =
                    List.of(
                            lever,
                            button,
                            candle,
                            tnt,
                            infested,
                            stone,
                            door,
                            door.add(0, 1, 0),
                            iron,
                            gate,
                            trapdoor,
                            bell);

            fixture.explode(null);

            assertEquals(ExplosionBlockInteraction.TRIGGER_BLOCK, fixture.result);
            assertTrue(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
            assertTrue(
                    fixture.level.getBlockState(button).ensureTrait(BlockTraits.IS_BUTTON_PRESSED));
            assertFalse(fixture.level.getBlockState(candle).ensureTrait(BlockTraits.IS_LIT));
            assertSame(BlockTypes.TNT, fixture.level.getBlockState(tnt).getType());
            assertSame(BlockStates.INFESTED_STONE, fixture.level.getBlockState(infested));
            assertSame(BlockStates.STONE, fixture.level.getBlockState(stone));
            assertTrue(fixture.level.getBlockState(door).ensureTrait(BlockTraits.IS_OPEN));
            assertTrue(
                    fixture.level
                            .getBlockState(door.add(0, 1, 0))
                            .ensureTrait(BlockTraits.IS_OPEN));
            assertFalse(fixture.level.getBlockState(iron).ensureTrait(BlockTraits.IS_OPEN));
            assertTrue(fixture.level.getBlockState(gate).ensureTrait(BlockTraits.IS_OPEN));
            assertTrue(fixture.level.getBlockState(trapdoor).ensureTrait(BlockTraits.IS_OPEN));
            assertEquals(1, fixture.bellRings);
            assertEquals(fixture.initialEntities, fixture.level.getEntities());
        }
    }

    @Test
    void explosionCancellationFilteringAndRedstoneDenialPreventTriggers() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i lever =
                    fixture.put(
                            0,
                            BlockTypes.LEVER
                                    .getDefaultState()
                                    .withTrait(
                                            BlockTraits.LEVER_DIRECTION,
                                            LeverDirection.forDirection(
                                                    Direction.UP, Direction.NORTH)));
            fixture.explosionBlocks = List.of(lever);
            fixture.cancelExplosion = true;
            fixture.explode(null);
            assertFalse(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
            fixture.cancelExplosion = false;
            fixture.explosionBlocks = List.of();
            fixture.explode(null);
            assertFalse(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
            fixture.explosionBlocks = List.of(lever);
            fixture.cancelRedstone = true;
            fixture.explode(null);
            assertFalse(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
        }
    }

    @Test
    void breezeTriggersRespectMobGriefingWhilePlayerWindChargesStillWork() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i lever =
                    fixture.put(
                            0,
                            BlockTypes.LEVER
                                    .getDefaultState()
                                    .withTrait(
                                            BlockTraits.LEVER_DIRECTION,
                                            LeverDirection.forDirection(
                                                    Direction.UP, Direction.NORTH)));
            fixture.explosionBlocks = List.of(lever);
            fixture.level.getGameRules().set(GameRules.MOB_GRIEFING, false);
            Entity breeze =
                    InterfaceProxy.create(
                            Entity.class,
                            Map.of(
                                    "getLevel",
                                    fixture.level,
                                    "getType",
                                    EntityTypes.BREEZE_WIND_CHARGE));
            fixture.explode(breeze);
            assertFalse(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
            Entity wind =
                    InterfaceProxy.create(
                            Entity.class,
                            Map.of("getLevel", fixture.level, "getType", EntityTypes.WIND_CHARGE));
            fixture.explode(wind);
            assertTrue(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
        }
    }

    @Test
    void realWindChargesUseTheTriggerPipelineAndOnlyImmuneBlocksStopTheirBlast() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i center = fixture.put(0, BlockStates.STONE);
            Vector3i lever = center.add(1, 0, 0);
            fixture.set(lever.add(0, -1, 0), BlockStates.STONE);
            BlockState leverState =
                    BlockTypes.LEVER
                            .getDefaultState()
                            .withTrait(
                                    BlockTraits.LEVER_DIRECTION,
                                    LeverDirection.forDirection(Direction.UP, Direction.NORTH));
            fixture.set(lever, leverState);
            EntityWindCharge charge =
                    (EntityWindCharge)
                            CloudEntityRegistry.get()
                                    .create(
                                            EntityTypes.WIND_CHARGE,
                                            Location.from(
                                                    center.toFloat().add(0.5f, 0.5f, 0.5f),
                                                    fixture.level));
            charge.explode();
            assertTrue(charge.isClosed());
            assertEquals(ExplosionBlockInteraction.TRIGGER_BLOCK, fixture.result);
            assertTrue(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
            assertSame(BlockStates.STONE, fixture.level.getBlockState(center));

            fixture.set(center, BlockTypes.BARRIER.getDefaultState());
            fixture.set(lever, leverState);
            EntityWindCharge blocked =
                    (EntityWindCharge)
                            CloudEntityRegistry.get()
                                    .create(
                                            EntityTypes.WIND_CHARGE,
                                            Location.from(
                                                    center.toFloat().add(0.5f, 0.5f, 0.5f),
                                                    fixture.level));
            blocked.explode();
            assertFalse(fixture.level.getBlockState(lever).ensureTrait(BlockTraits.IS_OPEN));
            assertTrue(
                    fixture.level
                            .getBlockState(center)
                            .is(BlockTags.BLOCKS_WIND_CHARGE_EXPLOSIONS));
        }
    }

    @Test
    void windChargeDoorReactionsUseCapabilityDataInsteadOfBlockIdentity() throws Exception {
        try (Fixture fixture = new Fixture()) {
            Vector3i position = fixture.put(0, BlockTypes.IRON_TRAPDOOR.getDefaultState());
            Block captured = fixture.level.getBlock(position);
            Block enabled = windCapability(captured, true);
            assertFalse(
                    captured.requireComponent(BlockComponents.ON_EXPLOSION_HIT)
                            .execute(
                                    enabled,
                                    new ExplosionSettings(
                                            1,
                                            ExplosionBlockInteraction.TRIGGER_BLOCK,
                                            false,
                                            null,
                                            null)));
            assertTrue(fixture.level.getBlockState(position).ensureTrait(BlockTraits.IS_OPEN));

            fixture.set(position, BlockTypes.OAK_TRAPDOOR.getDefaultState());
            Block wooden = fixture.level.getBlock(position);
            wooden.requireComponent(BlockComponents.ON_EXPLOSION_HIT)
                    .execute(
                            windCapability(wooden, false),
                            new ExplosionSettings(
                                    1, ExplosionBlockInteraction.TRIGGER_BLOCK, false, null, null));
            assertFalse(fixture.level.getBlockState(position).ensureTrait(BlockTraits.IS_OPEN));
        }
    }

    @Test
    void cancelledCreatureSpawnNeverRemovesTheGolemStructure() throws Exception {
        try (Fixture fixture = new Fixture()) {
            fixture.cancelSpawn = true;
            Vector3i head = fixture.snowman();
            assertNotNull(fixture.place(head, GameMode.CREATIVE));
            assertEquals(List.of("place", "spawn"), fixture.order);
            assertTrue(fixture.spawnObservedIntactPattern);
            assertSame(BlockTypes.CARVED_PUMPKIN, fixture.level.getBlockState(head).getType());
            assertSame(BlockStates.SNOW, fixture.level.getBlockState(head.add(0, -1, 0)));
            assertSame(BlockStates.SNOW, fixture.level.getBlockState(head.add(0, -2, 0)));
            assertEquals(0, fixture.newGolems());
        }
    }

    private static Block windCapability(Block block, boolean enabled) {
        return InterfaceProxy.create(
                Block.class,
                (proxy, method, arguments) -> {
                    if (method.getName().equals("requireComponent")
                            && arguments[0] == BlockComponents.CAN_OPEN_BY_WIND_CHARGE) {
                        return enabled;
                    }
                    return method.invoke(block, arguments);
                });
    }

    private static final class Fixture implements AutoCloseable {
        private final CloudServer server = HeadlessServer.get();
        private final CloudLevel level = HeadlessServer.level();
        private final Object owner = new Object();
        private final Map<Object, PluginContainer> plugins;
        private final Map<Vector3i, BlockSnapshot> originals = new LinkedHashMap<>();
        private final Set<Entity> initialEntities = new HashSet<>(level.getEntities());
        private final boolean mobGriefing = level.getGameRules().get(GameRules.MOB_GRIEFING);
        private final List<String> order = new ArrayList<>();
        private List<Vector3i> explosionBlocks;
        private ExplosionBlockInteraction result;
        private boolean cancelPlace;
        private boolean cancelSpawn;
        private boolean spawnObservedIntactPattern;
        private Vector3i head;
        private boolean cancelDestroy;
        private boolean cancelExplosion;
        private boolean cancelRedstone;
        private boolean destroyObservedAir;
        private int destroyEvents;
        private int bellRings;

        @SuppressWarnings("unchecked")
        private Fixture() throws Exception {
            Field field = CloudPluginManager.class.getDeclaredField("pluginInstances");
            field.setAccessible(true);
            plugins = (Map<Object, PluginContainer>) field.get(server.getPluginManager());
            PluginDescription description =
                    InterfaceProxy.create(
                            PluginDescription.class,
                            Map.of("getId", "LifecycleTests", "getName", "Lifecycle tests"));
            plugins.put(
                    owner,
                    InterfaceProxy.create(
                            PluginContainer.class, Map.of("getDescription", description)));
            server.getEventManager()
                    .registerListeners(
                            owner,
                            new Object() {
                                @Listener
                                public void place(BlockPlaceEvent event) {
                                    order.add("place");
                                    if (cancelPlace) {
                                        event.cancellation().cancel();
                                    }
                                }

                                @Listener
                                public void spawn(CreatureSpawnEvent event) {
                                    order.add("spawn");
                                    if (head != null) {
                                        spawnObservedIntactPattern = level.getBlockState(head).getType() == BlockTypes.CARVED_PUMPKIN
                                                && level.getBlockState(head.add(0, -1, 0)) == BlockStates.SNOW
                                                && level.getBlockState(head.add(0, -2, 0)) == BlockStates.SNOW;
                                    }
                                    if (cancelSpawn) {
                                        event.cancellation().cancel();
                                    }
                                }

                                @Listener
                                public void destroy(BlockDestroyEvent event) {
                                    if (cancelDestroy) {
                                        event.cancellation().cancel();
                                    }
                                }

                                @Listener
                                public void game(GenericGameEvent event) {
                                    if (event.getEvent() == GameEvents.BLOCK_DESTROY) {
                                        destroyEvents++;
                                        destroyObservedAir =
                                                level.getBlockState(
                                                                event.getLocation()
                                                                        .getPosition()
                                                                        .toInt())
                                                        == BlockStates.AIR;
                                    }
                                }

                                @Listener
                                public void blockExplosion(BlockExplodeEvent event) {
                                    result = event.getExplosionResult();
                                    if (explosionBlocks != null) {
                                        event.blockList().clear();
                                        explosionBlocks.forEach(
                                                position ->
                                                        event.blockList()
                                                                .add(level.getBlock(position)));
                                    }
                                    if (cancelExplosion) {
                                        event.cancellation().cancel();
                                    }
                                }

                                @Listener
                                public void entityExplosion(EntityExplodeEvent event) {
                                    result = event.getExplosionResult();
                                    if (explosionBlocks != null) {
                                        event.blockList().clear();
                                        explosionBlocks.forEach(
                                                position ->
                                                        event.blockList()
                                                                .add(level.getBlock(position)));
                                    }
                                    if (cancelExplosion) {
                                        event.cancellation().cancel();
                                    }
                                }

                                @Listener
                                public void redstone(BlockRedstoneEvent event) {
                                    if (cancelRedstone) {
                                        event.setNewCurrent(event.getOldCurrent());
                                    }
                                }

                                @Listener
                                public void bell(BellRingEvent event) {
                                    bellRings++;
                                }
                            });
        }

        private void set(Vector3i position, BlockState state) {
            originals.computeIfAbsent(position, key -> level.getBlock(key).snapshot());
            level.setBlockState(
                    position,
                    state,
                    BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }

        private Vector3i put(int index, BlockState state) {
            Vector3i position = Vector3i.from(3200 + index * 8, 122, 3200);
            set(position.add(0, -1, 0), BlockStates.STONE);
            set(position, state);
            return position;
        }

        private Vector3i snowman() {
            head = Vector3i.from(3200, 122, 3200);
            set(head, BlockStates.AIR);
            set(head.add(0, -1, 0), BlockStates.SNOW);
            set(head.add(0, -2, 0), BlockStates.SNOW);
            return head;
        }

        private BlockPlacementResult place(Vector3i head, GameMode mode) {
            Player player =
                    InterfaceProxy.create(
                            Player.class,
                            Map.of(
                                    "getGameMode",
                                    mode,
                                    "isCreative",
                                    mode == GameMode.CREATIVE,
                                    "getHorizontalDirection",
                                    Direction.NORTH,
                                    "getLevel",
                                    level,
                                    "getServer",
                                    server,
                                    "getPosition",
                                    head.toFloat().add(3, 0, 0),
                                    "getMotion",
                                    Vector3f.ZERO,
                                    "getBoundingBox",
                                    new BoundingBox(
                                            head.toFloat().add(3, 0, 0),
                                            head.toFloat().add(3.6f, 1.8f, 0.6f))));
            return level.tryPlaceBlock(
                    level.getBlock(head.add(0, -1, 0)),
                    level.getBlock(head),
                    Direction.UP,
                    Vector3f.from(0.5f, 1, 0.5f),
                    ItemStack.from(ItemTypes.CARVED_PUMPKIN),
                    player,
                    false);
        }

        private long newGolems() {
            return level.getEntities().stream()
                    .filter(
                            entity ->
                                    !initialEntities.contains(entity)
                                            && entity.getType() == EntityTypes.SNOW_GOLEM)
                    .count();
        }

        private void explode(Entity source) {
            level.explode(
                    Vector3f.from(3200.5f, 122.5f, 3200.5f),
                    new ExplosionSettings(
                            1, ExplosionBlockInteraction.TRIGGER_BLOCK, false, source, null));
        }

        @Override
        public void close() {
            server.getEventManager().deregisterAllListeners(owner);
            plugins.remove(owner);
            for (Entity entity : Set.copyOf(level.getEntities())) {
                if (!initialEntities.contains(entity)) {
                    entity.close();
                }
            }
            originals.forEach(
                    (position, snapshot) ->
                            level.setBlockState(
                                    position,
                                    snapshot,
                                    BlockUpdateFlags.CLIENTS
                                            | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS));
            level.getGameRules().set(GameRules.MOB_GRIEFING, mobGriefing);
        }
    }
}
