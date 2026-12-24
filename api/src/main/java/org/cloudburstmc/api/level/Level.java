package org.cloudburstmc.api.level;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.block.LiquidState;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.boss.DragonBattle;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gamerule.LevelGameRules;
import org.cloudburstmc.api.level.particle.ParticleEmission;
import org.cloudburstmc.api.level.particle.ParticleEmitter;
import org.cloudburstmc.api.level.particle.ParticleOptions;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.level.weather.ClientWeather;
import org.cloudburstmc.api.level.weather.Weather;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.*;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Represents a loaded level and provides access to its blocks, entities, rules, time, and weather.
 *
 * <p>Unless a method explicitly refers to loaded data, block and chunk access may load or generate chunks.
 */
public interface Level extends SignalGetter, LevelHeightAccessor {

    /**
     * Returns the server that owns this level.
     *
     * @return the server
     */
    Server getServer();

    /**
     * Returns the stable identifier used to locate this level's stored data.
     *
     * @return the level identifier
     */
    String getId();

    /**
     * Returns the level's display name.
     *
     * @return the level name
     */
    String getName();

    /**
     * Returns the fixed seed used for generation.
     *
     * @return the level seed
     */
    long getSeed();

    /**
     * @return the registered ID of this level's terrain generator
     */
    Identifier getGeneratorId();

    /**
     * Returns the immutable settings used by this level's plugin generator.
     *
     * @param type the expected settings type
     * @param <T>  the settings type
     * @return the settings, or empty if no settings match the requested type
     */
    <T> Optional<T> getGeneratorSettings(Class<T> type);

    /**
     * Returns the sea level used by this level's terrain generator.
     *
     * @return sea level
     */
    int getSeaLevel();

    /**
     * Returns the default spawn position.
     *
     * @return the spawn position
     */
    Vector3f getSpawnLocation();

    /**
     * Changes the default spawn position.
     *
     * @param position the new spawn position
     */
    void setSpawnLocation(Vector3f position);

    /**
     * Returns the game rules for this level.
     *
     * @return the level game rules
     */
    LevelGameRules getGameRules();

    /**
     * Returns this level's difficulty.
     *
     * @return the level difficulty
     */
    Difficulty getDifficulty();

    /**
     * Changes this level's difficulty.
     *
     * @param difficulty the new difficulty
     */
    void setDifficulty(Difficulty difficulty);

    /**
     * Returns the dragon battle associated with this level.
     *
     * @return the dragon battle, or {@code null} when this is not an End level
     */
    @Nullable
    DragonBattle getDragonBattle();

    /**
     * Saves changed level and chunk data.
     *
     * @return {@code true} when saving was started
     */
    default boolean save() {
        return save(false);
    }

    /**
     * Saves level and chunk data.
     *
     * @param force whether to save when automatic saving is disabled
     * @return {@code true} when saving was started
     */
    boolean save(boolean force);

    /**
     * Schedules an update of a block type at a position after a delay with
     * {@link TickPriority#NORMAL} priority. The update runs only if that block type is still
     * there when it is due. Nothing is scheduled when an update of the same block type at the
     * position is already pending.
     *
     * @param position the block position
     * @param type     the block type the update belongs to
     * @param delay    the delay in ticks
     */
    default void scheduleUpdate(Vector3i position, BlockType type, int delay) {
        this.scheduleUpdate(position, type, delay, TickPriority.NORMAL);
    }

    /**
     * Schedules an update of a block type at a position after a delay. The update runs only if
     * that block type is still there when it is due. Nothing is scheduled when an update of the
     * same block type at the position is already pending.
     *
     * @param position the block position
     * @param type     the block type the update belongs to
     * @param delay    the delay in ticks
     * @param priority the order among updates due in the same tick
     */
    void scheduleUpdate(Vector3i position, BlockType type, int delay, TickPriority priority);

    /**
     * Cancels a pending block update. If none is scheduled, this has no effect.
     *
     * @param position the block position
     * @param type     the block type the update belongs to
     */
    void cancelScheduledUpdate(Vector3i position, BlockType type);

