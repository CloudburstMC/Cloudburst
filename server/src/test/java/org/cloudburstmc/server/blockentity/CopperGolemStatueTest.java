package org.cloudburstmc.server.blockentity;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.blockentity.BlockEntityTypes;
import org.cloudburstmc.api.blockentity.CopperGolemPose;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.passive.CopperGolem;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTags;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.BoundingBox;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryTransactionType;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.ItemUseTransaction;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.item.ItemStackPacketCodec;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.ChunkGenerationStatus;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.registry.CloudItemRegistry;
import org.cloudburstmc.server.registry.VanillaCopperBlocks;
import org.cloudburstmc.server.testutil.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CopperGolemStatueTest {

    private static final Vector3i POSITION = Vector3i.from(32, 67, 32);
    private static final Vector3f HIT = Vector3f.from(0.5f, 0.5f, 0.5f);

    @Test
    void allCopperVariantsCreateTheSameBlockEntity() {
        PersistenceFixtures.ensureInitialized();
        CloudBlockEntityRegistry registry = CloudBlockEntityRegistry.get();
        List<BlockType> variants = VanillaCopperBlocks.family(BlockTypes.COPPER_GOLEM_STATUE);

        assertEquals(8, variants.size());
        for (BlockType type : variants) {
            assertSame(BlockEntityTypes.COPPER_GOLEM_STATUE, registry.forBlock(type).orElseThrow());
            assertTrue(registry.isValid(BlockEntityTypes.COPPER_GOLEM_STATUE, type.getDefaultState()));
            assertTrue(type.getDefaultState().is(BlockTags.COPPER_GOLEM_STATUES));
            assertTrue(type.getDefaultState().is(BlockTags.MINEABLE_WITH_PICKAXE));
            assertTrue(CloudItemRegistry.get().getTag(ItemTags.COPPER_GOLEM_STATUES)
                    .isTagged(ItemTypes.get(type.getId()).orElseThrow()));
            assertEquals(VanillaCopperBlocks.next(type) != null,
                    BlockTestRegistry.get().requireComponent(type, BlockComponents.CAN_RANDOM_TICK));
        }
    }

    @Test
    void savedPoseSurvivesReloadAndMatchesTheClientActorTag() {
        CopperGolemStatueBlockEntity statue = newStatue();
        statue.setPose(CopperGolemPose.RUNNING);
        statue.setCustomName("Copper");

        CopperGolemStatueBlockEntity restored = newStatue();
        restored.loadAdditionalData(statue.getServerTag());

        assertEquals(CopperGolemPose.RUNNING, restored.getPose());
        assertEquals("Copper", restored.getCustomName());
        assertTrue(restored.isSpawnable());
        assertFalse(restored.isMovable());

        NbtMap tag = restored.getChunkTag();
        assertEquals("CopperGolemStatue", tag.getString("id"));
        assertEquals(32, tag.getInt("x"));
        assertEquals(67, tag.getInt("y"));
        assertEquals(32, tag.getInt("z"));
        assertEquals(0, tag.getInt("BlockEntityVersion"));
        assertTrue(tag.containsKey("Pose", NbtType.INT));
        assertEquals(2, tag.getInt("Pose"));
        assertEquals("minecraft:copper_golem<>", tag.getCompound("Actor").getString("ActorIdentifier"));
        assertEquals(NbtMap.EMPTY, tag.getCompound("Actor").getCompound("SaveData"));
        assertEquals(tag, restored.createUpdatePacket().getData());
    }

    @Test
    void chunkInitializationCreatesMissingStatuesWithoutReplacingSavedOnes() {
        PersistenceFixtures.ensureInitialized();
        Level level = TestLevels.overworld();
        LevelChunkSection[] sections = new LevelChunkSection[level.getSectionsCount()];
        LevelChunkSection section = new LevelChunkSection(CloudBlockRegistry.get());
        sections[level.getSectionIndex(67)] = section;
        section.setBlockState(0, 3, 0, BlockLayer.PRIMARY, BlockTypes.COPPER_GOLEM_STATUE.getDefaultState());
        section.setBlockState(1, 3, 0, BlockLayer.PRIMARY, BlockTypes.WAXED_COPPER_GOLEM_STATUE.getDefaultState());

        LevelChunk chunk = new LevelChunk(2, 2, level, sections, new int[256], ChunkGenerationStatus.FINISHED,
                null, List.of(loaded -> {
                    CopperGolemStatueBlockEntity saved = (CopperGolemStatueBlockEntity) CloudBlockEntityRegistry.get()
                            .newEntity(BlockEntityTypes.COPPER_GOLEM_STATUE, loaded, POSITION);
                    saved.loadAdditionalData(NbtMap.builder().putInt("Pose", 3).build());
                    return false;
                }));
        chunk.initialize();

        assertEquals(2, chunk.getBlockEntities().size());
        assertEquals(CopperGolemPose.STAR, assertInstanceOf(CopperGolemStatueBlockEntity.class,
                chunk.getBlockEntity(0, 67, 0)).getPose());
        assertEquals(CopperGolemPose.STANDING, assertInstanceOf(CopperGolemStatueBlockEntity.class,
                chunk.getBlockEntity(1, 67, 0)).getPose());
    }

    @Test
    void placementInteractionPickAndWaxingPreserveThePose() {
        CloudLevel level = HeadlessServer.level();
        Vector3i position = Vector3i.from(2140, 90, 2140);
        Vector3i floor = Direction.DOWN.relative(position);
        level.getChunk(position);
        BlockState previous = level.getBlockState(position);
        BlockState previousFloor = level.getBlockState(floor);
        try {
            level.setBlockState(floor, BlockStates.STONE);
            level.setBlockState(position, BlockStates.AIR);
            Player player = InterfaceProxy.create(Player.class, Map.of("getLevel", level, "isCreative", true));
            ItemStack item = ItemStack.from(ItemTypes.WEATHERED_COPPER_GOLEM_STATUE).toBuilder()
                    .setData(ItemDataComponents.COPPER_GOLEM_POSE, CopperGolemPose.RUNNING)
                    .build();

            assertNotNull(level.tryPlaceBlock(level.getBlock(floor), level.getBlock(position),
                    Direction.UP, HIT, item, null, false));
            Block block = level.getBlock(position);
            CopperGolemStatueBlockEntity statue = assertInstanceOf(CopperGolemStatueBlockEntity.class,
                    level.getBlockEntity(position));
            assertEquals(CopperGolemPose.RUNNING, statue.getPose());

            for (ItemStack held : List.of(ItemStack.from(ItemTypes.STONE), ItemStack.from(ItemTypes.HONEYCOMB),
                    ItemStack.from(ItemTypes.IRON_AXE))) {
                assertEquals(UseResult.PASS, block.requireComponent(BlockComponents.USE)
                        .execute(block, player, Direction.UP, HIT, held));
                assertEquals(CopperGolemPose.RUNNING, statue.getPose());
            }

            for (CopperGolemPose pose : List.of(CopperGolemPose.STAR, CopperGolemPose.STANDING,
                    CopperGolemPose.SITTING, CopperGolemPose.RUNNING)) {
                block.requireComponent(BlockComponents.USE).execute(block, player, Direction.UP, HIT, ItemStack.EMPTY);
                assertEquals(pose, statue.getPose());
                assertEquals(pose.getId() + 1, block.requireComponent(BlockComponents.GET_ANALOG_OUTPUT_SIGNAL)
                        .execute(block, Direction.NORTH));
            }

            ItemStack picked = block.requireComponent(BlockComponents.GET_PICK_BLOCK).execute(block);
            ItemData packet = ItemStackPacketCodec.toNetwork(picked);
            assertEquals(2, packet.getTag().getInt("Pose"));
            assertEquals(picked, ItemStackPacketCodec.fromNetwork(packet));
            assertEquals(List.of(picked), block.requireComponent(BlockComponents.GET_LOOT)
                    .execute(block, BlockLootContext.empty(new Random(1))));

            level.setBlockState(position, BlockTypes.WAXED_WEATHERED_COPPER_GOLEM_STATUE.getDefaultState());
            assertSame(statue, level.getBlockEntity(position));
            assertEquals(CopperGolemPose.RUNNING, statue.getPose());
        } finally {
            level.setBlockState(position, previous);
            level.setBlockState(floor, previousFloor);
        }
    }

    @Test
    void emptyHandClickSendsOneBlockUpdateAndOnePoseWithoutAnExplicitSound() {
        CloudLevel level = HeadlessServer.level();
        Vector3i position = Vector3i.from(2180, 90, 2180);
        List<BedrockPacket> packets = new ArrayList<>();
        TestPlayer player = TestPlayer.join("StatuePose", level, position.toFloat().add(2, 0, 0), packets::add);
        BlockState previous = level.getBlockState(position);
        try {
            BlockState state = BlockTypes.COPPER_GOLEM_STATUE.getDefaultState();
            level.setBlockState(position, state);
            level.doTick(1);
            player.tickAfterLevels(1);
            packets.clear();

            player.receive(emptyHandClick(player.getPlayer(), position, state));
            player.tickBeforeLevels();
            level.doTick(2);
            player.tickAfterLevels(2);

            List<BedrockPacket> updates = packets.stream()
                    .filter(packet -> packet instanceof UpdateBlockPacket || packet instanceof BlockEntityDataPacket
                            || packet instanceof PlaySoundPacket)
                    .toList();

            assertEquals(2, updates.size(), updates.toString());

            UpdateBlockPacket block = assertInstanceOf(UpdateBlockPacket.class, updates.getFirst());
            assertEquals(position, block.getBlockPosition());
            assertEquals(0, block.getDataLayer());
            assertEquals(UpdateBlockPacket.FLAG_ALL_PRIORITY, block.getFlags());

            BlockEntityDataPacket pose = assertInstanceOf(BlockEntityDataPacket.class, updates.getLast());
            assertEquals(position, pose.getBlockPosition());
            assertEquals(1, pose.getData().getInt("Pose"));
        } finally {
            player.leave();
            level.setBlockState(position, previous);
        }
    }

    @Test
    void cancelledChangesLeaveTheStatueIntact() {
        CopperGolemStatueBlockEntity statue = newStatue();
        BlockTestWorld world = new BlockTestWorld(BlockTestRegistry.get());
        world.setState(POSITION, BlockTypes.COPPER_GOLEM_STATUE.getDefaultState());
        world.setBlockEntity(POSITION, statue);
        world.onEvent(EntityChangeBlockEvent.class, event -> event.cancellation().cancel());
        Block block = world.block(POSITION);
        Player player = InterfaceProxy.create(Player.class);
        UseBlockHandler use = block.requireComponent(BlockComponents.USE);

        assertEquals(UseResult.DENIED, use.execute(block, player, Direction.UP, HIT, ItemStack.EMPTY));
        assertEquals(UseResult.DENIED, use.execute(block, player, Direction.UP, HIT, ItemStack.from(ItemTypes.IRON_AXE)));

        assertEquals(2, world.getEvents(EntityChangeBlockEvent.class).size());
        assertEquals(CopperGolemPose.STANDING, statue.getPose());
        assertSame(BlockTypes.COPPER_GOLEM_STATUE, world.state(POSITION).getType());
    }

    @Test
    void axeReanimatesAnUnwaxedStatueAndTransfersItsName() {
        CloudLevel level = HeadlessServer.level();
        Vector3i position = Vector3i.from(2144, 90, 2144);
        level.getChunk(position);
        BlockState previous = level.getBlockState(position);
        BoundingBox area = new BoundingBox(position.sub(1, 1, 1), position.add(1, 2, 1));
        try {
            level.setBlockState(position, BlockTypes.COPPER_GOLEM_STATUE.getDefaultState());
            Block block = level.getBlock(position);
            level.getBlockEntity(position).setCustomName("Copper");
            Player player = InterfaceProxy.create(Player.class, Map.of("getLevel", level, "isCreative", true));

            block.requireComponent(BlockComponents.USE)
                    .execute(block, player, Direction.UP, HIT, ItemStack.from(ItemTypes.IRON_AXE));

            assertSame(BlockStates.AIR, level.getBlockState(position));
            assertNull(level.getBlockEntity(position));
            Entity golem = level.getNearbyEntities(area, entity -> entity instanceof CopperGolem).iterator().next();
            assertEquals(Component.text("Copper"), golem.customName());
        } finally {
            for (Entity golem : level.getNearbyEntities(area, entity -> entity instanceof CopperGolem)) {
                golem.close();
            }
            level.setBlockState(position, previous);
        }
    }

    private static CopperGolemStatueBlockEntity newStatue() {
        return (CopperGolemStatueBlockEntity) PersistenceFixtures.blockEntity(
                BlockEntityTypes.COPPER_GOLEM_STATUE, POSITION);
    }

    private static InventoryTransactionPacket emptyHandClick(Player player, Vector3i position, BlockState state) {
        InventoryTransactionPacket click = new InventoryTransactionPacket();
        click.setTransactionType(InventoryTransactionType.ITEM_USE);
        click.setActionType(0);
        click.setBlockPosition(position);
        click.setBlockFace(Direction.EAST.getIndex());
        click.setClickPosition(HIT);
        click.setPlayerPosition(player.getPosition());
        click.setItemInHand(ItemData.AIR);
        click.setBlockDefinition(BlockPalette.INSTANCE.network().getDefinition(state));
        click.setTriggerType(ItemUseTransaction.TriggerType.PLAYER_INPUT);
        click.setClientInteractPrediction(ItemUseTransaction.PredictedResult.SUCCESS);
        return click;
    }
}
