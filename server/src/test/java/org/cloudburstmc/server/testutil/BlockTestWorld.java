package org.cloudburstmc.server.testutil;

import lombok.Getter;
import lombok.Setter;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.BlockShapeContext;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.event.EventManager;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockEffect;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.level.particle.ParticleEmission;
import org.cloudburstmc.api.level.particle.ParticleEmitter;
import org.cloudburstmc.api.level.particle.ParticleOptions;
import org.cloudburstmc.api.level.particle.ParticleType;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.registry.BlockRegistry;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockLayerRules;
import org.cloudburstmc.server.block.BlockLayers;
import org.cloudburstmc.server.block.CloudLiquidState;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.blockentity.BeehiveBlockEntity;
import org.cloudburstmc.server.level.gamerule.CloudGameRules;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;

import java.lang.reflect.InvocationHandler;
import java.util.*;
import java.util.function.Consumer;

/**
 * Sparse world fixture for block-handler tests. Records changes, events and tick delays
 * without executing scheduled ticks. Neighbor callbacks can be enabled for selected block types.
 */
public class BlockTestWorld {

    private final BlockRegistry registry;
    private final Server server;
    private final Level level;

    private final Map<Vector3i, BlockState> states = new HashMap<>();
    private final Map<Vector3i, BlockEntity> blockEntities = new HashMap<>();
    private final Map<Vector3i, LiquidState> liquids = new HashMap<>();
    private final Map<Vector3i, BlockState> secondaryStates = new HashMap<>();
    private final Map<Vector3i, Integer> scheduledUpdates = new HashMap<>();
    private final Set<Vector3i> unloadedPositions = new HashSet<>();
    private final Set<Vector3i> obstructedPositions = new HashSet<>();
    private final Set<BlockType> neighborUpdateTypes = new HashSet<>();
    private final List<ItemStack> drops = new ArrayList<>();
    private final List<Integer> scheduledDelays = new ArrayList<>();
    private final List<Event> events = new ArrayList<>();
    private final List<BlockEffectPlayback> blockEffects = new ArrayList<>();
    private final List<ParticleType> particles = new ArrayList<>();
    private final List<ParticleEmitter> particleEmitters = new ArrayList<>();
    private final List<Vector3f> particlePositions = new ArrayList<>();
    private final List<SoundType> sounds = new ArrayList<>();
    private final List<GameEvent> gameEvents = new ArrayList<>();
    private final List<SoundPlayback> soundPlaybacks = new ArrayList<>();
    private final List<Vector3i> neighborUpdates = new ArrayList<>();
    private final CloudGameRules gameRules = new CloudGameRules();

    private final Map<Class<? extends Event>, Consumer<Event>> eventListeners = new LinkedHashMap<>();
    @Setter
    private int biomeId = -1;
    @Setter
    private int blockLight;
    @Setter
    private int skyLight;
    @Setter
    private boolean raining;

    @Getter
    private int breakCount;

