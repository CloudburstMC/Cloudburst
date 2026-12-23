package org.cloudburstmc.api.player;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.ban.BanEntry;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.dialog.Dialog;
import org.cloudburstmc.api.dialog.DialogSession;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.HumanEntity;
import org.cloudburstmc.api.entity.misc.Npc;
import org.cloudburstmc.api.entity.projectile.FishingHook;
import org.cloudburstmc.api.event.player.KickCause;
import org.cloudburstmc.api.event.player.PlayerSetSpawnCause;
import org.cloudburstmc.api.event.player.PlayerSetSpawnEvent;
import org.cloudburstmc.api.form.Form;
import org.cloudburstmc.api.form.FormCloseReason;
import org.cloudburstmc.api.form.FormResult;
import org.cloudburstmc.api.inventory.ContainerView;
import org.cloudburstmc.api.inventory.InventoryType;
import org.cloudburstmc.api.inventory.InventoryView;
import org.cloudburstmc.api.inventory.slot.*;
import org.cloudburstmc.api.inventory.view.HudView;
import org.cloudburstmc.api.inventory.view.PlayerInventoryView;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.level.weather.ClientWeather;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueCloseReason;
import org.cloudburstmc.api.npc.dialogue.NpcDialogueSession;
import org.cloudburstmc.api.player.skin.Skin;
import org.cloudburstmc.api.plugin.PluginContainer;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;

import java.awt.*;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * A player connected to the server.
 */
public interface Player extends HumanEntity, CommandSender {

    /**
     * Returns whether this player has completed server login and is still connected.
     * Initial world loading may still be in progress.
     *
     * @return true if the player is online
     */
    boolean isOnline();

    /**
     * Hides the target player from this player on behalf of the specified plugin.
     */
    void hidePlayer(PluginContainer plugin, Player target);

    /**
     * Releases the specified plugin's hide. The target remains hidden if another plugin still hides them.
     */
    void showPlayer(PluginContainer plugin, Player target);

    /**
     * Returns whether the target player is not hidden from this player.
     */
    boolean canSee(Player target);

    /**
     * Returns the remote address of this connection, or null when unavailable.
     *
     * @return the remote IP address and port, or null
     */
    @Nullable
    InetSocketAddress getAddress();

    /**
     * Returns the player's profile UUID, used to identify the player across sessions.
     */
    UUID getServerId();

    /**
     * Returns this player's connection profile.
     *
     * @return the player profile
     */
    PlayerProfile getProfile();

    /**
     * Returns the settings reported by this player's client.
     *
     * @return the client information
     */
    PlayerClientInfo getClientInfo();

    /**
     * Returns the authenticated Xbox user identifier, or an empty string when unauthenticated.
     */
    String getXuid();

    /**
     * Returns whether the player's network connection is active.
     */
    boolean isConnected();

    /**
     * Returns whether the server has completed this player's initial spawn.
     * This does not indicate that the client has finished loading the world.
     */
    boolean isSpawned();

    /**
     * Checks whether this player's UUID has an active ban.
     *
     * @return true if banned
     */
    boolean isBanned();

    /**
     * Adds or replaces this player's UUID ban and optionally disconnects them.
     *
     * @param reason     the reason, or null for the default
     * @param expiration the expiration, or null for a permanent ban
     * @param source     the issuer, or null for the default
     * @param kick       whether to disconnect the player when the saved ban is active
     * @return the saved ban
     */
    BanEntry<UUID> ban(@Nullable String reason, @Nullable Instant expiration, @Nullable String source, boolean kick);

    /**
     * Checks whether this player's UUID is explicitly whitelisted.
     * Operators and players admitted while the whitelist is disabled are not implicitly listed.
     *
     * @return true if whitelisted
     */
    boolean isWhitelisted();

    /**
     * Adds or removes this player from the whitelist.
     *
     * @param value true if whitelisted
     */
    void setWhitelisted(boolean value);

    /**
     * Returns when this player first played on this server.
     *
     * @return milliseconds since the Unix epoch, or an empty optional if unknown
     */
    OptionalLong getFirstPlayed();

