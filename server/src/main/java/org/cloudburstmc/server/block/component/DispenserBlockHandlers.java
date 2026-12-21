package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import lombok.extern.log4j.Log4j2;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.NeighborBlockHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.event.block.BlockFailedDispenseEvent;
import org.cloudburstmc.api.event.block.BlockPreDispenseEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.blockentity.ContainerBlockEntity;
import org.cloudburstmc.server.dispenser.DispenseBehavior;
import org.cloudburstmc.server.dispenser.DispenseBehaviorList;
import org.cloudburstmc.server.dispenser.DispenseSource;
import org.cloudburstmc.server.dispenser.InsertIntoContainerDispenseBehavior;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.random.RandomGenerator;

@Log4j2
@UtilityClass
public class DispenserBlockHandlers {

    private static final int TRIGGER_DELAY = 4;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> {
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        BlockState state = block.getState();
        boolean shouldTrigger = level.hasNeighborSignal(position) || level.hasNeighborSignal(Direction.UP.relative(position));
        boolean isTriggered = state.ensureTrait(BlockTraits.IS_TRIGGERED);
        if (shouldTrigger && !isTriggered) {
            level.scheduleUpdate(position, state.getType(), TRIGGER_DELAY);
            level.setBlockState(position, state.withTrait(BlockTraits.IS_TRIGGERED, true), BlockUpdateFlags.CLIENTS);
        } else if (!shouldTrigger && isTriggered) {
            level.setBlockState(position, state.withTrait(BlockTraits.IS_TRIGGERED, false), BlockUpdateFlags.CLIENTS);
        }
    };

    public static final TickBlockHandler DISPENSE = dispense(item ->
            CloudItemRegistry.get().requireComponent(item.getType(), DispenseBehaviorList.COMPONENT).behaviors());

    public static TickBlockHandler dispense(Function<ItemStack, List<DispenseBehavior>> behaviors) {
        return (block, random) -> dispenseFrom((CloudLevel) block.getLevel(), block.getPosition(), block.getState(), random, behaviors);
    }

    private static void dispenseFrom(CloudLevel level, Vector3i position, BlockState state, RandomGenerator random, Function<ItemStack, List<DispenseBehavior>> behaviors) {
        BlockEntity found = level.getBlockEntity(position);
        Optional<BlockEntityType<?>> expected = CloudBlockEntityRegistry.get().forBlock(state.getType());
        if (!(found instanceof ContainerBlockEntity blockEntity) || expected.isEmpty() || found.getType() != expected.get()) {
            log.warn("Ignoring dispensing attempt for {} without matching block entity at {}", state.getType().getId(), position);
            return;
        }

        DispenseSource source = new DispenseSource(level, position, state, blockEntity, random, behaviors);
        int slot = randomSlot(blockEntity, random);
        if (slot < 0) {
            BlockFailedDispenseEvent event = new BlockFailedDispenseEvent(source.block());
            level.getServer().getEventManager().fire(event);
            if (event.shouldPlayEffect()) {
                DispenseBehavior.playDefaultFailureSound(source);
                level.sendGameEvent(GameEvents.BLOCK_ACTIVATE, position, GameEventContext.of(state));
            }
            return;
        }

        ItemStack item = blockEntity.getItem(slot);
        List<DispenseBehavior> itemBehaviors = behaviors.apply(item);
        if (!itemBehaviors.isEmpty() && !InsertIntoContainerDispenseBehavior.willInsert(itemBehaviors, source)) {
            BlockPreDispenseEvent event = new BlockPreDispenseEvent(source.block(), item, slot);
            level.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                return;
            }
        }

        blockEntity.setItem(slot, DispenseBehavior.dispense(itemBehaviors, source, item));
    }

    private static int randomSlot(ContainerBlockEntity blockEntity, RandomGenerator random) {
        int replaceSlot = -1;
        int replaceOdds = 1;
        for (int slot = 0; slot < blockEntity.size(); slot++) {
            if (!blockEntity.getItem(slot).isEmpty() && random.nextInt(replaceOdds++) == 0) {
                replaceSlot = slot;
            }
        }

        return replaceSlot;
    }
}
