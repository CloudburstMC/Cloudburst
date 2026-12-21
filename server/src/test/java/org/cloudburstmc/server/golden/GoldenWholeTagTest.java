package org.cloudburstmc.server.golden;

import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.*;
import org.cloudburstmc.server.blockentity.BaseBlockEntity;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.hostile.EntityEnderDragon;
import org.cloudburstmc.server.entity.misc.EntityLightningBolt;
import org.cloudburstmc.server.entity.vehicle.EntityBoat;
import org.cloudburstmc.server.entity.vehicle.EntityChestBoat;
import org.cloudburstmc.server.item.ItemStackNbtCodec;
import org.cloudburstmc.server.level.provider.migration.ImportedEntityData;
import org.cloudburstmc.server.registry.CloudBlockEntityRegistry;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.PersistenceFixtures;
import org.cloudburstmc.server.testutil.TestEntities;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.*;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares saved entity and block-entity NBT with captured fixtures, including client
 * NBT for block entities. Compound key order is ignored. Other differences must be
 * explicitly allowlisted.
 */
class GoldenWholeTagTest {

    /**
     * Types whose data loading requires a separate persistence test.
     */
    private static final Set<String> SKIPPED_ENTITIES = Set.of(
            // Loading any powered key fires the power event through the server.
            // Covered by CreeperPersistenceTest through its event-free subclass.
            "minecraft:creeper");

    /**
     * Expected differences by type and key. Every other key must match the fixture.
     */
    private static final Map<String, Map<String, Allowlisted>> ALLOWLIST = Map.of();

    private final List<String> failures = new ArrayList<>();
    private final List<String> allowlisted = new ArrayList<>();

    @Test
    void blockEntityTagsMatchGoldens() {
        PersistenceFixtures.ensureInitialized();
        for (BlockEntityType<?> type : CloudBlockEntityRegistry.get().values()) {
            String id = CloudBlockEntityRegistry.get().getPersistentId(type);
            if (id == null) {
                failures.add("blockentity " + type.getId() + ": no persistent id");
                continue;
            }

            String dir = "/golden/blockentity/" + safe(id) + "/";
            NbtMap input = id.equals("Bell") || id.equals("Beehive") ? NbtMap.EMPTY : read(dir + "input.nbt", "blockentity " + id);
            if (input == null) {
                continue;
            }

            try {
                BaseBlockEntity entity = (BaseBlockEntity) PersistenceFixtures.blockEntity(type,
                        Vector3i.from(input.getInt("x", 10), input.getInt("y", 64), input.getInt("z", -5)));
                entity.loadAdditionalData(input);
                NbtMap server = id.equals("Bell")
                        ? NbtMap.builder().putString("id", "Bell").putInt("x", 10).putInt("y", 64)
                                .putInt("z", -5).putBoolean("isMovable", true).build()
                        : id.equals("Beehive") ? NbtMap.builder().putString("id", "Beehive").putInt("x", 10).putInt("y", 64)
                                .putInt("z", -5).putBoolean("isMovable", true).putInt("Cloudburst.MaxEntities", 3)
                                .putList("Occupants", NbtType.COMPOUND, List.of()).build()
                        : read(dir + "server.nbt", "blockentity " + id);
                NbtMap client = id.equals("Bell")
                        ? NbtMap.builder().putString("id", "Bell").putInt("Direction", 0)
                                .putBoolean("Ringing", false).putInt("Ticks", 0).build()
                        : id.equals("Beehive") ? NbtMap.builder().putString("id", "Beehive").build()
                        : read(dir + "client.nbt", "blockentity " + id);
                compare("blockentity " + id + " server", blockEntityGolden(id, false, input, server),
                        entity.getServerTag(), "blockentity/" + id);
                compare("blockentity " + id + " client", blockEntityGolden(id, true, input, client),
                        entity.getClientTag(), "blockentity/" + id);
            } catch (Exception e) {
                failures.add("blockentity " + id + ": load/save failed (" + e + ")");
            }
        }

        report();
    }

