package org.cloudburstmc.server.level;

import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class BlockChangeJournalTest {

    @Test
    void duplicatePositionsKeepIndividualUpdatesUntilThe513thUniqueChange() {
        BlockChangeJournal journal = new BlockChangeJournal();
        for (int key = 0; key < 512; key++) {
            journal.record(10, key);
            journal.record(10, key);
        }

        BlockChangeJournal.ChunkChanges exactLimit = journal.drain().getFirst();
        assertFalse(exactLimit.wholeChunk());
        assertEquals(512, exactLimit.blockKeys().length);
        for (int key = 0; key < 10_000; key++) {
            journal.record(10, key);
        }

        BlockChangeJournal.ChunkChanges overflow = journal.drain().getFirst();
        assertTrue(overflow.wholeChunk());
        assertArrayEquals(new int[0], overflow.blockKeys());
    }

    @Test
    void forgottenPositionsAreNotSent() {
        BlockChangeJournal journal = new BlockChangeJournal();
        journal.record(10, 1);
        journal.record(10, 2);
        journal.forget(10, 1);
        journal.forget(11, 3);

        List<BlockChangeJournal.ChunkChanges> changes = journal.drain();
        assertEquals(1, changes.size());
        assertArrayEquals(new int[]{2}, changes.getFirst().blockKeys());
    }

    @Test
    void snapshotsAreIndependentAndChangesAfterDrainBelongToTheNextTick() {
        BlockChangeJournal journal = new BlockChangeJournal();
        long chunk = CloudChunk.key(-2, 0);
        int position = CloudChunk.blockKey(-17, -64, 0, -64);
        journal.record(chunk, position);
        journal.record(chunk, position); // Both layers changing at a position need one pair of packets.
        List<BlockChangeJournal.ChunkChanges> first = journal.drain();
        journal.record(chunk, position + 1);
        int[] exposed = first.getFirst().blockKeys();
        exposed[0] = 999;
        assertArrayEquals(new int[]{position}, first.getFirst().blockKeys());
        assertArrayEquals(new int[]{position + 1}, journal.drain().getFirst().blockKeys());
        assertTrue(journal.drain().isEmpty());
        assertThrows(UnsupportedOperationException.class, first::clear);
    }

    @Test
    void saturationIsPerChunk() {
        BlockChangeJournal journal = new BlockChangeJournal();
        for (int key = 0; key < 513; key++) {
            journal.record(1, key);
        }

        journal.record(2, 20);
        List<BlockChangeJournal.ChunkChanges> changes = journal.drain();
        assertEquals(2, changes.size());
        assertEquals(1, changes.get(0).chunkKey());
        assertTrue(changes.get(0).wholeChunk());
        assertEquals(2, changes.get(1).chunkKey());
        assertFalse(changes.get(1).wholeChunk());
        assertArrayEquals(new int[]{20}, changes.get(1).blockKeys());
    }

    @Test
    void concurrentRecordingAndDrainingLosesNoPositions() throws Exception {
        BlockChangeJournal journal = new BlockChangeJournal();
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread writer = Thread.ofPlatform().start(() -> {
            try {
                start.await();
                for (int position = 0; position < 500; position++) {
                    journal.record(1, position);
                }
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        });
        Set<Integer> observed = new HashSet<>();
        start.countDown();
        while (writer.isAlive()) {
            collect(journal.drain(), observed);
        }

        writer.join();
        collect(journal.drain(), observed);
        assertNull(failure.get());
        assertEquals(500, observed.size());
        for (int position = 0; position < 500; position++) {
            assertTrue(observed.contains(position));
        }
    }

    private static void collect(List<BlockChangeJournal.ChunkChanges> batches, Set<Integer> observed) {
        for (BlockChangeJournal.ChunkChanges batch : batches) {
            assertFalse(batch.wholeChunk());
            for (int position : batch.blockKeys()) {
                observed.add(position);
            }
        }
    }
}
