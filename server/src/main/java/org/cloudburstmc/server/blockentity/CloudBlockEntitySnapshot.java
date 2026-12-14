package org.cloudburstmc.server.blockentity;

import lombok.EqualsAndHashCode;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.BlockEntityState;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.nbt.NbtCopies;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;

import java.util.Objects;

@EqualsAndHashCode(doNotUseGetters = true)
public class CloudBlockEntitySnapshot implements BlockEntitySnapshot {

    private final BlockEntityType<?> type;
    private final NbtMap contents;

    public CloudBlockEntitySnapshot(BlockEntityType<?> type, NbtMap contents) {
        this.type = Objects.requireNonNull(type, "type");
        NbtMapBuilder copy = NbtMap.builder();
        contents.forEach((key, value) -> {
            if (!key.equals("id") && !key.equals("x") && !key.equals("y") && !key.equals("z")) {
                copy.put(key, NbtCopies.value(value));
            }
        });
        this.contents = copy.build();
    }

    @Override
    public BlockEntityType<?> getType() {
        return this.type;
    }

    @Override
    public BlockEntityState createState() {
        return CloudBlockEntityRegistry.get().newState(this.type, this.contents);
    }

    public NbtMap copyData() {
        return NbtCopies.compound(this.contents);
    }

    @Override
    public void applyTo(BlockEntity destination) {
        if (!(destination instanceof BaseBlockEntity target) || target.getType() != this.type || target.isClosed()) {
            throw new IllegalArgumentException("Snapshot destination must be an open block entity of the captured type");
        }

        target.restoreSnapshotData(this.copyData());
        target.setDirty();
        target.scheduleUpdate();
        target.queueClientUpdate();
    }
}