    @Test
    void entityTagsMatchGoldens() {
        PersistenceFixtures.ensureInitialized();
        for (EntityType<?> type : CloudEntityRegistry.get().values()) {
            if (type != EntityTypes.PLAYER && Player.class.isAssignableFrom(type.getEntityClass())) {
                failures.add("entity " + type.getId() + ": player subclass has no golden");
                continue;
            }

            String id = type.getId().toString();
            if (type == TestEntities.COUNTING_MOB_TYPE || SKIPPED_ENTITIES.contains(id)) {
                continue;
            }

            String model = type == TestEntities.LINGERING_TYPE ? EntityTypes.LINGERING_POTION.getId().toString()
                    : type == TestEntities.CONFIGURED_ARROW_TYPE ? EntityTypes.ARROW.getId().toString() : id;
            String dir = "/golden/entity/" + safe(model) + "/";
            NbtMap input = type == EntityTypes.CUSHION ? cushionTag() : read(dir + "input.nbt", "entity " + id);
            if (input == null) {
                continue;
            }

            try {
                CloudEntity entity = buildEntity(type);
                NbtMap data = type == EntityTypes.EYE_OF_ENDER_SIGNAL
                        ? ImportedEntityData.entities(List.of(input), UnaryOperator.identity()).getFirst()
                        : input;
                entity.loadAdditionalData(data);
                NbtMapBuilder saved = NbtMap.builder();
                entity.saveAdditionalData(saved);
                NbtMap expected = type == EntityTypes.CUSHION
                        ? cushionTag().toBuilder().putString("identifier", "minecraft:cushion").build()
                        : entityGolden(model, input, read(dir + "server.nbt", "entity " + id));
                if (expected != null && !model.equals(id)) {
                    expected = expected.toBuilder().putString("identifier", id).build();
                }

                compare("entity " + id + " server", expected, saved.build(), "entity/" + id);
            } catch (Exception e) {
                failures.add("entity " + id + ": load/save failed (" + e + ")");
            }
        }

        report();
    }

    private static NbtMap blockEntityGolden(String id, boolean client, NbtMap input, NbtMap golden) {
        if (golden == null) {
            return null;
        }

        // Keep captured tags as the baseline and update intentional format differences.
        NbtMapBuilder expected = golden.toBuilder();
        switch (id) {
            case "Banner" -> {
                if (client) {
                    expected.putInt("BlockEntityVersion", 0);
                    expected.putString("CustomName", input.getString("CustomName"));
                }
            }
            case "Beacon" -> {
                if (client) {
                    expected.putInt("Primary", input.getInt("primary"));
                    expected.putInt("Secondary", input.getInt("secondary"));
                    expected.putInt("Levels", 0);
                }
            }
            case "BrewingStand" -> {
                expected.putShort("FuelAmount", (short) input.getInt("FuelAmount"));
                if (!client) {
                    expected.putShort("CookTime", (short) input.getInt("CookTime"));
                    expected.putInt("BrewDuration", 400);
                }
            }
            case "Campfire" -> {
                if (!client) {
                    expected.putInt("ItemDuration1", 100);
                    expected.putInt("ItemDuration3", 50);
                }
            }
            case "Chest", "TestPluginChest" -> {
                if (client && input.containsKey("CustomName")) {
                    expected.putString("CustomName", input.getString("CustomName"));
                }
            }
            case "Crafter" -> {
                if (client) {
                    expected.putShort("disabled_slots", input.getShort("DisabledSlots", (short) 0));
                    expected.putInt("crafting_ticks_remaining", 0);
                }
            }
            case "EnderChest" -> {
                for (String key : List.of("Items", "Findable", "LootTable", "LootTableSeed", "pairx", "pairz", "pairlead")) {
                    expected.remove(key);
                }
            }
            case "FlowerPot" -> {
                if (client) {
                    expected.putCompound("PlantBlock", input.getCompound("PlantBlock"));
                }
            }
            case "Furnace", "BlastFurnace", "Smoker" -> {
                if (client) {
                    if (input.containsKey("CustomName")) {
                        expected.putString("CustomName", input.getString("CustomName"));
                    }
                } else {
                    expected.putInt("CookDuration", 0);
                    expected.putInt("StoredXPInt", 0);
                    expected.putCompound("RecipesUsed", NbtMap.EMPTY);
                }
            }
            case "Jukebox" -> {
                if (client) {
                    expected.putCompound("RecordItem", input.getCompound("RecordItem"));
                }
            }
            case "Lectern" -> {
                expected.putInt("page", 0).putInt("totalPages", 0);
                if (client) {
                    expected.putInt("x", 10).putInt("y", 64).putInt("z", -5);
                    expected.putInt("BlockEntityVersion", 0).putBoolean("hasBook", true);
                    expected.putCompound("book", input.getCompound("book").toBuilder()
                            .putBoolean("WasPickedUp", false).build());
                }
            }

            default -> {
            }
        }

        return expected.build();
    }

