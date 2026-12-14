package org.cloudburstmc.server.item.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.util.BlockSupport;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.SoundPacketFactory;

import java.util.random.RandomGenerator;

@UtilityClass
public class ChorusFruitTeleport {

    private static final int TELEPORT_ATTEMPTS = 16;
    private static final double TELEPORT_DIAMETER = 16;

    public static void teleport(LivingEntity entity) {
        if (entity.getVehicle() != null && !entity.dismount(entity.getVehicle())) {
            return;
        }

        CloudLevel level = (CloudLevel) entity.getLevel();
        RandomGenerator random = level.getRandom();
        for (int attempt = 0; attempt < TELEPORT_ATTEMPTS; attempt++) {
            double x = entity.getPosition().getX() + (random.nextDouble() - 0.5) * TELEPORT_DIAMETER;
            double y = Math.clamp(entity.getPosition().getY() + (random.nextDouble() - 0.5) * TELEPORT_DIAMETER, level.getMinHeight(), level.getMaxHeight() - 1);
            double z = entity.getPosition().getZ() + (random.nextDouble() - 0.5) * TELEPORT_DIAMETER;
            Vector3f destination = findDestination(entity, level, x, y, z);
            if (destination == null) {
                continue;
            }

            Vector3f source = entity.getPosition();
            float networkOffset = ((CloudEntity) entity).getBaseOffset();
            if (!entity.teleport(destination, TeleportCause.CHORUS_FRUIT)) {
                continue;
            }

            entity.resetFallDistance();
            level.sendGameEvent(entity, GameEvents.TELEPORT, source.toInt());

            Vector3f sourceSound = source.add(0, networkOffset, 0);
            Vector3f destinationSound = entity.getPosition().add(0, networkOffset, 0);
            level.addChunkPacket(sourceSound, SoundPacketFactory.entityEvent(entity, sourceSound, SoundEvent.TELEPORT));

            CloudLevel destinationLevel = (CloudLevel) entity.getLevel();
            destinationLevel.addChunkPacket(destinationSound, SoundPacketFactory.entityEvent(entity, destinationSound, SoundEvent.TELEPORT));
            break;
        }
    }

    private static Vector3f findDestination(LivingEntity entity, CloudLevel level, double x, double y, double z) {
        Vector3i blockPosition = Vector3i.from((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        if (!level.isChunkLoaded(blockPosition)) {
            return null;
        }

        while (blockPosition.getY() > level.getMinHeight()) {
            BlockState below = level.getBlockState(blockPosition.sub(0, 1, 0));
            if (BlockSupport.blocksMotion(below)) {
                if (below.is(BlockTags.CONSUMABLE_DOES_NOT_TELEPORT_TO)) {
                    return null;
                }

                break;
            }

            y--;
            blockPosition = blockPosition.sub(0, 1, 0);
        }

        if (blockPosition.getY() <= level.getMinHeight()) {
            return null;
        }

        Vector3f destination = Vector3f.from(x, y, z);
        Vector3f movement = destination.sub(entity.getPosition());
        BoundingBox destinationBounds = entity.getBoundingBox().move(movement);
        if (level.hasCollision(entity, destinationBounds, false) || hasInvalidBlocks(level, destinationBounds)) {
            return null;
        }

        return destination;
    }

    private static boolean hasInvalidBlocks(CloudLevel level, BoundingBox bounds) {
        int minX = (int) Math.floor(bounds.getMinX());
        int minY = (int) Math.floor(bounds.getMinY());
        int minZ = (int) Math.floor(bounds.getMinZ());

        int maxX = (int) Math.floor(Math.nextDown(bounds.getMaxX()));
        int maxY = (int) Math.floor(Math.nextDown(bounds.getMaxY()));
        int maxZ = (int) Math.floor(Math.nextDown(bounds.getMaxZ()));

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Vector3i position = Vector3i.from(x, y, z);
                    if (!level.getLiquidState(position).isEmpty() || level.getBlockState(position).is(BlockTags.CONSUMABLE_DOES_NOT_TELEPORT_TO)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
}