    /**
     * Checks whether an update of a block type is scheduled at a position.
     *
     * @param position the block position
     * @param type     the block type the update belongs to
     * @return {@code true} when an update is scheduled
     */
    boolean isUpdateScheduled(Vector3i position, BlockType type);

    /**
     * Checks whether an update of a block type at a position runs later in the current tick.
     *
     * @param position the block position
     * @param type     the block type the update belongs to
     * @return {@code true} when an update is due in this tick and has not run yet
     */
    boolean willUpdateThisTick(Vector3i position, BlockType type);

    /**
     * Notifies the six neighbors of a position that a block changed there.
     *
     * @param position the changed position
     * @param source   the type of the block that caused the change
     */
    default void updateNeighborsAt(Vector3i position, BlockType source) {
        this.updateNeighborsAtExceptFromFacing(position, source, null);
    }

    /**
     * Notifies the neighbors of a position that a block changed there, skipping one side.
     *
     * @param position the changed position
     * @param source   the type of the block that caused the change
     * @param skip     the side to skip, or {@code null} to notify every side
     */
    void updateNeighborsAtExceptFromFacing(Vector3i position, BlockType source, @Nullable Direction skip);

    /**
     * Notifies the block at a position that a neighbor changed.
     *
     * @param position the position to notify
     * @param source   the type of the block that caused the change
     */
    void neighborChanged(Vector3i position, BlockType source);

    /**
     * Tells the block at a position that a neighbor's state changed, so that it can update its
     * shape.
     *
     * @param direction        the direction from the updated block toward the neighbor
     * @param position         the position of the block to update
     * @param neighborPosition the position of the neighbor
     * @param neighborState    the new state of the neighbor
     * @param flags            the {@link BlockUpdateFlags} to store a changed shape with
     * @param limit            the remaining depth of recursive shape updates
     */
    void neighborShapeChanged(Direction direction, Vector3i position, Vector3i neighborPosition, BlockState neighborState, int flags, int limit);

    /**
     * Notifies the blocks that read the analog output of the block at a position, directly or
     * through a conductor.
     *
     * @param position the position of the block with the analog output
     * @param source   the type of the block whose output changed
     */
    void updateNeighbourForOutputSignal(Vector3i position, BlockType source);

    /**
     * Queues a block event for later in the tick. Identical events are queued once, and an event
     * runs only if the block at the position is still of the given type.
     *
     * @param position the block position
     * @param type     the block type that receives the event
     * @param event    the event identifier
     * @param data     the event data
     */
    void blockEvent(Vector3i position, BlockType type, int event, int data);

    /**
     * Defers neighbor notifications caused by block-state changes until the action finishes.
     * State changes and other updates still occur immediately. Nested batches flush after the outermost action.
     * Changes are not rolled back if the action throws.
     *
     * @param action the block changes to perform
     */
    void batchBlockUpdates(Runnable action);

    /**
     * Notifies the game event listeners near a position, such as sculk sensors, of a game event.
     *
     * @param event    the game event
     * @param position the position where the event happened
     * @param context  what caused the event
     */
    void sendGameEvent(GameEvent event, Vector3f position, GameEventContext context);

    /**
     * Notifies listeners of a game event at the center of a block.
     *
     * @param event    the game event
     * @param position the block where the event happened
     * @param context  what caused the event
     */
    default void sendGameEvent(GameEvent event, Vector3i position, GameEventContext context) {
        this.sendGameEvent(event, position.toFloat().add(0.5f, 0.5f, 0.5f), context);
    }

    /**
     * Notifies listeners of a game event caused by an entity at the center of a block.
     *
     * @param sourceEntity the entity that caused the event, or {@code null}
     * @param event        the game event
     * @param position     the block where the event happened
     */
    default void sendGameEvent(@Nullable Entity sourceEntity, GameEvent event, Vector3i position) {
        this.sendGameEvent(event, position, GameEventContext.of(sourceEntity));
    }

    /**
     * Notifies listeners of a game event caused by an entity.
     *
     * @param sourceEntity the entity that caused the event, or {@code null}
     * @param event        the game event
     * @param position     the position where the event happened
     */
    default void sendGameEvent(@Nullable Entity sourceEntity, GameEvent event, Vector3f position) {
        this.sendGameEvent(event, position, GameEventContext.of(sourceEntity));
    }