    /**
     * Returns when this player last joined this server.
     *
     * @return milliseconds since the Unix epoch, or an empty optional if unknown
     */
    OptionalLong getLastPlayed();

    /**
     * Checks if the player has played on this server before.
     *
     * @return true if this player has played before
     */
    boolean hasPlayedBefore();

    /**
     * Returns whether the player's eyes are below the surface of water.
     */
    boolean isInsideOfWater();

    /**
     * Reports the sneaking state independently of the resolved {@link #getPose() pose}.
     *
     * @return whether sneaking is active
     */
    boolean isSneaking();

    /**
     * Returns whether the player is sleeping in a bed.
     */
    boolean isSleeping();

    /**
     * Attempts to sleep in the bed at the supplied position in the player's level.
     *
     * @param position the bed position
     * @return whether the player started sleeping
     */
    boolean sleepOn(Vector3i position);

    /**
     * Wakes the player if they are sleeping.
     */
    void stopSleep();

    /**
     * Returns whether the player is supported by the ground.
     */
    boolean isOnGround();

    /**
     * Returns the player's main 36-slot inventory.
     *
     * <p>Armor, offhand, and crafting slots are separate. The same inventory is available
     * regardless of the open view and through {@link ContainerView#getPlayerInventory()}.</p>
     *
     * @return the player's 36-slot main inventory
     */
    PlayerInventorySlotGroup getInventory();

    /**
     * Returns the player's hotbar, a 9-slot section view (slots 0-8) that mirrors the
     * first 9 slots of {@link #getInventory()}.
     *
     * <p>Use this when you need hotbar-specific semantics (selected slot, selected item)
     * without operating on the full 36-slot inventory.</p>
     *
     * @return the hotbar section
     */
    HotbarSlotGroup getHotbar();

    /**
     * Returns the player's armor equipment slots (helmet, chestplate, leggings, boots).
     *
     * @return the armor slot group
     */
    ArmorSlotGroup getArmor();

    /**
     * Returns the player's offhand slot.
     *
     * @return the offhand slot group
     */
    OffhandSlotGroup getOffhand();

    /**
     * Returns the player's ender chest storage (27 slots).
     *
     * @return the ender chest slot group
     */
    EnderChestSlotGroup getEnderChest();

    /**
     * Returns the remaining cooldown for an item type.
     *
     * @param itemType the item type
     * @return remaining cooldown in ticks, or zero when the item is ready
     */
    int getItemCooldown(ItemType itemType);

    /**
     * Returns whether an item type is currently on cooldown.
     *
     * @param itemType the item type
     * @return whether the item is on cooldown
     */
    default boolean hasItemCooldown(ItemType itemType) {
        return this.getItemCooldown(itemType) > 0;
    }

    /**
     * Sets the cooldown shared by stacks of an item type.
     *
     * @param itemType the item type
     * @param ticks    the non-negative cooldown in ticks
     */
    void setItemCooldown(ItemType itemType, int ticks);

    /**
     * Returns this player's active fishing hook.
     *
     * @return the active hook, or {@code null} when the player is not fishing
     */
    @Nullable
    FishingHook getFishingHook();

    /**
     * Returns the player's movement speed after sprinting, potion effects and freezing.
     */
    float getMovementSpeed();

    /**
     * Returns the player's movement speed before modifiers.
     */
    float getBaseMovementSpeed();

    /**
     * Sets the player's movement speed before modifiers.
     *
     * @param speed the finite, non-negative base speed
     * @throws IllegalArgumentException if the speed is negative or not finite
     */
    void setBaseMovementSpeed(float speed);

    /**
     * Returns whether the player may use an input. Every input is allowed until it is denied.
     */
    boolean hasInputPermission(InputPermission permission);

    /**
     * Allows or denies the player an input. Denied inputs last until they are allowed again or the player leaves.
     */
    void setInputPermission(InputPermission permission, boolean allowed);

    /**
     * Returns the player's current abilities. Call {@link PlayerAbilities#update()} after
     * making changes for them to take effect.
     */
    PlayerAbilities getAbilities();

