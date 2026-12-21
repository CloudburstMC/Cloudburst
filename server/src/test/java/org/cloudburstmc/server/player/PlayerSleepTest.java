package org.cloudburstmc.server.player;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.PlayerActionType;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayerActionPacket;
import org.cloudburstmc.protocol.bedrock.packet.TextPacket;
import org.cloudburstmc.server.block.component.BedBlockHandlers;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.CloudWorldClock;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerSleepTest {

    @Test
    void fullRestIsSilentAndRequiresTheClientToFinishWakingBeforeAnotherUse() {
        CloudLevel level = HeadlessServer.level();
        CloudWorldClock clock = Objects.requireNonNull(level.getDefaultClock());
        long previousTime = clock.getTotalTicks();
        boolean previousDaylightCycle = level.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE);
        BlockState bed = BlockTypes.BED.getDefaultState();
        Direction forward = BedBlockHandlers.getFacing(bed);
        Vector3i foot = Vector3i.from(8, 80, 8);
        Vector3i head = forward.relative(foot);
        Map<Vector3i, BlockState> previousBlocks = new LinkedHashMap<>();
        for (Vector3i position : List.of(foot, head, foot.sub(0, 1, 0), head.sub(0, 1, 0),
                foot.add(0, 1, 0), head.add(0, 1, 0))) {
            previousBlocks.put(position, level.getBlockState(position));
        }

        List<BedrockPacket> packets = new ArrayList<>();
        Vector3f standing = forward.getOpposite().relative(foot).toFloat().add(0.5f, 0, 0.5f);
        TestPlayer connection = TestPlayer.join("Sleeping", level, standing, packets::add);
        try {
            level.getGameRules().set(GameRules.DO_DAYLIGHT_CYCLE, true);
            level.setBlockState(foot.sub(0, 1, 0), BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(head.sub(0, 1, 0), BlockStates.STONE, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(foot.add(0, 1, 0), BlockStates.AIR, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(head.add(0, 1, 0), BlockStates.AIR, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(foot, bed.withTrait(BlockTraits.IS_HEAD_PIECE, false), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            level.setBlockState(head, bed.withTrait(BlockTraits.IS_HEAD_PIECE, true), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            CloudPlayer player = connection.getPlayer();
            clock.setTotalTicks(18000);
            level.doTick(0);

            assertTrue(player.sleepOn(head));
            player.stopSleep();
            player.handleSleepStop();
            connection.tickAfterLevels(1);
            packets.clear();

            assertTrue(player.sleepOn(head));
            for (int tick = 1; tick <= 101 && player.isSleeping(); tick++) {
                level.doTick(tick);
            }

            assertFalse(player.isSleeping());
            assertFalse(player.canUseItems());
            assertFalse(player.sleepOn(head));
            connection.tickAfterLevels(102);
            assertFalse(hasBedMessage(packets));

            PlayerActionPacket acknowledgement = new PlayerActionPacket();
            acknowledgement.setAction(PlayerActionType.STOP_SLEEP);
            acknowledgement.setBlockPosition(Vector3i.ZERO);
            acknowledgement.setResultPosition(Vector3i.ZERO);
            connection.receive(acknowledgement);
            connection.tickBeforeLevels();

            assertTrue(player.canUseItems());
            assertFalse(player.sleepOn(head));
            connection.tickAfterLevels(103);
            assertTrue(packets.stream().filter(TextPacket.class::isInstance).map(TextPacket.class::cast)
                    .anyMatch(packet -> packet.getMessage().contains("tile.bed.noSleep")));
        } finally {
            connection.leave();
            for (Map.Entry<Vector3i, BlockState> entry : previousBlocks.entrySet()) {
                level.setBlockState(entry.getKey(), entry.getValue(), BlockUpdateFlags.CLIENTS | BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
            }
            clock.setTotalTicks(previousTime);
            level.getGameRules().set(GameRules.DO_DAYLIGHT_CYCLE, previousDaylightCycle);
            level.doTick(0);
        }
    }

    private static boolean hasBedMessage(List<BedrockPacket> packets) {
        return packets.stream().filter(TextPacket.class::isInstance).map(TextPacket.class::cast)
                .anyMatch(packet -> packet.getMessage().contains("tile.bed."));
    }
}
