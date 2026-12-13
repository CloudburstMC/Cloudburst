package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.definitions.BlockDefinition;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class BlockUpdateBatchTest {

    @Test
    void batchKeepsLayerAndBlockOrderForEachConnectedTarget() {
        BlockState primary = stub(BlockState.class, name -> {
            throw new AssertionError(name);
        });
        BlockState secondary = stub(BlockState.class, name -> {
            throw new AssertionError(name);
        });
        BlockDefinition firstDefinition = stub(BlockDefinition.class, name -> 10);
        BlockDefinition secondDefinition = stub(BlockDefinition.class, name -> 20);
        Vector3i firstPosition = Vector3i.from(-17, 40, 0);
        Vector3i secondPosition = Vector3i.from(16, 2, -1);
        BlockUpdateBatch batch = BlockUpdateBatch.capture(new Block[]{
                block(firstPosition, primary, secondary), block(secondPosition, primary, secondary)}, Block::getState,
                state -> state == primary ? firstDefinition : secondDefinition);

        Player connected = stub(Player.class, name -> name.equals("isConnected"));
        Player offline = stub(Player.class, name -> false);
        List<UpdateBlockPacket> sent = new ArrayList<>();
        batch.deliver(new Player[]{connected, offline, connected}, (recipient, packet) -> {
            assertSame(connected, recipient);
            sent.add(packet);
        });
        assertEquals(8, sent.size());
        for (int index = 0; index < sent.size(); index++) {
            UpdateBlockPacket packet = sent.get(index);
            assertEquals(index % 2, packet.getDataLayer());
            assertEquals(index % 4 < 2 ? firstPosition : secondPosition, packet.getBlockPosition());
            assertSame(index % 2 == 0 ? firstDefinition : secondDefinition, packet.getDefinition());
            assertEquals(Set.of(UpdateBlockPacket.Flag.NETWORK), packet.getFlags());
        }

        batch.deliver(null, (recipient, packet) -> fail("Null audience must not send"));
    }

    @Test
    void validatesAllBlocksBeforeResolvingDefinitionsAndDoesNotFetchChunks() {
        Block valid = block(Vector3i.ZERO, null, null);
        assertThrows(NullPointerException.class, () -> BlockUpdateBatch.capture(new Block[]{valid, null},
                Block::getState, state -> {
                    fail("Resolve only after validation");
                    return null;
                }));
        BlockUpdateBatch.capture(new Block[]{valid}, Block::getState, state -> null);

        Player unexpectedRecipient = stub(Player.class, name -> {
            throw new AssertionError(name);
        });
        BlockUpdateBatch.capture(new Block[0], Block::getState, state -> null)
                .deliver(new Player[]{unexpectedRecipient}, (recipient, packet) -> fail("Empty batches must not send"));
    }

    private static Block block(Vector3i position, BlockState primary, BlockState secondary) {
        return stub(Block.class, name -> switch (name) {
            case "getPosition" -> position;
            case "getState" -> primary;
            case "getSecondaryState" -> secondary;
            default -> throw new AssertionError("Unexpected block access: " + name);
        });
    }

    private static <T> T stub(Class<T> type, Function<String, Object> result) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> result.apply(method.getName())));
    }
}
