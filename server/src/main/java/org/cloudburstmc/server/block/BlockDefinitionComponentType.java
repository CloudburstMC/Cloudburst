package org.cloudburstmc.server.block;

import lombok.Value;
import lombok.experimental.NonFinal;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.util.Identifier;

import java.util.Objects;

/**
 * Identifies a component in a block definition, distinct from runtime hooks in {@link BlockComponents}.
 */
@Value
@NonFinal
public class BlockDefinitionComponentType {

    Identifier id;

    private BlockDefinitionComponentType(Identifier id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    /**
     * Creates a block definition component type for the given identifier.
     *
     * @param id component identifier
     * @return the component type
     */
    public static BlockDefinitionComponentType of(Identifier id) {
        return new BlockDefinitionComponentType(id);
    }

    @Override
    public String toString() {
        return this.id.toString();
    }
}
