package org.cloudburstmc.server.level.gameevent.vibration;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.packet.LevelEventGenericPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;

/**
 * Advances the vibration of a listener by one tick: picks the next vibration, lets it travel and
 * delivers it on arrival.
 */
@UtilityClass
public class VibrationTicker {

    private static final double PARTICLE_VIEW_DISTANCE = 32;
    private static final float PARTICLE_SPEED = 20;

    /**
     * Runs one tick of a listener.
     *
     * @param level the level of the listener
     * @param data  the vibration state of the listener
     * @param user  how the listener reacts to vibrations
     */
    public static void tick(CloudLevel level, VibrationData data, VibrationUser user) {
        if (data.getCurrentVibration() == null) {
            trySelectAndScheduleVibration(level, data, user);
        }

        VibrationInfo current = data.getCurrentVibration();
        if (current == null) {
            return;
        }

        boolean changed = data.getTravelTimeInTicks() > 0;
        tryReloadVibrationParticle(level, data, user);
        data.decrementTravelTime();
        if (data.getTravelTimeInTicks() <= 0) {
            changed = receiveVibration(level, data, user, current);
        }

        if (changed) {
            user.onDataChanged();
        }
    }

    private static void trySelectAndScheduleVibration(CloudLevel level, VibrationData data, VibrationUser user) {
        data.getSelectionStrategy().chosenCandidate(level.getGameTime()).ifPresent(vibration -> {
            data.setCurrentVibration(vibration);
            data.setTravelTimeInTicks(user.calculateTravelTimeInTicks(vibration.distance()));
            sendParticle(level, vibration.position(), user, data.getTravelTimeInTicks());
            user.onDataChanged();
            data.getSelectionStrategy().startOver();
        });
    }

    /**
     * Resends the particle of a vibration restored from storage, starting where it would be by now.
     */
    private static void tryReloadVibrationParticle(CloudLevel level, VibrationData data, VibrationUser user) {
        if (!data.isReloadVibrationParticle()) {
            return;
        }

        VibrationInfo current = data.getCurrentVibration();
        if (current == null) {
            data.setReloadVibrationParticle(false);
            return;
        }

        Vector3f origin = current.position();
        Vector3f destination = user.getPositionSource().getPosition(level).orElse(origin);
        int travelTime = data.getTravelTimeInTicks();
        int initialTravelTime = user.calculateTravelTimeInTicks(current.distance());
        double alpha = 1.0 - (double) travelTime / initialTravelTime;
        Vector3f start = Vector3f.from(
                origin.getX() + alpha * (destination.getX() - origin.getX()),
                origin.getY() + alpha * (destination.getY() - origin.getY()),
                origin.getZ() + alpha * (destination.getZ() - origin.getZ())
        );

        if (sendParticle(level, start, user, travelTime)) {
            data.setReloadVibrationParticle(false);
        }
    }

    private static boolean receiveVibration(CloudLevel level, VibrationData data, VibrationUser user, VibrationInfo vibration) {
        Vector3i origin = VibrationSystem.blockPosition(vibration.position());
        Vector3i destination = user.getPositionSource().getPosition(level).map(VibrationSystem::blockPosition).orElse(origin);
        if (user.requiresAdjacentChunksToBeTicking() && !areAdjacentChunksLoaded(level, destination)) {
            return false;
        }

        user.onReceiveVibration(level, origin, vibration.gameEvent(),
                vibration.getEntity(level).orElse(null),
                vibration.getProjectileOwner(level).orElse(null),
                VibrationListener.distanceBetweenInBlocks(origin, destination)
        );
        data.setCurrentVibration(null);
        return true;
    }

    private static boolean areAdjacentChunksLoaded(CloudLevel level, Vector3i position) {
        int chunkX = position.getX() >> 4;
        int chunkZ = position.getZ() >> 4;
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                if (level.getLoadedChunk(x, z) == null) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Shows the vibration traveling to the listener to the players near its start.
     *
     * @return whether any player was sent the particle
     */
    private static boolean sendParticle(CloudLevel level, Vector3f origin, VibrationUser user, int travelTimeInTicks) {
        Vector3f target = user.getPositionSource().getPosition(level).orElse(origin);
        NbtMap tag = NbtMap.builder()
                .putCompound("origin", vec3(origin))
                .putFloat("speed", PARTICLE_SPEED)
                .putCompound("target", vec3(target))
                .putFloat("timeToLive", travelTimeInTicks / 20f)
                .build();
        LevelEventGenericPacket packet = new LevelEventGenericPacket();
        packet.setType(LevelEvent.PARTICLE_VIBRATION_SIGNAL);
        packet.setTag(tag);

        boolean sent = false;
        for (CloudPlayer player : level.getPlayers().values()) {
            if (player.getPosition().distanceSquared(origin) < PARTICLE_VIEW_DISTANCE * PARTICLE_VIEW_DISTANCE) {
                player.sendPacket(packet);
                sent = true;
            }
        }
        return sent;
    }

    private static NbtMap vec3(Vector3f position) {
        return NbtMap.builder()
                .putString("type", "vec3")
                .putFloat("x", position.getX())
                .putFloat("y", position.getY())
                .putFloat("z", position.getZ())
                .build();
    }
}