    public BlockTestWorld(BlockRegistry registry) {
        this.registry = registry;
        this.gameRules.set(GameRules.DO_TILE_DROPS, true);

        EventManager eventManager = InterfaceProxy.create(EventManager.class, (proxy, method, arguments) -> {
            if (!method.getName().equals("fire")) {
                throw new AssertionError("Unexpected event access: " + method);
            }

            Event event = (Event) arguments[0];
            this.events.add(event);
            List.copyOf(this.eventListeners.values()).forEach(listener -> listener.accept(event));
            return null;
        });

        this.server = InterfaceProxy.create(Server.class,
                Map.of("getBlockRegistry", registry, "getEventManager", eventManager,
                        "getBlockEntityRegistry", CloudBlockEntityRegistry.get()));

        this.level = InterfaceProxy.create(Level.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "getServer" -> this.server;
            case "getGameRules" -> this.gameRules;
            case "getBiomeId" -> this.biomeId;
            case "getSeaLevel" -> 63;
            case "getMinHeight" -> -64;
            case "getMaxHeight" -> 320;
            case "getFullLight" -> this.blockLight;
            case "isRainingAt" -> this.raining;
            case "getDefaultClock" -> null;
            case "getBlockState" -> this.state(position(arguments));
            case "getBlock" -> this.block(position(arguments));
            case "getBlockEntity" -> this.blockEntities.get(position(arguments));
            case "getNearbyEntities" -> Set.of();
            case "getLoadedBlock" -> this.unloadedPositions.contains(position(arguments))
                    ? null
                    : this.block(position(arguments));
            case "hasPlacementObstruction" -> this.obstructedPositions.contains((Vector3i) arguments[1]);
            case "setBlockState" -> this.applyState(arguments);
            case "removeLiquid" -> {
                Vector3i position = position(arguments);
                boolean present = !this.liquid(position).isEmpty();
                this.liquids.remove(position);
                if (this.state(position).getType().isLiquid()) {
                    this.setState(position, BlockStates.AIR);
                } else {
                    this.secondaryStates.remove(position);
                }
                yield present;
            }
            case "batchBlockUpdates" -> {
                ((Runnable) arguments[0]).run();
                yield null;
            }
            case "sendGameEvent" -> {
                if (!(arguments[0] instanceof GameEvent event)) {
                    yield InvocationHandler.invokeDefault(proxy, method, arguments);
                }
                this.gameEvents.add(event);
                yield null;
            }
            case "playSound" -> {
                SoundPlayback playback;
                if (arguments[1] instanceof SoundPlayback supplied) {
                    playback = supplied;
                } else {
                    float volume = arguments.length > 2 && arguments[2] instanceof Number value ? value.floatValue() : 1;
                    float pitch = arguments.length > 3 && arguments[3] instanceof Number value ? value.floatValue() : 1;
                    playback = new SoundPlayback((SoundType) arguments[1], volume, pitch);
                }

                this.sounds.add(playback.sound());
                this.soundPlaybacks.add(playback);
                yield null;
            }
            case "spawnParticleEffect" -> {
                this.particleEmitters.add((ParticleEmitter) arguments[0]);
                this.particlePositions.add((Vector3f) arguments[1]);
                yield null;
            }
            case "spawnParticle" -> {
                ParticleOptions options = arguments[0] instanceof ParticleEmission emission
                        ? emission.options()
                        : (ParticleOptions) arguments[0];
                this.particles.add(options.getType());
                this.particlePositions.add((Vector3f) arguments[1]);
                yield null;
            }
            case "dropItem" -> {
                this.drops.add((ItemStack) arguments[1]);
                yield null;
            }
            case "playBlockEffect" -> {
                this.blockEffects.add(new BlockEffectPlayback((Vector3i) arguments[0], (BlockState) arguments[1], (BlockEffect) arguments[2]));
                yield null;
            }
            case "updateNeighborsAt", "updateNeighborsAtExceptFromFacing" -> {
                this.updateNeighbors((Vector3i) arguments[0], (BlockType) arguments[1], false);
                yield null;
            }
            case "neighborChanged" -> {
                this.neighborChanged((Vector3i) arguments[0], (BlockType) arguments[1], false);
                yield null;
            }
            case "scheduleUpdate" -> {
                this.scheduledDelays.add((Integer) arguments[2]);
                Vector3i position = arguments[0] instanceof Block block ? block.getPosition() : (Vector3i) arguments[0];
                this.scheduledUpdates.put(position, (Integer) arguments[2]);
                yield null;
            }
            case "isUpdateScheduled" -> this.scheduledUpdates.containsKey((Vector3i) arguments[0]);
            case "cancelScheduledUpdate" -> {
                this.scheduledUpdates.remove((Vector3i) arguments[0]);
                yield null;
            }
            case "breakBlock" -> {
                this.setState((Vector3i) arguments[0], BlockStates.AIR);
                this.breakCount++;
                yield ItemStack.EMPTY;
            }
            default -> {
                if (method.isDefault()) {
                    yield InvocationHandler.invokeDefault(proxy, method, arguments);
                }
                throw new AssertionError("Unexpected level access: " + method);
            }
        });
    }

    public void setState(Vector3i position, BlockState state) {
        BlockState previous = this.state(position);
        this.states.put(position, state);
        boolean hive = state.getType() == BlockTypes.BEEHIVE || state.getType() == BlockTypes.BEE_NEST;
        if (hive && !this.blockEntities.containsKey(position)) {
            Chunk chunk = InterfaceProxy.create(Chunk.class, Map.of("getLevel", this.level));
            this.blockEntities.put(position, new BeehiveBlockEntity(BlockEntityTypes.BEEHIVE, chunk, position));
        } else if (!hive && (previous.getType() == BlockTypes.BEEHIVE || previous.getType() == BlockTypes.BEE_NEST)) {
            this.blockEntities.remove(position);
        }
    }

    public void setBlockEntity(Vector3i position, BlockEntity entity) {
        this.blockEntities.put(position, entity);
    }

    public void setLiquid(Vector3i position, LiquidState liquid) {
        this.liquids.put(position, liquid);
    }

    public void unload(Vector3i position) {
        this.unloadedPositions.add(position);
    }

    public void obstruct(Vector3i position) {
        this.obstructedPositions.add(position);
    }

    public void enableNeighborUpdates(BlockType... types) {
        this.neighborUpdateTypes.addAll(List.of(types));
    }

    /** Registers a callback, replacing only the previous callback for the same event type. */
    public <E extends Event> void onEvent(Class<E> eventType, Consumer<E> listener) {
        this.eventListeners.put(eventType, event -> {
            if (eventType.isInstance(event)) {
                listener.accept(eventType.cast(event));
            }
        });
    }

    public BlockState state(Vector3i position) {
        return this.states.getOrDefault(position, BlockStates.AIR);
    }

    public Block block(Vector3i position) {
        BlockState state = this.state(position);
        BlockState secondary = this.secondaryState(position);
        LiquidState liquid = this.liquid(position);

        return InterfaceProxy.create(Block.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "getState" -> arguments == null || arguments.length == 0 || arguments[0] == BlockLayer.PRIMARY
                    ? state
                    : secondary;
            case "getSecondaryState" -> secondary;
            case "getLiquidLayer" -> state.getType().isLiquid()
                    ? BlockLayer.PRIMARY
                    : liquid.isEmpty() ? null
                    : BlockLayer.SECONDARY;
            case "getPosition" -> position;
            case "getLevel" -> this.level;
            case "getBlockLight" -> this.blockLight;
            case "getSkyLight" -> this.skyLight;
            case "getLiquid" -> liquid;
            case "refresh" -> this.block(position);
            case "getCollisionShape" -> this.registry.requireComponent(state.getType(), BlockComponents.GET_COLLISION_SHAPE)
                    .execute(state, BlockShapeContext.at(this.level, position), (CollisionContext) arguments[0]);
            case "getOutlineShape" -> this.registry.requireComponent(state.getType(), BlockComponents.GET_OUTLINE_SHAPE)
                    .execute(state, BlockShapeContext.at(this.level, position));
            case "getSide" -> this.block(((Direction) arguments[0]).relative(position));
            case "getSideState" -> {
                int step = arguments.length > 1 ? (Integer) arguments[1] : 1;
                Vector3i neighbor = position.add(((Direction) arguments[0]).getUnitVector().mul(step));
                yield arguments.length < 3 || arguments[2] == BlockLayer.PRIMARY
                        ? this.state(neighbor)
                        : this.secondaryState(neighbor);
            }
            case "isFaceSturdy" ->
                    BlockSupport.isFaceSturdy(this.level, position, (Direction) arguments[0], (SupportType) arguments[1]);
            case "getRelative" ->
                    this.block(position.add((Integer) arguments[0], (Integer) arguments[1], (Integer) arguments[2]));
            case "getRelativeState" ->
                    this.state(position.add((Integer) arguments[0], (Integer) arguments[1], (Integer) arguments[2]));
            case "getComponents" -> this.registry.requireComponents(state.getType());
            case "set" -> {
                this.setState(position, (BlockState) arguments[0]);
                yield null;
            }
            default -> {
                if (method.isDefault()) {
                    yield InvocationHandler.invokeDefault(proxy, method, arguments);
                }
                throw new AssertionError("Unexpected block access: " + method);
            }
        });
    }

    public Map<Vector3i, BlockState> getStates() {
        return Map.copyOf(this.states);
    }

    public List<Integer> getScheduledDelays() {
        return List.copyOf(this.scheduledDelays);
    }

    public List<GameEvent> getGameEvents() {
        return List.copyOf(this.gameEvents);
    }

    public Map<Vector3i, Integer> getScheduledUpdates() {
        return Map.copyOf(this.scheduledUpdates);
    }

    public List<Vector3i> getNeighborUpdates() {
        return List.copyOf(this.neighborUpdates);
    }

    public List<BlockEffectPlayback> getBlockEffects() {
        return List.copyOf(this.blockEffects);
    }

    public List<ParticleType> getParticles() {
        return List.copyOf(this.particles);
    }

    public List<ParticleEmitter> getParticleEmitters() {
        return List.copyOf(this.particleEmitters);
    }

    public List<Vector3f> getParticlePositions() {
        return List.copyOf(this.particlePositions);
    }

    public List<SoundType> getSounds() {
        return List.copyOf(this.sounds);
    }

    public List<SoundPlayback> getSoundPlaybacks() {
        return List.copyOf(this.soundPlaybacks);
    }

    public List<ItemStack> getDrops() {
        return List.copyOf(this.drops);
    }

    public <E extends Event> List<E> getEvents(Class<E> eventType) {
        return this.events.stream()
                .filter(eventType::isInstance)
                .map(eventType::cast)
                .toList();
    }

    private boolean applyState(Object[] arguments) {
        Vector3i position = position(arguments);
        int index = arguments[0] instanceof Vector3i ? 1 : 3;
        BlockLayer layer = arguments[index] instanceof BlockLayer requested ? requested : BlockLayer.PRIMARY;
        int stateIndex = index + (arguments[index] instanceof BlockLayer ? 1 : 0);
        BlockState state = (BlockState) arguments[stateIndex];
        int flags = arguments.length > stateIndex + 1 ? (Integer) arguments[stateIndex + 1] : BlockUpdateFlags.DEFAULT;

        BlockLayers before = new BlockLayers(this.state(position), this.secondaryState(position));
        BlockLayers after = BlockLayerRules.resolveReplacement(before, layer, state);
        if (after == null || before.equals(after)) {
            return false;
        }

        this.states.put(position, after.primary());
        this.secondaryStates.put(position, after.secondary());
        this.liquids.remove(position);

        if (BlockUpdateFlags.has(flags, BlockUpdateFlags.NEIGHBORS)) {
            this.updateNeighbors(position, before.primary().getType(), BlockUpdateFlags.has(flags, BlockUpdateFlags.MOVED_BY_PISTON));
        }

        return true;
    }

    private void updateNeighbors(Vector3i position, BlockType source, boolean movedByPiston) {
        this.neighborUpdates.add(position);
        for (Direction direction : Direction.values()) {
            this.neighborChanged(direction.relative(position), source, movedByPiston);
        }
    }

    private void neighborChanged(Vector3i position, BlockType source, boolean movedByPiston) {
        if (this.unloadedPositions.contains(position)) {
            return;
        }

        Block block = this.block(position);
        if (this.neighborUpdateTypes.contains(block.getState().getType())) {
            this.registry.requireComponent(block.getState().getType(), BlockComponents.ON_NEIGHBOUR_CHANGED)
                    .execute(block, source, movedByPiston);
        }
    }

    private LiquidState liquid(Vector3i position) {
        LiquidState override = this.liquids.get(position);
        if (override != null) {
            return override;
        }

        BlockState state = this.state(position);
        BlockState liquid = state.getType().isLiquid() ? state : this.secondaryState(position);
        return liquid.getType().isLiquid() ? liquid.getLiquidState() : LiquidState.empty();
    }

    private BlockState secondaryState(Vector3i position) {
        LiquidState override = this.liquids.get(position);
        if (override != null && !this.state(position).getType().isLiquid()) {
            return CloudLiquidState.toBlockState(override);
        }

        return this.secondaryStates.getOrDefault(position, BlockStates.AIR);
    }

    private static Vector3i position(Object[] arguments) {
        return arguments[0] instanceof Vector3i position
                ? position
                : Vector3i.from((Integer) arguments[0], (Integer) arguments[1], (Integer) arguments[2]);
    }

    public record BlockEffectPlayback(Vector3i position, BlockState state, BlockEffect effect) {
    }
}
