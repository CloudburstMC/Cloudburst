package org.cloudburstmc.server.crafting;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.map.MapView;
import org.cloudburstmc.server.map.CloudMapManager;
import org.cloudburstmc.server.map.CloudMapView;

import java.util.Map;
import java.util.Objects;

/**
 * The output of one craft and the leftover items keyed by row-major input slot.
 */
public record CraftingAssembly(ItemStack result, Map<Integer, ItemStack> remainders, @Nullable MapView mapToExtend) {

    public CraftingAssembly {
        Objects.requireNonNull(result, "result");
        remainders = Map.copyOf(remainders);
    }

    public CraftingAssembly(ItemStack result) {
        this(result, Map.of());
    }

    public CraftingAssembly(ItemStack result, Map<Integer, ItemStack> remainders) {
        this(result, remainders, null);
    }

    public PreparedMap prepareMapExtension(CloudMapManager maps, ItemStack item) {
        CloudMapView map = maps.prepareExtension(Objects.requireNonNull(this.mapToExtend, "mapToExtend"));
        ItemStack extended = item.toBuilder()
                .setData(ItemDataComponents.MAP_ID, map.getId())
                .setData(ItemDataComponents.MAP_TRACKING_POSITION, map.isTrackingPosition())
                .build();
        return new PreparedMap(extended, () -> maps.publishExtension(map));
    }

    public record PreparedMap(ItemStack result, Runnable publish) {
    }
}
