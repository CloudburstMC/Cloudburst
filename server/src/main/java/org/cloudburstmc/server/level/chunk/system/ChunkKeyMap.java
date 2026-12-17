package org.cloudburstmc.server.level.chunk.system;

import it.unimi.dsi.fastutil.HashCommon;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A concurrent map keyed by chunk keys. Chunk keys hash badly on their own, since every chunk on one diagonal shares
 * a hash, so keys are mixed before they reach the table. Mixing is a bijection, so distinct chunks never share an
 * entry.
 */
public class ChunkKeyMap<V> {

    private final ConcurrentHashMap<Long, V> entries = new ConcurrentHashMap<>();

    public V get(long chunkKey) {
        return this.entries.get(HashCommon.mix(chunkKey));
    }

    public boolean containsKey(long chunkKey) {
        return this.entries.containsKey(HashCommon.mix(chunkKey));
    }

    public V put(long chunkKey, V value) {
        return this.entries.put(HashCommon.mix(chunkKey), value);
    }

    public boolean remove(long chunkKey, V value) {
        return this.entries.remove(HashCommon.mix(chunkKey), value);
    }

    public Collection<V> values() {
        return this.entries.values();
    }
}
