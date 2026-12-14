package org.cloudburstmc.server.blockentity;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.BlockEntityState;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.persistence.PersistentDataContainer;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.blockentity.data.CloudBlockEntityData;
import org.cloudburstmc.server.nbt.NbtCopies;
import org.cloudburstmc.server.nbt.ServerNbt;
import org.cloudburstmc.server.persistence.CloudPersistentDataContainer;

import java.util.Objects;

public class CloudBlockEntityState implements BlockEntityState {

    private final BlockEntityType<?> type;
    private final NbtMap original;
    private final CloudBlockEntityData data;
    private final CloudPersistentDataContainer persistentData = new CloudPersistentDataContainer(() -> {});

    public CloudBlockEntityState(BlockEntityType<?> type, NbtMap contents) {
        this(type, contents, new CloudBlockEntityData());
    }

    protected CloudBlockEntityState(BlockEntityType<?> type, NbtMap contents, CloudBlockEntityData data) {
        this.type = Objects.requireNonNull(type, "type");
        this.original = NbtCopies.compound(contents);
        this.data = data;
        ServerNbt.MAPPER.readInto(this.original, data);
        this.persistentData.load(this.original);
    }

    protected CloudBlockEntityData data() {
        return this.data;
    }

    @Override
    public BlockEntityType<?> getType() {
        return this.type;
    }

    @Override
    public @Nullable String getCustomName() {
        return this.data.getCustomName();
    }

    @Override
    public void setCustomName(@Nullable String name) {
        this.data.setCustomName(name);
    }

    @Override
    public boolean isMovable() {
        return this.data.isMovable();
    }

    @Override
    public void setMovable(boolean movable) {
        this.data.setMovable(movable);
    }

    @Override
    public PersistentDataContainer getPersistentDataContainer() {
        return this.persistentData;
    }

    @Override
    public BlockEntitySnapshot createSnapshot() {
        NbtMapBuilder contents = this.original.toBuilder();
        ServerNbt.MAPPER.ownedKeys(this.data.getClass()).forEach(contents::remove);
        contents.putAll(ServerNbt.MAPPER.write(this.data));
        this.persistentData.save(contents);
        return new CloudBlockEntitySnapshot(this.type, contents.build());
    }
}
