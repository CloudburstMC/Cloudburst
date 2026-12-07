package org.cloudburstmc.api.block;

import lombok.Builder;
import lombok.NonNull;
import lombok.Value;
import lombok.experimental.NonFinal;

/**
 * Texture and shading for the faces of a custom block.
 */
@Value
@NonFinal
@Builder
public class BlockMaterial {

    /**
     * Texture key from a resource pack's terrain atlas.
     */
    @NonNull
    String texture;

    /**
     * How the texture is drawn. Defaults to opaque.
     */
    @NonNull
    @Builder.Default
    BlockRenderMethod renderMethod = BlockRenderMethod.OPAQUE;

    /**
     * Whether corners and edges are darkened where blocks meet.
     */
    @Builder.Default
    boolean ambientOcclusion = true;

    /**
     * Whether faces are shaded by the direction they point.
     */
    @Builder.Default
    boolean faceDimming = true;
}
