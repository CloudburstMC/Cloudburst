package org.cloudburstmc.server.blockentity;

import lombok.Getter;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.DecoratedPot;
import org.cloudburstmc.api.blockentity.DecoratedPotSide;
import org.cloudburstmc.api.blockentity.DecoratedPotWobbleStyle;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.PotDecorations;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.blockentity.data.CloudDecoratedPotData;
import org.cloudburstmc.server.crafting.CloudDecoratedPotRecipe;
import org.cloudburstmc.server.item.ItemStackNbtCodec;
import org.cloudburstmc.server.item.data.serializer.PotDecorationsSerializer;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class DecoratedPotBlockEntity extends BaseBlockEntity implements DecoratedPot, AutomatedBlockStorage {

    private static final byte WOBBLE_NEGATIVE = 1;
    private static final byte WOBBLE_POSITIVE = 2;

    private final CloudDecoratedPotData persistenceState;
    private byte animation;
    @Getter
    private boolean cracked;

    public DecoratedPotBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudDecoratedPotData state = new CloudDecoratedPotData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudDecoratedPotData data() {
        return this.persistenceState;
    }

    @Override
    public ItemStack getStoredItem() {
        ItemStack item = this.data().getItem();
        return item == null ? ItemStack.EMPTY : item;
    }

    @Override
    public void setStoredItem(ItemStack item) {
        this.data().setItem(item.isEmpty() ? null : item);
        this.setChanged();
    }

    @Override
    public PotDecorations getDecorations() {
        List<String> sherds = this.data().getSherds();
        return sherds == null ? PotDecorations.EMPTY : PotDecorationsSerializer.read(sherds);
    }

    @Override
    public void setDecorations(PotDecorations decorations) {
        Objects.requireNonNull(decorations, "decorations");
        this.data().setSherds(decorations.isEmpty() ? null : PotDecorationsSerializer.write(decorations));
        this.setDirty();
        this.queueClientUpdate();
    }

    @Override
    public ItemType getSherd(DecoratedPotSide side) {
        ItemType sherd = side(this.getDecorations(), side);
        return sherd == null ? ItemTypes.BRICK : sherd;
    }

    @Override
    public void setSherd(DecoratedPotSide side, @Nullable ItemType sherd) {
        Objects.requireNonNull(side, "side");
        if (sherd != null && !CloudDecoratedPotRecipe.isSideType(sherd)) {
            throw new IllegalArgumentException("Not a brick or pottery sherd: " + sherd);
        }

        ItemType value = sherd == ItemTypes.BRICK ? null : sherd;
        PotDecorations current = this.getDecorations();
        this.setDecorations(switch (side) {
            case BACK -> new PotDecorations(value, current.left(), current.right(), current.front());
            case LEFT -> new PotDecorations(current.back(), value, current.right(), current.front());
            case RIGHT -> new PotDecorations(current.back(), current.left(), value, current.front());
            case FRONT -> new PotDecorations(current.back(), current.left(), current.right(), value);
        });
    }

    @Override
    public Map<DecoratedPotSide, ItemType> getSherds() {
        Map<DecoratedPotSide, ItemType> sherds = new EnumMap<>(DecoratedPotSide.class);
        for (DecoratedPotSide side : DecoratedPotSide.values()) {
            sherds.put(side, this.getSherd(side));
        }

        return sherds;
    }

    @Override
    public void startWobble(DecoratedPotWobbleStyle style) {
        Objects.requireNonNull(style, "style");
        this.animation = style == DecoratedPotWobbleStyle.POSITIVE ? WOBBLE_POSITIVE : WOBBLE_NEGATIVE;
        this.queueClientUpdate();
    }

    public ItemStack asItem() {
        PotDecorations decorations = this.getDecorations();
        ItemStack item = ItemStack.from(ItemTypes.DECORATED_POT);
        return decorations.isEmpty() ? item : item.toBuilder().setData(ItemDataComponents.POT_DECORATIONS, decorations).build();
    }

    public void crack() {
        this.cracked = true;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public ItemStack getItem(int slot) {
        Objects.checkIndex(slot, this.size());
        return this.getStoredItem();
    }

    @Override
    public void setItem(int slot, ItemStack item) {
        Objects.checkIndex(slot, this.size());
        this.setStoredItem(item);
    }

    @Override
    public @Nullable SlotGroup transferSlotGroup() {
        return null;
    }

    @Override
    public void onBreak() {
        this.dropItemOnBreak(this.getStoredItem());
        this.data().setItem(null);
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }
    @Override
    protected void applyCustomPlacementItem(ItemStack item) {
        PotDecorations decorations = item.get(ItemDataComponents.POT_DECORATIONS);
        if (decorations != null && !decorations.isEmpty()) {
            this.data().setSherds(PotDecorationsSerializer.write(decorations));
            this.setDirty();
            this.queueClientUpdate();
        }
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        tag.putByte("animation", this.animation);
        tag.putCompound("item", ItemStackNbtCodec.serializeItem(this.getStoredItem()));
        List<String> sherds = this.data().getSherds();
        if (sherds != null) {
            tag.putList("sherds", NbtType.STRING, sherds);
        }
    }

    private static @Nullable ItemType side(PotDecorations decorations, DecoratedPotSide side) {
        return switch (side) {
            case BACK -> decorations.back();
            case LEFT -> decorations.left();
            case RIGHT -> decorations.right();
            case FRONT -> decorations.front();
        };
    }

}
