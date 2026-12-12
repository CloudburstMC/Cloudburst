package org.cloudburstmc.server.inventory.view;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTypes;
import org.cloudburstmc.api.crafting.Recipe;
import org.cloudburstmc.api.event.inventory.PrepareResultEvent;
import org.cloudburstmc.api.event.player.PlayerStonecutterRecipeSelectEvent;
import org.cloudburstmc.api.inventory.InventoryTypes;
import org.cloudburstmc.api.inventory.slot.BlockStonecutterSlotGroup;
import org.cloudburstmc.api.inventory.view.StonecutterView;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.protocol.bedrock.data.inventory.FullContainerName;
import org.cloudburstmc.server.crafting.CloudStonecuttingRecipe;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudStonecutterSlotGroup;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudRecipeRegistry;

import java.util.function.BiConsumer;

public class CloudStonecutterView extends CloudBlockInventoryView implements StonecutterView, ResultInventoryView {

    public static final int INPUT_UI_SLOT = 3;
    private static final int RESULT_UI_SLOT = 50;

    private final CloudStonecutterSlotGroup stonecutter;
    private boolean closed;
    private int lastSoundTick = -1;

    public CloudStonecutterView(CloudPlayer player, Block block) {
        super(InventoryTypes.STONECUTTER, player, block);
        this.stonecutter = new CloudStonecutterSlotGroup(block);
    }

    @Override
    public BlockStonecutterSlotGroup getStonecutter() {
        return this.stonecutter;
    }

    @Override
    protected void onClose() {
        if (this.closed) {
            return;
        }

        this.closed = true;
        ItemStack input = this.stonecutter.getInput();
        this.stonecutter.setInput(ItemStack.EMPTY);
        super.onClose();

        if (!input.isEmpty()) {
            for (ItemStack remainder : this.player.getInventoryStorage().addItem(input)) {
                this.player.dropItem(remainder);
            }
        }
    }

    @Override
    protected InventoryStorage getInventoryStorage() {
        return this.stonecutter.getInventoryStorage();
    }

    @Override
    protected void setupMappings() {
        super.setupMappings();
        this.addMapping(new UIContainerMapping(ContainerSlotType.STONECUTTER_INPUT, this.stonecutter, CloudStonecutterSlotGroup.INPUT_SLOT));
        this.addMapping(new UIContainerMapping(ContainerSlotType.STONECUTTER_RESULT, this.stonecutter, CloudStonecutterSlotGroup.RESULT_SLOT));
        this.addMapping(new UIContainerMapping(ContainerSlotType.CREATED_OUTPUT, this.stonecutter, CloudStonecutterSlotGroup.RESULT_SLOT));
    }

    @Override
    protected @Nullable FullContainerName uiSlotContainerName(ContainerSlotType type) {
        return switch (type) {
            case STONECUTTER_INPUT, STONECUTTER_RESULT, CREATED_OUTPUT -> null;
            default -> super.uiSlotContainerName(type);
        };
    }

    @Override
    public boolean isResultSlot(ContainerSlotType type, int slot) {
        return slot == RESULT_UI_SLOT && (type == ContainerSlotType.STONECUTTER_RESULT || type == ContainerSlotType.CREATED_OUTPUT);
    }

    @Override
    public boolean isInputSlot(ContainerSlotType type) {
        return type == ContainerSlotType.STONECUTTER_INPUT;
    }

    @Override
    public void trackResultSlots(BiConsumer<ContainerSlotType, Integer> tracker) {
        tracker.accept(ContainerSlotType.STONECUTTER_INPUT, INPUT_UI_SLOT);
        tracker.accept(ContainerSlotType.STONECUTTER_RESULT, RESULT_UI_SLOT);
    }

    @Override
    public @Nullable ResultTake prepareTake(ItemStack expected, int count) {
        return null;
    }

