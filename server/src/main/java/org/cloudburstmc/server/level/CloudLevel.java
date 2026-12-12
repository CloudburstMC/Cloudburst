package org.cloudburstmc.server.level;

import com.google.common.base.Preconditions;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.RemovalListener;
import com.google.common.collect.ImmutableSet;
import com.google.inject.Inject;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.*;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import lombok.Getter;
import lombok.Synchronized;
import lombok.extern.log4j.Log4j2;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.BlockShapeContext;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.component.ComponentMap;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.entity.misc.ExperienceOrb;
import org.cloudburstmc.api.entity.misc.LightningBolt;
import org.cloudburstmc.api.event.block.*;
import org.cloudburstmc.api.event.entity.ExplosionPrimeEvent;
import org.cloudburstmc.api.event.level.*;
import org.cloudburstmc.api.event.player.PlayerInteractAction;
import org.cloudburstmc.api.event.player.PlayerInteractEvent;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.component.UseHandler;
import org.cloudburstmc.api.item.component.UseOnHandler;
import org.cloudburstmc.api.level.*;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.level.chunk.ChunkSection;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.level.particle.ParticleEmission;
import org.cloudburstmc.api.level.particle.ParticleEmitter;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.api.level.weather.ClientWeather;
import org.cloudburstmc.api.level.weather.Weather;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.registry.RegistryException;
import org.cloudburstmc.api.util.*;
import org.cloudburstmc.math.GenericMath;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.math.vector.Vector4i;
import org.cloudburstmc.protocol.bedrock.data.BlockSyncType;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.block.*;
import org.cloudburstmc.server.block.component.LiquidBlockHandlers;
import org.cloudburstmc.server.block.util.BlockShapeTransitions;
import org.cloudburstmc.server.blockentity.BaseBlockEntity;
import org.cloudburstmc.server.blockentity.UnknownBlockEntity;
import org.cloudburstmc.server.configuration.LevelConfiguration;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.misc.EntityExperienceOrb;
import org.cloudburstmc.server.entity.misc.EntityFallingBlock;
import org.cloudburstmc.server.entity.projectile.EntityArrow;
import org.cloudburstmc.server.inject.LevelModule;
import org.cloudburstmc.server.item.ToolUtils;
import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.cloudburstmc.server.level.chunk.CloudChunkSection;
import org.cloudburstmc.server.level.collision.CloudVoxelShapes;
import org.cloudburstmc.server.level.collision.CollisionEngine;
import org.cloudburstmc.server.level.gameevent.GameEventDispatcher;
import org.cloudburstmc.server.level.gamerule.CloudGameRules;
import org.cloudburstmc.server.level.generator.BlockStateRegion;
import org.cloudburstmc.server.level.generator.Generator;
import org.cloudburstmc.server.level.generator.PluginChunkGenerator;
import org.cloudburstmc.server.level.light.*;
import org.cloudburstmc.server.level.manager.LevelChunkManager;
import org.cloudburstmc.server.level.provider.LevelProvider;
import org.cloudburstmc.server.level.update.BlockEventQueue;
import org.cloudburstmc.server.level.update.LevelBlockUpdates;
import org.cloudburstmc.server.level.weather.PrecipitationHandler;
import org.cloudburstmc.server.math.MathHelper;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;
import org.cloudburstmc.server.network.LevelTimePacketFactory;
import org.cloudburstmc.server.network.ParticlePacketFactory;
import org.cloudburstmc.server.network.SoundDispatcher;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.registry.CloudItemRegistry;
import org.cloudburstmc.server.scheduler.BlockUpdateScheduler;
import org.cloudburstmc.server.utils.BlockUpdateEntry;

import java.awt.*;
import java.io.IOException;
import java.util.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.LongPredicate;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

import static com.google.common.base.Preconditions.*;

@Log4j2
public class CloudLevel implements Level, BlockStateRegion {

    public static final int DIMENSION_OVERWORLD = 0;
    public static final int DIMENSION_NETHER = 1;
    public static final int DIMENSION_THE_END = 2;

    private final Set<BlockEntity> blockEntities = Collections.newSetFromMap(new IdentityHashMap<>());

    private final Long2ObjectOpenHashMap<CloudPlayer> players = new Long2ObjectOpenHashMap<>();

    private final ConcurrentHashMap<Long, Entity> entities = new ConcurrentHashMap<>();
    private static final RemovalListener<Long, ByteBuf> cacheRemover = notification -> notification.getValue().release();

    private final ConcurrentLinkedQueue<BlockEntity> updateBlockEntities = new ConcurrentLinkedQueue<>();

    private final CloudServer server;

    private LevelProvider provider;

    private final EntityTickList updateEntities = new EntityTickList();

    private final Long2ObjectOpenHashMap<Deque<BedrockPacket>> chunkPackets = new Long2ObjectOpenHashMap<>();
    private final Set<BaseBlockEntity> pendingBlockEntitySync = new LinkedHashSet<>();
    private final LevelBlockUpdates blockUpdates;
    private final BlockEventQueue blockEvents = new BlockEventQueue();

    @Getter
    private boolean handlingTick;
    private final GameEventDispatcher gameEventDispatcher = new GameEventDispatcher(this);
    private @Nullable PendingSync pendingSync;

    private int skyDarkness;
    private final BlockChangeJournal blockChanges = new BlockChangeJournal();
    private final Long2ObjectMap<IntSet> lightQueue = new Long2ObjectOpenHashMap<>();

    @Getter
    private final BlockUpdateScheduler blockUpdateQueue;
    @Getter
    private final BlockUpdateScheduler liquidUpdateQueue;

    private boolean autoSave;

    //private BlockMetadataStore blockMetadata;


    private final Long2IntMap chunkTickList = new Long2IntOpenHashMap();

    private final RandomGenerator random = RandomGenerator.getDefault();
    private @Nullable List<DroppedItem> capturedBlockDrops;
    private int updateLCG = this.random.nextInt();

    private static final int LCG_CONSTANT = 1013904223;
    private final String id;

    private double lastTickDuration;

    private final Long2ObjectOpenHashMap<Set<Player>> chunkPlayers = new Long2ObjectOpenHashMap<>();
    private final Cache<Long, ByteBuf> chunkCache = CacheBuilder.newBuilder()
            .softValues()
            .removalListener(cacheRemover)
            .build();
    private final LevelChunkManager chunkManager;
    private final LightScheduler lightScheduler;
    private final CloudLevelData levelData;
    private final Generator generator;
    private final @Nullable CloudWorldClock daylightClock;
    private final CollisionEngine collisionEngine;
    private final EndFightManager endFight;

    @Getter
    private volatile ClientWeather clientWeather = ClientWeather.INHERIT;

    @Inject
    CloudBlockRegistry blockRegistry;

    @Inject
    CloudItemRegistry itemRegistry;

    @Inject
    CloudEntityRegistry entityRegistry;

    @Inject
    CloudLevel(CloudServer server, String id, LevelProvider levelProvider, CloudLevelData levelData, Generator generator) {
        this.id = id;
        //this.blockMetadata = new BlockMetadataStore(this);
        this.server = server;
        this.server.getConfig().initializeLevelConfiguration(id);
        this.autoSave = server.getAutoSave();
        this.provider = levelProvider;
        this.levelData = levelData;
        this.daylightClock = levelData.getDimension() == DIMENSION_OVERWORLD ? new CloudWorldClock(this, levelData.getClock()) : null;

        this.generator = generator;

        if (this.levelData.getRainTime() <= 0) {
            this.levelData.setRainTime(this.sampleRainTime(this.levelData.getRainLevel() > 0));
        }

        if (this.levelData.getLightningTime() <= 0) {
            this.levelData.setLightningTime(this.sampleThunderTime(this.levelData.getLightningLevel() > 0));
        }

        this.chunkTickList.clear();
        this.chunkManager = new LevelChunkManager(this);
        this.lightScheduler = new LightScheduler(new CloudLevelLightView(this.server.getBlockRegistry(),
                this.getMinHeight(), this.getMaxHeight(), this.getDimension() == DIMENSION_OVERWORLD,
                this.chunkManager::getChunkForLighting), this.chunkManager.getScheduler()::scheduleLight
        );
        this.collisionEngine = new CollisionEngine(this);
        this.endFight = this.getDimension() == DIMENSION_THE_END
                ? new EndFightManager(this, this.levelData.getEndFightData())
                : null;

        LongPredicate loadedChunk = this.chunkManager::isChunkLoaded;
        this.blockUpdateQueue = new BlockUpdateScheduler(this.levelData.getGameTime(), loadedChunk, this::tickBlock, this::markTicksChanged);
        this.liquidUpdateQueue = new BlockUpdateScheduler(this.levelData.getGameTime(), loadedChunk, this::tickLiquid, this::markTicksChanged);
        this.blockUpdates = new LevelBlockUpdates(this, new LevelStorage(), this.getConfiguration().getLevel().getMaxChainedNeighborUpdates());

        this.updateSkyBrightness();
    }

    public static CloudLevel create(CloudServer server, String id, LevelProvider provider, CloudLevelData data) {
        Generator generator = server.getGeneratorRegistry()
                .getGeneratorFactory(data.getGenerator())
                .create(data.getSeed(), data.getGeneratorOptions());
        return server.getInjector()
                .createChildInjector(new LevelModule(id, provider, data, generator))
                .getInstance(CloudLevel.class);
    }

    public double getLastTickDuration() {
        return this.lastTickDuration;
    }

    public RandomGenerator getRandom() {
        return this.random;
    }

    public void setLastTickDuration(double lastTickDuration) {
        this.lastTickDuration = lastTickDuration;
    }

    public EndFightManager getEndFight() {
        return Objects.requireNonNull(this.endFight, "End fight is only available in the End dimension");
    }

    @Override
    public @Nullable EndFightManager getDragonBattle() {
        return this.endFight;
    }

    /*public BlockMetadataStore getBlockMetadata() {
        return this.blockMetadata;
    }*/

    public void init() {
    }

    public LevelConfiguration getConfiguration() {
        return this.server.getConfig().getLevelConfiguration(this.id);
    }

    public int getWaterOverLavaFlowSpeed() {
        return this.getConfiguration().getLevel().getWaterOverLavaFlowSpeed();
    }

    public CloudServer getServer() {
        return server;
    }

    final public LevelProvider getProvider() {
        return this.provider;
    }

    public final String getId() {
        return this.id;
    }

    public void close() {
        this.lightScheduler.close();
        this.save(true, true);

        try {
            this.provider.close();
        } catch (IOException e) {
            throw new LevelException("Error occurred whilst closing level", e);
        }

        this.provider = null;
        // this.blockMetadata = null;
    }

    @Override
    public void playSound(Vector3f position, SoundPlayback playback) {
        SoundDispatcher.play(this, position, null, playback, packet -> CloudServer.broadcastPacket(this.getPlayers().values().toArray(Player[]::new), packet));
    }

    @Override
    public void playSound(Vector3f position, SoundPlayback playback, Player... players) {
        Objects.requireNonNull(players, "players");
        SoundDispatcher.play(this, position, null, playback, packet -> CloudServer.broadcastPacket(players, packet));
    }

    public void playEntitySound(Entity source, Vector3f position, SoundPlayback playback) {
        SoundDispatcher.play(this, position, source, playback, packet -> this.addChunkPacket(position, packet));
    }

    public void addLevelSoundEvent(Vector3f pos, SoundEvent event, int data, EntityType<?> type) {
        addLevelSoundEvent(pos, event, data, type, false, false);
    }

    public void addLevelSoundEvent(Vector3f pos, SoundEvent event, int data, EntityType<?> type, boolean isBaby, boolean isGlobal) {
        addLevelSoundEvent(pos, event, data, type.getId(), isBaby, isGlobal);
    }

    public void addLevelSoundEvent(Vector3i pos, SoundEvent event) {
        this.addLevelSoundEvent(pos.toFloat().add(0.5, 0.5, 0.5), event);
    }

    public void addLevelSoundEvent(Vector3f pos, SoundEvent event) {
        this.addLevelSoundEvent(pos, event, -1);
    }

    public void addLevelSoundEvent(Vector3i pos, SoundEvent event, int data) {
        this.addLevelSoundEvent(Vector3f.from(pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f), event, data,
                Identifier.EMPTY, false, false);
    }

    /**
     * Broadcasts sound to players
     *
     * @param pos   position where sound should be played
     * @param event ID of the sound from {@link SoundEvent}
     * @param data  generic data that can affect sound
     */
    public void addLevelSoundEvent(Vector3f pos, SoundEvent event, int data) {
        this.addLevelSoundEvent(pos, event, data, Identifier.EMPTY, false, false);
    }

    @Override
    public void spawnParticle(ParticleEmission emission, Vector3f position) {
        for (LevelEventPacket packet : particlePackets(emission, position)) {
            this.addChunkPacket(packet.getPosition(), packet);
        }
    }

    @Override
    public void spawnParticle(ParticleEmission emission, Vector3f position, Player... players) {
        Objects.requireNonNull(players, "players");
        List<LevelEventPacket> packets = particlePackets(emission, position);
        CloudServer.broadcastPackets(players, packets.toArray(BedrockPacket[]::new));
    }

    @Override
    public void spawnParticleEffect(ParticleEmitter emitter, Vector3f position) {
        Vector3f origin = emitterOrigin(emitter, position);
        this.addChunkPacket(origin, ParticlePacketFactory.emitter(emitter, position, this.getDimension()));
    }

    @Override
    public void spawnParticleEffect(ParticleEmitter emitter, Vector3f position, Player... players) {
        Objects.requireNonNull(players, "players");
        emitterOrigin(emitter, position);
        CloudServer.broadcastPacket(players, ParticlePacketFactory.emitter(emitter, position, this.getDimension()));
    }

    private static List<LevelEventPacket> particlePackets(ParticleEmission emission, Vector3f position) {
        Objects.requireNonNull(emission, "emission");
        ParticlePacketFactory.validatePosition(position);

        LevelEventPacket prototype = ParticlePacketFactory.builtIn(emission.options(), position);
        List<LevelEventPacket> packets = new ArrayList<>(emission.count());
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int index = 0; index < emission.count(); index++) {
            Vector3f spread = emission.spread();
            Vector3f location = position.add(
                    random.nextGaussian() * spread.getX(),
                    random.nextGaussian() * spread.getY(),
                    random.nextGaussian() * spread.getZ());
            ParticlePacketFactory.validatePosition(location);
            LevelEventPacket packet = prototype.clone();
            packet.setPosition(location);
            packets.add(packet);
        }