    /**
     * Returns the level the player is currently in.
     */
    Level getLevel();

    /**
     * Sets this player's displayed time without changing the level clock.
     *
     * @param time     the offset from the level time, or from the start of its current day when fixed
     * @param relative whether the displayed time follows the level clock
     */
    void setPlayerTime(long time, boolean relative);

    /**
     * Returns the displayed daylight tick count, or zero in a dimension without a daylight clock.
     */
    long getPlayerTime();

    /**
     * Returns the configured time offset.
     */
    long getPlayerTimeOffset();

    /**
     * Returns whether the displayed time follows the level clock.
     */
    boolean isPlayerTimeRelative();

    /**
     * Removes this player's time override.
     */
    default void resetPlayerTime() {
        this.setPlayerTime(0, true);
    }

    /**
     * Returns this player's weather override, or {@link ClientWeather#INHERIT}.
     */
    ClientWeather getClientWeather();

    /**
     * Overrides the level's displayed weather for this player.
     * Use {@link ClientWeather#INHERIT} to follow the level again.
     * Snowfall appears as clear weather outside the Overworld.
     */
    void setClientWeather(ClientWeather weather);

    /**
     * Returns this player's own fog settings from lowest to highest priority, or an empty list when they follow the
     * level.
     */
    List<Identifier> getFogStack();

    /**
     * Shows this player their own fog settings instead of the level's. Fog settings are defined by resource packs.
     * Any kind of fog the stack does not define, such as water fog, still comes from the biome.
     *
     * @param fogStack the fog settings from lowest to highest priority, or an empty list to follow the level again
     * @throws IllegalArgumentException if there are more than 16 fog settings
     */
    void setFogStack(List<Identifier> fogStack);

    /**
     * Returns the player's current game mode.
     *
     * @return the current {@link GameMode}
     */
    GameMode getGameMode();

    /**
     * Sets the player's game mode.
     *
     * @param gameMode the new {@link GameMode}
     */
    void setGameMode(GameMode gameMode);

    /**
     * Returns the game mode this player was in before their current one, or
     * {@code null} if the game mode has never been changed since login.
     *
     * @return the previous {@link GameMode}, or {@code null}
     */
    @Nullable
    GameMode getPreviousGameMode();

    /**
     * Returns {@code true} if the player is currently in {@link GameMode#SURVIVAL}.
     */
    default boolean isSurvival() {
        return getGameMode() == GameMode.SURVIVAL;
    }

    /**
     * Returns {@code true} if the player is currently in {@link GameMode#CREATIVE}.
     */
    default boolean isCreative() {
        return getGameMode() == GameMode.CREATIVE;
    }

    /**
     * Returns {@code true} if the player is currently in {@link GameMode#ADVENTURE}.
     */
    default boolean isAdventure() {
        return getGameMode() == GameMode.ADVENTURE;
    }

    /**
     * Returns {@code true} if the player is currently in {@link GameMode#SPECTATOR}.
     */
    default boolean isSpectator() {
        return getGameMode() == GameMode.SPECTATOR;
    }

    /**
     * Returns the current food level, from zero to twenty.
     *
     * @return food level
     */
    int getFoodLevel();

    /**
     * Sets the food level, clamped to the range from 0 to 20.
     *
     * @param level food level
     */
    void setFoodLevel(int level);

    /**
     * Returns the saturation remaining before exhaustion starts reducing food.
     *
     * @return saturation level
     */
    float getSaturation();

    /**
     * Sets the saturation level, clamped to the range from 0 to 20.
     * Saturation may exceed the current food level.
     *
     * @param saturation saturation level
     */
    void setSaturation(float saturation);

    /**
     * Returns accumulated exhaustion.
     *
     * @return exhaustion level
     */
    float getExhaustion();

    /**
     * Adds exhaustion with the supplied cause, firing
     * {@link org.cloudburstmc.api.event.player.PlayerExhaustionEvent} before the increase.
     * A zero amount still fires the event so listeners may supply an increase.
     * Negative or non-finite amounts have no effect.
     *
     * @param amount exhaustion to add
     * @param reason the cause of the increase
     * @throws NullPointerException if the reason is {@code null}
     */
    void addExhaustion(float amount, ExhaustionReason reason);