    public @Nullable ResultQuote quoteRecipe(int recipeNetworkId, int requestedCrafts) {
        if (requestedCrafts <= 0) {
            return null;
        }

        Selection selection = this.prepareSelection(recipeNetworkId);
        if (selection == null || selection.output().isEmpty()) {
            return null;
        }

        ItemStack output = selection.output();
        int maxCrafts = Math.min(requestedCrafts, selection.input().getCount());
        return new ResultQuote(output, count -> isInvalidCutCount(output.getCount(), count, maxCrafts), count -> this.prepareCut(selection, count, maxCrafts));
    }

    public @Nullable Runnable prepareRecipeSelection(int recipeNetworkId) {
        Selection selection = this.prepareSelection(recipeNetworkId);
        return selection == null ? null : () -> this.stonecutter.updateSelection(selection.recipe(), selection.output());
    }

    private @Nullable Selection prepareSelection(int recipeNetworkId) {
        ItemStack input = this.stonecutter.getInput();
        if (this.isUnavailable(input)) {
            return null;
        }

        CloudRecipeRegistry registry = CloudRecipeRegistry.get();
        if (!(registry.getRecipeFromNetId(recipeNetworkId) instanceof CloudStonecuttingRecipe recipe) || !registry.matchesStonecuttingInput(recipe, input)) {
            return null;
        }

        if (this.stonecutter.getSelectedRecipe() != recipe) {
            PlayerStonecutterRecipeSelectEvent selection = new PlayerStonecutterRecipeSelectEvent(this.player, this, recipe);
            this.player.getServer().getEventManager().fire(selection);

            Recipe replacement = registry.getRecipe(selection.getRecipe().getId());
            if (selection.cancellation().isCancelled() || this.isUnavailable(input)
                    || !(replacement instanceof CloudStonecuttingRecipe selected)
                    || !registry.matchesStonecuttingInput(selected, input)) {
                return null;
            }
            recipe = selected;
        }

        PrepareResultEvent prepare = new PrepareResultEvent(this, recipe.getResult());
        this.player.getServer().getEventManager().fire(prepare);

        ItemStack output = prepare.getResult().normalizeBlockState();
        return this.isUnavailable(input) ? null : new Selection(input, recipe, output);
    }

    private static boolean isInvalidCutCount(int outputPerCut, int count, int maxCrafts) {
        return outputPerCut <= 0 || count <= 0 || count % outputPerCut != 0 || count / outputPerCut > maxCrafts;
    }

    private @Nullable ResultTake prepareCut(Selection selection, int count, int maxCrafts) {
        ItemStack input = selection.input();
        ItemStack output = selection.output();
        if (this.isUnavailable(input) || isInvalidCutCount(output.getCount(), count, maxCrafts)) {
            return null;
        }

        int remainingCount = input.getCount() - count / output.getCount();
        ItemStack remaining = remainingCount == 0 ? ItemStack.EMPTY : input.withCount(remainingCount);
        return new ResultTake(
                output.withCount(count),
                () -> this.stonecutter.finishCut(remaining, selection.recipe(), output),
                this::playCutSound
        );
    }

    private boolean isUnavailable(ItemStack input) {
        return this.closed
                || this.player.getInventoryManager().getView() != this
                || this.player.getLevel() != this.block.getLevel()
                || !this.player.isAlive()
                || this.player.isSpectator()
                || !this.player.canInteractWithBlock(this.block.getPosition())
                || this.player.getLevel().getBlockState(this.block.getPosition()).getType() != BlockTypes.STONECUTTER_BLOCK
                || input.isEmpty()
                || input.get(ItemDataComponents.ITEM_LOCK) != null
                || this.stonecutter.getInput() != input;
    }

    private void playCutSound() {
        int tick = this.player.getServer().getTick();
        if (this.lastSoundTick != tick) {
            this.lastSoundTick = tick;
            this.player.getLevel().addLevelSoundEvent(this.block.getPosition(), SoundEvent.UI_STONECUTTER_USE);
        }
    }

    private record Selection(ItemStack input, CloudStonecuttingRecipe recipe, ItemStack output) {
    }
}