    /**
     * Returns the biome ID at a position.
     *
     * @param x the block X coordinate
     * @param y the block Y coordinate
     * @param z the block Z coordinate
     * @return the biome ID
     */
    int getBiomeId(int x, int y, int z);

    /**
     * Changes the biome at a position.
     *
     * @param x       the block X coordinate
     * @param y       the block Y coordinate
     * @param z       the block Z coordinate
     * @param biomeId the biome ID
     */
    void setBiomeId(int x, int y, int z, int biomeId);

    /**
     * Returns the highest non-air block in a column.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the block Y coordinate, or {@code -1} when the column is empty
     */
    int getHighestBlock(int x, int z);

    /**
     * Returns the block entity at a position.
     *
     * @param position the block position
     * @return the block entity, or {@code null} when none is present
     */
    @Nullable
    BlockEntity getBlockEntity(Vector3i position);

    /**
     * Checks whether a position has an unobstructed view of the sky.
     *
     * @param position the block position
     * @return {@code true} when the position can see the sky
     */
    boolean canBlockSeeSky(Vector3i position);

    /**
     * Checks whether rain falls on a position. Snowfall and covered positions do not count.
     *
     * @param position the block position
     * @return {@code true} when rain reaches the position
     */
    boolean isRainingAt(Vector3i position);

    /**
     * Returns the greater of sky and block light at a position.
     *
     * @param position the block position
     * @return the light level from {@code 0} to {@code 15}
     */
    int getFullLight(Vector3i position);

    /**
     * Returns the liquid in either block layer.
     *
     * @param position the block position
     * @return the liquid state, or the empty liquid state when none is present
     */
    default LiquidState getLiquidState(Vector3i position) {
        return getBlock(position).getLiquid();
    }

    /**
     * Returns the liquid surface height at a block position.
     *
     * @param position the block position
     * @return the height from {@code 0} for no liquid to {@code 1} for a full column
     */
    float getLiquidHeight(Vector3i position);

    /**
     * Returns the direction in which liquid at a block position is flowing.
     *
     * @param position the block position
     * @return the normalized flow vector, or the zero vector when there is no flow
     */
    Vector3f getLiquidFlow(Vector3i position);

    /**
     * Checks whether liquid can occupy the primary or secondary block layer.
     *
     * @param position the block position
     * @param liquid   the liquid state
     * @return whether the liquid can be placed
     */
    boolean canSetLiquidState(Vector3i position, LiquidState liquid);

    /**
     * Places liquid in the primary layer or in a block state that can contain it.
     *
     * @param position the block position
     * @param liquid   the liquid state to place
     * @return whether the liquid was placed
     */
    boolean setLiquidState(Vector3i position, LiquidState liquid);

    /**
     * Removes liquid from either block layer without removing its container.
     *
     * @param position the block position
     * @return whether liquid was removed
     */
    boolean removeLiquid(Vector3i position);

    /**
     * Breaks a block without a player or tool.
     *
     * @param position the block position
     * @return the resulting tool stack, or {@code null} if the block was not broken
     */
    default @Nullable ItemStack breakBlock(Vector3i position) {
        return this.breakBlock(position, null);
    }

    /**
     * Breaks a block using a tool without a player.
     *
     * @param position the block position
     * @param item     the tool, or {@code null} for an empty hand
     * @return the resulting tool stack, or {@code null} if the block was not broken
     */
    default @Nullable ItemStack breakBlock(Vector3i position, @Nullable ItemStack item) {
        return this.breakBlock(position, item, null);
    }

    /**
     * Breaks a block on behalf of a player.
     *
     * @param position the block position
     * @param item     the tool, or {@code null} for an empty hand
     * @param player   the player, or {@code null} for no player
     * @return the resulting tool stack, or {@code null} if the block was not broken
     */
    default @Nullable ItemStack breakBlock(Vector3i position, @Nullable ItemStack item, @Nullable Player player) {
        return this.breakBlock(position, item, player, false);
    }

