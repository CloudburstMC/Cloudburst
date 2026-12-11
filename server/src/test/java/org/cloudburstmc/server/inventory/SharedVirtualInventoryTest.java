package org.cloudburstmc.server.inventory;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.event.EventManager;
import org.cloudburstmc.api.event.inventory.ActionType;
import org.cloudburstmc.api.event.inventory.ClickType;
import org.cloudburstmc.api.event.inventory.InventoryClickEvent;
import org.cloudburstmc.api.inventory.view.VirtualInventoryView;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.network.inventory.InventorySlotChanges;
import org.cloudburstmc.server.testutil.InterfaceProxy;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class SharedVirtualInventoryTest {

    private final List<Event> events = new ArrayList<>();
    private final EventManager eventManager = InterfaceProxy.create(EventManager.class, (method, args) -> {
        if (method.getName().equals("fire")) {
            this.events.add((Event) args[0]);
        }
        return null;
    });
    private final Server server = InterfaceProxy.create(Server.class, Map.of("getEventManager", this.eventManager));

    @Test
    void viewersShareStorageButHaveIndependentMembership() {
        CloudVirtualInventory inventory = new CloudVirtualInventory(this.server, 54, Component.text("Shared"));
        Player first = InterfaceProxy.create(Player.class);
        Player second = InterfaceProxy.create(Player.class);
        VirtualInventoryView one = viewer(inventory, first, new AtomicBoolean(true));
        VirtualInventoryView two = viewer(inventory, second, new AtomicBoolean(true));
        inventory.viewerOpened(one);
        inventory.viewerOpened(two);
        Set<Player> snapshot = inventory.getViewers();
        assertEquals(2, snapshot.size());
        assertSame(one.getStorage(), two.getStorage());

        inventory.viewerClosed(one);
        assertEquals(1, inventory.getViewers().size());
        assertTrue(inventory.getViewers().contains(second));
        assertEquals(2, snapshot.size());
        Iterator<Player> iterator = snapshot.iterator();
        iterator.next();
        assertThrows(UnsupportedOperationException.class, iterator::remove);
    }

    @Test
    void staleCloseDoesNotDetachReplacementOpening() {
        CloudVirtualInventory inventory = new CloudVirtualInventory(this.server, 9, Component.empty());
        Player player = InterfaceProxy.create(Player.class);
        VirtualInventoryView old = viewer(inventory, player, new AtomicBoolean(false));
        VirtualInventoryView replacement = viewer(inventory, player, new AtomicBoolean(true));
        inventory.viewerOpened(old);
        inventory.viewerOpened(replacement);
        inventory.viewerClosed(old);
        assertTrue(inventory.getViewers().contains(player));
        inventory.viewerClosed(replacement);
        assertTrue(inventory.getViewers().isEmpty());
    }

    @Test
    void pluginMutationsCommitAndRollbackWithoutFiringEvents() {
        CloudVirtualInventory inventory = new CloudVirtualInventory(this.server, 9, Component.empty());
        inventory.viewerOpened(viewer(inventory, InterfaceProxy.create(Player.class), new AtomicBoolean(true)));
        inventory.viewerOpened(viewer(inventory, InterfaceProxy.create(Player.class), new AtomicBoolean(true)));
        CloudInventory.applySlotWrites(() -> {
            inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.STICK));
            inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.DIAMOND));
            assertTrue(this.events.isEmpty());
        });
        assertTrue(this.events.isEmpty());
        assertEquals(ItemStack.from(ItemTypes.DIAMOND), inventory.getStorage().getItem(0));

        assertThrows(IllegalStateException.class, () -> CloudInventory.applySlotWrites(() -> {
            inventory.getStorage().setItem(0, ItemStack.EMPTY);
            throw new IllegalStateException("Rollback");
        }));
        assertTrue(this.events.isEmpty());
        assertEquals(ItemStack.from(ItemTypes.DIAMOND), inventory.getStorage().getItem(0));
    }

    @Test
    void anotherViewersChangeInvalidatesAStagedTransaction() {
        CloudVirtualInventory inventory = new CloudVirtualInventory(this.server, 9, Component.empty());
        inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.DIAMOND));
        InventorySlotChanges first = new InventorySlotChanges();
        first.read(inventory.getStorage(), 0);
        inventory.getStorage().setItem(0, ItemStack.EMPTY);
        assertTrue(first.isStale());
    }

    @Test
    void virtualClickRetainsTheSharedOwnerAndCancellationState() {
        CloudVirtualInventory inventory = new CloudVirtualInventory(this.server, 9, Component.empty());
        Player player = InterfaceProxy.create(Player.class);
        VirtualInventoryView view = viewer(inventory, player, new AtomicBoolean(true));
        InventoryClickEvent event = new InventoryClickEvent.Builder()
                .view(view).slot(0).slotGroup(inventory.getStorage())
                .sourceItem(ItemStack.EMPTY).cursorItem(ItemStack.EMPTY)
                .actionType(ActionType.TAKE).clickType(ClickType.TAKE_ALL).build();
        assertEquals(InventoryClickEvent.class, event.getClass());
        VirtualInventoryView eventView = assertInstanceOf(VirtualInventoryView.class, event.getView());
        assertSame(view, eventView);
        assertSame(inventory, eventView.getInventory());
        assertSame(player, event.getPlayer());
        event.cancellation().cancel();
        assertTrue(event.cancellation().isCancelled());
    }

    @Test
    void closingOneViewerDoesNotCloseAnotherOrClearStorage() {
        CloudVirtualInventory inventory = new CloudVirtualInventory(this.server, 9, Component.empty());
        inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.DIAMOND));
        AtomicBoolean firstOpen = new AtomicBoolean(true);
        AtomicBoolean secondOpen = new AtomicBoolean(true);
        Player first = InterfaceProxy.create(Player.class, (method, _) -> {
            if (method.getName().equals("closeInventory")) {
                firstOpen.set(false);
            }
            return null;
        });
        Player second = InterfaceProxy.create(Player.class, (method, _) -> {
            if (method.getName().equals("closeInventory")) {
                secondOpen.set(false);
            }
            return null;
        });
        VirtualInventoryView one = viewer(inventory, first, firstOpen);
        VirtualInventoryView two = viewer(inventory, second, secondOpen);
        inventory.viewerOpened(one);
        inventory.viewerOpened(two);
        assertTrue(inventory.close(first));
        assertFalse(firstOpen.get());
        assertTrue(secondOpen.get());
        assertFalse(inventory.close(first));
        assertEquals(1, inventory.close());
        assertFalse(secondOpen.get());
        assertEquals(ItemStack.from(ItemTypes.DIAMOND), inventory.getStorage().getItem(0));
        inventory.viewerClosed(one);
        inventory.viewerClosed(two);
        assertTrue(inventory.getViewers().isEmpty());
    }

    @Test
    void committedSlotsNotifyEverySubscribedViewer() {
        CloudVirtualInventory inventory = new CloudVirtualInventory(this.server, 9, Component.empty());
        int[] changes = new int[2];
        InventoryListener first = listener(() -> changes[0]++);
        InventoryListener second = listener(() -> changes[1]++);
        inventory.getInventoryStorage().addInventoryListener(first);
        inventory.getInventoryStorage().addInventoryListener(second);
        inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.DIAMOND));
        assertArrayEquals(new int[]{1, 1}, changes);
        inventory.getInventoryStorage().removeInventoryListener(first);
        inventory.getStorage().setItem(0, ItemStack.EMPTY);
        assertArrayEquals(new int[]{1, 2}, changes);
    }

    private VirtualInventoryView viewer(CloudVirtualInventory inventory, Player player, AtomicBoolean open) {
        return InterfaceProxy.create(VirtualInventoryView.class, (method, _) -> switch (method.getName()) {
            case "getInventory" -> inventory;
            case "getPlayer" -> player;
            case "getStorage" -> inventory.getStorage();
            case "isOpen" -> open.get();
            default -> null;
        });
    }

    private static InventoryListener listener(Runnable changed) {
        return new InventoryListener() {
            public void onInventoryAdded(InventoryStorage inventory) { }
            public void onInventoryRemoved(InventoryStorage inventory) { }
            public void onInventoryContentsChange(InventoryStorage inventory) { }
            public void onInventoryDataChange(InventoryStorage inventory, int property, int value) { }
            public void onInventorySlotChange(InventoryStorage inventory, int slot) { changed.run(); }
        };
    }

}
