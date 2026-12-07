package org.cloudburstmc.api.block;

import lombok.Builder;
import lombok.NonNull;
import lombok.Singular;
import lombok.Value;
import lombok.experimental.NonFinal;
import org.cloudburstmc.api.block.trait.BlockTrait;
import org.cloudburstmc.api.registry.BlockRegistrar;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.api.util.component.ComponentBuilder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A custom block to register through {@link BlockRegistrar}. Models, textures and sounds come from resource packs.
 */
@Value
@NonFinal
@Builder
public class BlockDefinition {

    /**
     * Block identifier, saved with every placed block. Must not use the {@code minecraft} namespace.
     */
    @NonNull
    Identifier id;

    /**
     * Resource pack language key for the name shown to players, or plain text shown as written. Blank leaves the
     * client's default name.
     */
    @NonNull
    @Builder.Default
    String displayName = "";

    /**
     * Traits that make up the block's states, saved with every placed block. Their combinations may not
     * exceed 256 states. Traits may not use the {@code minecraft} namespace, except for {@link PlacementTraits}.
     */
    @Singular
    List<BlockTrait<?>> traits;

    /**
     * Tags the block belongs to. The block also joins every tag that includes one of these.
     */
    @Singular
    Set<BlockTagKey> tags;

    /**
     * Physical and visual settings, including the settings of each state.
     */
    @NonNull
    BlockSettings settings;

    /**
     * Item that places the block. Leave unset for a block without an item.
     */
    BlockItemDefinition item;

    /**
     * Sets typed {@link BlockComponents} for the block, such as {@link BlockComponents#USE}.
     */
    @NonNull
    @Builder.Default
    Consumer<ComponentBuilder> behavior = builder -> {};

    /**
     * @return the item that places this block, or empty if the block has no item
     */
    public Optional<BlockItemDefinition> getItem() {
        return Optional.ofNullable(this.item);
    }
}
