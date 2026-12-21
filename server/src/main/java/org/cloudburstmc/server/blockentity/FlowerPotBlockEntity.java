package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.FlowerPot;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.blockentity.data.CloudFlowerPotData;

import java.util.Objects;

public class FlowerPotBlockEntity extends BaseBlockEntity implements FlowerPot {

    private static final String PLANT_BLOCK = "PlantBlock";

    private final CloudFlowerPotData persistenceState;

    public FlowerPotBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudFlowerPotData state = new CloudFlowerPotData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudFlowerPotData data() {
        return this.persistenceState;
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        if (tag.containsKey("item") || tag.containsKey("mData")) {
            throw new UnsupportedOperationException("Numeric flower pot data is no longer supported");
        }
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        super.saveCustomClient(tag);

        if (this.getPlant() == BlockStates.AIR) {
            tag.remove(PLANT_BLOCK);
        } else {
            tag.putCompound(PLANT_BLOCK, BlockPalette.INSTANCE.getSerialized(this.getPlant()));
        }
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }

    @Override
    public BlockState getPlant() {
        return Objects.requireNonNullElse(this.data().getPlant(), BlockStates.AIR);
    }

    @Override
    public void setPlant(BlockState blockState) {
        Objects.requireNonNull(blockState, "blockState");
        if (blockState != BlockStates.AIR && !blockState.is(BlockTags.POTTABLE_PLANTS)) {
            throw new IllegalArgumentException("Block cannot be potted: " + blockState);
        }

        if (this.isClosed() || !this.isValid()) {
            throw new IllegalStateException("Flower pot is no longer placed");
        }

        if (this.getPlant() == blockState) {
            return;
        }

        this.data().setPlant(blockState == BlockStates.AIR ? null : blockState);
        this.setDirty();

        Block block = this.getBlock();
        BlockState state = block.getState();
        BlockState updated = state.withTrait(BlockTraits.HAS_UPDATE, blockState != BlockStates.AIR);
        if (updated != state) {
            block.set(updated, BlockUpdateFlags.CLIENTS | BlockUpdateFlags.KNOWN_SHAPE | BlockUpdateFlags.IMMEDIATE);
        }

        this.queueClientUpdate();
    }
}