    /**
     * Breaks a block on behalf of a player.
     *
     * @param position        the block position
     * @param item            the tool, or {@code null} for an empty hand
     * @param player          the player, or {@code null} for no player
     * @param createParticles whether to send block-break particles
     * @return the resulting tool stack, or {@code null} if the block was not broken
     */
    @Nullable
    ItemStack breakBlock(Vector3i position, @Nullable ItemStack item, @Nullable Player player, boolean createParticles);

    /**
     * Applies an explosion at a position. Cancelling its block or entity explosion event
     * prevents block destruction and fire. Entity damage and visual effects still occur.
     *
     * @param position explosion center
     * @param settings radius, block interaction, fire, and source
     * @return {@code true} when the explosion was applied
     */
    boolean explode(Vector3f position, ExplosionSettings settings);

    /**
     * Returns the players currently present in this level, keyed by unique entity ID.
     *
     * @return the players in this level
     */
    Map<Long, ? extends Player> getPlayers();

    /**
     * Returns the entities currently loaded in this level.
     *
     * @return loaded entities
     */
    Set<? extends Entity> getEntities();

    /**
     * Gets entities whose bounding boxes intersect the supplied box.
     *
     * @param boundingBox the search box
     * @return the matching entities
     */
    Set<? extends Entity> getNearbyEntities(BoundingBox boundingBox);

    /**
     * Gets entities whose bounding boxes intersect the supplied box and match a filter.
     *
     * @param boundingBox the search box
     * @param filter      the entity filter, or {@code null} to include all nearby entities
     * @return the matching entities
     */
    Set<? extends Entity> getNearbyEntities(BoundingBox boundingBox, @Nullable Predicate<? super Entity> filter);

    /**
     * Traces a segment against the requested block shapes and liquids without loading chunks.
     * Tracing stops at the first unloaded cell.
     *
     * @param context the segment and shape rules
     * @return the nearest hit, or a miss at the segment end or first unloaded cell
     */
    HitResult rayTraceBlocks(RayTraceContext context);

    /**
     * Finds the first entity collision along a line segment.
     *
     * @param start   the segment start
     * @param end     the segment end
     * @param raySize expands entity hitboxes by this amount
     * @param filter  selects entities eligible for a hit
     * @return the nearest entity hit, or a miss at the segment end
     */
    HitResult rayTraceEntities(Vector3f start, Vector3f end, float raySize, Predicate<? super Entity> filter);

    /**
     * Finds the first block, liquid, or eligible entity collision along a segment.
     * Entities beyond an unloaded cell are excluded.
     *
     * @param context      the segment and block shape rules
     * @param raySize      expands entity hitboxes by this amount
     * @param entityFilter selects entities eligible for a hit
     * @return the nearest hit, or a miss at the segment end or first unloaded cell
     */
    HitResult rayTrace(RayTraceContext context, float raySize, Predicate<? super Entity> entityFilter);

    /**
     * Tests whether a bounding box collides with blocks or entities in this level.
     *
     * @param boundingBox the box to test
     * @return {@code true} if the box collides
     */
    default boolean hasCollision(BoundingBox boundingBox) {
        return this.hasCollision(null, boundingBox);
    }

    /**
     * Tests whether an entity's current bounding box collides with blocks or other entities.
     *
     * @param entity the entity to test
     * @return {@code true} if the entity collides
     */
    default boolean hasCollision(Entity entity) {
        return this.hasCollision(entity, entity.getBoundingBox());
    }

    /**
     * Tests whether a bounding box collides with blocks or entities in this level.
     *
     * <p>The supplied entity is excluded from entity collision checks.</p>
     *
     * @param entity      the entity being tested, or {@code null}
     * @param boundingBox the box to test
     * @return {@code true} if the box collides
     */
    default boolean hasCollision(@Nullable Entity entity, BoundingBox boundingBox) {
        return this.hasCollision(entity, boundingBox, true);
    }

    /**
     * Tests whether a bounding box collides in this level.
     *
     * @param entity          the entity being tested, or {@code null}
     * @param boundingBox     the box to test
     * @param includeEntities whether entity collisions should be included
     * @return {@code true} if the box collides
     */
    boolean hasCollision(@Nullable Entity entity, BoundingBox boundingBox, boolean includeEntities);

