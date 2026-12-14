package org.cloudburstmc.server.nbt;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.nbt.NbtList;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtUtils;

/**
 * Copies nested containers as well as mutable array tags.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class NbtCopies {

    public static NbtMap compound(NbtMap value) {
        NbtMapBuilder copy = NbtMap.builder();
        value.forEach((key, element) -> copy.put(key, value(element)));
        return copy.build();
    }

    public static Object value(Object value) {
        return switch (value) {
            case NbtMap compound -> compound(compound);
            case NbtList<?> list -> list(list);
            default -> NbtUtils.copy(value);
        };
    }

    private static <T> NbtList<T> list(NbtList<T> list) {
        return new NbtList<>(list.getType(), list.stream()
                .map(element -> list.getType().getTagClass().cast(value(element)))
                .toList());
    }
}
