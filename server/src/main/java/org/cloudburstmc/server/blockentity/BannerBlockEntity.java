package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.Banner;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.util.data.BannerPattern;
import org.cloudburstmc.api.util.data.BannerType;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.blockentity.data.CloudBannerData;
import org.cloudburstmc.server.item.BannerItems;

import java.util.List;
import java.util.Objects;

public class BannerBlockEntity extends BaseBlockEntity implements Banner {

    private final CloudBannerData persistenceState;

    public BannerBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudBannerData state = new CloudBannerData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudBannerData data() {
        return this.persistenceState;
    }

    @Override
    public DyeColor getBaseColor() {
        return this.data().getBase();
    }

    @Override
    public void setBaseColor(DyeColor color) {
        Objects.requireNonNull(color, "color");
        if (this.data().getBase() != color) {
            this.data().setBase(color);
            this.designChanged();
        }
    }

    @Override
    public BannerType getBannerType() {
        return BannerType.byId(this.data().getType());
    }

    @Override
    public void setBannerType(BannerType type) {
        Objects.requireNonNull(type, "type");
        if (this.getBannerType() != type) {
            this.data().setType(type.getId());
            this.designChanged();
        }
    }

    @Override
    public List<BannerPattern> getPatterns() {
        List<BannerPattern> patterns = this.data().getPatterns();
        return patterns == null ? List.of() : List.copyOf(patterns);
    }

    @Override
    public void setPatterns(List<BannerPattern> patterns) {
        List<BannerPattern> layers = List.copyOf(patterns);
        if (!this.getPatterns().equals(layers)) {
            this.data().setPatterns(layers.isEmpty() ? null : layers);
            this.designChanged();
        }
    }

    private void designChanged() {
        this.setDirty();
        if (this.getLevel() != null) {
            this.queueClientUpdate();
        }
    }

    public ItemStack asItem(boolean includeDesign) {
        ItemStackBuilder builder = ItemStack.from(ItemTypes.BANNER).toBuilder().setData(ItemDataComponents.COLOR, this.getBaseColor());
        if (includeDesign) {
            BannerItems.setDesign(builder, this.getBannerType(), this.getPatterns());
            if (this.hasCustomName()) {
                builder.setData(ItemDataComponents.CUSTOM_NAME, this.getCustomName());
            }
        }

        return builder.build();
    }

    @Override
    protected void applyCustomPlacementItem(ItemStack item) {
        this.data().setBase(item.getOrDefault(ItemDataComponents.COLOR, DyeColor.BLACK));
        this.data().setType(item.getOrDefault(ItemDataComponents.BANNER_TYPE, BannerType.DEFAULT).getId());
        List<BannerPattern> patterns = item.getOrDefault(ItemDataComponents.BANNER_PATTERNS, List.of());
        this.data().setPatterns(patterns.isEmpty() ? null : List.copyOf(patterns));
        this.setCustomName(item.get(ItemDataComponents.CUSTOM_NAME));
        this.setDirty();
        this.queueClientUpdate();
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        tag.putInt("BlockEntityVersion", 0);

        if (this.getPatterns().isEmpty()) {
            tag.remove("Patterns");
        }

        if (this.hasCustomName()) {
            tag.putString("CustomName", this.getCustomName());
        } else {
            tag.remove("CustomName");
        }
    }
}
