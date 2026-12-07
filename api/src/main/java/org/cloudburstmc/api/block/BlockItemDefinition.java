package org.cloudburstmc.api.block;

import lombok.Builder;
import lombok.NonNull;
import lombok.Value;
import lombok.experimental.NonFinal;
import org.cloudburstmc.api.item.CreativeCategory;

import java.util.Optional;

/**
 * The item that places a custom block. It shares the block's identifier.
 */
@Value
@NonFinal
@Builder
public class BlockItemDefinition {

    /**
     * Creative inventory tab to list the item in. Leave unset to keep the item out of the creative inventory.
     */
    CreativeCategory creativeCategory;

    /**
     * Collapsible group within the creative tab, or blank for none. Items naming the same group in the same
     * tab are listed together.
     */
    @NonNull
    @Builder.Default
    String creativeGroup = "";

    /**
     * @return the creative inventory tab, or empty to keep the item out of the creative inventory
     */
    public Optional<CreativeCategory> getCreativeCategory() {
        return Optional.ofNullable(this.creativeCategory);
    }
}