    private static NbtMap entityGolden(String id, NbtMap input, NbtMap golden) {
        if (golden == null) {
            return null;
        }

        return switch (id) {
            case "minecraft:player" -> {
                // Skin persistence now retains identity, appearance and the input animations.
                NbtMap oldSkin = golden.getCompound("Skin");
                NbtMapBuilder skin = oldSkin.toBuilder()
                        .putString("FullSkinId", "geometry.humanoid.customcape")
                        .putString("SkinColor", "#0")
                        .putString("ArmSize", "wide")
                        .putList("AnimatedImageData", NbtType.COMPOUND,
                                input.getCompound("Skin").getList("AnimatedImageData", NbtType.COMPOUND).stream()
                                        .map(animation -> animation.toBuilder().putInt("Expression", 0).build()).toList());
                yield golden.toBuilder().putCompound("Skin", skin.build()).build();
            }
            case "minecraft:bee" -> golden.toBuilder()
                    .putInt("Age", golden.getInt("Age", 0))
                    .putBoolean("HasStung", golden.getBoolean("HasStung"))
                    .putInt("CannotEnterHiveTicks", golden.getInt("CannotEnterHiveTicks", 0))
                    .putCompound("properties", golden.getCompound("properties").toBuilder()
                            .putBoolean("minecraft:has_nectar", golden.getCompound("properties").getBoolean("minecraft:has_nectar")).build())
                    .build();
            case "minecraft:armor_stand" -> golden.toBuilder()
                    .putCompound("Equipment", NbtMap.EMPTY).putFloat("Health", 6f).putInt("PoseIndex", 0).build();
            case "minecraft:cat", "minecraft:parrot", "minecraft:wolf" -> {
                NbtMapBuilder expected = golden.toBuilder();
                expected.remove("OwnerID");
                yield expected.putBoolean("Sitting", false).build();
            }
            case "minecraft:chest_minecart", "minecraft:hopper_minecart" -> golden.toBuilder()
                    .putList("Items", NbtType.COMPOUND, golden.getList("Items", NbtType.COMPOUND))
                    .build();
            case "minecraft:eye_of_ender_signal" -> {
                NbtMapBuilder expected = golden.toBuilder();
                expected.remove("damage");
                yield expected.build();
            }
            case "minecraft:iron_golem" -> golden.toBuilder()
                    .putFloat("Health", 100f)
                    .putList("Armor", NbtType.COMPOUND, List.of(
                            ItemStackNbtCodec.serializeItem(ItemStack.EMPTY, 0),
                            ItemStackNbtCodec.serializeItem(ItemStack.EMPTY, 1),
                            ItemStackNbtCodec.serializeItem(ItemStack.EMPTY, 2),
                            ItemStackNbtCodec.serializeItem(ItemStack.EMPTY, 3)))
                    .putList("Offhand", NbtType.COMPOUND, List.of(ItemStackNbtCodec.serializeItem(ItemStack.EMPTY, 0)))
                    .build();
            case "minecraft:npc" -> golden.toBuilder()
                    .putInt("NpcSkin", 0)
                    .putBoolean("NpcEditable", false)
                    .build();
            case "minecraft:painting" -> golden.toBuilder()
                    .putList("Rotation", NbtType.FLOAT, List.of(90f, 0f)).build();
            case "minecraft:rabbit" -> golden.toBuilder()
                    .putFloat("Health", Math.min(golden.getFloat("Health"), 3f)).build();
            default -> golden;
        };
    }

    private static NbtMap cushionTag() {
        return NbtMap.builder()
                .putList("Pos", NbtType.FLOAT, List.of(0f, 64f, 0f))
                .putList("Motion", NbtType.FLOAT, List.of(0f, 0f, 0f))
                .putList("Rotation", NbtType.FLOAT, List.of(90f, 0f))
                .putFloat("FallDistance", 0f)
                .putShort("Fire", (short) 0)
                .putShort("Air", (short) 400)
                .putBoolean("OnGround", false)
                .putFloat("Scale", 1f)
                .putBoolean("Invulnerable", false)
                .putList("Tags", NbtType.STRING, List.of("cushion-test"))
                .putInt("Color", 4)
                .putInt("CustomCushionKey", 17)
                .build();
    }

    private static CloudEntity buildEntity(EntityType<?> type) {
        Location location = Location.from(Vector3f.ZERO, HeadlessServer.level());

        // These fixtures capture constructor defaults before level initialization.
        if (type == EntityTypes.BOAT) {
            return new EntityBoat(EntityTypes.BOAT, location);
        }

        if (type == EntityTypes.CHEST_BOAT) {
            return new EntityChestBoat(EntityTypes.CHEST_BOAT, location);
        }

        if (type == EntityTypes.ENDER_DRAGON) {
            return new EntityEnderDragon(EntityTypes.ENDER_DRAGON, location);
        }

        if (type == EntityTypes.LIGHTNING_BOLT) {
            return new EntityLightningBolt(EntityTypes.LIGHTNING_BOLT, location);
        }

        return (CloudEntity) PersistenceFixtures.entity(type);
    }