    /**
     * Tests whether a bounding box collides with block collision shapes.
     *
     * @param entity      the entity being tested, or {@code null}
     * @param boundingBox the box to test
     * @return {@code true} if any block collision shape overlaps the box
     */
    boolean hasBlockCollision(@Nullable Entity entity, BoundingBox boundingBox);

    /**
     * Tests whether a bounding box collides with collidable entities.
     *
     * @param entity      the entity being tested, or {@code null}
     * @param boundingBox the box to test
     * @return {@code true} if any entity collision shape overlaps the box
     */
    boolean hasEntityCollision(@Nullable Entity entity, BoundingBox boundingBox);

    /**
     * Tests whether a block-local shape collides with collidable entities.
     *
     * @param entity   the entity being tested, or {@code null}
     * @param shape    the shape in block-local coordinates
     * @param position the block position where the shape is placed
     * @return {@code true} if any entity collision shape overlaps the placed shape
     */
    boolean hasEntityCollision(@Nullable Entity entity, VoxelShape shape, Vector3i position);

    /**
     * Checks whether entities obstruct a block forming in the supplied shape.
     * Dropped items, projectiles and spectators do not obstruct formation.
     *
     * @param shape    the block-local shape to test
     * @param position the block position where the shape is placed
     * @return {@code true} when an entity obstructs formation
     */
    boolean hasPlacementObstruction(VoxelShape shape, Vector3i position);

    /**
     * Drops an item at the center of a block position.
     *
     * @param position the block position
     * @param item     the item to drop
     * @return the created dropped-item entity
     */
    default DroppedItem dropItem(Vector3i position, ItemStack item) {
        return dropItem(position.toFloat().add(0.5f, 0f, 0.5f), item);
    }

    /**
     * Drops an item at a position using default motion and pickup delay.
     *
     * @param position the drop position
     * @param item     the item to drop
     * @return the created dropped-item entity
     */
    default DroppedItem dropItem(Vector3f position, ItemStack item) {
        return dropItem(position, item, null);
    }

    /**
     * Drops an item at a position.
     *
     * @param position the drop position
     * @param item     the item to drop
     * @param motion   the initial motion, or {@code null} for default motion
     * @return the created dropped-item entity
     */
    default DroppedItem dropItem(Vector3f position, ItemStack item, @Nullable Vector3f motion) {
        return dropItem(position, item, motion, false);
    }

    /**
     * Drops an item at a position with a pickup delay.
     *
     * @param position the drop position
     * @param item     the item to drop
     * @param motion   the initial motion, or {@code null} for default motion
     * @param delay    the pickup delay in ticks
     * @return the created dropped-item entity
     */
    default DroppedItem dropItem(Vector3f position, ItemStack item, @Nullable Vector3f motion, int delay) {
        return dropItem(position, item, motion, false, delay);
    }

    /**
     * Drops an item at a position using the default pickup delay.
     *
     * @param position   the drop position
     * @param item       the item to drop
     * @param motion     the initial motion, or {@code null} for default motion
     * @param dropAround whether default motion should spread outward
     * @return the created dropped-item entity
     */
    default DroppedItem dropItem(Vector3f position, ItemStack item, @Nullable Vector3f motion, boolean dropAround) {
        return dropItem(position, item, motion, dropAround, 10);
    }

    /**
     * Attempts to spawn a dropped item with the given motion and pickup delay.
     *
     * @param position   the drop position
     * @param item       the item to drop
     * @param motion     the initial motion, or {@code null} for default motion
     * @param dropAround whether default motion should spread outward
     * @param delay      the pickup delay in ticks
     * @return the dropped-item entity, even if its spawn was canceled
     */
    DroppedItem dropItem(Vector3f position, ItemStack item, @Nullable Vector3f motion, boolean dropAround, int delay);

    /**
     * Returns the daylight clock, or {@code null} in a dimension without a daylight cycle.
     */
    @Nullable
    WorldClock getDefaultClock();

    /**
     * Returns elapsed simulation ticks. Daylight changes and pauses do not change this value.
     */
    long getGameTime();

    /**
     * Returns whether outside light is bright enough for daytime behavior.
     */
    boolean isDayTime();

    /**
     * Returns whether outside light is dark enough for nighttime behavior.
     */
    boolean isNightTime();

