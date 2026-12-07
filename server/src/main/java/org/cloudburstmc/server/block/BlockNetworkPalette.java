package org.cloudburstmc.server.block;

import it.unimi.dsi.fastutil.ints.Int2ReferenceMap;
import it.unimi.dsi.fastutil.ints.Int2ReferenceOpenHashMap;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.protocol.bedrock.data.BlockPropertyData;
import org.cloudburstmc.protocol.bedrock.data.definitions.BlockDefinition;
import org.cloudburstmc.protocol.common.DefinitionRegistry;

import java.util.*;

/**
 * The frozen block definitions and declarations shared by a client's packets.
 */
public class BlockNetworkPalette implements DefinitionRegistry<BlockDefinition> {

    private final Int2ReferenceMap<CloudBlockDefinition> byId = new Int2ReferenceOpenHashMap<>();
    private final Map<BlockState, CloudBlockDefinition> byState = new IdentityHashMap<>();
    private final Map<Identifier, CloudBlockDefinition> firstByName = new HashMap<>();
    private final List<BlockPropertyData> customBlockProperties;

    /**
     * @param definitions           the definition of every state sent to clients
     * @param canonicalStates       the state sent in place of each registered state
     * @param customBlockProperties the declarations of the custom blocks
     */
    public BlockNetworkPalette(List<CloudBlockDefinition> definitions, Map<BlockState, BlockState> canonicalStates, List<BlockPropertyData> customBlockProperties) {
        for (CloudBlockDefinition definition : definitions) {
            this.byId.put(definition.getRuntimeId(), definition);
            this.byState.put(definition.getCloudState(), definition);
            this.firstByName.putIfAbsent(Identifier.parse(definition.getState().getString("name")), definition);
        }

        canonicalStates.forEach((state, canonical) -> {
            CloudBlockDefinition definition = this.byState.get(canonical);
            if (definition != null) {
                this.byState.putIfAbsent(state, definition);
            }
        });

        this.customBlockProperties = List.copyOf(customBlockProperties);
    }

    /**
     * Looks up a runtime ID read from a client packet. Clients send IDs that name no state, such as 0 when an
     * item use targets no block, so callers must handle a missing definition.
     *
     * @return the definition, or {@code null} if no state has this runtime ID
     */
    @Override
    public @Nullable CloudBlockDefinition getDefinition(int runtimeId) {
        return this.byId.get(runtimeId);
    }

    @Override
    public boolean isRegistered(BlockDefinition definition) {
        return definition instanceof CloudBlockDefinition cloudDefinition && this.byId.get(cloudDefinition.getRuntimeId()) == cloudDefinition;
    }

    public CloudBlockDefinition getDefinition(BlockState state) {
        CloudBlockDefinition definition = this.byState.get(state);
        if (definition == null) {
            throw new IllegalArgumentException("Block state has no runtime definition: " + state);
        }

        return definition;
    }

    public @Nullable CloudBlockDefinition findDefinition(BlockState state) {
        return this.byState.get(state);
    }

    public @Nullable CloudBlockDefinition getFirstDefinition(Identifier id) {
        return this.firstByName.get(id);
    }

    public Map<Integer, CloudBlockDefinition> getRuntimeMap() {
        return Collections.unmodifiableMap(this.byId);
    }

    public List<BlockPropertyData> customBlockProperties() {
        return this.customBlockProperties;
    }
}
