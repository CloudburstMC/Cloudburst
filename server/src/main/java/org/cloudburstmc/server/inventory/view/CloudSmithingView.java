package org.cloudburstmc.server.inventory.view;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.event.inventory.PrepareResultEvent;
import org.cloudburstmc.api.event.inventory.PrepareSmithingEvent;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.SmithingSlotGroup;
import org.cloudburstmc.api.inventory.view.SmithingView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudSmithingSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudRecipeRegistry;
import org.cloudburstmc.server.registry.CloudRecipeRegistry.SmithingResult;

import java.util.List;
import java.util.function.BiConsumer;

import static org.cloudburstmc.server.inventory.slot.CloudSmithingSlotGroup.*;

public class CloudSmithingView extends CloudBlockInventoryView implements SmithingView, ResultInventoryView {

    private static final int RESULT_UI_SLOT = 50;
    private static final int BASE_UI_SLOT = 51;
    private static final int ADDITION_UI_SLOT = 52;
    private static final int TEMPLATE_UI_SLOT = 53;

    private final CloudSmithingSlotGroup smithingSlots;
    private @Nullable PreparedResult prepared;
    private boolean updating;
    private boolean closed;

    public CloudSmithingView(CloudPlayer player, Block block) {
        super(InventoryTypes.SMITHING, player, block);
        this.smithingSlots = new CloudSmithingSlotGroup(this::prepareResult);
    }

    @Override
    public SmithingSlotGroup getSmithing() {
        return smithingSlots;
    }

    @Override
    protected void onClose() {
        if (this.closed) {
            return;
        }

        this.closed = true;
        Inputs inputs = this.inputs();
        this.prepared = null;
        this.smithingSlots.setTemplate(ItemStack.EMPTY);
        this.smithingSlots.setBase(ItemStack.EMPTY);
        this.smithingSlots.setAddition(ItemStack.EMPTY);
        this.smithingSlots.updateResult(ItemStack.EMPTY);
        super.onClose();

        for (ItemStack input : List.of(inputs.template(), inputs.base(), inputs.addition())) {
            if (!input.isEmpty()) {
                for (ItemStack remaining : this.player.getInventoryStorage().addItem(input)) {
                    this.player.dropItem(remaining);
                }
            }
        }
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return smithingSlots.getInventoryStorage();
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new UIContainerMapping(ContainerSlotType.SMITHING_TABLE_TEMPLATE, smithingSlots, TEMPLATE_SLOT));
        this.addMapping(new UIContainerMapping(ContainerSlotType.SMITHING_TABLE_INPUT, smithingSlots, BASE_SLOT));
        this.addMapping(new UIContainerMapping(ContainerSlotType.SMITHING_TABLE_MATERIAL, smithingSlots, ADDITION_SLOT));
        this.addMapping(new UIContainerMapping(ContainerSlotType.SMITHING_TABLE_RESULT, smithingSlots, RESULT_SLOT));
        this.addMapping(new UIContainerMapping(ContainerSlotType.CREATED_OUTPUT, smithingSlots, RESULT_SLOT));
    }

    @Override
    public boolean isResultSlot(ContainerSlotType type, int slot) {
        return slot == RESULT_UI_SLOT && (type == ContainerSlotType.SMITHING_TABLE_RESULT || type == ContainerSlotType.CREATED_OUTPUT);
    }

    @Override
    public boolean isInputSlot(ContainerSlotType type) {
        return type == ContainerSlotType.SMITHING_TABLE_TEMPLATE
                || type == ContainerSlotType.SMITHING_TABLE_INPUT
                || type == ContainerSlotType.SMITHING_TABLE_MATERIAL;
    }

    @Override
    public @Nullable ResultTake prepareTake(ItemStack expected, int count) {
        PreparedResult result = this.prepared;
        Block block = this.getBlock();
        if (this.closed || this.updating || result == null || this.isInvalidResultCount(expected, count)
                || !expected.equals(result.output()) || !expected.equals(this.smithingSlots.getResult())
                || !result.inputs().equals(this.inputs())
                || block.getLevel() != this.player.getLevel()
                || block.getLevel().getBlock(block.getPosition()).getState().getType() != BlockTypes.SMITHING_TABLE) {
            return null;
        }

        return new ResultTake(expected, () -> this.consumeResult(result), () -> {
            block.getLevel().playSound(block.getPosition(), SoundTypes.SMITHING_TABLE_USE);
            this.prepareResult();
        });
    }

    private void consumeResult(PreparedResult result) {
        this.updating = true;
        this.prepared = null;
        try {
            Inputs inputs = result.inputs();
            SmithingResult recipe = result.recipe();
            this.smithingSlots.updateResult(ItemStack.EMPTY);
            this.smithingSlots.getInventoryStorage().setItem(CloudSmithingSlotGroup.TEMPLATE_SLOT, inputs.template().decreaseCount(recipe.templateCost()));
            this.smithingSlots.getInventoryStorage().setItem(CloudSmithingSlotGroup.BASE_SLOT, inputs.base().decreaseCount(recipe.baseCost()));
            this.smithingSlots.getInventoryStorage().setItem(CloudSmithingSlotGroup.ADDITION_SLOT, inputs.addition().decreaseCount(recipe.additionCost()));
        } finally {
            this.updating = false;
        }
    }

    @Override
    public void trackResultSlots(BiConsumer<ContainerSlotType, Integer> tracker) {
        tracker.accept(ContainerSlotType.SMITHING_TABLE_TEMPLATE, TEMPLATE_UI_SLOT);
        tracker.accept(ContainerSlotType.SMITHING_TABLE_INPUT, BASE_UI_SLOT);
        tracker.accept(ContainerSlotType.SMITHING_TABLE_MATERIAL, ADDITION_UI_SLOT);
        tracker.accept(ContainerSlotType.SMITHING_TABLE_RESULT, RESULT_UI_SLOT);
    }

    public void prepareResult() {
        if (this.closed || this.updating) {
            return;
        }

        this.updating = true;
        this.prepared = null;
        try {
            Inputs inputs = this.inputs();
            SmithingResult result = CloudRecipeRegistry.get().findSmithingResult(inputs.template(), inputs.base(), inputs.addition());
            if (result == null) {
                this.smithingSlots.updateResult(ItemStack.EMPTY);
                return;
            }

            PrepareResultEvent event = new PrepareSmithingEvent(this, result.item(), result.recipe());
            this.player.getServer().getEventManager().fire(event);
            ItemStack output = this.closed || !inputs.equals(this.inputs()) ? ItemStack.EMPTY : event.getResult();
            if (!output.isEmpty()) {
                this.prepared = new PreparedResult(inputs, result, output);
            }
            this.smithingSlots.updateResult(output);
        } finally {
            this.updating = false;
        }
    }

    private Inputs inputs() {
        return new Inputs(this.smithingSlots.getTemplate(), this.smithingSlots.getBase(), this.smithingSlots.getAddition());
    }

    private record Inputs(ItemStack template, ItemStack base, ItemStack addition) {
    }

    private record PreparedResult(Inputs inputs, SmithingResult recipe, ItemStack output) {
    }
}