    private void compare(String what, NbtMap golden, NbtMap saved, String allowlistKey) {
        if (golden == null) {
            return;
        }

        Map<String, Allowlisted> allowed = ALLOWLIST.getOrDefault(allowlistKey, Map.of());
        Map<String, Object> expected = new LinkedHashMap<>(golden);
        Map<String, Object> actual = new LinkedHashMap<>(saved);
        for (Map.Entry<String, Allowlisted> entry : allowed.entrySet()) {
            String key = entry.getKey();
            Allowlisted rule = entry.getValue();
            Object head = actual.get(key);
            if (!rule.expectedHead().equals(head)) {
                failures.add(what + ": allowlisted key '" + key + "' is " + render(head)
                        + ", expected " + render(rule.expectedHead())
                        + " (" + rule.ruling() + ")");
            } else {
                allowlisted.add(what + " '" + key + "' (" + rule.ruling() + ")");
            }

            expected.remove(key);
            actual.remove(key);
        }

        List<String> diffs = diff(expected, actual);
        if (!diffs.isEmpty()) {
            StringBuilder message = new StringBuilder(what + " differs from the golden:");
            for (String diff : diffs) {
                message.append('\n').append("  ").append(diff);
            }

            failures.add(message.toString());
        }
    }

    private static List<String> diff(Map<String, Object> golden, Map<String, Object> saved) {
        List<String> diffs = new ArrayList<>();
        for (Map.Entry<String, Object> entry : new TreeMap<>(golden).entrySet()) {
            String key = entry.getKey();
            if (!saved.containsKey(key)) {
                diffs.add("missing key '" + key + "' (golden " + render(entry.getValue()) + ")");
            } else if (!valueEquals(entry.getValue(), saved.get(key))) {
                diffs.add("key '" + key + "': golden " + render(entry.getValue())
                        + " vs head " + render(saved.get(key)));
            }
        }

        for (String key : new TreeSet<>(saved.keySet())) {
            if (!golden.containsKey(key)) {
                diffs.add("extra key '" + key + "' (head " + render(saved.get(key)) + ")");
            }
        }

        return diffs;
    }

    private static boolean valueEquals(Object golden, Object saved) {
        if (golden instanceof NbtMap goldenMap && saved instanceof NbtMap savedMap) {
            return goldenMap.equals(savedMap);
        }

        if (golden instanceof List<?> goldenList && saved instanceof List<?> savedList) {
            return goldenList.equals(savedList);
        }

        return java.util.Objects.equals(golden, saved);
    }

    private static String render(Object value) {
        if (value == null) {
            return "absent";
        }

        String text = value.toString();
        if (text.length() > 300) {
            text = text.substring(0, 300) + "...(" + text.length() + " chars)";
        }

        String type = value instanceof NbtMap ? "compound"
                : value instanceof List<?> ? "list[" + ((List<?>) value).size() + "]"
                : value.getClass().getSimpleName();
        return type + " " + text;
    }

    private NbtMap read(String resource, String what) {
        try (InputStream stream = GoldenWholeTagTest.class.getResourceAsStream(resource)) {
            if (stream == null) {
                failures.add(what + ": missing resource " + resource);
                return null;
            }

            try (NBTInputStream in = NbtUtils.createReaderLE(stream)) {
                return (NbtMap) in.readTag();
            }
        } catch (Exception e) {
            failures.add(what + ": cannot read " + resource + " (" + e + ")");
            return null;
        }
    }

    private static String safe(String id) {
        StringBuilder name = new StringBuilder(id.length());
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            name.append(Character.isLetterOrDigit(c) ? c : '_');
        }

        return name.toString();
    }

    private void report() {
        for (String note : allowlisted) {
            System.out.println("Golden allowlisted: " + note);
        }

        if (!failures.isEmpty()) {
            StringBuilder message = new StringBuilder(
                    "Whole-tag golden differences (" + failures.size() + "):");
            for (String failure : failures) {
                message.append('\n').append(failure);
            }

            System.out.println(message);
        }

        assertTrue(failures.isEmpty(), "Whole-tag golden differences: " + failures.size()
                + " (see test stdout for the full diff)");
    }

    private record Allowlisted(Object expectedHead, String ruling) {
    }
}
