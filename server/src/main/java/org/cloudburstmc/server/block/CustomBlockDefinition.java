package org.cloudburstmc.server.block;

import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.nbt.NbtList;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.BlockPropertyData;
import org.cloudburstmc.server.block.serializer.BlockSerializer;

import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Server properties and the client declaration for a registered custom block.
 */
public record CustomBlockDefinition(BlockType type, BlockSerializer serializer, Map<BlockState, BlockStateProperties> stateProperties, NbtMap clientProperties) {

    public CustomBlockDefinition {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(serializer, "serializer");
        stateProperties = Map.copyOf(stateProperties);
        Objects.requireNonNull(clientProperties, "clientProperties");

        if (type.getId().getNamespace().isEmpty() || type.getId().getName().isEmpty() || "minecraft".equals(type.getId().getNamespace())) {
            throw new IllegalArgumentException("Expected a non-vanilla block identifier: " + type.getId());
        }

        if (stateProperties.size() != type.getStates().size() || !stateProperties.keySet().containsAll(type.getStates())) {
            throw new IllegalArgumentException("Physical properties must cover every state of " + type.getId());
        }

        if (!clientProperties.containsKey("components", NbtType.COMPOUND)
                || !clientProperties.containsKey("menu_category", NbtType.COMPOUND)
                || !(clientProperties.get("properties") instanceof NbtList<?> properties)
                || properties.getType() != NbtType.COMPOUND) {
            throw new IllegalArgumentException("Incomplete client declaration for " + type.getId());
        }

        Set<String> names = new HashSet<>();
        for (NbtMap property : clientProperties.getList("properties", NbtType.COMPOUND)) {
            String name = property.getString("name", "");
            if (name.isBlank() || !names.add(name)
                    || !(property.get("enum") instanceof NbtList<?> values) || values.isEmpty()
                    || values.stream().anyMatch(value -> !(value instanceof Byte || value instanceof Integer || value instanceof String))
                    || new HashSet<>(values).size() != values.size()) {
                throw new IllegalArgumentException("Invalid client property " + name + " for " + type.getId());
            }
        }
    }

    public BlockPropertyData toClientDeclaration(int blockId) {
        NbtMapBuilder properties = this.clientProperties.toBuilder();
        properties.putCompound("vanilla_block_data", NbtMap.builder().putInt("block_id", blockId).build());
        return new BlockPropertyData(this.type.getId().toString(), properties.build());
    }
}
