package org.cloudburstmc.server.level.gameevent.vibration;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.level.gameevent.GameEvent;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

/**
 * Stores the vibration state of a listener in the {@code VibrationListener} compound of its owner.
 * Game events are stored by their numeric storage ID, and a vibration whose game event has none is
 * not stored.
 */
@UtilityClass
public class VibrationDataNbt {

    public static final String TAG_VIBRATION_LISTENER = "VibrationListener";

    private static final String TAG_EVENT = "event";
    private static final String TAG_PENDING = "pending";
    private static final String TAG_SELECTOR = "selector";
    private static final String TAG_TICKS = "ticks";
    private static final String TAG_SELECTOR_TICK = "tick";
    private static final String TAG_SELECTOR_CONTEXT = "context";
    private static final String TAG_DISTANCE = "distance";
    private static final String TAG_SOURCE = "source";
    private static final String TAG_PROJECTILE = "projectile";
    private static final String TAG_VIBRATION = "vibration";
    private static final String TAG_X = "x";
    private static final String TAG_Y = "y";
    private static final String TAG_Z = "z";

    private static final Object2IntMap<GameEvent> STORAGE_IDS = new Object2IntOpenHashMap<>();
    private static final Int2ObjectMap<GameEvent> BY_STORAGE_ID = new Int2ObjectOpenHashMap<>();

    static {
        STORAGE_IDS.put(GameEvents.BLOCK_ACTIVATE, 1);
        STORAGE_IDS.put(GameEvents.BLOCK_ATTACH, 2);
        STORAGE_IDS.put(GameEvents.BLOCK_CHANGE, 3);
        STORAGE_IDS.put(GameEvents.BLOCK_CLOSE, 4);
        STORAGE_IDS.put(GameEvents.BLOCK_DEACTIVATE, 5);
        STORAGE_IDS.put(GameEvents.BLOCK_DESTROY, 6);
        STORAGE_IDS.put(GameEvents.BLOCK_DETACH, 7);
        STORAGE_IDS.put(GameEvents.BLOCK_OPEN, 8);
        STORAGE_IDS.put(GameEvents.BLOCK_PLACE, 9);
        STORAGE_IDS.put(GameEvents.BOUNCE, 10);
        STORAGE_IDS.put(GameEvents.CONTAINER_CLOSE, 11);
        STORAGE_IDS.put(GameEvents.CONTAINER_OPEN, 12);
        STORAGE_IDS.put(GameEvents.DRINK, 14);
        STORAGE_IDS.put(GameEvents.EAT, 15);
        STORAGE_IDS.put(GameEvents.ELYTRA_GLIDE, 16);
        STORAGE_IDS.put(GameEvents.ENTITY_DAMAGE, 17);
        STORAGE_IDS.put(GameEvents.ENTITY_DIE, 18);
        STORAGE_IDS.put(GameEvents.ENTITY_DISMOUNT, 19);
        STORAGE_IDS.put(GameEvents.ENTITY_INTERACT, 20);
        STORAGE_IDS.put(GameEvents.ENTITY_MOUNT, 21);
        STORAGE_IDS.put(GameEvents.STEP, 22);
        STORAGE_IDS.put(GameEvents.ENTITY_PLACE, 23);
        STORAGE_IDS.put(GameEvents.ENTITY_ACTION, 25);
        STORAGE_IDS.put(GameEvents.EQUIP, 26);
        STORAGE_IDS.put(GameEvents.EXPLODE, 27);
        STORAGE_IDS.put(GameEvents.FLAP, 28);
        STORAGE_IDS.put(GameEvents.FLUID_PICKUP, 29);
        STORAGE_IDS.put(GameEvents.FLUID_PLACE, 30);
        STORAGE_IDS.put(GameEvents.HIT_GROUND, 31);
        STORAGE_IDS.put(GameEvents.ITEM_INTERACT_FINISH, 32);
        STORAGE_IDS.put(GameEvents.ITEM_INTERACT_START, 33);
        STORAGE_IDS.put(GameEvents.LIGHTNING_STRIKE, 34);
        STORAGE_IDS.put(GameEvents.NOTE_BLOCK_PLAY, 36);
        STORAGE_IDS.put(GameEvents.PRIME_FUSE, 39);
        STORAGE_IDS.put(GameEvents.PROJECTILE_LAND, 40);
        STORAGE_IDS.put(GameEvents.PROJECTILE_SHOOT, 41);
        STORAGE_IDS.put(GameEvents.RESONATE_1, 42);
        STORAGE_IDS.put(GameEvents.RESONATE_2, 43);
        STORAGE_IDS.put(GameEvents.RESONATE_3, 44);
        STORAGE_IDS.put(GameEvents.RESONATE_4, 45);
        STORAGE_IDS.put(GameEvents.RESONATE_5, 46);
        STORAGE_IDS.put(GameEvents.RESONATE_6, 47);
        STORAGE_IDS.put(GameEvents.RESONATE_7, 48);
        STORAGE_IDS.put(GameEvents.RESONATE_8, 49);
        STORAGE_IDS.put(GameEvents.RESONATE_9, 50);
        STORAGE_IDS.put(GameEvents.RESONATE_10, 51);
        STORAGE_IDS.put(GameEvents.RESONATE_11, 52);
        STORAGE_IDS.put(GameEvents.RESONATE_12, 53);
        STORAGE_IDS.put(GameEvents.RESONATE_13, 54);
        STORAGE_IDS.put(GameEvents.RESONATE_14, 55);
        STORAGE_IDS.put(GameEvents.RESONATE_15, 56);
        STORAGE_IDS.put(GameEvents.SCULK_SENSOR_TENDRILS_CLICKING, 58);
        STORAGE_IDS.put(GameEvents.SHEAR, 59);
        STORAGE_IDS.put(GameEvents.SHRIEK, 60);
        STORAGE_IDS.put(GameEvents.SPLASH, 62);
        STORAGE_IDS.put(GameEvents.SWIM, 63);
        STORAGE_IDS.put(GameEvents.TELEPORT, 64);
        STORAGE_IDS.put(GameEvents.UNEQUIP, 65);
        STORAGE_IDS.defaultReturnValue(-1);
        for (Object2IntMap.Entry<GameEvent> entry : STORAGE_IDS.object2IntEntrySet()) {
            BY_STORAGE_ID.put(entry.getIntValue(), entry.getKey());
        }
    }