        return packets;
    }

    private Vector3f emitterOrigin(ParticleEmitter emitter, Vector3f position) {
        Objects.requireNonNull(emitter, "emitter");
        ParticlePacketFactory.validatePosition(position);
        Entity attachment = emitter.attachment();
        if (attachment == null) {
            return position;
        }

        if (attachment.getLevel() != this) {
            throw new IllegalArgumentException("Particle attachment must belong to this level");
        }

        Vector3f origin = attachment.getPosition().add(position);
        ParticlePacketFactory.validatePosition(origin);
        return origin;
    }

    public boolean getAutoSave() {
        return this.autoSave;
    }

    public void setAutoSave(boolean autoSave) {
        this.autoSave = autoSave;
    }

    @Override
    public Set<CloudPlayer> getChunkPlayers(int chunkX, int chunkZ) {
        ImmutableSet.Builder<CloudPlayer> players = ImmutableSet.builder();
        for (CloudPlayer player : this.players.values()) {
            if (player.isChunkInView(chunkX, chunkZ)) {
                players.add(player);
            }
        }
        return players.build();
    }

    public void addLevelSoundEvent(Vector3f pos, SoundEvent event, int data, Identifier identifier, boolean isBaby, boolean isGlobal) {
        LevelSoundEventPacket packet = new LevelSoundEventPacket();
        packet.setSound(event);
        packet.setExtraData(data);
        packet.setIdentifier(identifier.toString());
        packet.setPosition(pos);
        packet.setRelativeVolumeDisabled(isGlobal);
        packet.setBabySound(isBaby);

        this.addChunkPacket(pos, packet);
    }

    public void addLevelEvent(Vector3f position, LevelEvent event, int data) {
        LevelEventPacket packet = new LevelEventPacket();
        packet.setType(event);
        packet.setPosition(position);
        packet.setData(data);
        this.addChunkPacket(position, packet);
    }

    private boolean doWeatherCycle() {
        return this.getGameRules().get(GameRules.DO_WEATHER_CYCLE);
    }

    public void sendTime(CloudPlayer player) {
        if (player.isConnected()) {
            player.sendPacket(LevelTimePacketFactory.time(player));
        }
    }

    public void sendTime() {
        for (CloudPlayer player : this.players.values()) {
            this.sendTime(player);
        }
    }

    public void synchronizeDaylightSettings() {
        for (CloudPlayer player : this.players.values()) {
            player.sendPacket(LevelTimePacketFactory.daylightRule(player));
        }
        this.sendTime();
    }

    @Override
    public CloudGameRules getGameRules() {
        return this.levelData.getGameRules();
    }

    public void addChunkPacket(Vector3i pos, BedrockPacket packet) {
        addChunkPacket(pos.getX() >> 4, pos.getZ() >> 4, packet);
    }

    public void addChunkPacket(Vector3f pos, BedrockPacket packet) {
        addChunkPacket(pos.getFloorX() >> 4, pos.getFloorZ() >> 4, packet);
    }

    public void addChunkPacket(int chunkX, int chunkZ, BedrockPacket packet) {
        long index = CloudChunk.key(chunkX, chunkZ);

        synchronized (chunkPackets) {
            Deque<BedrockPacket> packets = chunkPackets.computeIfAbsent(index, i -> new ArrayDeque<>());
            packets.add(packet);
        }
    }

    public void queueBlockEntitySync(BaseBlockEntity entity) {
        Preconditions.checkArgument(entity.getLevel() == this, "BlockEntity is not in this level");
        this.pendingBlockEntitySync.add(entity);
    }

    public void sendBlockEntityUpdate(BaseBlockEntity entity, CloudPlayer player) {
        if (!entity.isClosed() && entity.getLevel() == this && player.getLevel() == this) {
            player.sendPacket(entity.createUpdatePacket());
        }
    }

    private void flushBlockEntitySync() {
        if (this.pendingBlockEntitySync.isEmpty()) {
            return;
        }

        List<BaseBlockEntity> entities = List.copyOf(this.pendingBlockEntitySync);
        this.pendingBlockEntitySync.clear();
        for (BaseBlockEntity entity : entities) {
            if (entity.isClosed()) {
                continue;
            }

            Vector3i position = entity.getPosition();
            Set<CloudPlayer> viewers = this.getChunkPlayers(position.getX() >> 4, position.getZ() >> 4);
            if (viewers.isEmpty() || !entity.isValid()) {
                continue;
            }

            for (CloudPlayer viewer : viewers) {
                if (viewer.isSpawned()) {
                    this.sendBlockEntityUpdate(entity, viewer);
                }
            }
            entity.afterClientSync();
        }
    }

    public void doTick(int currentTick) {
        this.updateQueuedLight();

        this.levelData.tick();

        if (this.getGameTime() % 20 == 0 || this.daylightClock != null && !this.daylightClock.isPaused() && this.daylightClock.getRate() != 1 && this.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE)) {
            this.sendTime();
        }

        if (this.getDimension() == DIMENSION_OVERWORLD && this.doWeatherCycle()) {
            this.tickWeather();
        }

        this.checkSleep();
        this.updateSkyBrightness();
        if (this.endFight != null) {
            this.endFight.tick();
        }

        int maxBlockTicks = this.getConfiguration().getLevel().getMaxBlockTicks();
        int maxLiquidTicks = this.getConfiguration().getLevel().getMaxLiquidTicks();
        this.chunkManager.promoteReadyChunks();
        this.handlingTick = true;
        this.blockUpdateQueue.tick(this.getGameTime(), maxBlockTicks);

        this.liquidUpdateQueue.tick(this.getGameTime(), maxLiquidTicks);
        this.handlingTick = false;

        this.tickChunks();

        this.runBlockEvents();

        if (!this.updateEntities.isEmpty()) {
            this.updateEntities.forEach(entity -> {
                if (!(entity instanceof CloudEntity tickingEntity) || !tickingEntity.tick(currentTick)) {
                    this.updateEntities.remove(entity);
                }
            });
        }

        this.updateBlockEntities.removeIf(blockEntity -> blockEntity.isClosed() || !blockEntity.onUpdate());

        this.flushBlockChanges();

        this.flushBlockEntitySync();

        synchronized (chunkPackets) {
            for (long index : this.chunkPackets.keySet()) {
                CloudChunk chunk = this.getLoadedChunk(index);

                Set<CloudPlayer> viewers;
                if (chunk == null || (viewers = chunk.getViewers()).isEmpty()) {
                    // Chunk is unloaded.
                    continue;
                }

                for (BedrockPacket packet : this.chunkPackets.get(index)) {
                    CloudServer.broadcastPacket(viewers, packet);
                }
            }
            this.chunkPackets.clear();
        }

        if (this.levelData.getGameRules().isDirty()) {
            for (CloudPlayer player : this.players.values()) {
                player.sendPacket(LevelTimePacketFactory.gameRules(player));
            }
            this.sendTime();
            this.levelData.getGameRules().markClean();
        }
    }

    private void performThunder(Chunk chunk) {
        if (LevelSpatialQueries.cardinalChunksLoaded(chunk.getX(), chunk.getZ(), this.chunkManager::isChunkLoaded)) return;
        if (this.random.nextInt(10000) == 0) {
            int LCG = this.getUpdateLCG() >> 2;

            int chunkX = chunk.getX() * 16;
            int chunkZ = chunk.getZ() * 16;
            Vector3f vector = this.adjustPosToNearbyEntity(Vector3f.from(chunkX + (LCG & 0xf), 0, chunkZ + (LCG >> 8 & 0xf)));

            BlockType blockType = chunk.getBlockState(vector.getFloorX() & 0xf, vector.getFloorY(), vector.getFloorZ() & 0xf).getType();
            if (blockType != BlockTypes.TALL_GRASS && !blockType.isLiquid())
                vector = vector.add(0, 1, 0);

            this.strikeLightning(vector);
        }
    }

    public void checkSleep() {
        if (this.daylightClock == null || this.players.isEmpty()) {
            return;
        }

        int active = 0;
        int deepSleepers = 0;
        for (CloudPlayer player : this.players.values()) {
            if (!player.isSpectator()) {
                active++;
                if (player.isSleepingLongEnough()) {
                    deepSleepers++;
                }
            }
        }

        int percentage = this.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        int required = Math.max(1, (int) Math.ceil(active * (double) percentage / 100));
        if (deepSleepers < required) {
            return;
        }

        boolean wakePlayers = true;
        if (this.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE)) {
            long untilMorning = DayCycle.TICKS_PER_DAY - this.daylightClock.getTimeOfDay();
            wakePlayers = this.daylightClock.skipTicks(untilMorning, TimeSkipReason.NIGHT_SKIP);
        }

        if (wakePlayers) {
            for (CloudPlayer player : this.players.values()) {
                if (player.isSleeping()) {
                    player.stopSleep();
                }
            }
        }

        if (this.doWeatherCycle() && (this.isRaining() || this.levelData.getLightningLevel() > 0)) {
            this.changeWeather(Weather.CLEAR, 0, WeatherChangeCause.SLEEP);
        }
    }

    public Vector3f adjustPosToNearbyEntity(Vector3f pos) {
        pos = Vector3f.from(pos.getX(), this.getHighestBlockAt(pos.getFloorX(), pos.getFloorZ()), pos.getZ());
        BoundingBox boundingBox = new BoundingBox(pos, Vector3f.from(pos.getX(), 255, pos.getZ())).inflate(3, 3, 3);
        List<Entity> list = new ArrayList<>();

        for (Entity entity : this.getCollidingEntities(boundingBox)) {
            if (entity.isAlive() && canBlockSeeSky(entity.getPosition())) {
                list.add(entity);
            }
        }

        if (!list.isEmpty()) {
            return list.get(this.random.nextInt(list.size())).getPosition();
        } else {
            if (pos.getY() == -1) {
                pos = pos.add(0, 2, 0);
            }

            return pos;
        }
    }

    public void sendBlocks(Player[] target, Block[] blocks) {
        this.sendBlocks(target, blocks, Collections.emptySet());
    }

    public void sendBlocks(Player[] target, Block[] blocks, Set<UpdateBlockPacket.Flag> flags) {
        BlockUpdateBatch batch;
        try {
            batch = BlockUpdateBatch.capture(blocks, flags, this::getClientBlockState, BlockPalette.INSTANCE.network()::getDefinition);
        } catch (RegistryException exception) {
            throw new IllegalStateException("Unable to create block updates in " + getName(), exception);
        }
        batch.deliver(target, (recipient, packet) -> ((CloudPlayer) recipient).sendPacket(packet));
    }

    /**
     * Returns the primary state clients see at a block, which a block entity may replace.
     */
    private BlockState getClientBlockState(Block block) {
        BlockState shown = this.getLoadedBlockEntity(block.getPosition()) instanceof BaseBlockEntity entity && !entity.isClosed()
                ? entity.getClientBlockState()
                : null;
        return shown != null ? shown : block.getState();
    }

    public boolean save() {
        return this.save(false);
    }

    public boolean save(boolean force) {
        return this.save(force, false);
    }

    private boolean save(boolean force, boolean sync) {
        if (!this.getAutoSave() && !force) {
            return false;
        }

        this.server.getEventManager().fire(new LevelSaveEvent(this));

        CompletableFuture<Void> chunksFuture = this.saveChunks();
        CompletableFuture<Void> dataFuture = this.provider.saveLevelData(this.levelData);

        if (sync) {
            chunksFuture.join();
            dataFuture.join();
        }

        return true;
    }

    public CompletableFuture<Void> saveChunks() {
        return this.chunkManager.saveChunks();
    }

    private void tickChunks() {
        LevelConfiguration.ChunkTicking settings = this.getConfiguration().getChunkTicking();
        int chunksPerTick = settings.perTick();
        int tickRadius = Math.min(this.server.getViewDistance(), this.server.getSimulationDistance());

        if (chunksPerTick <= 0 || this.players.isEmpty()) {
            this.chunkTickList.clear();
            return;
        }

        int chunksPerLoader = Math.clamp((int) (((double) (chunksPerTick - this.players.size()) / this.players.size() + 0.5)), 1, 200);
        int randRange = 3 + chunksPerLoader / 30;
        randRange = Math.min(randRange, tickRadius);

        for (CloudPlayer player : this.players.values()) {
            int chunkX = (int) player.getX() >> 4;
            int chunkZ = (int) player.getZ() >> 4;

            long index = CloudChunk.key(chunkX, chunkZ);
            int existingLoaders = Math.max(0, this.chunkTickList.getOrDefault(index, 0));
            this.chunkTickList.put(index, existingLoaders + 1);
            for (int chunk = 0; chunk < chunksPerLoader; ++chunk) {
                int dx = this.random.nextInt(2 * randRange) - randRange;
                int dz = this.random.nextInt(2 * randRange) - randRange;
                long hash = CloudChunk.key(dx + chunkX, dz + chunkZ);
                if (!this.chunkTickList.containsKey(hash) && this.chunkManager.isChunkLoaded(hash)) {
                    this.chunkTickList.put(hash, -1);
                }
            }
        }

        if (!chunkTickList.isEmpty()) {
            ObjectIterator<Long2IntMap.Entry> iter = chunkTickList.long2IntEntrySet().iterator();
            while (iter.hasNext()) {
                Long2IntMap.Entry entry = iter.next();
                long index = entry.getLongKey();
                if (!LevelSpatialQueries.cardinalChunksLoaded(CloudChunk.fromKeyX(index), CloudChunk.fromKeyZ(index),
                        this.chunkManager::isChunkLoaded)) {
                    iter.remove();
                    continue;
                }

                int loaders = entry.getIntValue();

                int chunkX = CloudChunk.fromKeyX(index);
                int chunkZ = CloudChunk.fromKeyZ(index);

                Chunk chunk;
                if ((chunk = this.getLoadedChunk(chunkX, chunkZ)) == null) {
                    iter.remove();
                    continue;
                } else if (loaders <= 0) {
                    iter.remove();
                }

                chunk.getEntities().forEach(this::scheduleEntityUpdate);

                int tickSpeed = getGameRules().get(GameRules.RANDOM_TICK_SPEED);

                if (tickSpeed > 0) {
                    ChunkSection[] sections = chunk.getSections();
                    int minHeight = this.getMinHeight();
                    int baseWorldX = chunkX << 4;
                    int baseWorldZ = chunkZ << 4;
                    RandomGenerator rng = this.random;

                    for (int i = 0; i < tickSpeed; i++) {
                        if (rng.nextInt(48) == 0) {
                            PrecipitationHandler.tickColumn(this, baseWorldX + rng.nextInt(16), baseWorldZ + rng.nextInt(16));
                        }
                    }

                    for (int sectionIdx = 0; sectionIdx < sections.length; sectionIdx++) {
                        CloudChunkSection section = (CloudChunkSection) sections[sectionIdx];
                        if (section == null || !section.isRandomlyTicking()) {
                            continue;
                        }

                        int sectionBaseY = (sectionIdx << 4) + minHeight;
                        for (int i = 0; i < tickSpeed; ++i) {
                            int blockIndex = rng.nextInt(CloudChunkSection.SIZE);
                            int lx = blockIndex >>> 8;
                            int ly = blockIndex & 15;
                            int lz = (blockIndex >>> 4) & 15;

                            BlockState state = section.getRandomTickingState(lx, ly, lz);
                            if (state == null) {
                                continue;
                            }

                            int worldX = baseWorldX + lx;
                            int worldY = sectionBaseY + ly;
                            int worldZ = baseWorldZ + lz;

                            ComponentMap behaviors = this.blockRegistry.requireComponents(state.getType());
                            TickBlockHandler randomTick = behaviors.require(BlockComponents.ON_RANDOM_TICK);

                            Block block = new CloudBlock(
                                    this,
                                    Vector3i.from(worldX, worldY, worldZ),
                                    new BlockState[]{state, section.getBlockState(lx, ly, lz, BlockLayer.SECONDARY)}
                            );

                            randomTick.execute(block, rng);
                        }
                    }
                }
            }
        }

        if (settings.clearTickList()) {
            this.chunkTickList.clear();
        }
    }

    /**
     * Updates the shapes of the six neighbors of a position as if its state had just changed.
     *
     * @param position the position whose neighbors update
     * @param state    the state at the position
     * @param flags    the {@link BlockUpdateFlags} for any resulting changes
     */
    public void updateNeighbourShapes(Vector3i position, BlockState state, int flags) {
        this.blockUpdates.updateNeighbourShapes(position, state, flags, LevelBlockUpdates.UPDATE_LIMIT);
    }

    /**
     * Updates the shapes of the blocks that depend on a block without touching it.
     *
     * @param position the position of the block
     * @param state    the state of the block
     * @param flags    the {@link BlockUpdateFlags} for any resulting changes
     */
    public void updateIndirectNeighbourShapes(Vector3i position, BlockState state, int flags) {
        this.blockUpdates.updateIndirectNeighbourShapes(position, state, flags, LevelBlockUpdates.UPDATE_LIMIT);
    }

    /**
     * Returns the state a block would take at a position once every neighbor has updated its
     * shape. Nothing is stored.
     *
     * @param position the position
     * @param state    the state to update
     * @return the updated state, or air when the block cannot stay
     */
    public BlockState updateFromNeighbourShapes(Vector3i position, BlockState state) {
        return this.blockUpdates.updateFromNeighbourShapes(position, state);
    }

    /**
     * Stores the state a shape update returned, or destroys the block when it returned air.
     *
     * @param position the position
     * @param current  the state before the shape update
     * @param updated  the state the shape update returned
     * @param flags    the {@link BlockUpdateFlags}
     */
    public void updateOrDestroy(Vector3i position, BlockState current, BlockState updated, int flags) {
        this.blockUpdates.updateOrDestroy(position, current, updated, flags, LevelBlockUpdates.UPDATE_LIMIT);
    }

    /**
     * Breaks the block at a position as if it lost its support, leaving any liquid it held.
     *
     * @param position the position
     * @param drops    whether the block drops its loot
     * @return whether the block was removed
     */
    public boolean destroyBlock(Vector3i position, boolean drops) {
        return this.blockUpdates.destroyBlock(position, drops, LevelBlockUpdates.UPDATE_LIMIT);
    }

    @Override
    public void updateNeighborsAt(Vector3i position, BlockType source) {
        this.blockUpdates.updateNeighborsAt(position, source);
    }

    @Override
    public void updateNeighborsAtExceptFromFacing(Vector3i position, BlockType source, @Nullable Direction skip) {
        this.blockUpdates.updateNeighborsAtExceptFromFacing(position, source, skip);
    }

    @Override
    public void neighborChanged(Vector3i position, BlockType source) {
        this.blockUpdates.neighborChanged(position, source);
    }

    @Override
    public void neighborShapeChanged(Direction direction, Vector3i position, Vector3i neighborPosition, BlockState neighborState, int flags, int limit) {
        this.blockUpdates.neighborShapeChanged(direction, position, neighborPosition, neighborState, flags, limit);
    }

    @Override
    public void updateNeighbourForOutputSignal(Vector3i position, BlockType source) {
        this.blockUpdates.updateNeighbourForOutputSignal(position, source);
    }

    @Override
    public void blockEvent(Vector3i position, BlockType type, int event, int data) {
        this.blockEvents.add(new BlockEventQueue.BlockEvent(position, this.blockRegistry.baseType(type), event, data));
    }

    private void runBlockEvents() {
        this.blockEvents.run(this::isChunkLoaded, event -> {
            Block block = this.getBlock(event.position());
            if (!this.blockRegistry.sameBlock(block.getState().getType(), event.type())) {
                return;
            }

            block.requireComponent(BlockComponents.ON_BLOCK_EVENT).execute(block, event.event(), event.data());
        });
    }

    @Override
    public void scheduleUpdate(Vector3i position, BlockType type, int delay, TickPriority priority) {
        if (!this.isChunkLoaded(position)) {
            return;
        }

        this.blockUpdateQueue.add(BlockUpdateEntry.of(position, this.blockRegistry.baseType(type), (long) delay + this.getGameTime(), priority));
    }

    public void registerTickContainers(long chunkKey) {
        this.blockUpdateQueue.registerTickContainer(chunkKey);
        this.liquidUpdateQueue.registerTickContainer(chunkKey);
    }

    public void unregisterTickContainers(long chunkKey) {
        this.blockUpdateQueue.unregisterTickContainer(chunkKey);
        this.liquidUpdateQueue.unregisterTickContainer(chunkKey);
    }

    public void removeTickContainers(long chunkKey) {
        this.blockUpdateQueue.removeTickContainer(chunkKey);
        this.liquidUpdateQueue.removeTickContainer(chunkKey);
    }

    private void markTicksChanged(long chunkKey) {
        CloudChunk chunk = this.chunkManager.getLoadedChunk(chunkKey);
        if (chunk != null) {
            chunk.markUnsaved();
        }
    }

    @Override
    public void cancelScheduledUpdate(Vector3i position, BlockType type) {
        this.blockUpdateQueue.remove(BlockUpdateEntry.probe(position, this.blockRegistry.baseType(type)));
    }

    @Override
    public boolean isUpdateScheduled(Vector3i pos, BlockType type) {
        return this.blockUpdateQueue.contains(BlockUpdateEntry.probe(pos, this.blockRegistry.baseType(type)));
    }

    @Override
    public boolean willUpdateThisTick(Vector3i pos, BlockType type) {
        return this.blockUpdateQueue.willTickThisTick(pos, this.blockRegistry.baseType(type));
    }

    public Set<BlockUpdateEntry> getPendingBlockUpdates(CloudChunk chunk) {
        int minX = (chunk.getX() << 4) - 2;
        int maxX = minX + 16 + 2;
        int minZ = (chunk.getZ() << 4) - 2;
        int maxZ = minZ + 16 + 2;

        return this.getPendingBlockUpdates(new BoundingBox(minX, getMinHeight(), minZ, maxX, getMaxHeight(), maxZ));
    }

    public Set<BlockUpdateEntry> getPendingBlockUpdates(BoundingBox boundingBox) {
        Set<BlockUpdateEntry> result = new HashSet<>();
        Set<BlockUpdateEntry> blockTicks = this.blockUpdateQueue.getPendingBlockUpdates(boundingBox);
        Set<BlockUpdateEntry> liquidTicks = this.liquidUpdateQueue.getPendingBlockUpdates(boundingBox);

        if (blockTicks != null) {
            result.addAll(blockTicks);
        }

        if (liquidTicks != null) {
            result.addAll(liquidTicks);
        }

        return result;
    }

    public void clearPendingBlockUpdates(BoundingBox boundingBox) {
        this.blockUpdateQueue.clearArea(boundingBox);
        this.liquidUpdateQueue.clearArea(boundingBox);
    }

    public void copyPendingBlockUpdates(BoundingBox boundingBox, Vector3i offset) {
        this.blockUpdateQueue.copyArea(boundingBox, offset);
        this.liquidUpdateQueue.copyArea(boundingBox, offset);
    }

    public boolean isFullBlock(Vector3i pos, BlockState state) {
        ComponentMap behaviors = this.blockRegistry.requireComponents(state.getType());
        VoxelShape shape = behaviors.require(BlockComponents.GET_COLLISION_SHAPE)
                .execute(state, BlockShapeContext.at(this, pos), CollisionContext.empty());
        return CloudVoxelShapes.isFullBlock(shape);
    }

    @Override
    public boolean hasCollision(@Nullable Entity entity, BoundingBox boundingBox, boolean includeEntities) {
        return this.collisionEngine.hasCollision(entity, boundingBox, includeEntities);
    }

    @Override
    public boolean hasBlockCollision(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.collisionEngine.hasBlockCollision(entity, boundingBox);
    }

    public boolean hasBlockCollision(@Nullable Entity entity, BlockState state, Vector3i position, BoundingBox boundingBox) {
        return this.collisionEngine.hasBlockCollision(entity, state, position, boundingBox);
    }

    public boolean collidesWithSuffocatingBlock(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.collisionEngine.collidesWithSuffocatingBlock(entity, boundingBox);
    }

    public Iterable<VoxelShape> getBlockCollisions(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.collisionEngine.getBlockCollisions(entity, boundingBox);
    }

    public Optional<Vector3i> findSupportingBlock(Entity entity, BoundingBox boundingBox) {
        return this.collisionEngine.findSupportingBlock(entity, boundingBox);
    }

    public List<VoxelShape> getEntityCollisions(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.collisionEngine.getEntityCollisions(entity, boundingBox);
    }

    public Vector3f collideBoundingBox(@Nullable Entity entity, Vector3f movement, BoundingBox boundingBox) {
        return this.collisionEngine.collideBoundingBox(entity, movement, boundingBox);
    }

    public Vector3f collideBoundingBox(@Nullable Entity entity, Vector3f movement, BoundingBox boundingBox,
                                       boolean includeEntities) {
        return this.collisionEngine.collideBoundingBox(entity, movement, boundingBox, includeEntities);
    }

    public Vector3f collideWithStep(@Nullable Entity entity, Vector3f movement, Vector3f clippedMovement,
                                    BoundingBox boundingBox, float maxStepHeight, boolean includeEntities) {
        return this.collisionEngine.collideWithStep(
                entity, movement, clippedMovement, boundingBox, maxStepHeight, includeEntities);
    }

    public void forEachLoadedBlockIntersecting(BoundingBox boundingBox, Consumer<Block> consumer) {
        int minX = GenericMath.floor(boundingBox.getMinX());
        int minY = GenericMath.floor(boundingBox.getMinY());
        int minZ = GenericMath.floor(boundingBox.getMinZ());
        int maxX = GenericMath.ceil(boundingBox.getMaxX());
        int maxY = GenericMath.ceil(boundingBox.getMaxY());
        int maxZ = GenericMath.ceil(boundingBox.getMaxZ());

        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    Block block = this.getLoadedBlock(x, y, z);
                    if (block != null && block.getState() != BlockStates.AIR && intersectsUnitBlock(boundingBox, x, y, z)) {
                        consumer.accept(block);
                    }
                }
            }
        }
    }

    public boolean hasLoadedBlockIntersecting(BoundingBox boundingBox, Predicate<Block> predicate) {
        int minX = GenericMath.floor(boundingBox.getMinX());
        int minY = GenericMath.floor(boundingBox.getMinY());
        int minZ = GenericMath.floor(boundingBox.getMinZ());
        int maxX = GenericMath.ceil(boundingBox.getMaxX());
        int maxY = GenericMath.ceil(boundingBox.getMaxY());
        int maxZ = GenericMath.ceil(boundingBox.getMaxZ());

        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    Block block = this.getLoadedBlock(x, y, z);
                    if (block != null && block.getState() != BlockStates.AIR
                            && intersectsUnitBlock(boundingBox, x, y, z)
                            && predicate.test(block)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    public void forEachBlockCollision(@Nullable Entity entity, BoundingBox boundingBox, Consumer<Block> consumer) {
        CollisionContext context = CollisionContext.of(entity);
        this.forEachLoadedBlockIntersecting(boundingBox, block -> {
            BlockState state = block.getState();
            Vector3i position = block.getPosition();
            VoxelShape collisionShape = block.requireComponent(BlockComponents.GET_COLLISION_SHAPE)
                    .execute(state, BlockShapeContext.at(this, position), context);
            if (!collisionShape.isEmpty() && collisionShape.overlaps(boundingBox, position.getX(), position.getY(), position.getZ())) {
                consumer.accept(block);
            }
        });
    }

    private static boolean intersectsUnitBlock(BoundingBox boundingBox, int x, int y, int z) {
        return boundingBox.getMaxX() > x
                && boundingBox.getMinX() < x + 1
                && boundingBox.getMaxY() > y
                && boundingBox.getMinY() < y + 1
                && boundingBox.getMaxZ() > z
                && boundingBox.getMinZ() < z + 1;
    }

    @Override
    public boolean hasEntityCollision(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.collisionEngine.hasEntityCollision(entity, boundingBox);
    }

    @Override
    public boolean hasEntityCollision(@Nullable Entity entity, VoxelShape shape, Vector3i position) {
        return this.collisionEngine.hasEntityCollision(entity, shape, position);
    }

    @Override
    public boolean hasPlacementObstruction(VoxelShape shape, Vector3i position) {
        return this.collisionEngine.hasPlacementObstruction(shape, position);
    }

    /**
     * Computes the sky darkening once at the start of every tick, so a change to the time or
     * the weather shows from the next tick.
     */
    private void updateSkyBrightness() {
        long daylightTicks = this.daylightClock == null ? 0 : this.daylightClock.getTotalTicks();
        this.skyDarkness = SkyLightEngine.skyDarkness(daylightTicks, this.levelData.getRainLevel(), this.levelData.getLightningLevel());
    }

    /**
     * Returns the sky light at a position after the darkening from time of day and weather,
     * which is zero in dimensions without a sky.
     *
     * @param pos the position
     * @return the effective sky brightness
     */
    public int getEffectiveSkyBrightness(Vector3i pos) {
        if (this.getDimension() != DIMENSION_OVERWORLD) {
            return 0;
        }

        return Math.max(this.getSkyLightAt(pos.getX(), pos.getY(), pos.getZ()) - this.skyDarkness, 0);
    }

    public int getFullLight(Vector3i pos) {
        Chunk chunk = this.getChunk(pos);
        int x = pos.getX() & 15;
        int z = pos.getZ() & 15;
        int sky = this.getDimension() == DIMENSION_OVERWORLD ? chunk.getSkyLight(x, pos.getY(), z) - this.skyDarkness : 0;
        return Math.max(chunk.getBlockLight(x, pos.getY(), z), Math.clamp(sky, 0, 15));
    }

    @Nullable
    public Block getLoadedBlock(int x, int y, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;

        Chunk chunk = this.getLoadedChunk(chunkX, chunkZ);

        if (this.isOutsideBuildHeight(y)) {
            return new CloudBlock(this, Vector3i.from(x, y, z), CloudBlock.EMPTY);
        }

        if (chunk == null) {
            return null;
        }

        return new CloudBlock(this, Vector3i.from(x, y, z),
                new BlockState[]{
                        chunk.getBlockState(x & 0xf, y, z & 0xf, BlockLayer.PRIMARY),
                        chunk.getBlockState(x & 0xf, y, z & 0xf, BlockLayer.SECONDARY)
                }
        );
    }

    @NonNull
    public Block getBlock(int x, int y, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;

        Chunk chunk = this.getChunk(chunkX, chunkZ);

        if (this.isOutsideBuildHeight(y)) {
            return new CloudBlock(this, Vector3i.from(x, y, z), BlockStates.EMPTY);
        }

        return new CloudBlock(this, Vector3i.from(x, y, z), new BlockState[]{
                chunk.getBlockState(x & 0xf, y, z & 0xf, BlockLayer.PRIMARY),
                chunk.getBlockState(x & 0xf, y, z & 0xf, BlockLayer.SECONDARY)
        });
    }

    /**
     * Requests initial lighting before a finished chunk is promoted.
     *
     * @param chunk the finished chunk
     * @return completion of initial lighting and its neighbour propagation
     */
    public CompletableFuture<Void> initializeChunkLight(CloudChunk chunk) {
        return this.lightScheduler.chunkLoaded(chunk.getX(), chunk.getZ());
    }

    /**
     * Queues a boundary refresh around an unloaded chunk.
     *
     * @param chunk the unloaded chunk
     */
    public void updateChunkLightBoundary(CloudChunk chunk) {
        this.lightScheduler.chunkUnloaded(chunk.getX(), chunk.getZ());
    }

    /**
     * Returns whether the light work handed to the background lane has finished. Block changes
     * made since the last tick are not handed over until the next tick starts.
     *
     * @return whether no light work is running or waiting
     */
    public boolean isLightIdle() {
        return this.lightScheduler.isIdle();
    }

    /**
     * Drains the queued block changes into the background light lane.
     * Propagation runs without blocking this thread.
     */
    private void updateQueuedLight() {
        this.lightScheduler.checkFailure();

        LongCollection changed;

        synchronized (this.lightQueue) {
            if (this.lightQueue.isEmpty()) {
                return;
            }

            changed = LightPositions.collectChanges(this.lightQueue, this.getMinHeight());
            this.lightQueue.clear();
        }

        this.lightScheduler.blocksChanged(changed);
    }

    @Synchronized("lightQueue")
    public void addLightUpdate(int x, int y, int z) {
        if (this.isOutsideBuildHeight(y)) {
            return;
        }

        long index = CloudChunk.key(x >> 4, z >> 4);
        this.lightQueue.computeIfAbsent(index, aLong -> new IntOpenHashSet())
                .add(CloudChunk.blockKeyWithLayer(x, y, z, BlockLayer.PRIMARY, this.getMinHeight()));
    }

    @Override
    public boolean setBlockState(Vector3i position, BlockState state) {
        return this.setBlockState(position.getX(), position.getY(), position.getZ(), BlockLayer.PRIMARY, state, BlockUpdateFlags.DEFAULT);
    }

    @Override
    public boolean setBlockState(int x, int y, int z, BlockState state) {
        return this.setBlockState(x, y, z, BlockLayer.PRIMARY, state, BlockUpdateFlags.DEFAULT);
    }

    @Override
    public boolean setBlockState(int x, int y, int z, BlockLayer layer, BlockState state) {
        return this.setBlockState(x, y, z, layer, state, BlockUpdateFlags.DEFAULT);
    }

    @Override
    public boolean setBlockState(int x, int y, int z, BlockLayer layer, BlockState state, int flags) {
        return this.blockUpdates.setBlockState(Vector3i.from(x, y, z), layer, state, flags, LevelBlockUpdates.UPDATE_LIMIT);
    }

    public boolean removeBlockForFallingEntity(Vector3i position, BlockState replacement, EntityFallingBlock entity) {
        return this.setBlockStateSynced(position, replacement, entity, BlockSyncType.CREATE);
    }

    public boolean placeBlocksFromFallingEntity(List<BlockChange> changes, EntityFallingBlock entity) {
        Set<Vector3i> positions = new HashSet<>();
        for (BlockChange change : changes) {
            Block target = change.block();
            Vector3i position = target.getPosition();
            if (target.getLevel() != this || this.isOutsideBuildHeight(position.getY()) || !positions.add(position)) {
                return false;
            }

            Block current = this.getBlock(position);
            if (current.getState() != target.getState() || current.getSecondaryState() != target.getSecondaryState()) {
                return false;
            }
        }

        return this.blockUpdates.batch(() -> {
            BlockChange landing = changes.getFirst();
            if (!this.setBlockStateSynced(landing.block().getPosition(), landing.newState(), entity, BlockSyncType.DESTROY)) {
                return false;
            }

            for (int index = 1; index < changes.size(); index++) {
                BlockChange change = changes.get(index);
                this.setBlockState(change.block().getPosition(), change.newState());
            }

            return true;
        });
    }

    private boolean setBlockStateSynced(Vector3i position, BlockState state, EntityFallingBlock entity,
                                        BlockSyncType syncType) {
        PendingSync previous = this.pendingSync;
        this.pendingSync = new PendingSync(position, Objects.requireNonNull(entity, "entity"),
                Objects.requireNonNull(syncType, "syncType"));
        try {
            return this.setBlockState(position, state);
        } finally {
            this.pendingSync = previous;
        }
    }

    private boolean affectsLight(BlockLayers oldLayers, BlockLayers newLayers) {
        return LightOcclusion.affectsLight(this.blockRegistry, oldLayers.primary(), newLayers.primary())
                || LightOcclusion.affectsLight(this.blockRegistry, oldLayers.secondary(), newLayers.secondary());
    }

    @Override
    public void batchBlockUpdates(Runnable action) {
        Objects.requireNonNull(action, "action");
        this.blockUpdates.batch(() -> {
            action.run();
            return null;
        });
    }

    @Override
    public void sendGameEvent(GameEvent event, Vector3f position, GameEventContext context) {
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(context, "context");
        this.gameEventDispatcher.post(event, position, context);
    }

    private record PendingSync(Vector3i position, EntityFallingBlock entity, BlockSyncType syncType) {
    }

    private final class LevelStorage implements LevelBlockUpdates.Storage {

        @Override
        public void store(Vector3i position, BlockLayers oldLayers, BlockLayers newLayers) {
            int x = position.getX();
            int y = position.getY();
            int z = position.getZ();
            Chunk chunk = CloudLevel.this.getChunk(x >> 4, z >> 4);
            if (oldLayers.primary() != newLayers.primary()) {
                chunk.setBlockState(x & 0xf, y, z & 0xf, BlockLayer.PRIMARY, newLayers.primary());
            }

            if (oldLayers.secondary() != newLayers.secondary()) {
                chunk.setBlockState(x & 0xf, y, z & 0xf, BlockLayer.SECONDARY, newLayers.secondary());
            }

            if (CloudLevel.this.affectsLight(oldLayers, newLayers)) {
                CloudLevel.this.addLightUpdate(x, y, z);
            }
        }

        @Override
        public void removeBlockEntity(Vector3i position, boolean sideEffects) {
            CloudChunk chunk = CloudLevel.this.getLoadedChunk(position);
            BlockEntity blockEntity = chunk == null ? null
                    : chunk.getBlockEntity(position.getX() & 0x0f, position.getY(), position.getZ() & 0x0f);
            if (blockEntity == null || !(blockEntity instanceof UnknownBlockEntity) && blockEntity.isValid()) {
                return;
            }

            if (sideEffects) {
                blockEntity.onBreak();
            }

            blockEntity.close();
        }

        @Override
        public void createBlockEntity(Vector3i position) {
            CloudChunk chunk = CloudLevel.this.getLoadedChunk(position);
            if (chunk != null && chunk.getBlockEntity(position.getX() & 0x0f, position.getY(), position.getZ() & 0x0f) == null) {
                CloudLevel.this.createBlockEntity(chunk, position);
            }
        }

        @Override
        public void changed(Vector3i position, BlockLayers oldLayers, BlockLayers newLayers, int flags) {
            int x = position.getX();
            int y = position.getY();
            int z = position.getZ();
            Block newBlock = new CloudBlock(CloudLevel.this, position, new BlockState[]{newLayers.primary(), newLayers.secondary()});
            PendingSync sync = CloudLevel.this.pendingSync;
            if (sync != null && sync.position().equals(position)) {
                CloudLevel.this.pendingSync = null;
                CloudLevel.this.sendSyncedBlockUpdate(newBlock, sync.entity(), sync.syncType());
                if (sync.syncType() == BlockSyncType.DESTROY) {
                    BlockShapeTransitions.pushEntitiesUp(CloudLevel.this, position, oldLayers.primary(), newLayers.primary(),
                            entity -> entity != sync.entity()
                                    && entity instanceof EntityFallingBlock falling
                                    && falling.isUnsettled());
                }
            } else if (BlockUpdateFlags.has(flags, BlockUpdateFlags.SKIP_CLIENT_SYNC)) {
                CloudLevel.this.blockChanges.forget(CloudChunk.key(x >> 4, z >> 4), CloudChunk.blockKey(x, y, z, CloudLevel.this.getMinHeight()));
            } else if (BlockUpdateFlags.has(flags, BlockUpdateFlags.IMMEDIATE)) {
                CloudLevel.this.sendBlocks(CloudLevel.this.getChunkPlayers(x >> 4, z >> 4).toArray(new Player[0]),
                        new Block[]{newBlock}, UpdateBlockPacket.FLAG_ALL_PRIORITY);
            } else {
                CloudLevel.this.blockChanges.record(CloudChunk.key(x >> 4, z >> 4), CloudChunk.blockKey(x, y, z, CloudLevel.this.getMinHeight()));
            }

            ComponentMap components = CloudLevel.this.blockRegistry.requireComponents(newLayers.primary().getType());
            components.require(BlockComponents.ON_STATE_CHANGED).execute(newBlock);

            if (CloudLevel.this.getBlockState(position) == newLayers.primary()
                    && CloudLevel.this.getBlockState(x, y, z, BlockLayer.SECONDARY) == newLayers.secondary()) {
                BlockState previousLiquidState = oldLayers.primary().getType().isLiquid() ? oldLayers.primary() : oldLayers.secondary();
                LiquidState previousLiquid = previousLiquidState.getType().isLiquid() ? previousLiquidState.getLiquidState() : LiquidState.empty();
                if (!previousLiquid.equals(newBlock.getLiquid())) {
                    components.require(BlockComponents.ON_LIQUID_CHANGED).execute(newBlock, previousLiquid);
                }
            }

            if (BlockUpdateFlags.has(flags, BlockUpdateFlags.NEIGHBORS)) {
                LevelSpatialQueries.wakeEntities(position, CloudLevel.this::getNearbyEntities, CloudLevel.this::scheduleEntityUpdate);
                CloudLevel.this.scheduleLiquidUpdate(position);
                for (Direction direction : Direction.values()) {
                    CloudLevel.this.scheduleLiquidUpdate(direction.relative(position));
                }
            }
        }

        @Override
        public void destroyed(Block block, boolean drops) {
            CloudLevel.this.playBlockEffect(block.getPosition(), block.getState(), BlockEffect.BREAK);
            if (drops) {
                CloudLevel.this.dropResources(block);
            }
        }

        @Override
        public boolean allowNeighborUpdate(Block block, Vector3i sourcePosition) {
            Block source = sourcePosition.equals(block.getPosition()) ? block : CloudLevel.this.getBlock(sourcePosition);
            return CloudLevel.this.firePhysics(new BlockPhysicsEvent(block, block.getState(), source));
        }

        @Override
        public boolean allowShapeUpdates(Block block) {
            return CloudLevel.this.firePhysics(new BlockPhysicsEvent(block, block.getState()));
        }
    }

    private boolean firePhysics(BlockPhysicsEvent event) {
        this.getServer().getEventManager().fire(event);
        return !event.cancellation().isCancelled();
    }

    private void sendSyncedBlockUpdate(Block block, CloudEntity entity, BlockSyncType syncType) {
        UpdateBlockSyncedPacket packet = new UpdateBlockSyncedPacket();
        packet.setBlockPosition(block.getPosition());
        packet.setDataLayer(0);
        packet.getFlags().addAll(UpdateBlockPacket.FLAG_ALL);
        packet.setRuntimeEntityId(entity.getUniqueId());
        packet.setEntityBlockSyncType(syncType);

        try {
            packet.setDefinition(BlockPalette.INSTANCE.network().getDefinition(block.getState()));
        } catch (RegistryException e) {
            throw new IllegalStateException("Unable to create synchronized block update at "
                    + block.getPosition() + " in " + this.getName(), e);
        }

        CloudServer.broadcastPacket(this.getChunkPlayers(block.getChunk().getX(), block.getChunk().getZ()), packet);
    }

    @Override
    public float getLiquidHeight(Vector3i position) {
        LiquidState liquid = this.getLiquidState(position);
        if (liquid.isEmpty()) {
            return 0;
        }

        LiquidState above = this.getLiquidState(Direction.UP.relative(position));
        return liquid.isSameFamily(above) ? 1 : liquid.getOwnHeight();
    }

    @Override
    public Vector3f getLiquidFlow(Vector3i position) {
        LiquidState liquid = this.getLiquidState(position);
        return liquid.isEmpty() ? Vector3f.ZERO : LiquidBlockHandlers.flow(this, position, liquid);
    }

    @Override
    public boolean canSetLiquidState(Vector3i position, LiquidState liquid) {
        if (liquid.isEmpty()) {
            return false;
        }

        BlockState primary = this.getBlockState(position);
        if (primary.getType().isLiquid() || primary == BlockStates.AIR) {
            return true;
        }

        return primary.getLiquidReaction().removesBlock() || BlockLayerRules.canCoexist(primary, CloudLiquidState.toBlockState(liquid));
    }

    @Override
    public boolean setLiquidState(Vector3i position, LiquidState liquid) {
        return this.setLiquidState(position, liquid, null);
    }

    /**
     * Sets the liquid of a block, breaking a block the liquid washes away.
     *
     * @param position the block position
     * @param liquid   the new liquid
     * @param source   the block the liquid flows from, or {@code null} when it does not flow
     * @return whether the liquid changed
     */
    public boolean setLiquidState(Vector3i position, LiquidState liquid, @Nullable Vector3i source) {
        if (this.canSetLiquidState(position, liquid)) {
            return this.applyLiquidState(position, liquid, source);
        }

        return false;
    }

    private boolean applyLiquidState(Vector3i position, LiquidState liquid, @Nullable Vector3i source) {
        BlockState primary = this.getBlockState(position);
        LiquidReaction reaction = primary.getLiquidReaction();
        if (BlockLayerRules.requiresBlockRemoval(primary, liquid)) {
            if (reaction == LiquidReaction.POPPED) {
                this.breakBlock(position, ItemStack.EMPTY, null, false, source);
            } else {
                this.setBlockState(position, BlockStates.AIR);
            }

            primary = this.getBlockState(position);
            if (primary != BlockStates.AIR && !primary.getType().isLiquid()) {
                return false;
            }
        }

        boolean changed;
        if (primary.getType().isLiquid() || primary == BlockStates.AIR) {
            boolean primaryChanged = this.setBlockState(position, CloudLiquidState.toBlockState(liquid));
            boolean secondaryChanged = this.setBlockState(position, BlockLayer.SECONDARY, BlockStates.AIR);
            changed = primaryChanged || secondaryChanged;
        } else {
            changed = this.setBlockState(position, BlockLayer.SECONDARY, CloudLiquidState.toBlockState(liquid));
        }

        if (changed) {
            this.scheduleLiquidUpdate(position);
        }

        return changed;
    }

    @Override
    public boolean removeLiquid(Vector3i position) {
        Block block = this.getBlock(position);
        if (block.getState().getType() == BlockTypes.BUBBLE_COLUMN) {
            boolean secondaryChanged = this.setBlockState(position.getX(), position.getY(), position.getZ(),
                    BlockLayer.SECONDARY, BlockStates.AIR, BlockUpdateFlags.KNOWN_SHAPE);
            boolean primaryChanged = this.setBlockState(position, BlockStates.AIR);
            return primaryChanged || secondaryChanged;
        }

        BlockLayer layer = block.getLiquidLayer();
        return layer != null && this.setBlockState(position, layer, BlockStates.AIR);
    }

    public boolean scheduleLiquidUpdate(Vector3i position) {
        Block block = this.getBlock(position);
        if (LiquidBlockHandlers.react(block)) {
            return false;
        }

        LiquidState liquid = block.getLiquid();
        if (liquid.isEmpty() || this.isLiquidUpdateScheduled(position, liquid)) {
            return false;
        }

        int delay = LiquidBlockHandlers.tickDelay(this, position, liquid);
        this.scheduleLiquidUpdate(position, liquid, delay);
        return this.isLiquidUpdateScheduled(position, liquid);
    }

    public void scheduleLiquidUpdate(Vector3i position, LiquidState liquid, int delay) {
        if (liquid.isEmpty()) {
            throw new IllegalArgumentException("Cannot schedule empty liquid");
        }

        if (!this.isChunkLoaded(position)) {
            return;
        }

        if (isLiquidUpdateScheduled(position, liquid)) {
            return;
        }

        this.liquidUpdateQueue.add(BlockUpdateEntry.of(position, CloudLiquidState.toBlockState(liquid).getType(),
                (long) delay + this.getGameTime(), TickPriority.NORMAL));
    }

    private boolean isLiquidUpdateScheduled(Vector3i position, LiquidState liquid) {
        return this.liquidUpdateQueue.contains(BlockUpdateEntry.probe(position, CloudLiquidState.toBlockState(liquid).getType()));
    }

    private void tickBlock(Vector3i position, BlockType scheduledType) {
        Block block = this.getBlock(position);
        if (!this.blockRegistry.sameBlock(block.getState().getType(), scheduledType)) {
            return;
        }

        block.requireComponent(BlockComponents.ON_TICK).execute(block, this.random);
    }

    private void tickLiquid(Vector3i position, BlockType scheduledType) {
        Block block = this.getBlock(position);
        LiquidState liquid = block.getLiquid();
        if (liquid.isEmpty() || CloudLiquidState.toBlockState(liquid).getType() != scheduledType) {
            return;
        }

        this.blockRegistry.requireComponent(scheduledType, BlockComponents.ON_LIQUID_TICK).execute(block);
    }

    private void flushBlockChanges() {
        if (this.players.isEmpty()) {
            return;
        }
        for (BlockChangeJournal.ChunkChanges changes : this.blockChanges.drain()) {
            int chunkX = CloudChunk.fromKeyX(changes.chunkKey());
            int chunkZ = CloudChunk.fromKeyZ(changes.chunkKey());
            if (changes.wholeChunk()) {
                if (this.getLoadedChunk(changes.chunkKey()) != null) {
                    this.getChunkPlayers(chunkX, chunkZ).forEach(
                            player -> player.getChunkManager().resendChunk(chunkX, chunkZ));
                }
                continue;
            }
            Block[] updates = Arrays.stream(changes.blockKeys())
                    .mapToObj(key -> CloudChunk.fromBlockKey(changes.chunkKey(), key, this.getMinHeight()))
                    .map(this::getBlock)
                    .toArray(Block[]::new);
            Player[] audience = this.getChunkPlayers(chunkX, chunkZ).toArray(Player[]::new);
            this.sendBlocks(audience, updates, UpdateBlockPacket.FLAG_ALL);
        }
    }

    @NonNull
    @Override
    public DroppedItem dropItem(Vector3f source, ItemStack item, @Nullable Vector3f motion, boolean dropAround, int delay) {
        DroppedItem droppedItem = this.createDroppedItem(source, item, motion, dropAround, delay);
        droppedItem.spawn();
        return droppedItem;
    }

    private DroppedItem createDroppedItem(Vector3f source, ItemStack item, @Nullable Vector3f motion, boolean dropAround, int delay) {
        checkNotNull(source, "source");
        checkNotNull(item, "item");
        checkArgument(!item.isEmpty(), "invalid item");

        if (motion == null) {
            if (dropAround) {
                float f = this.random.nextFloat() * 0.5f;
                float f1 = this.random.nextFloat() * ((float) Math.PI * 2);

                motion = Vector3f.from(-MathHelper.sin(f1) * f, 0.2, MathHelper.cos(f1) * f);
            } else {
                motion = Vector3f.from(
                        this.random.nextDouble() * 0.2 - 0.1, 0.2,
                        this.random.nextDouble() * 0.2 - 0.1
                );
            }
        }


        DroppedItem droppedItem = this.entityRegistry.create(EntityTypes.ITEM, Location.from(source, this));
        droppedItem.setPosition(source);
        droppedItem.setMotion(motion);
        droppedItem.setItem(item);
        droppedItem.setPickupDelay(delay);
        return droppedItem;
    }

    /**
     * Drops the loot of a block without breaking it.
     *
     * @param block the block
     */
    public void dropResources(Block block) {
        if (!this.getGameRules().get(GameRules.DO_TILE_DROPS)) {
            return;
        }

        BlockLootContext lootContext = new BlockLootContext(ItemStack.EMPTY, null, this.random);
        for (ItemStack drop : block.requireComponent(BlockComponents.GET_LOOT).execute(block, lootContext)) {
            if (drop != null && !drop.isEmpty() && drop.getCount() > 0) {
                this.dropBlockItem(block.getPosition(), drop);
            }
        }
    }

    /**
     * Drops what a block drops when another block broke it, such as a piston pushing into it.
     *
     * @param block  the broken block
     * @param source the block that broke it
     */
    public void dropResources(Block block, Vector3i source) {
        BlockLootContext lootContext = new BlockLootContext(ItemStack.EMPTY, null, this.random);
        this.dropBrokenResources(block, source, block.requireComponent(BlockComponents.GET_LOOT).execute(block, lootContext), lootContext);
    }

    private void dropBrokenResources(Block block, Vector3i source, Collection<ItemStack> loot, BlockLootContext lootContext) {
        List<ItemStack> drops = new ArrayList<>();
        for (ItemStack drop : loot) {
            if (drop != null && !drop.isEmpty() && drop.getCount() > 0) {
                drops.add(drop);
            }
        }

        BlockBreakBlockEvent event = new BlockBreakBlockEvent(block, this.getBlock(source), drops);
        event.setExpToDrop(block.requireComponent(BlockComponents.GET_EXPERIENCE).execute(block, lootContext));
        this.server.getEventManager().fire(event);
        if (!this.getGameRules().get(GameRules.DO_TILE_DROPS)) {
            return;
        }

        for (ItemStack drop : event.getDrops()) {
            if (drop != null && !drop.isEmpty()) {
                this.dropBlockItem(block.getPosition(), drop);
            }
        }

        if (event.getExpToDrop() > 0) {
            this.dropExpOrb(block.getPosition(), event.getExpToDrop());
        }
    }

    public void dropBlockItem(Vector3i position, ItemStack item) {
        if (this.getGameRules().get(GameRules.DO_TILE_DROPS)) {
            this.dropBlockContents(position, item);
        }
    }

    public void dropBlockContents(Vector3i position, ItemStack item) {
        checkNotNull(position, "position");
        checkNotNull(item, "item");
        checkArgument(!item.isEmpty(), "item must not be empty");

        float x = position.getX() + 0.5f + this.random.nextFloat(-0.25f, 0.25f);
        float y = position.getY() + 0.375f + this.random.nextFloat(-0.25f, 0.25f);
        float z = position.getZ() + 0.5f + this.random.nextFloat(-0.25f, 0.25f);

        Vector3f dropPosition = Vector3f.from(x, y, z);
        if (this.capturedBlockDrops != null) {
            this.capturedBlockDrops.add(this.createDroppedItem(dropPosition, item, null, false, 10));
            return;
        }

        this.dropItem(dropPosition, item);
    }

    @Override
    public boolean explode(Vector3f position, ExplosionSettings settings) {
        ExplosionSettings primed = this.primeExplosion(settings);
        return primed != null && new Explosion(this, position, primed).explode();
    }

    /**
     * Returns the approved explosion settings, or null if priming was canceled.
     */
    public @Nullable ExplosionSettings primeExplosion(ExplosionSettings settings) {
        if (settings.sourceEntity() == null) {
            return settings;
        }

        ExplosionPrimeEvent event = new ExplosionPrimeEvent(settings.sourceEntity(), settings.radius(), settings.blockInteraction());
        event.setCausesFire(settings.causesFire());
        this.server.getEventManager().fire(event);
        return event.cancellation().isCancelled() ? null : new ExplosionSettings(event.getRadius(), event.getBlockInteraction(), event.causesFire(), settings.sourceEntity(), null);
    }

    public ItemStack breakBlock(Vector3i pos) {
        return this.breakBlock(pos, null);
    }

    public ItemStack breakBlock(Vector3i pos, ItemStack item) {
        return this.breakBlock(pos, item, null);
    }

    public ItemStack breakBlock(Vector3i pos, ItemStack item, Player player) {
        return this.breakBlock(pos, item, player, false);
    }

    public ItemStack breakBlock(Vector3i pos, ItemStack item, Player player, boolean createParticles) {
        return this.breakBlock(pos, item, player, createParticles, null);
    }

    private ItemStack breakBlock(Vector3i pos, ItemStack item, Player player, boolean createParticles, @Nullable Vector3i source) {
        if (player != null && player.getGameMode() == GameMode.SPECTATOR) {
            return null;
        }

        if (item == null || item.isEmpty()) {
            item = ItemStack.EMPTY;
        }

        Block target = this.getBlock(pos);
        BlockState brokenState = target.getState();
        ComponentMap targetBehaviors = target.getComponents();

        BlockLootContext lootContext = new BlockLootContext(item, player, this.random);
        boolean correctForDrops = ToolUtils.isCorrectForDrops(item, brokenState);

        ItemStack[] drops;
        boolean dropItems = true;
        int dropExp = 0;

        if (player != null) {
            ComponentMap itemBehaviors = item.isEmpty() ? null : this.itemRegistry.requireComponents(item.getType());
            if (player.getGameMode() == GameMode.ADVENTURE && (itemBehaviors == null || !itemBehaviors.require(ItemBehaviors.CAN_DESTROY).execute(item, target))) {
                return null;
            }

            if (player.isCreative() && !ToolUtils.canDestroyInCreative(item)) {
                return null;
            }

            if (!player.isCreative() && correctForDrops) {
                dropExp = targetBehaviors.require(BlockComponents.GET_EXPERIENCE)
                        .execute(target, lootContext);
            }

            BlockBreakEvent ev = new BlockBreakEvent(target, player);
            ev.setExpToDrop(dropExp);
            if (!player.isCreative() && !targetBehaviors.require(BlockComponents.IS_BREAKABLE).execute(target, item)) {
                ev.cancellation().cancel();
            } else if (this.isUnderSpawnProtection(target.getPosition(), player)) {
                ev.cancellation().cancel();
            }

            this.server.getEventManager().fire(ev);
            if (ev.cancellation().isCancelled()) {
                return null;
            }

            dropItems = ev.isDropItems();
            dropExp = ev.getExpToDrop();

            target = this.getBlock(pos);
            if (target.getState() == BlockStates.AIR) {
                return item;
            }

            targetBehaviors = target.getComponents();
            correctForDrops = ToolUtils.isCorrectForDrops(item, target.getState());

            if (player.isCreative()) {
                drops = targetBehaviors.require(BlockComponents.GET_CREATIVE_LOOT).execute(target, lootContext)
                        .toArray(ItemStack[]::new);
            } else {
                drops = correctForDrops ? targetBehaviors.require(BlockComponents.GET_LOOT).execute(target, lootContext)
                        .toArray(ItemStack[]::new) : new ItemStack[0];
            }
        } else if (!targetBehaviors.require(BlockComponents.IS_BREAKABLE).execute(target, item)) {
            return null;
        } else {
            drops = targetBehaviors.require(BlockComponents.GET_LOOT)
                    .execute(target, lootContext).toArray(ItemStack[]::new);
        }

        boolean doBlockDrops = this.getGameRules().get(GameRules.DO_TILE_DROPS);
        List<DroppedItem> capturedDrops = new ArrayList<>();
        if (player != null) {
            checkState(this.capturedBlockDrops == null, "Block drops are already being captured");
            this.capturedBlockDrops = capturedDrops;
        }

        try {
            Block above = this.getLoadedBlock(target.getPosition().add(0, 1, 0));
            if (above != null) {
                if (above.getState().getType() == BlockTypes.FIRE) {
                    this.setBlockState(above.getPosition(), BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
                }
            }

            if (createParticles) {
                this.addBlockDestroyParticle(target, player);
            }

            this.sendGameEvent(GameEvents.BLOCK_DESTROY, target.getPosition(), GameEventContext.of(player, target.getState()));
            targetBehaviors.require(BlockComponents.ON_DESTROY).execute(target, player);

            ComponentMap itemBehaviors = item.isEmpty() ? null : this.itemRegistry.requireComponents(item.getType());
            if (itemBehaviors != null && player != null && !player.isCreative()) {
                item = itemBehaviors.require(ItemBehaviors.MINE_BLOCK).execute(item, target, player);
            }

            if (doBlockDrops && player != null && dropItems) {
                for (ItemStack drop : drops) {
                    if (drop != null && !drop.isEmpty() && drop.getCount() > 0) {
                        this.dropBlockItem(pos, drop);
                    }
                }
            }

            targetBehaviors.require(BlockComponents.AFTER_BREAK).execute(target, lootContext);
        } finally {
            if (player != null) {
                this.capturedBlockDrops = null;
            }
        }

        if (player == null && source != null) {
            this.dropBrokenResources(target, source, Arrays.asList(drops), lootContext);
        } else if (doBlockDrops && player == null) {
            for (ItemStack drop : drops) {
                if (drop != null && !drop.isEmpty() && drop.getCount() > 0) {
                    this.dropBlockItem(pos, drop);
                }
            }
        }

        if (player != null && dropItems) {
            BlockDropItemEvent dropEvent = new BlockDropItemEvent(this.getBlock(pos), brokenState, player,
                    capturedDrops);
            this.server.getEventManager().fire(dropEvent);
            if (!dropEvent.cancellation().isCancelled()) {
                for (DroppedItem drop : capturedDrops) {
                    if (drop != null && !drop.getItem().isEmpty() && drop.getItem().getCount() > 0) {
                        drop.spawn();
                    }
                }
            } else {
                capturedDrops.forEach(Entity::close);
            }
        }

        if (doBlockDrops && player != null && !player.isCreative() && dropExp > 0) {
            this.dropExpOrb(pos, dropExp);
        }

        return item;
    }

    @Override
    public void playBlockEffect(Vector3i position, BlockState state, BlockEffect effect) {
        for (BedrockPacket packet : LevelEffectPacketFactory.blockEffect(position, state, effect)) {
            this.addChunkPacket(position.toFloat(), packet);
        }
    }

    private void addBlockDestroyParticle(Block target, @Nullable Player player) {
        Vector3f position = target.getPosition().toFloat().add(0.5f, 0.5f, 0.5f);
        LevelEventPacket effect = LevelEffectPacketFactory.blockDestruction(position, target.getState(), true);
        List<Player> viewers = new ArrayList<>(this.getChunkPlayers(position.getFloorX() >> 4, position.getFloorZ() >> 4));

        if (player != null && !viewers.contains(player)) {
            viewers.add(player);
        }

        if (!viewers.isEmpty()) {
            CloudServer.broadcastPacket(viewers.toArray(Player[]::new), effect);
        }
    }

    public void dropExpOrb(Vector3i source, int exp) {
        dropExpOrb(source.toFloat().add(0.5f, 0.5f, 0.5f), exp, null);
    }

    public void dropExpOrb(Vector3f source, int exp) {
        dropExpOrb(source, exp, null);
    }

    public void dropExpOrb(Vector3f source, int exp, @Nullable Vector3f motion) {
        dropExpOrb(source, exp, motion, 0);
    }

    public void dropExpOrb(Vector3f source, int exp, @Nullable Vector3f motion, int delay) {
        EntityExperienceOrb.forEachOrbValue(exp, value -> this.spawnExperienceOrb(source, value, motion, delay));
    }

    public void spawnExperienceOrb(Vector3f source, int experience, @Nullable Vector3f motion, int pickupDelay) {
        Preconditions.checkArgument(experience > 0, "Experience must be greater than zero");
        Preconditions.checkArgument(pickupDelay >= 0, "Pickup delay cannot be negative");

        RandomGenerator random = this.random;
        ExperienceOrb orb = this.entityRegistry.create(EntityTypes.XP_ORB, Location.from(source, this));
        orb.setPickupDelay(pickupDelay);
        orb.setExperience(experience);
        orb.setRotation(random.nextFloat() * 360, 0);
        orb.setMotion(motion == null ? Vector3f.from(
                (random.nextDouble() * 0.2 - 0.1) * 2,
                random.nextDouble() * 0.4,
                (random.nextDouble() * 0.2 - 0.1) * 2) : motion);
        orb.spawn();
    }

    /**
     * Attempts to interact with the target block.
     * Does not require an item in hand.
     *
     * @return whether item use may proceed, the block consumed the interaction, or the interaction was denied
     */
    public BlockInteractionResult interactWithBlock(Block target, Direction face, Vector3f clickPosition, ItemStack item, Player player) {
        ComponentMap targetBehaviors = target.getComponents();
        if (player != null) {
            PlayerInteractEvent ev = new PlayerInteractEvent(player, item, target, face, PlayerInteractAction.RIGHT_CLICK_BLOCK);
            if (player.isSpectator() || this.isUnderSpawnProtection(target.getPosition(), player)) {
                ev.cancellation().cancel();
            }
            this.server.getEventManager().fire(ev);

            if (ev.cancellation().isCancelled()) {
                return BlockInteractionResult.DENIED;
            }

            if (player.isSneaking() && !item.isEmpty()) {
                return BlockInteractionResult.PASS;
            }

            if (!isWithinBlockOutline(target.getOutlineShape(), clickPosition)) {
                return BlockInteractionResult.PASS;
            }

            return targetBehaviors.require(BlockComponents.USE).execute(target, player, face, clickPosition, item) == UseResult.CONSUME
                    ? BlockInteractionResult.CONSUMED : BlockInteractionResult.PASS;
        } else {
            return targetBehaviors.require(BlockComponents.USE).execute(target, null, face, clickPosition, ItemStack.EMPTY) == UseResult.CONSUME
                    ? BlockInteractionResult.CONSUMED : BlockInteractionResult.PASS;
        }
    }

    private static boolean isWithinBlockOutline(VoxelShape outline, Vector3f clickPosition) {
        for (BoundingBox box : outline.getBoundingBoxes()) {
            if (box.inflate(0.0001f, 0.0001f, 0.0001f).contains(clickPosition)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Attempts to activate the item's USE_ON handler against the target block.
     * Requires a non-empty item.
     *
     * @return the updated ItemStack if the item was consumed/used, or null if not handled
     */
    public @Nullable ItemStack tryUseItem(Block target, Direction face, Vector3f clickPos, ItemStack item, Player player) {
        ComponentMap itemBehaviors = this.itemRegistry.requireComponents(item.getType());

        UseOnHandler useOnHandler = itemBehaviors.get(ItemBehaviors.USE_ON);
        if (useOnHandler == null) {
            return null;
        }

        return useOnHandler.execute(item, player, target.getPosition(), face, clickPos);
    }

    /**
     * Attempts to activate an item used in the air.
     *
     * @param item   the held item
     * @param player the player using it
     * @return the resulting item, or {@code null} when use in the air is unsupported
     */
    public ItemStack tryActivateItem(ItemStack item, Player player) {
        ComponentMap itemBehaviors = this.itemRegistry.requireComponents(item.getType());

        UseHandler useHandler = itemBehaviors.get(ItemBehaviors.USE);
        if (useHandler == null) {
            return null;
        }

        ItemStack result = useHandler.execute(item, player);
        return Objects.requireNonNullElse(result, item);
    }

    /**
     * Attempts to place a block from the held item against the target block.
     * Requires a non-empty item.
     *
     * @return the placement position and remaining item, or null if placement was rejected
     */
    public @Nullable BlockPlacementResult tryPlaceBlock(Block target, Block side, Direction face, Vector3f clickPos, ItemStack item, Player player, boolean playSound) {
        ComponentMap itemBehaviors = this.itemRegistry.requireComponents(item.getType());

        BlockState hand = itemBehaviors.require(ItemBehaviors.GET_BLOCK).execute(item).orElse(null);
        if (hand == null) {
            return null;
        }

        BlockPlacementContext context = new BlockPlacementContext(target, face, clickPos, player);
        BlockPlacementTarget placementTarget = BlockPlacementTarget.resolve(hand, side, context);
        if (placementTarget == null) {
            return null;
        }

        Block block = placementTarget.block();
        Direction placementFace = placementTarget.placementFace();
        ComponentMap handBehaviors = this.blockRegistry.requireComponents(hand.getType());
        hand = handBehaviors.require(BlockComponents.RESOLVE_PLACEMENT_STATE).execute(hand, block, player, placementFace, clickPos);
        if (hand == null) {
            return null;
        }

        handBehaviors = this.blockRegistry.requireComponents(hand.getType());
        Vector3i blockPos = block.getPosition();

        BlockLayers placement = BlockLayerRules.resolveReplacement(new BlockLayers(block.getState(), block.getSecondaryState()), BlockLayer.PRIMARY, hand);
        if (placement == null) {
            return null;
        }

        placement = BlockLayerRules.normalizeSnowCover(placement, this.getBlockState(blockPos.getX(), blockPos.getY() - 1, blockPos.getZ()));
        Block prospectiveBlock = new CloudBlock(this, blockPos, new BlockState[]{placement.primary(), placement.secondary()});
        if (!handBehaviors.require(BlockComponents.CAN_BE_PLACED).execute(prospectiveBlock)) {
            return null;
        }

        VoxelShape handShape = handBehaviors.require(BlockComponents.GET_COLLISION_SHAPE)
                .execute(hand, BlockShapeContext.at(this, blockPos), CollisionContext.forPlacement(player))
                .move(blockPos.getX(), blockPos.getY(), blockPos.getZ());

        if (!handShape.isEmpty()) {
            BoundingBox handBB = handShape.bounds();

            Set<Entity> entities = this.getCollidingEntities(player instanceof CloudPlayer cp ? cp : null, handBB);
            int realCount = 0;
            for (Entity e : entities) {
                if (e instanceof EntityArrow || e instanceof DroppedItem || (e instanceof CloudPlayer && ((CloudPlayer) e).isSpectator())) {
                    continue;
                }
                ++realCount;
            }

            if (player != null) {
                BoundingBox shrunkPlayer = player.getBoundingBox().deflate(1e-4f, 1e-4f, 1e-4f);
                if (handShape.overlaps(shrunkPlayer)) {
                    ++realCount;
                }

                Vector3f diff = ((CloudPlayer) player).getNextPosition().sub(player.getPosition());
                if (diff.lengthSquared() > 0.00001) {
                    BoundingBox movedPlayer = shrunkPlayer.move(diff.getX(), diff.getY(), diff.getZ());
                    if (handShape.overlaps(movedPlayer)) {
                        ++realCount;
                    }
                }
            }

            if (realCount > 0) {
                return null;
            }
        }

        if (player != null) {
            boolean canBuild = (player.getGameMode() != GameMode.ADVENTURE
                    || itemRegistry.requireComponent(item.getType(), ItemBehaviors.CAN_BE_PLACED_ON)
                    .execute(item, target))
                    && !this.isUnderSpawnProtection(block.getPosition(), player);
            BlockPlaceEvent event = new BlockPlaceEvent(prospectiveBlock, block.getState(), target, item, player,
                    canBuild, EquipmentSlot.MAIN_HAND);

            this.server.getEventManager().fire(event);
            if (event.cancellation().isCancelled() || !event.canBuild()) {
                return null;
            }
        }

        if (!handBehaviors.require(BlockComponents.ON_PLACE).execute(hand, block, player, placementFace, clickPos)) {
            return null;
        }

        if (this.getLoadedBlockEntity(blockPos) instanceof BaseBlockEntity entity && entity.getBlockState().getType() == hand.getType()) {
            entity.applyPlacementItem(item);
            if (player != null) {
                entity.placedBy(player);
            }
        }

        this.sendGameEvent(GameEvents.BLOCK_PLACE, block.getPosition(), GameEventContext.of(player, this.getBlockState(block.getPosition())));

        if (player != null && !player.isCreative()) {
            item = item.decreaseCount();
        }

        if (playSound) {
            int runtimeId = BlockPalette.INSTANCE.network().getDefinition(hand).getRuntimeId();
            this.addLevelSoundEvent(block.getPosition(), SoundEvent.PLACE, runtimeId);
        }

        return new BlockPlacementResult(blockPos, item.getCount() <= 0 ? ItemStack.EMPTY : item);
    }

    public Entity getEntityByRuntimeId(long entityId) {
        return this.entities.get(entityId);
    }

    @Override
    public Set<Entity> getEntities() {
        return Set.copyOf(this.entities.values());
    }

    public Set<Entity> getCollidingEntities(BoundingBox boundingBox) {
        return this.getCollidingEntities(null, boundingBox);
    }

    public Set<Entity> getCollidingEntities(@Nullable Entity except, BoundingBox boundingBox) {
        ImmutableSet.Builder<Entity> entities = null;

        if (except == null || except.canCollide()) {
            int minX = GenericMath.floor((boundingBox.getMinX() - 2) / 16);
            int maxX = GenericMath.ceil((boundingBox.getMaxX() + 2) / 16);
            int minZ = GenericMath.floor((boundingBox.getMinZ() - 2) / 16);
            int maxZ = GenericMath.ceil((boundingBox.getMaxZ() + 2) / 16);

            for (int x = minX; x <= maxX; ++x) {
                for (int z = minZ; z <= maxZ; ++z) {
                    Set<CloudEntity> colliding = this.getLoadedChunkEntities(x, z);
                    for (CloudEntity ent : colliding) {
                        if ((except == null || (ent != except && except.canCollideWith(ent)))
                                && ent.getBoundingBox().intersects(boundingBox)) {
                            if (entities == null) {
                                entities = ImmutableSet.builder();
                            }
                            entities.add(ent);
                        }
                    }
                }
            }
        }

        return entities == null ? ImmutableSet.of() : entities.build();
    }

    @Override
    public Set<Entity> getNearbyEntities(BoundingBox boundingBox) {
        return this.getNearbyEntities(boundingBox, null);
    }

    @Override
    public Set<Entity> getNearbyEntities(BoundingBox boundingBox, @Nullable Predicate<? super Entity> filter) {
        return this.getNearbyEntities(boundingBox, filter, false);
    }

    @Override
    public HitResult rayTraceBlocks(RayTraceContext context) {
        return LevelRayTracer.rayTraceBlocks(this, context);
    }

    @Override
    public HitResult rayTraceEntities(Vector3f start, Vector3f end, float raySize, Predicate<? super Entity> filter) {
        return LevelRayTracer.rayTraceEntities(this, start, end, raySize, filter);
    }

    @Override
    public HitResult rayTrace(RayTraceContext context, float raySize, Predicate<? super Entity> entityFilter) {
        return LevelRayTracer.rayTrace(this, context, raySize, entityFilter);
    }

    public Set<Entity> getNearbyEntities(@Nullable Entity except, BoundingBox boundingBox) {
        return this.getNearbyEntities(except, boundingBox, false);
    }

    public Set<Entity> getNearbyEntities(@Nullable Entity except, BoundingBox boundingBox, boolean loadChunks) {
        return this.getNearbyEntities(boundingBox, candidate -> candidate != except, loadChunks);
    }

    private Set<Entity> getNearbyEntities(BoundingBox boundingBox, @Nullable Predicate<? super Entity> filter, boolean loadChunks) {
        int minX = GenericMath.floor((boundingBox.getMinX() - 2) * 0.0625);
        int maxX = GenericMath.ceil((boundingBox.getMaxX() + 2) * 0.0625);
        int minZ = GenericMath.floor((boundingBox.getMinZ() - 2) * 0.0625);
        int maxZ = GenericMath.ceil((boundingBox.getMaxZ() + 2) * 0.0625);

        ImmutableSet.Builder<Entity> entities = null;

        for (int x = minX; x <= maxX; ++x) {
            for (int z = minZ; z <= maxZ; ++z) {
                Set<CloudEntity> entitiesInRange = loadChunks ? this.getChunkEntities(x, z) : this.getLoadedChunkEntities(x, z);
                for (CloudEntity entityInRange : entitiesInRange) {
                    if (entityInRange.getBoundingBox().intersects(boundingBox) && (filter == null || filter.test(entityInRange))) {
                        if (entities == null) {
                            entities = ImmutableSet.builder();
                        }
                        entities.add(entityInRange);
                    }
                }
            }
        }

        return entities == null ? ImmutableSet.of() : entities.build();
    }

    @Override
    public int getMinHeight() {
        // TODO: Support custom world heights.
        return DimensionHeight.of(this.getDimension()).getMinHeight();
    }

    @Override
    public int getMaxHeight() {
        return DimensionHeight.of(this.getDimension()).getMaxHeight();
    }

    @Override
    public int getSeaLevel() {
        return this.generator.getSeaLevel();
    }

    public Set<BlockEntity> getBlockEntities() {
        return blockEntities;
    }

    @Override
    public Map<Long, CloudPlayer> getPlayers() {
        return players;
    }

    /**
     * Returns the block entity at a position, loading its chunk. A block whose block entity is
     * missing gets a new one, as the block would have when it was placed.
     *
     * @param pos the position
     * @return the block entity, or null when the block has none
     */
    @Nullable
    public BlockEntity getBlockEntity(Vector3i pos) {
        return this.blockEntityOrCreate(this.getChunk(pos), pos);
    }

    /**
     * Returns the block entity at a position in a loaded chunk. A block whose block entity is
     * missing gets a new one, as the block would have when it was placed.
     *
     * @param pos the position
     * @return the block entity, or null when the block has none or its chunk is not loaded
     */
    @Nullable
    public BlockEntity getLoadedBlockEntity(Vector3i pos) {
        CloudChunk chunk = this.getLoadedChunk(pos);
        return chunk == null ? null : this.blockEntityOrCreate(chunk, pos);
    }

    private @Nullable BlockEntity blockEntityOrCreate(CloudChunk chunk, Vector3i pos) {
        BlockEntity existing = chunk.getBlockEntity(pos.getX() & 0x0f, pos.getY(), pos.getZ() & 0x0f);
        if (existing != null || !this.server.isPrimaryThread()) {
            return existing;
        }
        return this.createBlockEntity(chunk, pos);
    }

    /**
     * Creates the block entity that the block at a position has, if its block has one.
     */
    private @Nullable BlockEntity createBlockEntity(CloudChunk chunk, Vector3i pos) {
        BlockState state = chunk.getBlockState(pos.getX() & 0x0f, pos.getY(), pos.getZ() & 0x0f, BlockLayer.PRIMARY);
        BlockEntityType<?> type = CloudBlockEntityRegistry.get().forBlock(state.getType()).orElse(null);
        return type == null ? null : CloudBlockEntityRegistry.get().newEntity(type, chunk, pos);
    }

    @NonNull
    public Set<CloudEntity> getChunkEntities(int chunkX, int chunkZ) {
        return this.getChunk(chunkX, chunkZ).getEntities();
    }

    @NonNull
    public Set<CloudEntity> getLoadedChunkEntities(int chunkX, int chunkZ) {
        CloudChunk chunk = this.getLoadedChunk(chunkX, chunkZ);
        if (chunk != null) {
            return ImmutableSet.<CloudEntity>builder()
                    .addAll(chunk.getEntities())
                    .addAll(chunk.getPlayers())
                    .build();
        }
        return Collections.emptySet();
    }


    @NonNull
    public Collection<BaseBlockEntity> getChunkBlockEntities(int chunkX, int chunkZ) {
        return this.getChunk(chunkX, chunkZ).getBlockEntities();
    }

    @NonNull
    public Collection<BaseBlockEntity> getLoadedBlockEntities(int chunkX, int chunkZ) {
        CloudChunk chunk = this.getLoadedChunk(chunkX, chunkZ);
        return chunk == null ? Collections.emptyList() : chunk.getBlockEntities();
    }

    @Override
    public BlockState getBlockState(int x, int y, int z, BlockLayer layer) {
        Chunk chunk = this.getChunk(x >> 4, z >> 4);
        return chunk.getBlockState(x & 0x0f, y, z & 0x0f, layer);
    }

    @Override
    public BlockState getBlockState(int x, int y, int z) {
        return this.getBlockState(x, y, z, BlockLayer.PRIMARY);
    }

    @Override
    public BlockState getBlockState(Vector3i position) {
        return this.getBlockState(position.getX(), position.getY(), position.getZ(), BlockLayer.PRIMARY);
    }

    public int getBiomeId(int x, int y, int z) {
        return this.getChunk(x >> 4, z >> 4).getBiome(x & 0xF, y, z & 0xF);
    }

    public void setBiomeId(int x, int y, int z, int biomeId) {
        this.getChunk(x >> 4, z >> 4).setBiome(x & 0xF, y, z & 0xF, biomeId);
    }

    public int getSkyLightAt(int x, int y, int z) {
        return this.getChunk(x >> 4, z >> 4).getSkyLight(x & 0xF, y, z & 0xF);
    }

    public void setSkyLightAt(int x, int y, int z, int level) {
        this.getChunk(x >> 4, z >> 4).setSkyLight(x & 0xF, y, z & 0xF, level);
    }

    public int getBlockLightAt(int x, int y, int z) {
        return this.getChunk(x >> 4, z >> 4).getBlockLight(x & 0xF, y, z & 0xF);
    }

    public void setBlockLightAt(int x, int y, int z, int level) {
        this.getChunk(x >> 4, z >> 4).setBlockLight(x & 0xF, y, z & 0xF, level);
    }

    public int getHighestBlock(int x, int z) {
        return this.getChunk(x >> 4, z >> 4).getHighestBlock(x & 0xF, z & 0xF);
    }

    @Override
    public CloudChunk getLoadedChunk(long chunkKey) {
        return this.chunkManager.getLoadedChunk(chunkKey);
    }

    @Override
    public CloudChunk getLoadedChunk(int chunkX, int chunkZ) {
        return this.chunkManager.getLoadedChunk(chunkX, chunkZ);
    }

    @Override
    public CloudChunk getLoadedChunk(Vector3i pos) {
        return this.getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    @Override
    public CloudChunk getLoadedChunk(Vector3f pos) {
        return this.getLoadedChunk(pos.toInt());
    }

    @NonNull
    public Set<CloudChunk> getChunks() {
        return this.chunkManager.getLoadedChunks();
    }

    public int getChunkCount() {
        return this.chunkManager.getLoadedCount();
    }

    @Override
    public CloudChunk getChunk(Vector3i pos) {
        return getChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    @Override
    public CloudChunk getChunk(Vector3f pos) {
        return getChunk(pos.getFloorX() >> 4, pos.getFloorZ() >> 4);
    }

    @Override
    public CloudChunk getChunk(long chunkKey) {
        return getChunk(CloudChunk.fromKeyX(chunkKey), CloudChunk.fromKeyZ(chunkKey));
    }

    @Override
    public CloudChunk getChunk(int chunkX, int chunkZ) {
        return this.chunkManager.getChunk(chunkX, chunkZ);
    }

    @Override
    public CompletableFuture<CloudChunk> getChunkFuture(int chunkX, int chunkZ) {
        return this.chunkManager.getChunkFuture(chunkX, chunkZ);
    }

    /**
     * Promotes chunks that finished loading and runs their load callbacks without ticking the level.
     * Must run on the server thread.
     */
    public void promoteReadyChunks() {
        this.chunkManager.promoteReadyChunks();
    }

    public void addPlayerViewChunkTicket(long chunkKey, Object identifier) {
        this.chunkManager.addPlayerViewTicket(chunkKey, identifier);
    }

    public void removePlayerViewChunkTicket(long chunkKey, Object identifier) {
        this.chunkManager.removePlayerViewTicket(chunkKey, identifier);
    }

    public int getHighestBlockAt(int x, int z) {
        LevelSpatialQueries.Column column = LevelSpatialQueries.Column.at(x, z);
        return this.getChunk(column.chunkX(), column.chunkZ()).getHighestBlock(column.localX(), column.localZ());
    }

    public Color getMapColorAt(int x, int z) {
        int highest = this.getHighestBlockAt(x, z);
        return LevelSpatialQueries.mapColor(highest, height -> {
            Block block = this.getBlock(Vector3i.from(x, height, z));
            return block.requireComponent(BlockComponents.GET_MAP_COLOR).execute(block);
        });
    }

    public boolean isChunkLoaded(Vector4i pos) {
        return isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public boolean isChunkLoaded(Vector3i pos) {
        return isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public boolean isChunkLoaded(int x, int z) {
        return this.chunkManager.isChunkLoaded(x, z);
    }

    public Vector3f getSpawnLocation() {
        return this.levelData.getSpawn().toFloat().add(0.5f, 0f, 0.5f);
    }

    public void setSpawnLocation(Vector3f pos) {
        Vector3f previousSpawn = this.getSpawnLocation();
        Vector3i blockPos = pos.toInt();
        this.levelData.setSpawn(blockPos);
        this.server.getEventManager().fire(new SpawnChangeEvent(this, previousSpawn));

        SetSpawnPositionPacket packet = new SetSpawnPositionPacket();
        packet.setSpawnType(SetSpawnPositionPacket.Type.WORLD_SPAWN);
        packet.setBlockPosition(blockPos);
        CloudServer.broadcastPacket(this.players.values().toArray(new CloudPlayer[0]), packet);
    }

    public boolean isUnderSpawnProtection(Vector3i position, Player player) {
        int radius = this.server.getSpawnProtectionRadius();
        if (radius <= 0 || this != this.server.getDefaultLevel() || !this.server.hasOperators()) {
            return false;
        }

        Vector3i spawn = this.levelData.getSpawn();
        long deltaX = Math.abs((long) position.getX() - spawn.getX());
        long deltaZ = Math.abs((long) position.getZ() - spawn.getZ());
        return Math.max(deltaX, deltaZ) <= radius && !player.hasPermission(BlockPermissions.BYPASS_SPAWN_PROTECTION);
    }

    public void scheduleEntityUpdate(Entity entity) {
        checkNotNull(entity, "entity");
        this.updateEntities.add(entity);
    }

    public void unregisterEntity(Entity entity) {
        if (entity.getLevel() != this) {
            throw new LevelException("Invalid Entity level");
        }

        if (entity instanceof CloudPlayer) {
            this.players.remove(entity.getUniqueId());
            this.checkSleep();
        }

        this.entities.remove(entity.getUniqueId());
        this.updateEntities.remove(entity);
    }

    public void registerEntity(Entity entity) {
        if (entity.getLevel() != this) {
            throw new LevelException("Invalid Entity level");
        }

        if (entity instanceof CloudPlayer) {
            this.players.put(entity.getUniqueId(), (CloudPlayer) entity);
        }
        this.entities.put(entity.getUniqueId(), entity);
    }

    public void registerBlockEntity(BlockEntity blockEntity) {
        if (blockEntity.getLevel() != this) {
            throw new LevelException("Invalid Block Entity level");
        }
        blockEntities.add(blockEntity);
    }

    public void scheduleBlockEntityUpdate(BlockEntity entity) {
        checkNotNull(entity, "entity");
        Preconditions.checkArgument(entity.getLevel() == this, "BlockEntity is not in this level");
        if (!updateBlockEntities.contains(entity)) {
            updateBlockEntities.add(entity);
        }
    }

    public void unregisterBlockEntity(BlockEntity entity) {
        checkNotNull(entity, "entity");
        Preconditions.checkArgument(entity.getLevel() == this, "BlockEntity is not in this level");
        blockEntities.remove(entity);
        updateBlockEntities.remove(entity);
        this.pendingBlockEntitySync.remove(entity);
    }

    public Location getSafeSpawn() {
        return this.getSafeSpawn(null);
    }

    public Location getSafeSpawn(Location pos) {
        if (pos == null) {
            pos = Location.from(this.getSpawnLocation(), this);
        }

        Vector3f v = pos.getPosition();
        int originX = v.getFloorX();
        int originZ = v.getFloorZ();

        int spawnRadius = Math.max(0, this.getGameRules().get(GameRules.SPAWN_RADIUS));

        // Search in expanding rings from the origin outward so the closest dry-land
        // column is preferred. This guarantees every column within the radius is
        // checked exactly once.
        for (int r = 0; r <= spawnRadius; r++) {
            if (r == 0) {
                Integer safeY = getOverworldRespawnY(originX, originZ);
                if (safeY != null) {
                    return Location.from(originX + 0.5f, safeY, originZ + 0.5f, pos.getYaw(), pos.getPitch(), this);
                }
            } else {
                // Walk the perimeter of the ring at distance r.
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) != r && Math.abs(dz) != r) {
                            continue; // only the perimeter
                        }

                        int cx = originX + dx;
                        int cz = originZ + dz;
                        Integer safeY = getOverworldRespawnY(cx, cz);
                        if (safeY != null) {
                            return Location.from(cx + 0.5f, safeY, cz + 0.5f, pos.getYaw(), pos.getPitch(), this);
                        }
                    }
                }
            }
        }

        // Fallback: entire search area is liquid. Place on top of the water surface.
        int fallbackY = fixupSpawnHeight(originX, v.getFloorY(), originZ);
        return Location.from(originX + 0.5f, fallbackY, originZ + 0.5f, pos.getYaw(), pos.getPitch(), this);
    }

    /**
     * Returns the Y coordinate the player should stand at in column (x,z), or
     * {@code null} if the column is unsuitable (over liquid, no collision floor found).
     */
    private Integer getOverworldRespawnY(int x, int z) {
        Chunk chunk = this.getChunk(x >> 4, z >> 4);
        if (chunk == null) {
            return null;
        }

        int lx = x & 0x0f;
        int lz = z & 0x0f;

        int motionBlockingY = chunk.getHighestBlock(lx, lz);
        if (motionBlockingY < 0) {
            return null;
        }

        BlockState topBlock = chunk.getBlockState(lx, motionBlockingY, lz);
        if (topBlock.is(BlockTags.LIQUID)) {
            return null;
        }

        for (int y = motionBlockingY; y >= getMinHeight(); y--) {
            BlockState state = chunk.getBlockState(lx, y, lz);
            if (state.is(BlockTags.LIQUID)) {
                break;
            }

            Vector3i position = Vector3i.from(x, y, z);
            boolean collisionFloor = this.hasBlockCollision(null, state, position, BoundingBox.unit(position));

            if (collisionFloor) {
                int standY = y + 1;
                if (standY + 1 <= 255) {
                    BlockState feet = chunk.getBlockState(lx, standY, lz);
                    BlockState head = chunk.getBlockState(lx, standY + 1, lz);
                    boolean feetClear = this.isSpawnSpaceClear(feet, x, standY, z);
                    boolean headClear = this.isSpawnSpaceClear(head, x, standY + 1, z);
                    if (feetClear && headClear) {
                        return standY;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Scans up until a clear 2-block gap is found, then walks back down to the floor.
     * Used as a last-resort fallback when the entire search area is liquid.
     */
    private int fixupSpawnHeight(int x, int startY, int z) {
        Chunk chunk = this.getChunk(x >> 4, z >> 4);
        if (chunk == null) {
            return startY;
        }

        int lx = x & 0x0f;
        int lz = z & 0x0f;
        int y = GenericMath.clamp(startY, getMinHeight(), 254);

        while (y < 254) {
            BlockState feet = chunk.getBlockState(lx, y, lz);
            BlockState head = chunk.getBlockState(lx, y + 1, lz);
            boolean feetClear = this.isSpawnSpaceClear(feet, x, y, z);
            boolean headClear = this.isSpawnSpaceClear(head, x, y + 1, z);
            if (feetClear && headClear) {
                break;
            }
            y++;
        }

        while (y > getMinHeight()) {
            BlockState feet = chunk.getBlockState(lx, y - 1, lz);
            BlockState head = chunk.getBlockState(lx, y, lz);
            boolean feetClear = this.isSpawnSpaceClear(feet, x, y - 1, z);
            boolean headClear = this.isSpawnSpaceClear(head, x, y, z);
            if (!feetClear || !headClear) {
                break;
            }
            y--;
        }

        return y;
    }

    private boolean isSpawnSpaceClear(BlockState state, int x, int y, int z) {
        Vector3i position = Vector3i.from(x, y, z);
        return !state.is(BlockTags.LIQUID)
                && !this.hasBlockCollision(null, state, position, BoundingBox.unit(position));
    }

    @Override
    public @Nullable CloudWorldClock getDefaultClock() {
        return this.daylightClock;
    }

    @Override
    public long getGameTime() {
        return this.levelData.getGameTime();
    }

    @Override
    public boolean isDayTime() {
        return this.daylightClock != null && this.skyDarkness < 4;
    }

    @Override
    public boolean isNightTime() {
        return this.daylightClock != null && this.skyDarkness >= 4;
    }

    @Override
    public String getName() {
        return this.levelData.getName();
    }

    public long getSeed() {
        return this.levelData.getSeed();
    }

    @Override
    public Identifier getGeneratorId() {
        return this.levelData.getGenerator();
    }

    @Override
    public <T> Optional<T> getGeneratorSettings(Class<T> type) {
        Objects.requireNonNull(type, "type");
        if (this.generator instanceof PluginChunkGenerator plugin && type.isInstance(plugin.settings())) {
            return Optional.of(type.cast(plugin.settings()));
        }
        return Optional.empty();
    }

    public void doChunkGarbageCollection() {
        this.chunkManager.tick();
    }

/*    @Override
    public void setMetadata(String metadataKey, MetadataValue newMetadataValue) throws Exception {
        this.server.getLevelMetadata().setMetadata(this, metadataKey, newMetadataValue);
    }

    @Override
    public List<MetadataValue> getMetadata(String metadataKey) throws Exception {
        return this.server.getLevelMetadata().getMetadata(this, metadataKey);
    }

    @Override
    public boolean hasMetadata(String metadataKey) throws Exception {
        return this.server.getLevelMetadata().hasMetadata(this, metadataKey);
    }

    @Override
    public void removeMetadata(String metadataKey, PluginContainer owningPlugin) throws Exception {
        this.server.getLevelMetadata().removeMetadata(this, metadataKey, owningPlugin);
    }*/

    public void addEntityMovement(Entity entity, double x, double y, double z, double yaw, double pitch, double headYaw) {
        MoveEntityAbsolutePacket packet = new MoveEntityAbsolutePacket();
        packet.setRuntimeEntityId(((CloudEntity) entity).getRuntimeId());
        packet.setPosition(Vector3f.from(x, y, z));
        packet.setRotation(Vector3f.from(pitch, yaw, headYaw));

        CloudServer.broadcastPacket(((CloudEntity) entity).getViewers(), packet);
    }

    @Override
    public Weather getWeather() {
        return weatherOf(this.levelData.getRainLevel() > 0, this.levelData.getLightningLevel() > 0);
    }

    @Override
    public boolean setWeather(Weather weather) {
        return this.changeWeather(weather, 0, WeatherChangeCause.PLUGIN);
    }

    @Override
    public boolean setWeather(Weather weather, int durationTicks) {
        return this.setWeather(weather, durationTicks, WeatherChangeCause.PLUGIN);
    }

    public boolean setWeather(Weather weather, int durationTicks, WeatherChangeCause cause) {
        checkArgument(durationTicks > 0, "Weather duration must be positive");
        return this.changeWeather(weather, durationTicks, cause);
    }

    @Override
    public int getWeatherDuration() {
        if (this.getDimension() != DIMENSION_OVERWORLD || !this.doWeatherCycle()) {
            return 0;
        }

        int rainTime = this.levelData.getRainTime();
        int nextChange = this.isRaining() ? Math.min(rainTime, this.levelData.getLightningTime()) : rainTime;
        return Math.max(0, nextChange);
    }

    @Override
    public boolean strikeLightning(Vector3f position) {
        LightningBolt bolt = this.entityRegistry.create(EntityTypes.LIGHTNING_BOLT, Location.from(position, this));
        LightningStrikeEvent event = new LightningStrikeEvent(this, bolt);
        this.getServer().getEventManager().fire(event);
        return !event.cancellation().isCancelled() && ((CloudEntity) bolt).spawn();
    }

    @Override
    public void setClientWeather(ClientWeather weather) {
        checkNotNull(weather, "weather");
        checkState(weather != ClientWeather.SNOW || this.getDimension() == DIMENSION_OVERWORLD, "Client snowfall requires an Overworld level");
        ClientWeather previous = this.clientWeather;
        if (previous == weather) {
            return;
        }

        this.clientWeather = weather;
        for (CloudPlayer player : this.players.values().toArray(CloudPlayer[]::new)) {
            if (player.getLevel() == this && player.getClientWeather() == ClientWeather.INHERIT) {
                player.refreshClientWeather(previous);
            }
        }
    }

    public void sendWeather(CloudPlayer player) {
        Weather weather = player.getDisplayedWeather();
        player.sendPacket(precipitationPacket(weather));
        player.sendPacket(thunderPacket(weather));
    }

    private boolean changeWeather(Weather weather, int durationTicks, WeatherChangeCause cause) {
        checkNotNull(weather, "weather");
        boolean raining = weather != Weather.CLEAR;
        boolean thundering = weather == Weather.THUNDER;
        if (!this.applyWeather(raining, thundering, cause)) {
            return false;
        }

        int rainTime = durationTicks == 0 ? this.sampleRainTime(raining) : durationTicks;
        int thunderTime = durationTicks == 0 ? this.sampleThunderTime(thundering) : durationTicks;

        if (durationTicks > 0 && !thundering) {
            thunderTime = (int) Math.min(Integer.MAX_VALUE, (long) durationTicks + this.sampleThunderTime(false));
        }

        this.levelData.setRainTime(rainTime);
        this.levelData.setLightningTime(thunderTime);
        return true;
    }

    private void tickWeather() {
        int rainTime = this.levelData.getRainTime() - 1;
        int thunderTime = this.levelData.getLightningTime() - 1;
        if (rainTime <= 0 || thunderTime <= 0) {
            boolean raining = this.levelData.getRainLevel() > 0;
            boolean thundering = this.levelData.getLightningLevel() > 0;

            this.applyWeather(rainTime <= 0 ? !raining : raining, thunderTime <= 0 ? !thundering : thundering, WeatherChangeCause.NATURAL);
            if (rainTime <= 0) {
                rainTime = this.sampleRainTime(this.levelData.getRainLevel() > 0);
            }

            if (thunderTime <= 0) {
                thunderTime = this.sampleThunderTime(this.levelData.getLightningLevel() > 0);
            }
        }

        this.levelData.setRainTime(rainTime);
        this.levelData.setLightningTime(thunderTime);

        if (this.isThundering()) {
            for (Chunk chunk : this.getChunks()) {
                this.performThunder(chunk);
            }
        }
    }

    private boolean applyWeather(boolean raining, boolean thundering, WeatherChangeCause cause) {
        Weather previous = this.getWeather();
        Weather next = weatherOf(raining, thundering);
        if (previous != next) {
            WeatherChangeEvent event = new WeatherChangeEvent(this, previous, next, cause);
            this.server.getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                return false;
            }
        }

        this.levelData.setRainLevel(raining ? 1 : 0);
        this.levelData.setLightningLevel(thundering ? 1 : 0);
        if (previous != next) {
            this.broadcastWeatherChange(previous, next);
        }

        return true;
    }

    private void broadcastWeatherChange(Weather previous, Weather next) {
        boolean precipitationChanged = (previous == Weather.CLEAR) != (next == Weather.CLEAR);
        boolean thunderChanged = (previous == Weather.THUNDER) != (next == Weather.THUNDER);

        LevelEventPacket precipitation = precipitationChanged ? precipitationPacket(next) : null;
        LevelEventPacket thunder = thunderChanged ? thunderPacket(next) : null;

        for (CloudPlayer player : this.players.values().toArray(CloudPlayer[]::new)) {
            if (player.getLevel() != this || player.getEffectiveClientWeather() != ClientWeather.INHERIT) {
                continue;
            }

            if (precipitation != null) {
                player.sendPacket(precipitation);
            }

            if (thunder != null) {
                player.sendPacket(thunder);
            }
        }
    }

    private int sampleRainTime(boolean raining) {
        return this.random.nextInt(raining ? 12000 : 168000) + 12000;
    }

    private int sampleThunderTime(boolean thundering) {
        return thundering ? this.random.nextInt(12000) + 3600 : this.random.nextInt(168000) + 12000;
    }

    private static Weather weatherOf(boolean raining, boolean thundering) {
        if (!raining) {
            return Weather.CLEAR;
        }

        return thundering ? Weather.THUNDER : Weather.RAIN;
    }

    private static LevelEventPacket precipitationPacket(Weather weather) {
        boolean raining = weather != Weather.CLEAR;
        return weatherPacket(raining ? LevelEvent.START_RAINING : LevelEvent.STOP_RAINING, raining);
    }

    private static LevelEventPacket thunderPacket(Weather weather) {
        boolean thundering = weather == Weather.THUNDER;
        return weatherPacket(thundering ? LevelEvent.START_THUNDERSTORM : LevelEvent.STOP_THUNDERSTORM, thundering);
    }

    private static LevelEventPacket weatherPacket(LevelEvent type, boolean active) {
        LevelEventPacket packet = new LevelEventPacket();
        packet.setType(type);
        packet.setData(active ? 65535 : 0);
        packet.setPosition(Vector3f.ZERO);
        return packet;
    }

    public int getDimension() {
        return this.levelData.getDimension();
    }

    @Override
    public Difficulty getDifficulty() {
        return this.levelData.getDifficulty();
    }

    @Override
    public void setDifficulty(Difficulty difficulty) {
        this.levelData.setDifficulty(difficulty);

        SetDifficultyPacket packet = new SetDifficultyPacket();
        packet.setDifficulty(difficulty.getValue());
        for (CloudPlayer player : this.players.values()) {
            player.sendPacket(packet);
        }
    }

    public boolean canBlockSeeSky(Vector3f pos) {
        return canBlockSeeSky(pos.getFloorX(), pos.getFloorY(), pos.getFloorZ());
    }

    public boolean canBlockSeeSky(Vector3i pos) {
        return canBlockSeeSky(pos.getX(), pos.getY(), pos.getZ());
    }

    public boolean canBlockSeeSky(int x, int y, int z) {
        return this.getHighestBlockAt(x, z) < y;
    }


    public boolean isAreaLoaded(BoundingBox boundingBox) {
        if (boundingBox.getMaxY() < this.getMinHeight() || boundingBox.getMinY() >= this.getMaxHeight()) {
            return false;
        }

        int minX = GenericMath.floor(boundingBox.getMinX()) >> 4;
        int minZ = GenericMath.floor(boundingBox.getMinZ()) >> 4;
        int maxX = GenericMath.floor(boundingBox.getMaxX()) >> 4;
        int maxZ = GenericMath.floor(boundingBox.getMaxZ()) >> 4;

        for (int x = minX; x <= maxX; ++x) {
            for (int z = minZ; z <= maxZ; ++z) {
                if (!this.isChunkLoaded(x, z)) {
                    return false;
                }
            }
        }

        return true;
    }

    public int getUpdateLCG() {
        return (this.updateLCG = (this.updateLCG * 3) ^ LCG_CONSTANT);
    }

    public Generator getGenerator() {
        return this.generator;
    }

    @Override
    public String toString() {
        return "Level(id=" + id + ")";
    }
}
