package org.cloudburstmc.server.blockentity;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockLayer;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.blockentity.BlockEntitySnapshot;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.persistence.PersistentDataContainer;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.packet.BlockEntityDataPacket;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.blockentity.data.CloudBlockEntityData;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.nbt.ServerNbt;
import org.cloudburstmc.server.nbt.client.ClientNbtWriter;
import org.cloudburstmc.server.persistence.CloudPersistentDataContainer;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

import static com.google.common.base.Preconditions.checkNotNull;

public abstract class BaseBlockEntity implements BlockEntity {

    private static final Set<String> SAVE_METADATA = Set.of(
            "id", "x", "y", "z", CloudPersistentDataContainer.STORAGE_KEY
    );

    @Getter
    private final BlockEntityType<?> type;
    @Getter
    private final Vector3i position;
    @Getter
    private final LevelChunk chunk;
    @Getter
    private final CloudLevel level;
    @Getter
    protected final CloudServer server;

    private final CloudBlockEntityData data;
    private final CloudPersistentDataContainer persistentData = new CloudPersistentDataContainer(this::setDirty);
    private NbtMap loadedTag = NbtMap.EMPTY;

    @Getter
    private boolean closed;
    private boolean pendingInitialUpdate = true;
    private boolean loading;

    protected BaseBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        this(type, chunk, position, new CloudBlockEntityData());
    }

    protected BaseBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position, CloudBlockEntityData state) {
        this.type = checkNotNull(type, "type");
        this.position = checkNotNull(position, "position");
        this.data = checkNotNull(state, "state");

        Chunk owner = checkNotNull(chunk, "chunk");
        this.chunk = owner instanceof LevelChunk cloudChunk ? cloudChunk : null;
        this.level = owner.getLevel() instanceof CloudLevel cloudLevel ? cloudLevel : null;
        this.server = owner.getLevel().getServer() instanceof CloudServer cloudServer ? cloudServer : null;

        if (this.chunk != null) {
            this.chunk.registerBlockEntity(this);
        }

        if (this.level != null) {
            this.level.registerBlockEntity(this);
        }

        this.scheduleUpdate();
    }

    @Override
    public Block getBlock() {
        return this.level.getBlock(this.position);
    }

    @Override
    public BlockState getBlockState() {
        return this.level.getBlockState(this.position);
    }

    @Override
    public final boolean isValid() {
        return CloudBlockEntityRegistry.get().isValid(this.type, this.getBlockState());
    }

    @Override
    public boolean isMovable() {
        return this.data.isMovable();
    }

    @Override
    public void setMovable(boolean movable) {
        if (this.data.isMovable() != movable) {
            this.data.setMovable(movable);
            this.setDirty();
        }
    }

    @Override
    public @Nullable String getCustomName() {
        return this.data.getCustomName();
    }

    @Override
    public void setCustomName(@Nullable String customName) {
        if (!Objects.equals(this.data.getCustomName(), customName)) {
            this.data.setCustomName(customName);
            this.setDirty();
        }
    }

    @Override
    public boolean hasCustomName() {
        return this.getCustomName() != null;
    }

    @Override
    public PersistentDataContainer getPersistentDataContainer() {
        return this.persistentData;
    }

    protected CloudBlockEntityData data() {
        return this.data;
    }

    @Override
    public boolean onUpdate() {
        if (this.pendingInitialUpdate) {
            this.pendingInitialUpdate = false;
            if (this.isSpawnable()) {
                this.queueClientUpdate();
            }
        }

        return false;
    }

    @Override
    public final void scheduleUpdate() {
        if (!this.closed && this.level != null) {
            this.level.scheduleBlockEntityUpdate(this);
        }
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }

        this.closed = true;
        if (this.chunk != null) {
            this.chunk.unregisterBlockEntity(this);
        }
        if (this.level != null) {
            this.level.unregisterBlockEntity(this);
        }
    }

    public final void applyPlacementItem(ItemStack item) {
        BlockEntitySnapshot snapshot = item.get(ItemDataComponents.BLOCK_ENTITY_DATA);
        if (snapshot != null) {
            snapshot.applyTo(this);
        } else {
            this.applyCustomPlacementItem(item);
        }
    }

    protected void applyCustomPlacementItem(ItemStack item) {
    }

    /**
     * Called after a player places the block and its item data is applied.
     *
     * @param player the player who placed the block
     */
    public void placedBy(Player player) {
    }

    @Override
    public void onBreak() {
    }

    protected void dropItemOnBreak(@Nullable ItemStack item) {
        if (item != null && !item.isEmpty()) {
            this.level.dropBlockItem(this.position, item);
        }
    }

    /**
     * Returns whether saved data is being loaded into this block entity.
     *
     * @return whether it is loading
     */
    protected boolean isLoading() {
        return this.loading;
    }

    @Override
    public void setDirty() {
        if (this.chunk != null) {
            this.chunk.markDirty();
        }
    }

    /**
     * Marks the block entity as changed. Its chunk needs saving and comparators reading the
     * block update. Loading saved data changes nothing.
     */
    public void setChanged() {
        if (this.loading) {
            return;
        }

        this.setDirty();
        if (!this.closed && this.level != null) {
            this.level.updateNeighbourForOutputSignal(this.position, this.getBlockState().getType());
        }
    }

    @Override
    public boolean isSpawnable() {
        return false;
    }

    /**
     * Returns the block clients see in place of the block holding this block entity.
     *
     * @return the block clients see, or {@code null} to show the block itself
     */
    public @Nullable BlockState getClientBlockState() {
        return null;
    }

    protected void queueClientUpdate() {
        if (!this.closed && this.level != null) {
            this.level.queueBlockEntitySync(this);
        }
    }

    public void sendUpdate(CloudPlayer player) {
        player.sendPacket(this.createUpdatePacket());
    }

    public BlockEntityDataPacket createUpdatePacket() {
        BlockEntityDataPacket packet = new BlockEntityDataPacket();
        packet.setBlockPosition(this.position);
        packet.setData(this.getClientTag());
        return packet;
    }

    /**
     * Called after the level sends this block entity's data to the players viewing it.
     */
    public void afterClientSync() {
    }

    public final boolean updateFromClient(NbtMap tag, CloudPlayer player) {
        return !this.closed
                && CloudBlockEntityRegistry.get().getPersistentId(this.type).equals(tag.getString("id"))
                && this.applyClientUpdate(tag, player);
    }

    @Override
    public Optional<BlockEntitySnapshot> createSnapshot() {
        return this.closed ? Optional.empty() : Optional.of(new CloudBlockEntitySnapshot(this.type, this.snapshotContents()));
    }

    public final void loadAdditionalData(NbtMap tag) {
        this.readData(tag, false);
    }

    final void restoreSnapshotData(NbtMap tag) {
        this.readData(this.snapshotContentsAtDestination(tag), true);
    }

    public final NbtMap getServerTag() {
        NbtMapBuilder tag = this.newTypedTag();
        this.writePosition(tag);
        this.writePersistentData(tag);
        return tag.build();
    }

    public final NbtMap getClientTag() {
        NbtMapBuilder tag = this.newTypedTag();
        this.writeClientData(tag);
        return tag.build();
    }

    public final NbtMap getChunkTag() {
        NbtMapBuilder tag = this.newTypedTag();
        this.writePosition(tag);
        this.writeClientData(tag);
        return tag.build();
    }

    /**
     * Updates the block at this block entity straight in its chunk, with no updates or events.
     * Loading uses it, since the level does not see a chunk that is still loading.
     *
     * @param update turns the stored block state into the one to keep
     */
    protected void updateStateInChunk(UnaryOperator<BlockState> update) {
        if (this.chunk == null) {
            return;
        }

        int x = this.position.getX() & 15;
        int z = this.position.getZ() & 15;
        BlockState state = this.chunk.getBlockState(x, this.position.getY(), z, BlockLayer.PRIMARY);
        BlockState updated = update.apply(state);
        if (updated != state) {
            this.chunk.setBlockState(x, this.position.getY(), z, BlockLayer.PRIMARY, updated);
        }
    }

    /**
     * Returns persistent contents that can be copied to another block entity.
     */
    protected NbtMap snapshotContents() {
        return this.getServerTag();
    }

    /**
     * Preserves destination-specific state when applying copied contents.
     */
    protected NbtMap snapshotContentsAtDestination(NbtMap contents) {
        return contents;
    }

    protected void loadCustom(NbtMap tag) {
    }

    protected void saveCustom(NbtMapBuilder tag) {
    }

    protected void saveCustomClient(NbtMapBuilder tag) {
    }

    protected Set<String> customKeys() {
        return Set.of();
    }

    protected boolean applyClientUpdate(NbtMap tag, CloudPlayer player) {
        return false;
    }

    private void readData(NbtMap tag, boolean replace) {
        this.loadedTag = checkNotNull(tag, "tag");
        this.loading = true;
        try {
            this.persistentData.load(tag);
            if (replace) {
                ServerNbt.MAPPER.replaceInto(tag, this.data);
            } else {
                ServerNbt.MAPPER.readInto(tag, this.data);
            }
            this.loadCustom(tag);
        } finally {
            this.loading = false;
        }
    }

    private NbtMapBuilder newTypedTag() {
        String id = CloudBlockEntityRegistry.get().getPersistentId(this.type);
        return NbtMap.builder().putString("id", id);
    }

    private void writePosition(NbtMapBuilder tag) {
        tag.putInt("x", this.position.getX());
        tag.putInt("y", this.position.getY());
        tag.putInt("z", this.position.getZ());
    }

    private void writePersistentData(NbtMapBuilder tag) {
        if (!this.loadedTag.isEmpty()) {
            Set<String> owned = ServerNbt.MAPPER.ownedKeys(this.data.getClass());
            Set<String> custom = this.customKeys();

            for (Map.Entry<String, Object> entry : this.loadedTag.entrySet()) {
                String key = entry.getKey();
                if (!SAVE_METADATA.contains(key) && !owned.contains(key) && !custom.contains(key)) {
                    tag.put(key, entry.getValue());
                }
            }
        }

        tag.putAll(ServerNbt.MAPPER.write(this.data));
        this.saveCustom(tag);
        this.persistentData.save(tag);
    }

    private void writeClientData(NbtMapBuilder tag) {
        tag.putAll(ClientNbtWriter.write(ServerNbt.MAPPER, this.data));
        this.saveCustomClient(tag);
    }
}
