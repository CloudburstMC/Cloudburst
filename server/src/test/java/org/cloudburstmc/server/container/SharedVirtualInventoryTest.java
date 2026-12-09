package org.cloudburstmc.server.container;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.Server;
import org.cloudburstmc.api.event.Event;
import org.cloudburstmc.api.event.EventManager;
import org.cloudburstmc.api.event.inventory.ActionType;
import org.cloudburstmc.api.event.inventory.ClickType;
import org.cloudburstmc.api.event.inventory.InventoryClickEvent;
import org.cloudburstmc.api.inventory.VirtualInventoryScreen;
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
        VirtualInventoryScreen one = viewer(inventory, first, new AtomicBoolean(true));
        VirtualInventoryScreen two = viewer(inventory, second, new AtomicBoolean(true));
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
        VirtualInventoryScreen old = viewer(inventory, player, new AtomicBoolean(false));
        VirtualInventoryScreen replacement = viewer(inventory, player, new AtomicBoolean(true));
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
        CloudContainer.applySlotWrites(() -> {
            inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.STICK));
            inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.DIAMOND));
            assertTrue(this.events.isEmpty());
        });
        assertTrue(this.events.isEmpty());
        assertEquals(ItemStack.from(ItemTypes.DIAMOND), inventory.getStorage().getItem(0));

        assertThrows(IllegalStateException.class, () -> CloudContainer.applySlotWrites(() -> {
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
        VirtualInventoryScreen screen = viewer(inventory, player, new AtomicBoolean(true));
        InventoryClickEvent event = new InventoryClickEvent.Builder()
                .screen(screen).slot(0).slotGroup(inventory.getStorage())
                .sourceItem(ItemStack.EMPTY).cursorItem(ItemStack.EMPTY)
                .actionType(ActionType.TAKE).clickType(ClickType.TAKE_ALL).build();
        assertEquals(InventoryClickEvent.class, event.getClass());
        VirtualInventoryScreen view = assertInstanceOf(VirtualInventoryScreen.class, event.getScreen());
        assertSame(inventory, view.getInventory());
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
        VirtualInventoryScreen one = viewer(inventory, first, firstOpen);
        VirtualInventoryScreen two = viewer(inventory, second, secondOpen);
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
        ContainerListener first = listener(() -> changes[0]++);
        ContainerListener second = listener(() -> changes[1]++);
        inventory.getContainer().addContainerListener(first);
        inventory.getContainer().addContainerListener(second);
        inventory.getStorage().setItem(0, ItemStack.from(ItemTypes.DIAMOND));
        assertArrayEquals(new int[]{1, 1}, changes);
        inventory.getContainer().removeContainerListener(first);
        inventory.getStorage().setItem(0, ItemStack.EMPTY);
        assertArrayEquals(new int[]{1, 2}, changes);
    }

    private VirtualInventoryScreen viewer(CloudVirtualInventory inventory, Player player, AtomicBoolean open) {
        return InterfaceProxy.create(VirtualInventoryScreen.class, (method, _) -> switch (method.getName()) {
            case "getInventory" -> inventory;
            case "getPlayer" -> player;
            case "getStorage" -> inventory.getStorage();
            case "isOpen" -> open.get();
            default -> null;
        });
    }

    private static ContainerListener listener(Runnable changed) {
        return new ContainerListener() {
            public void onInventoryAdded(Container container) { }
            public void onInventoryRemoved(Container container) { }
            public void onInventoryContentsChange(Container container) { }
            public void onInventoryDataChange(Container container, int property, int value) { }
            public void onInventorySlotChange(Container container, int slot) { changed.run(); }
        };
    }

}
