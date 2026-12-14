package org.cloudburstmc.server.testutil;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.cloudburstmc.api.block.BlockType;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.blockentity.BaseBlockEntity;
import org.cloudburstmc.server.blockentity.ChestBlockEntity;
import org.cloudburstmc.server.blockentity.data.CloudBlockEntityData;
import org.cloudburstmc.server.nbt.client.NbtClient;

import java.util.Map;
import java.util.Set;

import static com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY;
import static com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.NONE;

public final class TestBlockEntities {

    public static final BlockEntityType<MigratedBlockEntity> MIGRATED_TYPE =
            BlockEntityType.from("test:migrated", MigratedBlockEntity.class);
    public static final BlockEntityType<LegacyBlockEntity> LEGACY_TYPE =
            BlockEntityType.from("test:legacy", LegacyBlockEntity.class);
    public static final BlockEntityType<PluginChestBlockEntity> PLUGIN_CHEST_TYPE =
            BlockEntityType.from("test:plugin_chest", PluginChestBlockEntity.class);

    private TestBlockEntities() {
    }

    public static void registerAll(org.cloudburstmc.server.registry.CloudBlockEntityRegistry registry) {
        registry.register(MIGRATED_TYPE, MigratedBlockEntity::new, "TestMigrated",
                Set.of(block("test:migrated_block")));
        registry.register(LEGACY_TYPE, LegacyBlockEntity::new, "TestLegacy",
                Set.of(block("test:legacy_block")));
        registry.register(PLUGIN_CHEST_TYPE, PluginChestBlockEntity::new, "TestPluginChest",
                Set.of(block("test:plugin_chest_block")));
    }

    private static BlockType block(String id) {
        return InterfaceProxy.create(BlockType.class, Map.of("getId", Identifier.parse(id)));
    }

    @Getter
    @Setter
    @EqualsAndHashCode(callSuper = true)
    @JsonAutoDetect(fieldVisibility = ANY, getterVisibility = NONE, isGetterVisibility = NONE, setterVisibility = NONE)
    public static class MigratedData extends CloudBlockEntityData {

        @NbtClient
        @JsonProperty("Count")
        private int count;

        public MigratedData() {
        }
    }

    public static class MigratedBlockEntity extends BaseBlockEntity {

        private boolean flag;

        private final MigratedData persistenceState;

        public MigratedBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
            MigratedData state = new MigratedData();
            super(type, chunk, position, state);
            this.persistenceState = state;
        }

        @Override
        public MigratedData data() {
            return this.persistenceState;
        }

        @Override
        protected void loadCustom(NbtMap tag) {
            tag.listenForBoolean("Flag", value -> this.flag = value);
        }

        @Override
        protected void saveCustom(NbtMapBuilder tag) {
            if (this.flag) {
                tag.putBoolean("Flag", true);
            }
        }

        @Override
        protected Set<String> customKeys() {
            return Set.of("Flag");
        }

        public void setFlag(boolean flag) {
            this.flag = flag;
        }
    }

    public static class LegacyBlockEntity extends BaseBlockEntity {

        public LegacyBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
            super(type, chunk, position);
        }
    }

    public static class PluginChestBlockEntity extends ChestBlockEntity {

        public PluginChestBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
            super(type, chunk, position);
        }
    }
}