    /**
     * Returns the moon phase, or a full moon when this level has no daylight clock.
     */
    default MoonPhase getMoonPhase() {
        WorldClock clock = this.getDefaultClock();
        return clock == null ? MoonPhase.FULL_MOON : MoonPhase.forDay(DayCycle.day(clock.getTotalTicks()));
    }

    /**
     * Returns the level's gameplay weather, regardless of client overrides.
     */
    Weather getWeather();

    /**
     * Changes gameplay weather for a duration chosen by the weather cycle.
     *
     * @return false if the change was cancelled
     */
    boolean setWeather(Weather weather);

    /**
     * Changes gameplay weather for a fixed duration. The duration only counts down while weather cycles.
     *
     * @return false if the change was cancelled
     * @throws IllegalArgumentException if the duration is not positive
     */
    boolean setWeather(Weather weather, int durationTicks);

    /**
     * Returns the ticks until the next scheduled gameplay weather change.
     * Returns zero when weather cycling is disabled or unsupported.
     */
    int getWeatherDuration();

    /**
     * Returns whether precipitation is active, including during thunderstorms.
     */
    default boolean isRaining() {
        return this.getWeather() != Weather.CLEAR;
    }

    /**
     * Returns whether a thunderstorm is active.
     */
    default boolean isThundering() {
        return this.getWeather() == Weather.THUNDER;
    }

    /**
     * Attempts to spawn a lightning bolt at the given position.
     *
     * @param position the strike position
     * @return {@code true} if the bolt spawned, or {@code false} otherwise
     */
    boolean strikeLightning(Vector3f position);

    /**
     * Returns the level's client weather override, or {@link ClientWeather#INHERIT}.
     */
    ClientWeather getClientWeather();

    /**
     * Sets the weather shown to players without a personal override.
     * Use {@link ClientWeather#INHERIT} to show gameplay weather.
     *
     * @throws IllegalStateException if snowfall is selected outside an Overworld level
     */
    void setClientWeather(ClientWeather weather);

    /**
     * Returns the fog settings shown to players without a personal fog stack, from lowest to highest priority.
     */
    List<Identifier> getFogStack();

    /**
     * Sets the fog settings shown to players without a personal fog stack. Fog settings are defined by resource packs.
     * Any kind of fog the stack does not define, such as water fog, still comes from the biome.
     *
     * @param fogStack the fog settings from lowest to highest priority, or an empty list to only show biome fog
     * @throws IllegalArgumentException if there are more than 16 fog settings
     */
    void setFogStack(List<Identifier> fogStack);

    /**
     * Plays a named sound for players in this level. Its resource-pack definition
     * determines the audible range and category.
     *
     * @param position the sound origin
     * @param sound    the sound to play
     */
    default void playSound(Vector3f position, SoundType sound) {
        this.playSound(position, sound, 1, 1);
    }

    /**
     * Plays a named sound at the center of a block.
     *
     * @param position the block position
     * @param sound    the sound to play
     */
    default void playSound(Vector3i position, SoundType sound) {
        this.playSound(position.toFloat().add(0.5f, 0.5f, 0.5f), sound);
    }

    /**
     * Plays a named sound at the center of a block with adjusted volume and pitch.
     *
     * @param position the block position
     * @param sound    the sound to play
     * @param volume   a finite, non-negative volume multiplier
     * @param pitch    a finite, positive pitch multiplier
     */
    default void playSound(Vector3i position, SoundType sound, float volume, float pitch) {
        this.playSound(position.toFloat().add(0.5f, 0.5f, 0.5f), sound, volume, pitch);
    }

    /**
     * Plays a named sound for players in this level. Playback and attenuation are
     * determined by the resource-pack definition.
     *
     * @param position the finite sound origin
     * @param sound    the sound to play
     * @param volume   a finite, non-negative volume multiplier
     * @param pitch    a finite, positive pitch multiplier
     */
    default void playSound(Vector3f position, SoundType sound, float volume, float pitch) {
        this.playSound(position, new SoundPlayback(sound, volume, pitch));
    }

