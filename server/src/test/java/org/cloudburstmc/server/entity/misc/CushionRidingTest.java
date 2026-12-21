package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.entity.EntityComponents;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityLinkData;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.LevelSoundEventPacket;
import org.cloudburstmc.protocol.bedrock.packet.MovePlayerPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityLinkPacket;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CushionRidingTest {

    @Test
    void mountingAndDismountingUseTheNativeSeatOrigins() {
        CloudLevel level = HeadlessServer.level();
        Vector3i floor = Vector3i.from(12, 79, 12);
        TestPlayer connection = TestPlayer.join("CushionRider", level, Vector3f.from(12.5f, 80, 11.5f));
        BlockState previous = level.getBlockState(floor);
        EntityCushion cushion = (EntityCushion) CloudEntityRegistry.get().create(EntityTypes.CUSHION,
                Location.from(Vector3f.from(12.5f, 80, 12.5f), level));
        CloudPlayer player = connection.getPlayer();

        try {
            level.setBlockState(floor, BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            assertTrue(cushion.spawnOnSurface());
            assertFalse(cushion.getData().getFlag(EntityFlag.HAS_COLLISION));
            assertFalse(cushion.getData().getFlag(EntityFlag.HAS_GRAVITY));
            assertTrue(cushion.getData().getFlag(EntityFlag.DOES_SERVER_AUTH_ONLY_DISMOUNT));
            assertEquals(0.999f, cushion.getWidth());
            assertEquals(0.249f, cushion.getHeight());
            assertEquals("action.interact.ride.cushion", prompt(cushion, player));

            assertTrue(player.mount(cushion));
            assertEquals(1.28251f, player.getData().require(EntityDataTypes.SEAT_OFFSET).getY(), 0.00001f);
            assertEquals(-90f, player.getData().require(EntityDataTypes.SEAT_ROTATION_OFFSET_DEGREES));
            assertEquals(79.6625f, player.getY(), 0.00001f);
            assertTrue(prompt(cushion, player).isEmpty());

            assertTrue(player.dismount(cushion));
            assertNull(player.getVehicle());
            assertEquals(80.274f, player.getY(), 0.00001f);
            assertEquals(0f, player.getData().require(EntityDataTypes.SEAT_ROTATION_OFFSET_DEGREES));
            assertEquals("action.interact.ride.cushion", prompt(cushion, player));
        } finally {
            cushion.close();
            connection.leave();
            level.setBlockState(floor, previous, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    @Test
    void playersCanImmediatelySwitchSeatsAndRemountAfterLeaving() {
        CloudLevel level = HeadlessServer.level();
        Vector3i firstFloor = Vector3i.from(20, 79, 20);
        Vector3i secondFloor = firstFloor.add(1, 0, 0);
        List<BedrockPacket> packets = new ArrayList<>();
        TestPlayer connection = TestPlayer.join("CushionSwitch", level, Vector3f.from(20.5f, 80, 19.5f), packets::add);
        BlockState firstPrevious = level.getBlockState(firstFloor);
        BlockState secondPrevious = level.getBlockState(secondFloor);
        EntityCushion first = (EntityCushion) CloudEntityRegistry.get().create(EntityTypes.CUSHION,
                Location.from(firstFloor.toFloat().add(0.5f, 1, 0.5f), level));
        EntityCushion second = (EntityCushion) CloudEntityRegistry.get().create(EntityTypes.CUSHION,
                Location.from(secondFloor.toFloat().add(0.5f, 1, 0.5f), level));
        CloudPlayer player = connection.getPlayer();

        try {
            level.setBlockState(firstFloor, BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(secondFloor, BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            assertTrue(first.spawnOnSurface());
            assertTrue(second.spawnOnSurface());

            assertTrue(player.tryMount(first));
            connection.tickAfterLevels(HeadlessServer.get().getTick() + 1);
            packets.clear();

            assertTrue(player.tryMount(second));
            assertTrue(player.tryMount(first));
            assertSame(first, player.getVehicle());
            connection.tickAfterLevels(HeadlessServer.get().getTick() + 2);

            List<EntityLinkData.Type> links = packets.stream()
                    .filter(SetEntityLinkPacket.class::isInstance)
                    .map(SetEntityLinkPacket.class::cast)
                    .map(packet -> packet.getEntityLink().getType())
                    .toList();
            assertEquals(List.of(EntityLinkData.Type.RIDER, EntityLinkData.Type.RIDER), links);
            List<Class<?>> transferPackets = packets.stream()
                    .filter(packet -> packet instanceof SetEntityLinkPacket
                            || packet instanceof LevelSoundEventPacket sound && sound.getSound() == SoundEvent.MOUNT)
                    .<Class<?>>map(Object::getClass)
                    .toList();
            assertEquals(List.of(LevelSoundEventPacket.class, SetEntityLinkPacket.class,
                    LevelSoundEventPacket.class, SetEntityLinkPacket.class), transferPackets);
            assertFalse(packets.stream().anyMatch(packet -> packet instanceof MovePlayerPacket movement
                    && movement.getMode() == MovePlayerPacket.Mode.TELEPORT));

            packets.clear();
            assertTrue(player.dismount(first));
            connection.tickAfterLevels(HeadlessServer.get().getTick() + 3);
            assertTrue(packets.stream().anyMatch(packet -> packet instanceof SetEntityLinkPacket link
                    && link.getEntityLink().getType() == EntityLinkData.Type.REMOVE));
            assertTrue(packets.stream().anyMatch(packet -> packet instanceof MovePlayerPacket movement
                    && movement.getMode() == MovePlayerPacket.Mode.TELEPORT));

            assertTrue(player.tryMount(second));
            assertSame(second, player.getVehicle());

            assertEquals(0, CloudEntityRegistry.get()
                    .requireComponent(EntityTypes.PLAYER, EntityComponents.BOARDING_COOLDOWN).intValue());
            assertEquals(60, CloudEntityRegistry.get()
                    .requireComponent(EntityTypes.PIG, EntityComponents.BOARDING_COOLDOWN).intValue());
        } finally {
            first.close();
            second.close();
            connection.leave();
            level.setBlockState(firstFloor, firstPrevious, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(secondFloor, secondPrevious, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }
    }

    private static String prompt(EntityCushion cushion, CloudPlayer player) {
        return CloudEntityRegistry.get().requireComponent(EntityTypes.CUSHION, EntityComponents.GET_INTERACTION_PROMPT)
                .execute(cushion, player);
    }
}
