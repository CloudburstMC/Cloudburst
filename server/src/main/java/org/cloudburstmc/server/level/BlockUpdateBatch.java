package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.protocol.bedrock.data.definitions.BlockDefinition;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * An ordered snapshot of both block layers for a specific audience.
 */
public class BlockUpdateBatch {

    private final List<UpdateBlockPacket> packets;

    private BlockUpdateBatch(List<UpdateBlockPacket> packets) {
        this.packets = packets;
    }

    /**
     * @param blocks        the blocks to send
     * @param flags         the update flags
     * @param primaryStates the primary state clients see for each block
     * @param definitions   the network definition of each state
     * @return the batch
     */
    public static BlockUpdateBatch capture(Block[] blocks, Set<UpdateBlockPacket.Flag> flags, Function<Block, BlockState> primaryStates, Function<BlockState, BlockDefinition> definitions) {
        for (Block block : blocks) {
            Objects.requireNonNull(block, "Null block in update array");
        }

        List<UpdateBlockPacket> packets = new ArrayList<>(Math.multiplyExact(blocks.length, 2));
        for (Block block : blocks) {
            BlockState[] layers = {primaryStates.apply(block), block.getSecondaryState()};
            for (int layer = 0; layer < layers.length; layer++) {
                UpdateBlockPacket packet = new UpdateBlockPacket();
                packet.setBlockPosition(block.getPosition());
                packet.setDataLayer(layer);
                packet.getFlags().addAll(flags);
                packet.setDefinition(definitions.apply(layers[layer]));
                packets.add(packet);
            }
        }

        return new BlockUpdateBatch(List.copyOf(packets));
    }

    public void deliver(Player[] audience, BiConsumer<Player, UpdateBlockPacket> send) {
        if (audience == null || packets.isEmpty()) {
            return;
        }

        for (Player recipient : audience) {
            if (recipient.isConnected()) {
                packets.forEach(packet -> send.accept(recipient, packet));
            }
        }
    }
}