    /**
     * Reads the vibration state from the compound of its owner. A vibration on its way when it was
     * saved shows its particle again once a player is near.
     *
     * @param owner the compound that holds the {@code VibrationListener} compound
     * @return the vibration state, empty when none was stored
     */
    public static VibrationData load(NbtMap owner) {
        VibrationData data = new VibrationData();
        NbtMap listener = owner.getCompound(TAG_VIBRATION_LISTENER, NbtMap.EMPTY);
        VibrationInfo current = readVibration(listener.getCompound(TAG_PENDING, NbtMap.EMPTY));
        data.setCurrentVibration(current);
        data.setTravelTimeInTicks(Math.max(0, listener.getInt(TAG_TICKS, 0)));
        data.setReloadVibrationParticle(true);

        NbtMap selector = listener.getCompound(TAG_SELECTOR, NbtMap.EMPTY);
        VibrationInfo candidate = readVibration(selector.getCompound(TAG_SELECTOR_CONTEXT, NbtMap.EMPTY));
        data.getSelectionStrategy().restore(candidate, readTick(selector));
        return data;
    }

    /**
     * Writes the vibration state into the compound of its owner.
     *
     * @param data  the vibration state
     * @param owner the compound that receives the {@code VibrationListener} compound
     */
    public static void save(VibrationData data, NbtMapBuilder owner) {
        NbtMapBuilder listener = NbtMap.builder();
        VibrationInfo current = data.getCurrentVibration();
        NbtMap pending = current == null ? null : writeVibration(current);
        if (pending != null) {
            listener.putInt(TAG_EVENT, pending.getInt(TAG_VIBRATION));
            listener.putCompound(TAG_PENDING, pending);
            listener.putInt(TAG_TICKS, data.getTravelTimeInTicks());
        }

        NbtMapBuilder selector = NbtMap.builder();
        VibrationInfo candidate = data.getSelectionStrategy().getCandidate();
        NbtMap context = candidate == null ? null : writeVibration(candidate);
        if (context != null) {
            selector.putLong(TAG_SELECTOR_TICK, data.getSelectionStrategy().getCandidateTick());
            selector.putCompound(TAG_SELECTOR_CONTEXT, context);
        }

        listener.putCompound(TAG_SELECTOR, selector.build());
        owner.putCompound(TAG_VIBRATION_LISTENER, listener.build());
    }

    private static @Nullable VibrationInfo readVibration(NbtMap tag) {
        GameEvent event = BY_STORAGE_ID.get(tag.getInt(TAG_VIBRATION, -1));
        if (event == null) {
            return null;
        }

        Vector3f position = Vector3f.from(tag.getInt(TAG_X, 0), tag.getInt(TAG_Y, 0), tag.getInt(TAG_Z, 0));
        return new VibrationInfo(event, Math.max(0, tag.getFloat(TAG_DISTANCE, 0)), position,
                tag.getLong(TAG_SOURCE, VibrationInfo.NO_ENTITY), tag.getLong(TAG_PROJECTILE, VibrationInfo.NO_ENTITY), null);
    }

    private static @Nullable NbtMap writeVibration(VibrationInfo vibration) {
        int id = STORAGE_IDS.getInt(vibration.gameEvent());
        if (id < 0) {
            return null;
        }

        Vector3f position = vibration.position();
        NbtMapBuilder tag = NbtMap.builder()
                .putFloat(TAG_DISTANCE, vibration.distance())
                .putLong(TAG_SOURCE, vibration.sourceId())
                .putInt(TAG_VIBRATION, id)
                .putInt(TAG_X, position.getFloorX())
                .putInt(TAG_Y, position.getFloorY())
                .putInt(TAG_Z, position.getFloorZ());
        if (vibration.projectileOwnerId() != VibrationInfo.NO_ENTITY) {
            tag.putLong(TAG_PROJECTILE, vibration.projectileOwnerId());
        }

        return tag.build();
    }

    private static long readTick(NbtMap selector) {
        Object tick = selector.get(TAG_SELECTOR_TICK);
        return tick instanceof Number number ? number.longValue() : -1;
    }
}
