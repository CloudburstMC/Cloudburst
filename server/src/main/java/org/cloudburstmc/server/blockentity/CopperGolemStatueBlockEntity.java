package org.cloudburstmc.server.blockentity;

import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.CopperGolemPose;
import org.cloudburstmc.api.blockentity.CopperGolemStatue;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.packet.BlockEntityDataPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.blockentity.data.CloudCopperGolemStatueData;
import org.cloudburstmc.server.player.CloudPlayer;

public class CopperGolemStatueBlockEntity extends BaseBlockEntity implements CopperGolemStatue {

    private static final NbtMap ACTOR = NbtMap.builder()
            .putString("ActorIdentifier", "minecraft:copper_golem<>")
            .putCompound("SaveData", NbtMap.EMPTY)
            .build();

    public CopperGolemStatueBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        super(type, chunk, position, new CloudCopperGolemStatueData());
    }

    @Override
    protected CloudCopperGolemStatueData data() {
        return (CloudCopperGolemStatueData) super.data();
    }

    @Override
    public CopperGolemPose getPose() {
        return this.data().getPose();
    }

    @Override
    public void setPose(CopperGolemPose pose) {
        if (this.getPose() == pose) {
            return;
        }

        this.data().setPose(pose);
        this.setChanged();
        this.queueClientUpdate();
    }

    public ItemStack asItem() {
        ItemStack item = ItemStack.from(this.getBlockState().getType().getDefaultState());
        CopperGolemPose pose = this.getPose();
        if (pose != CopperGolemPose.STANDING) {
            item = item.toBuilder().setData(ItemDataComponents.COPPER_GOLEM_POSE, pose).build();
        }

        String customName = this.getCustomName();
        if (customName != null) {
            item = item.toBuilder().setData(ItemDataComponents.CUSTOM_NAME, customName).build();
        }

        return item;
    }

    @Override
    protected void applyCustomPlacementItem(ItemStack item) {
        this.setCustomName(item.get(ItemDataComponents.CUSTOM_NAME));
        this.setPose(item.getOrDefault(ItemDataComponents.COPPER_GOLEM_POSE, CopperGolemPose.STANDING));
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }

    @Override
    public void sendUpdate(CloudPlayer player) {
        UpdateBlockPacket block = new UpdateBlockPacket();
        block.setBlockPosition(this.getPosition());
        block.setDataLayer(0);
        block.setDefinition(BlockPalette.INSTANCE.network().getDefinition(this.getBlockState()));
        block.getFlags().addAll(UpdateBlockPacket.FLAG_ALL_PRIORITY);

        player.sendPacket(block);
        super.sendUpdate(player);
    }

    @Override
    public BlockEntityDataPacket createUpdatePacket() {
        BlockEntityDataPacket packet = new BlockEntityDataPacket();
        packet.setBlockPosition(this.getPosition());
        packet.setData(this.getChunkTag());
        return packet;
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        tag.putCompound("Actor", ACTOR);
        tag.putInt("BlockEntityVersion", 0);
    }
}
