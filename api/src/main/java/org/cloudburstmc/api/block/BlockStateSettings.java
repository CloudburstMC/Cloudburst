package org.cloudburstmc.api.block;

import lombok.Builder;
import lombok.NonNull;
import lombok.Singular;
import lombok.Value;
import lombok.experimental.NonFinal;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.BlockRotation;

import java.awt.*;
import java.util.List;
import java.util.Map;

/**
 * Settings of a custom block that may differ between its states. Use {@link #toBuilder()} to derive
 * one state's settings from another's.
 */
@Value
@NonFinal
@Builder(toBuilder = true)
public class BlockStateSettings {

    private static final BoundingBox FULL_BLOCK = new BoundingBox(0, 0, 0, 1, 1, 1);

    /**
     * Material for every face without its own entry in {@link #getFaces()}.
     */
    @NonNull
    BlockMaterial material;

    /**
     * Materials for individual faces, named before rotation.
     */
    @Singular("face")
    Map<Direction, BlockMaterial> faces;

    /**
     * Collision boxes within the block before rotation, from 0 to 1 on each axis. Empty for no collision.
     * A single full cube makes the state solid.
     */
    @NonNull
    @Builder.Default
    List<BoundingBox> collision = List.of(FULL_BLOCK);

    /**
     * Targeting outline within the block before rotation, from 0 to 1 on each axis.
     */
    @NonNull
    @Builder.Default
    BoundingBox selection = FULL_BLOCK;

    /**
     * Turn of the model, materials, collision and selection about the X axis. Turns apply about the block's
     * center, X first, then Y, then Z.
     */
    @NonNull
    @Builder.Default
    BlockRotation rotationX = BlockRotation.NONE;

    /**
     * Turn about the Y axis.
     */
    @NonNull
    @Builder.Default
    BlockRotation rotationY = BlockRotation.NONE;

    /**
     * Turn about the Z axis.
     */
    @NonNull
    @Builder.Default
    BlockRotation rotationZ = BlockRotation.NONE;

    /**
     * Emitted light level, from 0 to 15.
     */
    @Builder.Default
    int lightEmission = 0;

    /**
     * Light levels absorbed by light passing through, from 0 to 15.
     */
    @Builder.Default
    int lightDampening = 15;

    /**
     * Color drawn for the block on maps.
     */
    @NonNull
    @Builder.Default
    Color mapColor = Color.GRAY;
}