    /**
     * Returns the player's experience level.
     *
     * @return the experience level
     */
    int getExperienceLevel();

    /**
     * Returns the display name of this player.
     *
     * @return the display name component
     */
    @Override
    Component displayName();

    /**
     * Sets the display name of this player.
     *
     * @param displayName the new display name component
     */
    void displayName(Component displayName);

    /**
     * Kicks this player with the default message and {@link KickCause#PLUGIN}.
     */
    default void kick() {
        this.kick(null);
    }

    /**
     * Kicks this player with {@link KickCause#PLUGIN}.
     *
     * @param message the message shown to the player, or {@code null} for the default message
     */
    default void kick(@Nullable Component message) {
        this.kick(message, KickCause.PLUGIN);
    }

    /**
     * Kicks this player unless a {@link org.cloudburstmc.api.event.player.PlayerKickEvent} listener cancels it.
     *
     * @param message the message shown to the player, or {@code null} for the default message
     * @param cause   why the player is kicked
     */
    void kick(@Nullable Component message, KickCause cause);

    /**
     * Returns the current round-trip latency of this player's connection in milliseconds.
     *
     * @return ping in milliseconds, or 0 if the connection is not yet established
     */
    int getPing();

    /**
     * Plays a named sound at this player's position for this player only.
     *
     * @param sound  the sound to play
     * @param volume a finite, non-negative volume multiplier
     * @param pitch  a finite, positive pitch multiplier
     */
    default void playSound(SoundType sound, float volume, float pitch) {
        this.playSound(this.getPosition(), sound, volume, pitch);
    }

    /**
     * Plays a named sound for this player only. The resource-pack definition
     * determines its category and attenuation.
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
     * Plays a sound with the supplied settings at this player's current position.
     *
     * @param playback the sound and playback settings
     */
    default void playSound(SoundPlayback playback) {
        this.playSound(this.getPosition(), playback);
    }

    /**
     * Plays a sound with the supplied settings for this player only.
     *
     * @param position the finite sound origin
     * @param playback the sound and playback settings
     */
    void playSound(Vector3f position, SoundPlayback playback);

    /**
     * Plays a sound at this player's position. The resource-pack definition selects
     * the category and samples, so source and seed overrides are not applied.
     *
     * @param sound the sound to play
     */
    @Override
    default void playSound(net.kyori.adventure.sound.@NonNull Sound sound) {
        Objects.requireNonNull(sound, "sound");
        this.playSound(this.getPosition(),
                SoundType.of(Identifier.parse(sound.name().asString())),
                sound.volume(),
                sound.pitch());
    }

    /**
     * Plays a sound at a fixed position. Category and sample selection follow the
     * resource-pack definition, not the sound's source or seed overrides.
     *
     * @param sound the sound to play
     * @param x     the finite x coordinate
     * @param y     the finite y coordinate
     * @param z     the finite z coordinate
     */
    @Override
    default void playSound(net.kyori.adventure.sound.@NonNull Sound sound, double x, double y, double z) {
        Objects.requireNonNull(sound, "sound");
        this.playSound(Vector3f.from(x, y, z),
                SoundType.of(Identifier.parse(sound.name().asString())),
                sound.volume(),
                sound.pitch());
    }

    /**
     * Plays a sound at the emitter's current position. Playback is not attached
     * to subsequent movement. Category and sample selection follow the resource pack.
     *
     * @param sound   the sound to play
     * @param emitter an entity or {@link net.kyori.adventure.sound.Sound.Emitter#self()}
     * @throws IllegalArgumentException if the emitter is neither an entity nor self
     */
    @Override
    default void playSound(net.kyori.adventure.sound.@NonNull Sound sound,
                           net.kyori.adventure.sound.Sound.@NonNull Emitter emitter) {
        Objects.requireNonNull(emitter, "emitter");
        if (emitter == net.kyori.adventure.sound.Sound.Emitter.self()) {
            this.playSound(sound);
        } else if (emitter instanceof Entity entity) {
            Vector3f position = entity.getPosition();
            this.playSound(sound, position.getX(), position.getY(), position.getZ());
        } else {
            throw new IllegalArgumentException("Sound emitter must be an entity or self");
        }
    }

