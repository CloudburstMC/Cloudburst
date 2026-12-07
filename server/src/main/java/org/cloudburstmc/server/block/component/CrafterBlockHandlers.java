package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.PlaceBlockHandler;
import org.cloudburstmc.api.block.component.PlacementStateHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.crafting.CraftingRecipe;
import org.cloudburstmc.api.crafting.DecoratedPotRecipe;
import org.cloudburstmc.api.event.block.CrafterCraftEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.CrafterOrientation;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.blockentity.CrafterBlockEntity;
import org.cloudburstmc.server.container.ItemTransfer;
import org.cloudburstmc.server.container.TransferContainer;
import org.cloudburstmc.server.dispenser.DropItemDispenseBehavior;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudRecipeRegistry;

import java.util.Objects;
import java.util.random.RandomGenerator;

@UtilityClass
public class CrafterBlockHandlers {

    private static final int TRIGGER_DELAY = 4;
    private static final int CRAFTING_TICKS = 6;
    private static final int GRID_SIZE = 3;
    private static final double DISPENSE_OFFSET = 0.7;
    private static final float SMOKE_DROP = 0.2f;
    private static final PlaceBlockHandler DEFAULT_PLACE = new DefaultBlockPlaceHandler();

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, _, _) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        boolean shouldTrigger = level.hasNeighborSignal(position);
        boolean isTriggered = state.ensureTrait(BlockTraits.CRAFTER_TRIGGERED);
        if (shouldTrigger && !isTriggered) {
            level.scheduleUpdate(position, state.getType(), TRIGGER_DELAY);
            level.setBlockState(position, state.withTrait(BlockTraits.CRAFTER_TRIGGERED, true), BlockUpdateFlags.NONE);
        } else if (!shouldTrigger && isTriggered) {
            level.setBlockState(position, state.withTrait(BlockTraits.CRAFTER_TRIGGERED, false)
                    .withTrait(BlockTraits.CRAFTER_CRAFTING, false), BlockUpdateFlags.NONE);
        }
    };

    public static final PlacementStateHandler RESOLVE_PLACEMENT_STATE = (state, block, player, _, _) -> {
        if (player != null) {
            Direction front = PlacementSupport.facingToward(player, block.getPosition());
            Direction top = switch (front) {
                case DOWN, UP -> player.getHorizontalDirection().getOpposite();
                default -> Direction.UP;
            };
            state = state.withTrait(BlockTraits.CRAFTER_ORIENTATION, CrafterOrientation.of(front, top));
        }

        return state.withTrait(BlockTraits.CRAFTER_TRIGGERED, block.getLevel().hasNeighborSignal(block.getPosition()));
    };

    public static final PlaceBlockHandler ON_PLACE = (state, block, player, face, click) -> {
        if (!DEFAULT_PLACE.execute(state, block, player, face, click)) {
            return false;
        }

        if (state.ensureTrait(BlockTraits.CRAFTER_TRIGGERED)) {
            block.getLevel().scheduleUpdate(block.getPosition(), block.getState().getType(), TRIGGER_DELAY);
        }

        return true;
    };

    public static final TickBlockHandler CRAFT = (block, random) -> craft((CloudLevel) block.getLevel(), block.getPosition(), block.getState(), random);

    private static void craft(CloudLevel level, Vector3i position, BlockState state, RandomGenerator random) {
        if (!(level.getBlockEntity(position) instanceof CrafterBlockEntity crafter)) {
            return;
        }

        ItemStack[][] grid = new ItemStack[GRID_SIZE][GRID_SIZE];
        for (int slot = 0; slot < crafter.size(); slot++) {
            grid[slot / GRID_SIZE][slot % GRID_SIZE] = crafter.getItem(slot);
        }

        CraftingRecipe recipe = CloudRecipeRegistry.get().matchCraftingGrid(grid);
        if (recipe == null) {
            level.addLevelSoundEvent(position, SoundEvent.CRAFTER_FAILED);
            return;
        }

        ItemStack result = recipe instanceof DecoratedPotRecipe pot
                ? Objects.requireNonNullElse(pot.assemble(grid), ItemStack.EMPTY)
                : recipe.getResult();
        CrafterCraftEvent event = new CrafterCraftEvent(level.getBlock(position), recipe, result);
        level.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return;
        }

        result = event.getResult();
        if (result.isEmpty()) {
            level.addLevelSoundEvent(position, SoundEvent.CRAFTER_FAILED);
            return;
        }

        crafter.setCraftingTicksRemaining(CRAFTING_TICKS);
        level.setBlockState(position, state.withTrait(BlockTraits.CRAFTER_CRAFTING, true), BlockUpdateFlags.NONE);
        dispenseItem(level, position, crafter, result, state, random);
        for (ItemStack remaining : recipe.getExtraResults()) {
            if (!remaining.isEmpty()) {
                dispenseItem(level, position, crafter, remaining, state, random);
            }
        }

        for (int slot = 0; slot < crafter.size(); slot++) {
            ItemStack item = crafter.getItem(slot);
            if (!item.isEmpty()) {
                crafter.setItem(slot, item.decreaseCount());
            }
        }
    }

    private static void dispenseItem(CloudLevel level, Vector3i position, CrafterBlockEntity crafter, ItemStack result, BlockState state,
                                     RandomGenerator random) {
        Direction direction = state.ensureTrait(BlockTraits.CRAFTER_ORIENTATION).front();
        ItemStack remaining = result;
        TransferContainer target = ItemTransfer.containerAt(level, direction.relative(position));
        if (target != null) {
            while (!remaining.isEmpty()
                    && ItemTransfer.moveIn(level, crafter, target, remaining.withCount(1), direction.getOpposite(), crafter).isEmpty()) {
                remaining = remaining.decreaseCount();
            }
        }

        if (remaining.isEmpty()) {
            return;
        }

        Vector3f center = position.toFloat().add(0.5f, 0.5f, 0.5f);
        Vector3f front = center.add((float) (direction.getStepX() * DISPENSE_OFFSET), (float) (direction.getStepY() * DISPENSE_OFFSET),
                (float) (direction.getStepZ() * DISPENSE_OFFSET));
        DropItemDispenseBehavior.spawnItem(level, remaining, direction, front, random);
        level.addLevelSoundEvent(position.toFloat(), SoundEvent.CRAFTER_CRAFT);
        level.addLevelEvent(front.sub(0, SMOKE_DROP, 0), LevelEvent.PARTICLE_SHOOT_WHITE_SMOKE,
                direction.getStepX() + 1 + (direction.getStepZ() + 1) * 3);
    }
}
