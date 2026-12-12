package org.cloudburstmc.server.inventory.view;

import com.google.common.collect.ImmutableSet;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.inventory.CursorAccess;
import org.cloudburstmc.api.inventory.Inventory;
import org.cloudburstmc.api.inventory.InventoryType;
import org.cloudburstmc.api.inventory.InventoryView;
import org.cloudburstmc.api.inventory.slot.SlotGroup;
import org.cloudburstmc.api.inventory.slot.SlotGroupType;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.protocol.adventure.BedrockLegacyTextSerializer;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerSlotType;
import org.cloudburstmc.protocol.bedrock.data.inventory.FullContainerName;
import org.cloudburstmc.protocol.bedrock.packet.ContainerOpenPacket;
import org.cloudburstmc.protocol.bedrock.packet.InventorySlotPacket;
import org.cloudburstmc.server.inventory.CloudInventory;
import org.cloudburstmc.server.inventory.InventoryStorage;
import org.cloudburstmc.server.inventory.mapping.ContainerMapping;
import org.cloudburstmc.server.inventory.mapping.UIContainerMapping;
import org.cloudburstmc.server.inventory.slot.CloudSlotGroup;
import org.cloudburstmc.server.item.ItemStackPacketCodec;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.*;

import static java.util.Objects.requireNonNull;

/**
 * Maps network slots to inventory sections and observes containers displayed by the view.
 * Subclasses define their mappings in {@link #setupMappings()} before {@link #setup()} completes.
 */
public abstract class CloudInventoryView implements InventoryView {

    protected final CloudPlayer player;
    private final Map<ContainerSlotType, ContainerMapping> mappings = new HashMap<>();
    private final Map<SlotGroupType<?>, SlotGroup> sections = new HashMap<>();
    private final Set<CloudInventory> observedInventories = new HashSet<>();
    private final InventoryType<?> type;

    @Nullable
    private String titleOverride;
    private Set<SlotGroupType<?>> cachedSlotGroupTypes;
    private Set<SlotGroup> cachedAllSlotGroups;

