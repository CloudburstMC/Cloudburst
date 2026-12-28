package org.cloudburstmc.server.item.data.serializer;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.blockentity.CopperGolemPose;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTags;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.server.registry.CloudItemRegistry;

public class CopperGolemPoseSerializer implements ItemDataComponentSerializer<CopperGolemPose> {

    @Override
    public void serialize(ItemStack item, NbtMapBuilder tag, CopperGolemPose value) {
        tag.putInt("Pose", value.getId());
    }

    @Override
    public @Nullable CopperGolemPose deserialize(Identifier id, NbtMap tag) {
        if (!tag.containsKey("Pose", NbtType.INT)) {
            return null;
        }

        ItemType type = ItemTypes.get(id).orElse(null);
        if (type == null || !CloudItemRegistry.get().getTag(ItemTags.COPPER_GOLEM_STATUES).isTagged(type)) {
            return null;
        }

        return CopperGolemPose.byId(tag.getInt("Pose"));
    }
}