    /**
     * Stops all playing instances of the named sound for this player.
     *
     * @param sound the sound to stop
     */
    void stopSound(SoundType sound);

    /**
     * Stops all playing instances of the sound's identifier. Its source override
     * does not change the resource-pack category used during playback.
     *
     * @param sound the sound to stop
     */
    @Override
    default void stopSound(net.kyori.adventure.sound.@NonNull Sound sound) {
        Objects.requireNonNull(sound, "sound");
        this.stopSound(SoundType.of(Identifier.parse(sound.name().asString())));
    }

    /**
     * Stops a named sound or all sounds. Category-filtered stops are not supported.
     *
     * @param stop the sounds to stop
     * @throws IllegalArgumentException if a category filter is supplied
     */
    @Override
    default void stopSound(net.kyori.adventure.sound.@NonNull SoundStop stop) {
        Objects.requireNonNull(stop, "stop");
        if (stop.source() != null) {
            throw new IllegalArgumentException("Sound categories cannot be filtered when stopping sounds");
        }
        net.kyori.adventure.key.Key name = stop.sound();
        if (name == null) {
            this.stopAllSounds();
        } else {
            this.stopSound(SoundType.of(Identifier.parse(name.asString())));
        }
    }

    /**
     * Stops all sounds currently playing for this player.
     */
    void stopAllSounds();

    /**
     * Sends a popup message.
     *
     * @param message the popup message
     */
    void sendPopup(Component message);

    /**
     * Sends a tip message.
     *
     * @param message the tip message
     */
    void sendTip(Component message);

    /**
     * Sends an action bar message.
     *
     * @param message the action bar message
     */
    @Override
    void sendActionBar(@NonNull Component message);

    /**
     * Sends an action bar message with explicit animation timing in ticks.
     *
     * @param message the action bar message
     * @param fadeIn  fade-in duration in ticks
     * @param stay    stay duration in ticks
     * @param fadeOut fade-out duration in ticks
     */
    void sendActionBar(Component message, int fadeIn, int stay, int fadeOut);

    /**
     * Sends a title with default animation timing.
     *
     * @param title the title text
     */
    void sendTitle(Component title);

    /**
     * Sends a title and subtitle with default animation timing.
     *
     * @param title    the title text
     * @param subtitle the subtitle text
     */
    void sendTitle(Component title, Component subtitle);

    /**
     * Sends a title and subtitle with explicit animation timing in ticks.
     *
     * @param title    the title text
     * @param subtitle the subtitle text
     * @param fadeIn   fade-in duration in ticks
     * @param stay     stay duration in ticks
     * @param fadeOut  fade-out duration in ticks
     */
    void sendTitle(Component title, Component subtitle, int fadeIn, int stay, int fadeOut);

    /**
     * Sends a subtitle without replacing the current title.
     *
     * @param subtitle the subtitle text
     */
    void sendSubtitle(Component subtitle);

    /**
     * Sets title animation timing in ticks.
     *
     * @param fadeIn  fade-in duration in ticks
     * @param stay    stay duration in ticks
     * @param fadeOut fade-out duration in ticks
     */
    void setTitleTimes(int fadeIn, int stay, int fadeOut);

    /**
     * Clears the currently displayed title.
     */
    @Override
    void clearTitle();

    /**
     * Resets title text and animation timings to the client defaults.
     */
    @Override
    void resetTitle();

    /**
     * Covers the player's screen with a colour: it fades in, stays, then fades out. A new fade replaces the one on
     * screen, so a fade with no fade-in and no stay lifts the current one.
     *
     * @param color   the colour, whose alpha is ignored
     * @param fadeIn  fade-in duration in ticks
     * @param stay    duration in ticks the screen stays covered
     * @param fadeOut fade-out duration in ticks
     */
    void fadeScreen(Color color, int fadeIn, int stay, int fadeOut);

