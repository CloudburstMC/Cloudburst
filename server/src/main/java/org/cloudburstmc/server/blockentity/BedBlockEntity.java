package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.blockentity.Bed;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.component.BedBlockHandlers;
import org.cloudburstmc.server.blockentity.data.CloudBedData;

import java.util.Objects;

public class BedBlockEntity extends BaseBlockEntity implements Bed {

    private final CloudBedData persistenceState;

    public BedBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudBedData state = new CloudBedData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudBedData data() {
        return this.persistenceState;
    }

    @Override
    public DyeColor getColor() {
        return data().getColor();
    }

    @Override
    public void setColor(DyeColor color) {
        Objects.requireNonNull(color, "color");

        if (this.getColor() != color) {
            this.data().setColor(color);
            this.setChanged();
            this.queueClientUpdate();
        }
    }

    @Override
    protected void applyCustomPlacementItem(ItemStack item) {
        this.setColor(item.getOrDefault(ItemDataComponents.COLOR, DyeColor.byId(item.getDamage())));
    }

    @Override
    public void placedBy(Player player) {
        Block block = this.getBlock();
        Direction facing = BedBlockHandlers.getFacing(block.getState());
        Vector3i partner = block.getState().ensureTrait(BlockTraits.IS_HEAD_PIECE) ? facing.getOpposite().relative(this.getPosition()) : facing.relative(this.getPosition());
        if (this.getLevel().getBlockState(partner).getType() == block.getState().getType() && this.getLevel().getBlockEntity(partner) instanceof Bed bed) {
            bed.setColor(this.getColor());
        }
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }
}
