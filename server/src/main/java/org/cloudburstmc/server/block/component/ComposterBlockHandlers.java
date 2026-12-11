package org.cloudburstmc.server.block.component;

import lombok.AllArgsConstructor;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.event.block.CompostItemEvent;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.event.entity.EntityCompostItemEvent;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.slot.ComposterSlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.inventory.slot.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.inventory.ItemTransfer;
import org.cloudburstmc.server.inventory.TransferInventory;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudItemRegistry;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

@UtilityClass
public class ComposterBlockHandlers {

    private static final int FULL = 7;
    private static final int READY = 8;
    private static final int MATURATION_TICKS = 20;

    public static final UseBlockHandler USE = (block, player, _, _, item) -> {
        if (!(player instanceof CloudPlayer cloudPlayer)) {
            return UseResult.PASS;
        }

        int fill = level(block);
        if (fill == READY) {
            empty(block);
            world(block).dropBlockContents(block.getPosition().add(0, 1, 0), boneMeal());
            return UseResult.CONSUME;
        }

        Integer chance = compostingChance(item);
        if (chance == null) {
            return UseResult.PASS;
        }

        if (fill == FULL) {
            return UseResult.CONSUME;
        }

        BlockState before = block.getState();
        EntityCompostItemEvent event = new EntityCompostItemEvent(cloudPlayer, block, item.withCount(1), roll(block, chance));
        cloudPlayer.getServer().getEventManager().fire(event);
        BlockState after = filledState(before, event.getLevelsToRaise());
        if (!event.cancellation().isCancelled() && after != before) {
            EntityChangeBlockEvent change = new EntityChangeBlockEvent(cloudPlayer, block, after);
            cloudPlayer.getServer().getEventManager().fire(change);
            if (change.cancellation().isCancelled()) {
                return UseResult.CONSUME;
            }
        }

        if (event.cancellation().isCancelled() || cloudPlayer.getLevel() != block.getLevel() || isStale(block, before) || !item.equals(cloudPlayer.getInventory().getSelectedItem())) {
            return UseResult.CONSUME;
        }

        if (!cloudPlayer.isCreative()) {
            cloudPlayer.getInventory().setSelectedItem(item.decreaseCount());
        }

        applyFill(block, before, after);

        return UseResult.CONSUME;
    };

    public static final TickBlockHandler ON_TICK = (block, _) -> {
        if (level(block) == FULL) {
            block.set(block.getState().withTrait(BlockTraits.COMPOSTER_FILL_LEVEL, READY));
            world(block).addLevelSoundEvent(block.getPosition(), SoundEvent.COMPOSTER_READY);
        }
    };

    public static final ItemTransfer.BlockContainer CONTAINER = ComposterContainer::new;

    private static ItemStack boneMeal() {
        return ItemStack.from(ItemTypes.BONE_MEAL);
    }

    private static @Nullable Integer compostingChance(ItemStack item) {
        return item.isEmpty() ? null : CloudItemRegistry.get().getComponent(item.getType(), ItemBehaviors.COMPOSTING_CHANCE);
    }

    private static int roll(Block block, int chance) {
        return level(block) == 0 || world(block).getRandom().nextInt(100) < chance ? 1 : 0;
    }

    private static BlockState filledState(BlockState state, int layers) {
        int fill = state.ensureTrait(BlockTraits.COMPOSTER_FILL_LEVEL);
        return layers == 0 ? state : state.withTrait(BlockTraits.COMPOSTER_FILL_LEVEL, fill + Math.min(layers, FULL - fill));
    }

    private static void applyFill(Block block, BlockState before, BlockState after) {
        CloudLevel level = world(block);
        boolean raised = after != before;
        if (raised) {
            block.set(after);
            if (after.ensureTrait(BlockTraits.COMPOSTER_FILL_LEVEL) == FULL) {
                level.scheduleUpdate(block.getPosition(), block.getState().getType(), MATURATION_TICKS);
            }
        }

        level.addLevelEvent(block.getPosition().toFloat().add(0.5f, 0.5f, 0.5f), LevelEvent.PARTICLE_CROP_GROWTH, 0);
        level.addLevelSoundEvent(block.getPosition(), raised ? SoundEvent.COMPOSTER_FILL_LAYER : SoundEvent.COMPOSTER_FILL);
    }

    private static void empty(Block block) {
        block.set(block.getState().withTrait(BlockTraits.COMPOSTER_FILL_LEVEL, 0));
        world(block).addLevelSoundEvent(block.getPosition(), SoundEvent.COMPOSTER_EMPTY);
    }

    private static int level(Block block) {
        return block.getState().ensureTrait(BlockTraits.COMPOSTER_FILL_LEVEL);
    }

    private static CloudLevel world(Block block) {
        return (CloudLevel) block.getLevel();
    }

    private static boolean isStale(Block block, BlockState expected) {
        Block current = world(block).getLoadedBlock(block.getPosition());
        return current == null || current.getState() != expected;
    }

    private static class ComposterContainer implements TransferInventory {

        private static final int[] ONE_SLOT = {0};
        private static final int[] NO_SLOTS = {};

        private final Block block;
        private final int fill;
        private final ComposterSlot slot;
        private boolean changed;

        private ComposterContainer(Block block) {
            this.block = block;
            this.fill = level(block);
            this.slot = new ComposterSlot(block, this.fill == READY ? boneMeal() : ItemStack.EMPTY);
        }

        @Override
        public Inventory transferSlots() {
            return this.slot;
        }

        @Override
        public int[] slotsForFace(Direction face) {
            boolean input = this.fill < FULL && face == Direction.UP;
            boolean output = this.fill == READY && face == Direction.DOWN;
            return input || output ? ONE_SLOT : NO_SLOTS;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack item, @Nullable Direction face) {
            return !this.changed && this.fill < FULL && face == Direction.UP && compostingChance(item) != null;
        }

        @Override
        public boolean canTakeItem(Inventory into, int slot, ItemStack item, Direction face) {
            return !this.changed && this.fill == READY && face == Direction.DOWN && item.getType() == ItemTypes.BONE_MEAL;
        }

        @Override
        public SlotGroup transferSlotGroup() {
            return this.slot;
        }

        @Override
        public void transferChanged() {
            if (this.changed) {
                return;
            }

            this.changed = true;
            if (this.fill == READY) {
                empty(this.block);
                return;
            }

            ItemStack item = this.slot.getItem(0);
            this.slot.setItem(0, ItemStack.EMPTY);
            Integer chance = compostingChance(item);
            if (chance == null) {
                return;
            }

            BlockState before = this.block.getState();
            CompostItemEvent event = new CompostItemEvent(this.block, item, roll(this.block, chance));
            world(this.block).getServer().getEventManager().fire(event);
            applyFill(this.block, before, filledState(before, event.getLevelsToRaise()));
        }
    }

    @AllArgsConstructor
    private static class ComposterSlot implements ComposterSlotGroup {

        private final Block block;
        private ItemStack item;

        @Override
        public Block getBlock() {
            return this.block;
        }

        @Override
        public SlotGroupType<ComposterSlotGroup> getSlotGroupType() {
            return SlotGroupTypes.COMPOSTER;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public ItemStack getItem(int slot) {
            Objects.checkIndex(slot, this.size());
            return this.item;
        }

        @Override
        public void setItem(int slot, ItemStack item) {
            Objects.checkIndex(slot, this.size());
            this.item = item;
        }

        @Override
        public int getMaxStackSize(int slot) {
            return 1;
        }
    }
}