    /**
     * Saves the player's current state, waiting for the write to complete.
     */
    default void save() {
        save(false);
    }

    /**
     * Saves the player's current state when player-data saving is enabled.
     *
     * @param async whether to return before the storage write completes
     * @throws IllegalStateException if the player is closed
     */
    void save(boolean async);

    /**
     * Returns the cardinal direction the player is facing.
     */
    CardinalDirection getCardinalDirection();

    /**
     * Returns the player's respawn location, falling back to the primary level's safe spawn
     * when no valid personal spawn is set.
     */
    Location getSpawn();

    /**
     * Sets the player's personal spawn point.
     * Fires {@link PlayerSetSpawnEvent}, which may cancel the change.
     * Use {@link #clearSpawn()} to clear the personal spawn.
     *
     * @param spawn the new spawn location
     */
    void setSpawn(Location spawn);

    /**
     * Sets the player's personal spawn point with an explicit cause.
     * Fires {@link PlayerSetSpawnEvent}, which may cancel the change.
     * Use {@link #clearSpawn()} to clear the personal spawn.
     *
     * @param spawn the new spawn location
     * @param cause the reason for the change (used as the event cause)
     */
    void setSpawn(Location spawn, PlayerSetSpawnCause cause);

    /**
     * Clears the player's personal spawn point so they will respawn at the primary level's spawn.
     * Fires {@link PlayerSetSpawnEvent}, which may cancel the change.
     */
    void clearSpawn();

    /**
     * Returns the player's current skin.
     */
    Skin getSkin();

    /**
     * Changes the player's skin and updates its appearance for viewers.
     *
     * @param newSkin the replacement skin
     */
    void setSkin(Skin newSkin);

    /**
     * Returns the outstanding form, including one waiting for an inventory to close, or null if none.
     * Call on the server thread.
     */
    @Nullable
    Form<?> getOpenForm();

    /**
     * Queues a form and replaces any outstanding form. Open containers close before the form is shown.
     * The player's own inventory stays open until they close it.
     * Call on the server thread. The result completes on that thread.
     * The request completes with {@link FormCloseReason#USER_BUSY} if the client is busy, without retrying,
     * or {@link FormCloseReason#NOT_READY} if the player has not finished joining.
     * Requests rejected because the player is not ready or disconnected do not fire form events.
     *
     * @param <R>  the submitted response type
     * @param form an immutable form that may also be shown to other players
     * @return the submitted response or the reason it closed
     * @throws IllegalArgumentException if the encoded form exceeds 1 MiB
     */
    <R> CompletionStage<FormResult<R>> showForm(Form<R> form);

    /**
     * Closes or cancels the outstanding form with {@link FormCloseReason#SERVER_CLOSED}.
     * Call on the server thread.
     *
     * @return whether a form was closed or canceled
     */
    boolean closeForm();

    /**
     * Returns the outstanding DDUI session, or {@code null} if none is open.
     * Call on the server thread.
     */
    @Nullable
    DialogSession getOpenDialog();

    /**
     * Opens an independent session for an immutable DDUI definition. Call on the server thread.
     * Another managed UI causes an immediate {@link org.cloudburstmc.api.dialog.DialogCloseReason#USER_BUSY}
     * result without closing that UI or retrying.
     * Requests made before joining finishes or after disconnecting also return completed sessions.
     * These rejected requests do not fire dialog events.
     *
     * @param dialog the dialog to show
     * @return the session, including a completed session if the request was rejected
     * @throws IllegalArgumentException if the encoded dialog data exceeds 1 MiB
     */
    DialogSession showDialog(Dialog dialog);

    /**
     * Returns the outstanding NPC dialogue session, or null if none is open.
     * Call on the server thread.
     */
    @Nullable
    NpcDialogueSession getOpenNpcDialogue();

