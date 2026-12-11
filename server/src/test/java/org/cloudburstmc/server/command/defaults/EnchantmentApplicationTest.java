package org.cloudburstmc.server.command.defaults;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.enchantment.Enchantment;
import org.cloudburstmc.api.enchantment.EnchantmentType;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.inventory.slot.PlayerInventorySlotGroup;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.server.registry.CloudEnchantmentRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class EnchantmentApplicationTest {

    @BeforeAll
    static void initializeRegistry() {
        BlockTestRegistry.ensureInitialized();
    }

    @Test
    void replacesSameTypeAndRetainsOtherEnchantmentsAndAllUnrelatedItemData() {
        Enchantment oldSharpness = new Enchantment(EnchantmentTypes.SHARPNESS, 1);
        Enchantment unbreaking = new Enchantment(EnchantmentTypes.UNBREAKING, 2);
        ItemStack original = ItemStack.builder(ItemTypes.DIAMOND_SWORD)
                .setData(ItemDataComponents.CUSTOM_NAME, "Keepsake")
                .setData(ItemDataComponents.CUSTOM_LORE, List.of("First", "Second"))
                .setData(ItemDataComponents.DAMAGE, 7)
                .setData(ItemDataComponents.REPAIR_COST, 5)
                .setData(ItemDataComponents.ENCHANTMENTS, Map.of(EnchantmentTypes.SHARPNESS, oldSharpness,
                        EnchantmentTypes.UNBREAKING, unbreaking))
                .build();
        RecordingTarget target = new RecordingTarget("First", original, new ArrayList<>());
        List<Component> messages = new ArrayList<>();

        plan(EnchantmentTypes.SHARPNESS, 3).applyTo(List.of(target), _ -> fail("Must broadcast"), messages::add);

        ItemStack updated = target.item;
        assertNotSame(original, updated);
        assertEquals(original.getType(), updated.getType());
        assertEquals(original.getCount(), updated.getCount());
        ItemStack expected = original.toBuilder().setData(ItemDataComponents.ENCHANTMENTS,
                Map.of(EnchantmentTypes.SHARPNESS, new Enchantment(EnchantmentTypes.SHARPNESS, 3),
                        EnchantmentTypes.UNBREAKING, unbreaking)).build();
        assertEquals(expected.getDataComponents(), updated.getDataComponents());
        assertEquals(Map.of(EnchantmentTypes.SHARPNESS, oldSharpness, EnchantmentTypes.UNBREAKING, unbreaking),
                original.get(ItemDataComponents.ENCHANTMENTS));
        assertEquals(List.of(Component.translatable("commands.enchant.success", Component.text("First"))), messages);
    }

    @Test
    void itemEvaluationProducesTypedImmutableOutcomesWithoutAnInventoryOrFeedbackSink() {
        EnchantmentApplication.Ready prepared =
                assertInstanceOf(EnchantmentApplication.Ready.class, plan(EnchantmentTypes.SHARPNESS, 2));
        ItemStack sword = ItemStack.from(ItemTypes.DIAMOND_SWORD);

        assertSame(EnchantmentApplication.EmptyItem.INSTANCE, prepared.evaluateItem(ItemStack.EMPTY));
        assertEquals(new EnchantmentApplication.Incompatible(EnchantmentTypes.SHARPNESS),
                prepared.evaluateItem(ItemStack.from(ItemTypes.APPLE)));
        EnchantmentApplication.Replacement replacement =
                assertInstanceOf(EnchantmentApplication.Replacement.class, prepared.evaluateItem(sword));
        assertEquals(new Enchantment(EnchantmentTypes.SHARPNESS, 2),
                replacement.item().get(ItemDataComponents.ENCHANTMENTS).get(EnchantmentTypes.SHARPNESS));
        assertNull(sword.get(ItemDataComponents.ENCHANTMENTS));
    }

    @Test
    void distinguishesEmptySelectedItemsFromRegistryIncompatibilityWithoutWritingEither() {
        List<String> order = new ArrayList<>();
        RecordingTarget empty = new RecordingTarget("Empty", ItemStack.EMPTY, order);
        RecordingTarget incompatible = new RecordingTarget("Apple", ItemStack.from(ItemTypes.APPLE), order);
        List<Component> messages = new ArrayList<>();
        assertFalse(CloudEnchantmentRegistry.get().canEnchant(new Enchantment(EnchantmentTypes.SHARPNESS, 1), incompatible.item));

        plan(EnchantmentTypes.SHARPNESS, 1).applyTo(List.of(empty, incompatible), messages::add,
                _ -> fail("Failures must be direct"));

        assertEquals(List.of(Component.translatable("commands.enchant.noItem", Component.text("Empty")),
                Component.translatable("commands.enchant.cantEnchant", Component.text("minecraft:sharpness"))), messages);
        assertEquals(List.of("Empty:read", "Empty:name", "Apple:read"), order);
        assertSame(ItemStack.EMPTY, empty.item);
        assertEquals(ItemStack.from(ItemTypes.APPLE), incompatible.item);
    }

    @Test
    void checksMaximumOnceBeforeReadingAnyTargetAndAllowsTheExactMaximum() {
        List<String> order = new ArrayList<>();
        RecordingTarget first = new RecordingTarget("First", ItemStack.from(ItemTypes.DIAMOND_SWORD), order);
        RecordingTarget second = new RecordingTarget("Second", ItemStack.from(ItemTypes.DIAMOND_SWORD), order);
        List<Component> messages = new ArrayList<>();

        plan(EnchantmentTypes.SHARPNESS, 6).applyTo(List.of(first, second), messages::add, _ -> fail("Must be direct"));
        assertTrue(order.isEmpty());
        assertEquals(List.of(Component.translatable("commands.enchant.invalidLevel", Component.text("minecraft:sharpness"),
                Component.text(6))), messages);

        plan(EnchantmentTypes.SHARPNESS, 5).applyTo(List.of(first), _ -> fail("Must broadcast"), _ -> {});
        assertEquals(5, first.item.get(ItemDataComponents.ENCHANTMENTS).get(EnchantmentTypes.SHARPNESS).level());
    }

    @Test
    void defaultsToLevelOneAndKeepsTheRegistryFailureForNonpositiveLevels() {
        RecordingTarget target = new RecordingTarget("First", ItemStack.from(ItemTypes.DIAMOND_SWORD), new ArrayList<>());
        new EnchantmentApplication.Request(EnchantmentTypes.SHARPNESS).prepare(CloudEnchantmentRegistry.get())
                .applyTo(List.of(target), _ -> fail("Must broadcast"), _ -> {});

        assertEquals(1, target.item.get(ItemDataComponents.ENCHANTMENTS).get(EnchantmentTypes.SHARPNESS).level());
        assertThrows(IllegalArgumentException.class, () -> plan(EnchantmentTypes.SHARPNESS, 0));
    }

    @Test
    void propagatesUnregisteredTypeLookupFailureButRejectsItsOutOfRangeLevelFirst() {
        EnchantmentType original = EnchantmentTypes.SHARPNESS;
        EnchantmentType unknown = new EnchantmentType(Identifier.parse("test:unknown"), original.maxLevel(), original.rarity(),
                original.treasure(), original.cursed(), original.target(), original.exclusiveGroup(),
                original.exclusiveWithGroups(),
                original.minCost(), original.maxCost(), original.anvilCost());

        assertThrows(IllegalArgumentException.class, () -> plan(unknown, 1));
        List<Component> messages = new ArrayList<>();
        plan(unknown, 6).applyTo(List.of(), messages::add, _ -> fail("Must be direct"));
        assertEquals(List.of(Component.translatable("commands.enchant.invalidLevel", Component.text("test:unknown"),
                Component.text(6))), messages);
    }

    @Test
    void targetOrderIncludesWriteBeforeFeedbackAndDeliveryBeforeTheNextRead() {
        List<String> order = new ArrayList<>();
        RecordingTarget first = new RecordingTarget("First", ItemStack.from(ItemTypes.DIAMOND_SWORD), order);
        RecordingTarget second = new RecordingTarget("Second", ItemStack.from(ItemTypes.DIAMOND_SWORD), order);

        plan(EnchantmentTypes.SHARPNESS, 1).applyTo(List.of(first, second), _ -> fail("Must broadcast"),
                _ -> order.add("broadcast"));

        assertEquals(List.of("First:read", "First:write", "First:name", "broadcast",
                "Second:read", "Second:write", "Second:name", "broadcast"), order);
    }

    @Test
    void productionPlayerAdapterReadsAndWritesTheSelectedInventoryItem() {
        ItemStack original = ItemStack.from(ItemTypes.DIAMOND_SWORD);
        AtomicReference<ItemStack> selected = new AtomicReference<>(original);
        List<String> order = new ArrayList<>();
        PlayerInventorySlotGroup inventory = InterfaceProxy.create(PlayerInventorySlotGroup.class, (_, method, values) -> switch (method.getName()) {
            case "getSelectedItem" -> {
                order.add("read");
                yield selected.get();
            }
            case "setSelectedItem" -> {
                order.add("write");
                selected.set((ItemStack) values[0]);
                yield null;
            }
            default -> throw new AssertionError("Unexpected inventory access: " + method);
        });
        Player player = InterfaceProxy.create(Player.class, Map.of("getInventory", inventory, "getName", "Adapter"));

        plan(EnchantmentTypes.SHARPNESS, 2).applyTo(List.of(new EnchantCommand.PlayerTarget(player)),
                _ -> fail("Must broadcast"), message -> {
                    order.add("broadcast");
                    assertEquals(Component.translatable("commands.enchant.success", Component.text("Adapter")), message);
                });

        assertEquals(List.of("read", "write", "broadcast"), order);
        assertEquals(2, selected.get().get(ItemDataComponents.ENCHANTMENTS).get(EnchantmentTypes.SHARPNESS).level());
        assertNull(original.get(ItemDataComponents.ENCHANTMENTS));
    }

    private static EnchantmentApplication.Plan plan(EnchantmentType type, int level) {
        return new EnchantmentApplication.Request(type, level).prepare(CloudEnchantmentRegistry.get());
    }

    private static final class RecordingTarget implements EnchantmentApplication.Target {

        private final String name;
        private final List<String> order;
        private ItemStack item;

        private RecordingTarget(String name, ItemStack item, List<String> order) {
            this.name = name;
            this.item = item;
            this.order = order;
        }

        @Override
        public String name() {
            this.order.add(this.name + ":name");
            return this.name;
        }

        @Override
        public ItemStack selectedItem() {
            this.order.add(this.name + ":read");
            return this.item;
        }

        @Override
        public void setSelectedItem(ItemStack item) {
            this.order.add(this.name + ":write");
            this.item = item;
        }
    }
}
