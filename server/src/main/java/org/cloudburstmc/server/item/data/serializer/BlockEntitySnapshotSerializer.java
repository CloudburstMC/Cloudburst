package org.cloudburstmc.server.item.data.serializer;

import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.blockentity.CloudBlockEntitySnapshot;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;

public class BlockEntitySnapshotSerializer implements ItemDataComponentSerializer<BlockEntitySnapshot> {

    private static final String TAG = "BlockEntityTag";

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag, BlockEntitySnapshot value) {
        if (!(value instanceof CloudBlockEntitySnapshot snapshot)) {
            throw new IllegalArgumentException("Block entity data must originate from a block entity snapshot");
        }

        tag.putCompound(TAG, snapshot.copyData().toBuilder().putString("id", CloudBlockEntityRegistry.get().getPersistentId(snapshot.getType())).build());
    }

    @Override
    public BlockEntitySnapshot deserialize(Identifier id, NbtMap tag) {
        if (!tag.containsKey(TAG, NbtType.COMPOUND)) {
            return null;
        }

        NbtMap contents = tag.getCompound(TAG);
        if (!contents.containsKey("id", NbtType.STRING)) {
            return null;
        }

        return new CloudBlockEntitySnapshot(CloudBlockEntityRegistry.get().getBlockEntityType(contents.getString("id")), contents);
    }
}