    /**
     * Opens a scene for this player, replacing their previous NPC dialogue.
     * The NPC must be alive and visible in the same level.
     * Other managed UI returns {@link NpcDialogueCloseReason#USER_BUSY} without closing that UI.
     * Requests made before joining finishes or after disconnecting return completed sessions.
     * Rejected requests do not fire dialogue events. Call on the server thread.
     *
     * @param npc      the NPC providing the portrait
     * @param dialogue the immutable scene to show
     * @return the session, including a completed session if the request was rejected
     * @throws IllegalArgumentException if the NPC is unavailable or the encoded scene exceeds 1 MiB
     */
    NpcDialogueSession showNpcDialogue(Npc npc, NpcDialogue dialogue);

    /**
     * Requests the native editor for an editable NPC in reach.
     * Requires a connected Creative-mode operator. Replaces the outstanding NPC dialogue.
     * Other managed UI prevents opening.
     * Call on the server thread.
     *
     * @param npc the editable NPC to show
     * @return whether the editor request was sent
     */
    boolean openNpcEditor(Npc npc);

    /**
     * Returns the player's HUD view (the always-visible hotbar and offhand slots).
     *
     * <p>This view is open at all times, even when a container is also open.
     * Use it to access the hotbar and offhand slot groups without holding a reference
     * to an open container view.</p>
     *
     * @return the player's HUD view
     */
    HudView getHudView();

    /**
     * Returns the explicitly open inventory view, including the player's own inventory,
     * or {@code null} when only the HUD is visible.
     * Use {@link #getInventoryView()} to include the HUD.
     *
     * @return the currently open {@link InventoryView}, or {@code null}
     */
    @Nullable
    InventoryView getOpenInventory();

    /**
     * Returns the view the player is currently viewing, never {@code null}.
     *
     * <p>Specifically:</p>
     * <ul>
     *   <li>If a container view is open (chest, furnace, etc.), returns that {@link ContainerView}.</li>
     *   <li>If the player's own inventory is open (2×2 crafting grid / armor / offhand), returns
     *       the {@link PlayerInventoryView}.</li>
     *   <li>Otherwise (normal game view, only the hotbar is visible), returns the
     *       {@link HudView}.</li>
     * </ul>
     *
     * @return the current view, never {@code null}
     */
    InventoryView getInventoryView();

    /**
     * Returns the player's own inventory view if the player currently has it open, or {@code null} otherwise.
     *
     * @return the {@link PlayerInventoryView} if the player's own inventory is open, or {@code null}
     */
    @Nullable
    PlayerInventoryView getPlayerInventoryView();

    /**
     * Returns the currently open inventory view if it matches the given type, or {@code null} otherwise.
     *
     * @param type the view type token to match
     * @param <T>  the view interface type
     * @return the open view cast to {@code T}, or {@code null} if no view is open or it is a different type
     */
    @Nullable
    @SuppressWarnings("unchecked")
    default <T extends InventoryView> T getOpenInventory(InventoryType<T> type) {
        InventoryView view = getOpenInventory();
        if (view != null && view.getType() == type) {
            return (T) view;
        }
        return null;
    }

    /**
     * Opens the given inventory view for this player. If the player already
     * has a view open it will be closed first.
     *
     * @param view the view to open
     */
    void openInventory(InventoryView view);

    /**
     * Closes the player's currently open inventory/container view.
     * If the player has no view open, this method does nothing.
     * This method is server-initiated and will notify the player's game to close the UI.
     */
    void closeInventory();

    /**
     * Opens the container associated with the given block for this player.
     * The block must be a container block (e.g. a chest, furnace, or hopper).
     * Does nothing when the player already has an inventory view open.
     *
     * @param block the container block to open
     * @throws IllegalArgumentException if the block is not a container
     */
    void openContainer(Block block);

    /**
     * Opens the container associated with the given block entity for this player.
     * The block entity must be a container (e.g. a chest, furnace, or hopper block entity).
     * Does nothing when the player already has an inventory view open.
     *
     * @param blockEntity the container block entity to open
     * @throws IllegalArgumentException if the block entity is not a container
     */
    void openContainer(BlockEntity blockEntity);
}
