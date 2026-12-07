package org.cloudburstmc.server.level;

import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.vehicle.ContainerMinecart;
import org.cloudburstmc.api.inventory.ItemContainer;
import org.cloudburstmc.api.inventory.view.PlayerInventoryView;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.data.BookPage;
import org.cloudburstmc.api.item.data.WrittenBook;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.player.PlayerAbilities;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.packet.ContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.LecternUpdatePacket;
import org.cloudburstmc.server.ServerJson;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.blockentity.ChestBlockEntity;
import org.cloudburstmc.server.blockentity.ItemFrameBlockEntity;
import org.cloudburstmc.server.container.screen.CloudLecternContainerScreen;
import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class RedstoneReplayTest {

    private static final Path REDSTONE = Path.of("src", "test", "resources", "redstone");
    private static final int SPACING = 64;
    private static final int COLUMNS = 8;
    private static final int GAME_TIME_PERIOD = 20;
    private static final int FIRST_X = 1024;
    private static final int BASE_Y = 64;
    private static final int REPORTED_DIFFERENCES = 16;
    private static final long LIGHT_TIMEOUT_NANOS = 10_000_000_000L;
    private static final int ENTITY_PADDING = 16;
    private static final double ENTITY_TOLERANCE = 2.0E-3;
    private static final Bedrock AIR = new Bedrock("minecraft:air", Map.of());

    @TestFactory
    Stream<DynamicTest> scenariosMatchTheirGoldenTraces() throws IOException {
        Path goldenDir = REDSTONE.resolve("golden");
        assertTrue(Files.isDirectory(goldenDir), "No golden traces in " + goldenDir.toAbsolutePath());

        List<Path> goldens;
        try (Stream<Path> files = Files.list(goldenDir)) {
            goldens = files.filter(file -> file.getFileName().toString().endsWith(".json")).sorted().toList();
        }

        List<DynamicTest> tests = new ArrayList<>();
        for (int index = 0; index < goldens.size(); index++) {
            Path golden = goldens.get(index);
            String name = golden.getFileName().toString().replace(".json", "");
            Vector3i base = Vector3i.from(FIRST_X + index % COLUMNS * SPACING, BASE_Y, FIRST_X + index / COLUMNS * SPACING);
            tests.add(DynamicTest.dynamicTest(name, () -> replay(name, golden, base)));
        }

        return tests.stream();
    }

    private static void replay(String name, Path goldenFile, Vector3i base) throws IOException {
        JsonNode golden = read(goldenFile);
        Vector3i size = vector(golden.get("size"));
        Vector3i origin = base.add(vector(golden.get("offset")));
        CloudLevel level = HeadlessServer.level();
        loadChunks(level, origin, size, name);
        awaitLight(level);
        long gameTime = golden.get("game_time").longValue();
        while (Math.floorMod(level.getGameTime() - gameTime, GAME_TIME_PERIOD) != 0) {
            level.doTick(0);
            awaitLight(level);
        }

        for (Map.Entry<String, JsonNode> entry : golden.get("environment").properties()) {
            level.setBlockState(origin.add(position(entry.getKey())), toState(Bedrock.of(entry.getValue())),
                    BlockUpdateFlags.SKIP_ALL_SIDE_EFFECTS);
        }

        Map<Vector3i, Bedrock> expected = new HashMap<>();
        List<JsonNode> actions = new ArrayList<>();
        golden.get("actions").forEach(actions::add);
        List<JsonNode> trace = new ArrayList<>();
        golden.get("trace").forEach(trace::add);
        Set<EntityType<?>> tracked = new HashSet<>();
        Map<Integer, JsonNode> entities = new HashMap<>();
        if (golden.has("track")) {
            golden.get("track").forEach(id -> tracked.add(entityType(id.stringValue())));
            golden.get("entities").forEach(entry -> entities.put(entry.get("tick").intValue(), entry.get("entities")));
        }

        int ticks = golden.get("ticks").intValue();
        int nextAction = 0;
        int nextTrace = 0;
        AtomicReference<TestPlayer> player = new AtomicReference<>();
        try {
            for (int tick = 0; tick <= ticks; tick++) {
                if (tick > 0) {
                    if (player.get() != null) {
                        player.get().tickBeforeLevels();
                    }

                    level.doTick(tick);
                    awaitLight(level);
                    if (player.get() != null) {
                        player.get().tickAfterLevels(tick);
                        awaitLight(level);
                    }
                }

                nextTrace = expect(expected, trace, nextTrace, tick, "tick");
                compare(name, level, origin, size, expected, tick, "tick");

                while (nextAction < actions.size() && actions.get(nextAction).get("tick").intValue() == tick) {
                    apply(level, origin, size, actions.get(nextAction++), player);
                }

                nextTrace = expect(expected, trace, nextTrace, tick, "actions");
                compare(name, level, origin, size, expected, tick, "actions");
                if (!tracked.isEmpty()) {
                    compareEntities(name, level, origin, size, tracked, entities.get(tick), tick);
                }
            }
        } finally {
            if (player.get() != null) {
                player.get().leave();
            }
        }
    }

    private static void apply(CloudLevel level, Vector3i origin, Vector3i size, JsonNode action,
                              AtomicReference<TestPlayer> player) {
        switch (action.get("type").stringValue()) {
            case "player_add" -> player.set(TestPlayer.join("Replay", level, origin.toFloat().add(vectorf(action.get("at")))));
            case "player_move" -> requirePlayer(player).moveTo(origin.toFloat().add(vectorf(action.get("at"))));
            case "player_use" -> {
                CloudPlayer user = requirePlayer(player).getPlayer();
                ItemStack item = ItemStack.EMPTY;
                if (action.has("item")) {
                    item = ItemStack.from(itemType(action.get("item").stringValue()));
                    if (action.has("pages")) {
                        List<BookPage> pages = new ArrayList<>();
                        for (int page = 0; page < 2 * action.get("pages").intValue() - 1; page++) {
                            pages.add(new BookPage("", ""));
                        }
                        item = item.toBuilder()
                                .setData(ItemDataComponents.BOOK_DATA, WrittenBook.of(0, "", "", "", 0, false, pages))
                                .build();
                    }
                }

                user.getInventory().setSelectedItem(item);
                Block block = level.getBlock(origin.add(vector(action.get("pos"))));
                Direction face = action.has("face") ? direction(action.get("face").stringValue()) : Direction.UP;
                Vector3f hit = action.has("hit") ? vectorf(action.get("hit")) : Vector3f.from(0.5f, 0.5f, 0.5f);
                level.interactWithBlock(block, face, hit, item, user);
            }
            case "player_close" -> {
                TestPlayer test = requirePlayer(player);
                if (test.getPlayer().getInventoryManager().getScreen() instanceof CloudLecternContainerScreen screen) {
                    test.receive(lecternUpdate(screen, screen.lecternEntity().getPage()));
                } else {
                    ContainerClosePacket close = new ContainerClosePacket();
                    close.setId((byte) test.getPlayer().getInventoryManager().getOpenWindowId());
                    close.setServerInitiated(false);
                    test.receive(close);
                }
                test.getPlayer().processNetworkInput();
            }
            case "player_page" -> {
                TestPlayer test = requirePlayer(player);
                if (!(test.getPlayer().getInventoryManager().getScreen() instanceof CloudLecternContainerScreen screen)) {
                    throw new IllegalStateException("The player is not reading a lectern");
                }
                test.receive(lecternUpdate(screen, action.get("page").intValue()));
                test.getPlayer().processNetworkInput();
            }
            case "set" -> level.setBlockState(origin.add(vector(action.get("pos"))),
                    toState(Bedrock.of(action.get("state"))), BlockUpdateFlags.DEFAULT);
            case "fill" -> {
                BlockState state = toState(Bedrock.of(action.get("state")));
                Vector3i from = vector(action.get("from"));
                Vector3i to = vector(action.get("to"));
                for (int y = Math.min(from.getY(), to.getY()); y <= Math.max(from.getY(), to.getY()); y++) {
                    for (int z = Math.min(from.getZ(), to.getZ()); z <= Math.max(from.getZ(), to.getZ()); z++) {
                        for (int x = Math.min(from.getX(), to.getX()); x <= Math.max(from.getX(), to.getX()); x++) {
                            level.setBlockState(origin.add(x, y, z), state, BlockUpdateFlags.DEFAULT);
                        }
                    }
                }
            }
            case "use" -> {
                Block block = level.getBlock(origin.add(vector(action.get("pos"))));
                ItemStack item = action.has("item") ? ItemStack.from(itemType(action.get("item").stringValue())) : ItemStack.EMPTY;
                block.requireComponent(BlockComponents.USE).execute(block, creativePlayer(item), Direction.NORTH, Vector3f.from(0.5f, 0.5f, 0.5f), item);
            }
            case "chest_pair" -> {
                ChestBlockEntity chest = (ChestBlockEntity) Objects.requireNonNull(level.getBlockEntity(origin.add(vector(action.get("pos")))));
                ChestBlockEntity partner = (ChestBlockEntity) Objects.requireNonNull(level.getBlockEntity(origin.add(vector(action.get("with")))));
                assertTrue(partner.pairWithPlacedChest(chest), "chests at " + action.get("pos") + " did not pair");
            }
            case "destroy" -> level.destroyBlock(origin.add(vector(action.get("pos"))), false);
            case "time" -> Objects.requireNonNull(level.getDefaultClock(), "The level has no day clock")
                    .setTotalTicks(action.get("time").longValue());
            case "summon" -> summon(level, origin, action);
            case "item_frame" -> itemFrame(level, origin, action);
            case "kill" -> {
                EntityType<?> type = entityType(action.get("entity").stringValue());
                for (Entity entity : level.getEntities()) {
                    if (entity.getType() == type && inside(entity.getPosition(), origin, size)) {
                        entity.close();
                    }
                }
            }
            case "item_slot" -> {
                Vector3i position = origin.add(vector(action.get("pos")));
                if (!(level.getBlockEntity(position) instanceof ItemContainer container)) {
                    throw new IllegalStateException("No container at " + position);
                }
                int count = action.get("count").intValue();
                container.setItem(action.get("slot").intValue(),
                        count == 0 ? ItemStack.EMPTY : ItemStack.from(itemType(action.get("item").stringValue()), count));
            }
            default -> fail("Unknown action " + action.get("type").stringValue());
        }
    }

    private static void summon(CloudLevel level, Vector3i origin, JsonNode action) {
        Vector3f position = origin.toFloat().add(vectorf(action.get("at")));
        Vector3f motion = action.has("motion") ? vectorf(action.get("motion")) : Vector3f.ZERO;
        EntityType<?> type = entityType(action.get("entity").stringValue());
        if (type == EntityTypes.ITEM) {
            level.dropItem(position, ItemStack.from(itemType(action.get("item").stringValue())), motion, false, 0);
            return;
        }

        Entity entity = CloudEntityRegistry.get().newEntity(type, Location.from(position, level));
        entity.setMotion(motion);
        if (action.has("item")) {
            if (!(entity instanceof ContainerMinecart minecart)) {
                throw new IllegalStateException(type + " holds no items");
            }
            int count = action.has("count") ? action.get("count").intValue() : 1;
            minecart.getInventory().setItem(0, ItemStack.from(itemType(action.get("item").stringValue()), count));
        }
        entity.spawn();
    }

    private static void itemFrame(CloudLevel level, Vector3i origin, JsonNode action) {
        Vector3i position = origin.add(vector(action.get("pos")));
        Direction facing = direction(action.get("facing").stringValue());
        BlockState state = level.getBlockState(position);
        if (state.getType() != BlockTypes.FRAME || state.ensureTrait(BlockTraits.FACING_DIRECTION) != facing) {
            level.setBlockState(position, BlockTypes.FRAME.getDefaultState().withTrait(BlockTraits.FACING_DIRECTION, facing),
                    BlockUpdateFlags.DEFAULT);
        }

        if (!(level.getBlockEntity(position) instanceof ItemFrameBlockEntity frame)) {
            throw new IllegalStateException("No item frame at " + position);
        }
        frame.setItem(action.has("item") ? ItemStack.from(itemType(action.get("item").stringValue())) : ItemStack.EMPTY);
        frame.setItemRotation(action.has("rotation") ? action.get("rotation").intValue() : 0);
    }

    private static Direction direction(String name) {
        return Direction.valueOf(name.toUpperCase(Locale.ROOT));
    }

    private static boolean inside(Vector3f position, Vector3i origin, Vector3i size) {
        Vector3f relative = position.sub(origin.toFloat());
        return relative.getX() >= 0 && relative.getY() >= 0 && relative.getZ() >= 0
                && relative.getX() < size.getX() && relative.getY() < size.getY() && relative.getZ() < size.getZ();
    }

    private static TestPlayer requirePlayer(AtomicReference<TestPlayer> player) {
        return Objects.requireNonNull(player.get(), "No player was added");
    }

    private static LecternUpdatePacket lecternUpdate(CloudLecternContainerScreen screen, int page) {
        LecternUpdatePacket packet = new LecternUpdatePacket();
        packet.setPage(page);
        packet.setTotalPages(screen.lecternEntity().lastPage() + 1);
        packet.setBlockPosition(screen.getBlock().getPosition());
        return packet;
    }

    private static ItemType itemType(String id) {
        return ItemTypes.get(Identifier.parse(id)).orElseThrow(() -> new IllegalStateException("Unknown item " + id));
    }

    private static EntityType<?> entityType(String id) {
        return CloudEntityRegistry.get().get(Identifier.parse(id)).orElseThrow(() -> new IllegalStateException("Unknown entity " + id));
    }

    private static int expect(Map<Vector3i, Bedrock> expected, List<JsonNode> trace, int next, int tick, String phase) {
        if (next < trace.size()) {
            JsonNode entry = trace.get(next);
            if (entry.get("tick").intValue() == tick && entry.get("phase").stringValue().equals(phase)) {
                for (Map.Entry<String, JsonNode> change : entry.get("changes").properties()) {
                    expected.put(position(change.getKey()), Bedrock.of(change.getValue()));
                }
                return next + 1;
            }
        }

        return next;
    }

    private static void compare(String name, CloudLevel level, Vector3i origin, Vector3i size,
                                Map<Vector3i, Bedrock> expected, int tick, String phase) {
        Map<String, String> differences = new TreeMap<>();
        for (int y = 0; y < size.getY(); y++) {
            for (int z = 0; z < size.getZ(); z++) {
                for (int x = 0; x < size.getX(); x++) {
                    Vector3i relative = Vector3i.from(x, y, z);
                    Bedrock wanted = expected.getOrDefault(relative, AIR);
                    BlockState state = level.getBlockState(origin.add(relative));
                    Bedrock actual = state.getType() == BlockTypes.FRAME || state.getType() == BlockTypes.GLOW_FRAME
                            ? AIR : Bedrock.of(state);
                    if (!wanted.equals(actual)) {
                        differences.put(x + "," + y + "," + z, "expected " + wanted + " but was " + actual);
                    }
                }
            }
        }

        if (!differences.isEmpty()) {
            StringBuilder message = new StringBuilder(name).append(" differs at tick ").append(tick)
                    .append(" after ").append(phase).append(" in ").append(differences.size()).append(" blocks");
            fail(message.toString());
        }
    }

    private static void compareEntities(String name, CloudLevel level, Vector3i origin, Vector3i size,
                                        Set<EntityType<?>> tracked, JsonNode wanted, int tick) {
        List<Entity> actual = new ArrayList<>();
        for (Entity entity : level.getEntities()) {
            if (tracked.contains(entity.getType()) && nearby(entity.getPosition(), origin, size)) {
                actual.add(entity);
            }
        }
        actual.sort(Comparator.comparingLong(Entity::getUniqueId));

        StringBuilder message = new StringBuilder();
        if (actual.size() != wanted.size()) {
            message.append("\n  expected ").append(wanted.size()).append(" entities but found ").append(actual.size());
        }

        for (int index = 0; index < Math.min(actual.size(), wanted.size()); index++) {
            JsonNode expected = wanted.get(index);
            Entity entity = actual.get(index);
            Vector3f position = entity.getPosition().sub(origin.toFloat());
            Vector3f motion = entity.getMotion();
            if (entity.getType() != entityType(expected.get("type").stringValue())
                    || far(position, expected.get("pos")) || far(motion, expected.get("motion"))) {
                message.append("\n  entity ").append(index).append(": expected ").append(expected.get("type").stringValue())
                        .append(" at ").append(expected.get("pos")).append(" moving ").append(expected.get("motion"))
                        .append(" but was ").append(entity.getType().getId()).append(" at ").append(position)
                        .append(" moving ").append(motion);
            }
        }

        if (!message.isEmpty()) {
            fail(name + " entities differ at tick " + tick + message);
        }
    }

    private static boolean nearby(Vector3f position, Vector3i origin, Vector3i size) {
        Vector3f relative = position.sub(origin.toFloat());
        return relative.getX() >= -ENTITY_PADDING && relative.getX() < size.getX() + ENTITY_PADDING
                && relative.getY() >= -ENTITY_PADDING && relative.getY() < size.getY() + ENTITY_PADDING
                && relative.getZ() >= -ENTITY_PADDING && relative.getZ() < size.getZ() + ENTITY_PADDING;
    }

    private static boolean far(Vector3f actual, JsonNode expected) {
        return Math.abs(actual.getX() - expected.get(0).doubleValue()) > ENTITY_TOLERANCE
                || Math.abs(actual.getY() - expected.get(1).doubleValue()) > ENTITY_TOLERANCE
                || Math.abs(actual.getZ() - expected.get(2).doubleValue()) > ENTITY_TOLERANCE;
    }

    private static BlockState toState(Bedrock wanted) {
        for (BlockState state : BlockPalette.INSTANCE.getStates(Identifier.parse(wanted.name())).values()) {
            if (Bedrock.of(state).equals(wanted)) {
                return state;
            }
        }

        throw new IllegalStateException("No block state matches " + wanted);
    }

    private static void loadChunks(CloudLevel level, Vector3i origin, Vector3i size, String ticket) {
        int margin = 16;
        for (int chunkX = (origin.getX() - margin) >> 4; chunkX <= (origin.getX() + size.getX() + margin) >> 4; chunkX++) {
            for (int chunkZ = (origin.getZ() - margin) >> 4; chunkZ <= (origin.getZ() + size.getZ() + margin) >> 4; chunkZ++) {
                level.addPlayerViewChunkTicket(CloudChunk.key(chunkX, chunkZ), ticket);
                level.getChunk(chunkX, chunkZ);
            }
        }
    }

    private static void awaitLight(CloudLevel level) {
        long deadline = System.nanoTime() + LIGHT_TIMEOUT_NANOS;
        while (!level.isLightIdle()) {
            if (System.nanoTime() > deadline) {
                fail("Lighting did not finish in time");
            }
            Thread.onSpinWait();
        }
    }

    private static Player creativePlayer(ItemStack item) {
        PlayerAbilities abilities = InterfaceProxy.create(PlayerAbilities.class, Map.of("get", true));
        PlayerInventoryView inventory = InterfaceProxy.create(PlayerInventoryView.class, Map.of("getSelectedItem", item));
        return InterfaceProxy.create(Player.class, Map.of(
                "getAbilities", abilities,
                "getInventory", inventory,
                "isCreative", true,
                "getHorizontalDirection", Direction.SOUTH));
    }

    private static JsonNode read(Path file) throws IOException {
        return ServerJson.MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8));
    }

    private static Vector3i vector(JsonNode array) {
        return Vector3i.from(array.get(0).intValue(), array.get(1).intValue(), array.get(2).intValue());
    }

    private static Vector3f vectorf(JsonNode array) {
        return Vector3f.from(array.get(0).doubleValue(), array.get(1).doubleValue(), array.get(2).doubleValue());
    }

    private static Vector3i position(String key) {
        String[] parts = key.split(",");
        return Vector3i.from(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    private record Bedrock(String name, Map<String, Object> states) {

        static Bedrock of(JsonNode node) {
            Map<String, Object> states = new TreeMap<>();
            for (Map.Entry<String, JsonNode> entry : node.get("states").properties()) {
                JsonNode value = entry.getValue();
                if (value.isBoolean()) {
                    states.put(entry.getKey(), value.booleanValue() ? 1 : 0);
                } else if (value.isNumber()) {
                    states.put(entry.getKey(), value.intValue());
                } else {
                    states.put(entry.getKey(), value.stringValue());
                }
            }
            return new Bedrock(node.get("name").stringValue(), states);
        }

        static Bedrock of(BlockState state) {
            BlockPalette palette = BlockPalette.INSTANCE;
            NbtMap tag = palette.getSerialized(palette.getCanonicalState(state));
            Map<String, Object> states = new TreeMap<>();
            tag.getCompound("states", NbtMap.EMPTY).forEach((key, value) -> states.put(key, switch (value) {
                case Byte b -> (int) b;
                case Short s -> (int) s;
                case Integer i -> i;
                default -> value.toString();
            }));
            return new Bedrock(tag.getString("name"), states);
        }

        @Override
        public String toString() {
            return this.states.isEmpty() ? this.name : this.name + this.states;
        }
    }
}