    /**
     * Plays a named sound only for the supplied players. An empty recipient list
     * does not send the sound to anyone.
     *
     * @param position the finite sound origin
     * @param sound    the sound to play
     * @param volume   a finite, non-negative volume multiplier
     * @param pitch    a finite, positive pitch multiplier
     * @param players  the recipients
     */
    default void playSound(Vector3f position, SoundType sound, float volume, float pitch, Player... players) {
        this.playSound(position, new SoundPlayback(sound, volume, pitch), players);
    }

    /**
     * Plays a sound with the supplied playback settings for players in this level.
     *
     * @param position the finite sound origin
     * @param playback the sound and playback settings
     */
    void playSound(Vector3f position, SoundPlayback playback);

    /**
     * Plays a sound with the supplied settings only for the supplied players.
     *
     * @param position the finite sound origin
     * @param playback the sound and playback settings
     * @param players  the recipients, empty to send to nobody
     */
    void playSound(Vector3f position, SoundPlayback playback, Player... players);

    /**
     * Plays a block effect for players tracking the surrounding chunk.
     * Does not change the block or drop items.
     *
     * @param position the block position
     * @param state    the state supplying the particles and sound
     * @param effect   the particles and sound to play
     */
    void playBlockEffect(Vector3i position, BlockState state, BlockEffect effect);

    /**
     * Spawns a built-in particle at a position for players tracking the surrounding chunk.
     *
     * @param particle the particle to spawn
     * @param position the particle position
     */
    default void spawnParticle(ParticleOptions particle, Vector3f position) {
        this.spawnParticle(new ParticleEmission(particle), position);
    }

    /**
     * Spawns a built-in particle only for the supplied players. An empty recipient
     * list does not send the particle to anyone.
     *
     * @param particle the particle to spawn
     * @param position the particle position
     * @param players  the players to receive the particle
     */
    default void spawnParticle(ParticleOptions particle, Vector3f position, Player... players) {
        this.spawnParticle(new ParticleEmission(particle), position, players);
    }

    /**
     * Spawns a particle group for players tracking the chunks where its particles appear.
     * Unsupported options or missing required values are rejected before any particles are sent.
     *
     * @param emission the particle values, count, and spread
     * @param position the finite group origin
     * @throws IllegalArgumentException if the particle does not support the supplied options
     */
    void spawnParticle(ParticleEmission emission, Vector3f position);

    /**
     * Spawns a particle group only for the supplied players.
     *
     * @param emission the particle values, count, and spread
     * @param position the finite group origin
     * @param players  the recipients, empty to send to nobody
     * @throws IllegalArgumentException if the particle does not support the supplied options
     */
    void spawnParticle(ParticleEmission emission, Vector3f position, Player... players);

    /**
     * Spawns a named resource-pack particle emitter for players tracking the surrounding chunk.
     * The identifier must refer to a particle effect in their resource packs.
     *
     * @param effect   the particle emitter identifier
     * @param position the finite emitter position
     */
    default void spawnParticleEffect(Identifier effect, Vector3f position) {
        this.spawnParticleEffect(new ParticleEmitter(effect), position);
    }

    /**
     * Spawns a named resource-pack particle emitter only for the supplied players.
     * An empty recipient list does not send the effect to anyone.
     *
     * @param effect   the particle emitter identifier
     * @param position the finite emitter position
     * @param players  the recipients
     */
    default void spawnParticleEffect(Identifier effect, Vector3f position, Player... players) {
        this.spawnParticleEffect(new ParticleEmitter(effect), position, players);
    }

    /**
     * Spawns a named emitter with optional entity attachment and initial variables.
     * An attachment must belong to this level. Attached positions are entity-relative offsets.
     *
     * @param emitter  the resource-pack emitter and its settings
     * @param position the finite world position or attachment offset
     */
    void spawnParticleEffect(ParticleEmitter emitter, Vector3f position);

    /**
     * Spawns a named emitter only for the supplied players.
     * An attachment must belong to this level. Attached positions are entity-relative offsets.
     *
     * @param emitter  the resource-pack emitter and its settings
     * @param position the finite world position or attachment offset
     * @param players  the recipients, empty to send to nobody
     */
    void spawnParticleEffect(ParticleEmitter emitter, Vector3f position, Player... players);
}
