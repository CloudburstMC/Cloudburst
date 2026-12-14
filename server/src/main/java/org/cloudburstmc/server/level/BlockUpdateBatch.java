package org.cloudburstmc.server.level;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.protocol.bedrock.data.definitions.BlockDefinition;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.BlockEntityDataPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * An ordered snapshot of block layers and their client block entity data.
 */
public class BlockUpdateBatch {

    private final List<BedrockPacket> packets;

    private BlockUpdateBatch(List<BedrockPacket> packets) {
        this.packets = packets;
    }

    /**
     * Captures client-visible block layers and block entity data without sending packets.
     *
     * @param blocks        the blocks to send
     * @param primaryStates the primary state clients see for each block
     * @param definitions   the network definition of each state
     * @param blockEntities supplies client data for each block, returning {@code null} when absent
     * @return the batch
     */
    public static BlockUpdateBatch capture(Block[] blocks, Function<Block, BlockState> primaryStates, Function<BlockState, BlockDefinition> definitions, Function<Block, @Nullable BlockEntityDataPacket> blockEntities) {
        for (Block block : blocks) {
            Objects.requireNonNull(block, "Null block in update array");
        }

        List<BedrockPacket> packets = new ArrayList<>(Math.multiplyExact(blocks.length, 3));
        for (Block block : blocks) {
            BlockState[] layers = {primaryStates.apply(block), block.getSecondaryState()};
            for (int layer = 0; layer < layers.length; layer++) {
                UpdateBlockPacket packet = new UpdateBlockPacket();
                packet.setBlockPosition(block.getPosition());
                packet.setDataLayer(layer);
                packet.getFlags().add(UpdateBlockPacket.Flag.NETWORK);
                packet.setDefinition(definitions.apply(layers[layer]));
                packets.add(packet);
            }

            BlockEntityDataPacket data = blockEntities.apply(block);
            if (data != null) {
                packets.add(data);
            }
        }

        return new BlockUpdateBatch(List.copyOf(packets));
    }

    public void deliver(Player[] audience, BiConsumer<Player, BedrockPacket> send) {
        if (audience == null || packets.isEmpty()) {
            return;
        }

        for (Player recipient : audience) {
            if (recipient.isConnected()) {
                for (BedrockPacket packet : this.packets) {
                    send.accept(recipient, packet);
                }
            }
        }
    }
}
