package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Direction;

import java.util.List;

@UtilityClass
public class MangrovePropaguleBlockHandlers {

    private static final int MAX_AGE = BlockTraits.PROPAGULE_STAGE.getRange().getEnd();

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, face, click) ->
            state.withTrait(BlockTraits.IS_HANGING, false).withTrait(BlockTraits.PROPAGULE_STAGE, MAX_AGE);

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        boolean hanging = block.getState().ensureTrait(BlockTraits.IS_HANGING);
        Block support = block.getLevel().getLoadedBlock(block.getPosition().add(0, hanging ? 1 : -1, 0));
        return support != null && support.getState().is(hanging ? BlockTags.SUPPORTS_HANGING_MANGROVE_PROPAGULE : BlockTags.SUPPORTS_MANGROVE_PROPAGULE);
    };

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = VegetationBlockHandlers.checkSurvival(CAN_SURVIVE);

    public static final TickBlockHandler ON_RANDOM_TICK = (block, random) -> {
        BlockState state = block.getState();
        if (!CAN_SURVIVE.execute(block)) {
            return;
        }

        if (!state.ensureTrait(BlockTraits.IS_HANGING)) {
            if (random.nextInt(7) == 0) {
                SaplingBlockHandlers.advance(block, random);
            }

            return;
        }

        if (state.ensureTrait(BlockTraits.PROPAGULE_STAGE) >= MAX_AGE) {
            return;
        }

        block.set(state.incrementTrait(BlockTraits.PROPAGULE_STAGE));
    };

    public static final FertilizeBlockHandler FERTILIZE = (block, player, random) -> {
        BlockState state = block.getState();
        if (!CAN_SURVIVE.execute(block)) {
            return FertilizationResult.none();
        }

        if (!state.ensureTrait(BlockTraits.IS_HANGING)) {
            return SaplingBlockHandlers.fertilize(block, random);
        }

        if (state.ensureTrait(BlockTraits.PROPAGULE_STAGE) >= MAX_AGE) {
            return FertilizationResult.none();
        }

        return new FertilizationResult(List.of(new BlockCapture(block, state.incrementTrait(BlockTraits.PROPAGULE_STAGE))), List.of());
    };

    public static final FertilizeBlockHandler FERTILIZE_LEAVES = (block, player, random) -> {
        if (block.getPosition().getY() <= block.getLevel().getMinHeight()) {
            return FertilizationResult.none();
        }

        Block below = block.getLevel().getLoadedBlock(Direction.DOWN.relative(block.getPosition()));
        if (below == null || below.getState() != BlockStates.AIR) {
            return FertilizationResult.none();
        }

        BlockState propagule = BlockStates.MANGROVE_PROPAGULE.withTrait(BlockTraits.IS_HANGING, true).withTrait(BlockTraits.PROPAGULE_STAGE, 0);
        return new FertilizationResult(List.of(new BlockCapture(below, propagule)), List.of());
    };

    public static final BlockLootHandler GET_LOOT = (block, context) ->
            block.getState().ensureTrait(BlockTraits.PROPAGULE_STAGE) == MAX_AGE ? List.of(ItemStack.from(ItemTypes.MANGROVE_PROPAGULE)) : List.of();

    public static final PickBlockHandler GET_PICK_BLOCK = block -> ItemStack.from(ItemTypes.MANGROVE_PROPAGULE);
}
