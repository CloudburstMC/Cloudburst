package org.cloudburstmc.server.item.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.EntityPlaceEvent;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.item.EquipmentSlot;
import org.cloudburstmc.api.item.component.UseOnHandler;
import org.cloudburstmc.api.level.BlockShapeMode;
import org.cloudburstmc.api.level.FluidCollisionMode;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.RayTraceContext;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.BlockHitResult;
import org.cloudburstmc.api.util.CollisionContext;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.entity.misc.EntityCushion;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.SoundPacketFactory;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

@UtilityClass
public class CushionItemHandlers {

    public static UseOnHandler place(DyeColor color) {
        return (item, entity, position, face, click) -> {
            if (!(entity instanceof CloudPlayer player) || player.isAdventure() || player.isSpectator() || !Float.isFinite(click.getY()) || click.getY() < 0 || click.getY() > 1) {
                return item;
            }

            CloudLevel level = player.getLevel();
            Block clicked = level.getLoadedBlock(position);
            if (clicked == null || !player.canInteractWithBlock(position)) {
                return item;
            }

            BlockHitResult hit = placementHit(clicked, player, face, click);
            if (hit.face() != Direction.UP) {
                return item;
            }

            Vector3f location = Vector3f.from(position.getX() + 0.5f, hit.position().getY(), position.getZ() + 0.5f);
            if (!Float.isFinite(location.getY()) || level.isOutsideBuildHeight((int) Math.floor(location.getY())) || level.isUnderSpawnProtection(location.toInt(), player)) {
                return item;
            }

            float yaw = Direction.fromYaw(player.getYaw()).getHorizontalIndex() * 90f;
            EntityCushion cushion = (EntityCushion) CloudEntityRegistry.get().createFromItem(item, EntityTypes.CUSHION, Location.from(location, yaw, 0, level));
            cushion.setColor(color);
            if (!cushion.canPlace()) {
                cushion.remove(EntityRemoveCause.DISCARD);
                return item;
            }

            EntityPlaceEvent event = new EntityPlaceEvent(cushion, player, clicked, hit.face(), EquipmentSlot.MAIN_HAND);
            player.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled() || cushion.getLevel() != level || !cushion.spawnOnSurface()) {
                cushion.remove(EntityRemoveCause.DISCARD);
                return item;
            }

            level.addChunkPacket(cushion.getPosition(), SoundPacketFactory.entityEvent(cushion, cushion.getPosition(), SoundEvent.SPAWN));
            level.sendGameEvent(GameEvents.ENTITY_PLACE, cushion.getPosition(), GameEventContext.of(player));
            return player.isCreative() ? item : item.decreaseCount();
        };
    }

    private static BlockHitResult placementHit(Block block, CloudPlayer player, Direction face, Vector3f click) {
        Vector3f target = block.getPosition().toFloat().add(click);
        BlockHitResult original = new BlockHitResult(target, block, face, false);
        if (!block.getState().is(BlockTags.CUSHION_USES_COLLISION_SHAPE)) {
            return original;
        }

        Vector3f eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vector3f ray = target.sub(eye);
        if (ray.lengthSquared() == 0) {
            return original;
        }

        Vector3f end = target.add(ray.normalize().mul(0.001f));
        if (block.getLevel().rayTraceBlocks(new RayTraceContext(
                eye, end, BlockShapeMode.COLLIDER, FluidCollisionMode.NONE, CollisionContext.of(player)
        )) instanceof BlockHitResult hit && hit.block().getPosition().equals(block.getPosition())) {
            return hit;
        }

        return original;
    }
}