    public CloudInventoryView(InventoryType<?> type, CloudPlayer player) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(player, "player");
        if (!type.getViewClass().isInstance(this)) {
            throw new IllegalArgumentException("View type " + type.getIdentifier() + " is not compatible with " + this.getClass().getName());
        }
        this.player = player;
        this.type = type;
    }

    public final void setup() {
        if (this.cachedSlotGroupTypes != null) {
            return;
        }

        this.setupMappings();
        this.cachedSlotGroupTypes = ImmutableSet.copyOf(this.sections.keySet());
        this.cachedAllSlotGroups = ImmutableSet.copyOf(this.sections.values());
    }

    public boolean canOpen() {
        return true;
    }

    public boolean canKeepOpen() {
        return true;
    }

    public void open() {
    }

    protected final void openWindow(ContainerOpenPacket packet) {
        this.openWindow(packet, null);
    }

    protected final void openWindow(ContainerOpenPacket packet, @Nullable InventoryStorage storage) {
        this.player.getInventoryManager().openWindow(this, packet, storage);

        if (storage instanceof CloudInventory inventory) {
            this.observeInventory(inventory);
        }

        for (ContainerMapping mapping : this.mappings.values()) {
            if (mapping instanceof UIContainerMapping && mapping.getSlotGroup() instanceof CloudSlotGroup group) {
                this.observeInventory(group.getInventoryStorage());
            }
        }
    }

    protected final void observeInventory(CloudInventory inventory) {
        if (!inventory.getListeners().contains(this.player)) {
            this.observedInventories.add(inventory);
            inventory.addInventoryListener(this.player);
        }
    }

    public final void stopObservingInventories() {
        for (CloudInventory inventory : this.observedInventories) {
            inventory.removeInventoryListener(this.player);
        }

        this.observedInventories.clear();
    }

    protected void addMapping(ContainerMapping mapping) {
        this.mappings.put(mapping.getSlotType(), mapping);
        this.sections.putIfAbsent(mapping.getSlotGroup().getSlotGroupType(), mapping.getSlotGroup());
    }

    protected abstract void setupMappings();

    public final void close() {
        try {
            this.onClose();
        } finally {
            if (this instanceof CursorAccess cursor) {
                this.returnItems(cursor.getCursor());
            }
        }
    }

    protected void onClose() {
    }

    protected final void returnItems(Inventory inventory) {
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item.isEmpty()) {
                continue;
            }

            inventory.setItem(slot, ItemStack.EMPTY);
            for (ItemStack remainder : this.player.getInventoryStorage().addItem(item)) {
                this.player.getLevel().dropItem(this.player.getPosition(), remainder);
            }
        }
    }

    public ItemStack getSlot(ContainerSlotType type, int slot) {
        ContainerMapping mapping = this.mappings.get(type);
        requireNonNull(mapping, "View for slot type " + type + " not found");

        int realSlot = mapping.getInventorySlot(slot);
        return mapping.getSlotGroup().getItem(realSlot);
    }

    public void setSlot(ContainerSlotType type, int slot, ItemStack item) {
        ContainerMapping mapping = this.mappings.get(type);
        requireNonNull(mapping, "View for slot type " + type + " not found");

        int realSlot = mapping.getInventorySlot(slot);
        mapping.getSlotGroup().setItem(realSlot, item);
    }

    public void sendSlot(ContainerSlotType type, int slot) {
        ContainerMapping mapping = requireNonNull(this.mappings.get(type), "mapping");
        if (mapping instanceof UIContainerMapping) {
            InventorySlotPacket packet = new InventorySlotPacket();
            packet.setContainerId(ContainerId.UI);
            packet.setContainerNameData(uiSlotContainerName(type));
            packet.setSlot(slot);
            ItemStack item = this.getSlot(type, slot);
            packet.setItem(ItemStackPacketCodec.toNetwork(item, this.player.getItemStackNetworkIds().get(item)));
            this.player.sendPacket(packet);
        } else if (this.resolveSlotGroup(type) instanceof CloudSlotGroup group) {
            int inventorySlot = this.resolveInventorySlot(type, slot);
            this.player.onInventorySlotChange(group.getInventoryStorage(), group.getStorageSlot(inventorySlot));
        }
    }

    protected @Nullable FullContainerName uiSlotContainerName(ContainerSlotType type) {
        return new FullContainerName(type, null);
    }

    public boolean sendUIContainerSlot(InventoryStorage inventory, int storageSlot) {
        Map<Integer, ContainerMapping> slotMappings = new TreeMap<>();
        for (ContainerMapping mapping : this.mappings.values()) {
            if (!(mapping instanceof UIContainerMapping) || !(mapping.getSlotGroup() instanceof CloudSlotGroup group) || group.getInventoryStorage() != inventory) {
                continue;
            }

            int inventorySlot = storageSlot - group.getStorageSlot(0);
            if (mapping.containsInventorySlot(inventorySlot)) {
                int protocolSlot = mapping.getProtocolSlot(inventorySlot);
                slotMappings.merge(protocolSlot, mapping, (existing, candidate) -> existing.getSlotType() == ContainerSlotType.CREATED_OUTPUT ? candidate : existing);
            }
        }

        slotMappings.forEach((slot, mapping) -> this.sendSlot(mapping.getSlotType(), slot));
        return !slotMappings.isEmpty();
    }

    public boolean sendUIContainerContents(InventoryStorage inventory) {
        boolean sent = false;
        for (int slot = 0; slot < inventory.size(); slot++) {
            sent |= this.sendUIContainerSlot(inventory, slot);
        }
        return sent;
    }

    @Nullable
    public SlotGroup resolveSlotGroup(ContainerSlotType type) {
        ContainerMapping mapping = this.mappings.get(type);
        return mapping != null ? mapping.getSlotGroup() : null;
    }

    public int resolveInventorySlot(ContainerSlotType type, int screenSlot) {
        ContainerMapping mapping = this.mappings.get(type);
        return mapping != null ? mapping.getInventorySlot(screenSlot) : -1;
    }

    public int resolveProtocolSlot(ContainerSlotType type, int inventorySlot) {
        ContainerMapping mapping = this.mappings.get(type);
        return mapping != null && mapping.containsInventorySlot(inventorySlot) ? mapping.getProtocolSlot(inventorySlot) : -1;
    }

    @Override
    public org.cloudburstmc.api.player.Player getPlayer() {
        return player;
    }

    @Override
    public InventoryType<?> getType() {
        return this.type;
    }

    @Override
    public Set<SlotGroupType<?>> getSlotGroupTypes() {
        return cachedSlotGroupTypes;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends SlotGroup> Optional<T> getSlots(SlotGroupType<T> type) {
        return Optional.ofNullable((T) this.sections.get(type));
    }

    @Override
    public Set<SlotGroup> getAllSlotGroups() {
        return cachedAllSlotGroups;
    }

    @Override
    @Nullable
    public Component getTitle() {
        return titleOverride != null ? BedrockLegacyTextSerializer.getInstance().deserialize(titleOverride) : null;
    }

    @Nullable
    public String getTitleOverride() {
        return titleOverride;
    }

    public void setTitleOverride(@Nullable Component component) {
        this.titleOverride = component != null ? BedrockLegacyTextSerializer.getInstance().serialize(component) : null;
    }
}
