package org.cloudburstmc.server.level;

import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Retains a bounded set of changed positions per chunk until its next synchronization.
 */
public class BlockChangeJournal {

    private static final int INDIVIDUAL_UPDATE_LIMIT = 512;

    private final Map<Long, Pending> pending = new LinkedHashMap<>();

    public synchronized void record(long chunkKey, int blockKey) {
        pending.computeIfAbsent(chunkKey, ignored -> new Pending()).add(blockKey);
    }

    /**
     * Drops a recorded position, for a change that viewers make themselves.
     *
     * @param chunkKey the chunk of the position
     * @param blockKey the position within the chunk
     */
    public synchronized void forget(long chunkKey, int blockKey) {
        Pending changes = pending.get(chunkKey);
        if (changes != null) {
            changes.positions.remove(blockKey);
        }
    }

    public synchronized List<ChunkChanges> drain() {
        List<ChunkChanges> result = new ArrayList<>(pending.size());
        for (Map.Entry<Long, Pending> entry : pending.entrySet()) {
            Pending changes = entry.getValue();
            result.add(new ChunkChanges(entry.getKey(), changes.wholeChunk, changes.positions.toIntArray()));
        }

        pending.clear();
        return List.copyOf(result);
    }

    public record ChunkChanges(long chunkKey, boolean wholeChunk, int[] blockKeys) {

        public ChunkChanges {
            blockKeys = blockKeys.clone();
        }

        @Override
        public int[] blockKeys() {
            return blockKeys.clone();
        }
    }

    private static class Pending {

        private final IntLinkedOpenHashSet positions = new IntLinkedOpenHashSet();
        private boolean wholeChunk;

        void add(int position) {
            if (wholeChunk) {
                return;
            }

            positions.add(position);
            if (positions.size() > INDIVIDUAL_UPDATE_LIMIT) {
                wholeChunk = true;
                positions.clear();
            }
        }
    }
}
