package org.cloudburstmc.api.block;

import lombok.Builder;
import lombok.NonNull;
import lombok.Value;
import lombok.experimental.NonFinal;

import java.util.function.Function;

/**
 * Physical and visual settings of a custom block.
 */
@Value
@NonFinal
@Builder
public class BlockSettings {

    /**
     * Model identifier from a resource pack. Defaults to a full cube.
     */
    @NonNull
    @Builder.Default
    String geometry = "minecraft:geometry.full_block";

    /**
     * How long the block takes to mine. Must not be negative.
     */
    @Builder.Default
    float hardness = 1.5f;

    /**
     * Resistance to explosions. Must not be negative.
     */
    @Builder.Default
    float explosionResistance = 6f;

    /**
     * Whether the block drops loot only when mined with a tool that is correct for it. Tools are matched
     * through tags such as {@link BlockTags#MINEABLE_WITH_PICKAXE}.
     */
    boolean requiresCorrectToolForDrops;

    /**
     * Slipperiness of the top surface, from 0 to 1. Higher values are more slippery.
     */
    @Builder.Default
    float friction = 0.6f;

    /**
     * How readily fire spreads to the block. Zero means it never catches fire.
     */
    int flameOdds;

    /**
     * How readily fire destroys the block once burning. Zero means fire never destroys it.
     */
    int burnOdds;

    /**
     * What flowing liquid does on entering the block.
     */
    @NonNull
    @Builder.Default
    LiquidReaction liquidReaction = LiquidReaction.BLOCKING;

    /**
     * Settings for each state. Called once per state during registration, so the result must depend
     * only on the state.
     */
    @NonNull
    Function<BlockState, BlockStateSettings> states;
}
