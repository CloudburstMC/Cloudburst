package org.cloudburstmc.server.level.light;

import io.netty.buffer.ByteBuf;
import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.lang.invoke.VarHandle;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The block and skylight of every section of one chunk.
 *
 * <p>Light is kept apart from the block sections and every section's light exists from the start, so light tasks
 * never create block sections and the chunk's owner never races them doing so.
 *
 * <p>Light is saved with the chunk when it can be trusted: the chunk has been lit or read with stored light, every
 * block change queued for it has been lit, and no light task wrote it while it was copied. Light tasks report their
 * writes through {@link #beginWrite()} and {@link #endWrite()} so the copy can tell.
 */
public class ChunkLight {

    private final SectionLight[] block;
    private final SectionLight[] sky;
    /**
     * The light tasks writing this chunk now.
     */
    private final AtomicInteger writers = new AtomicInteger();
    /**
     * The light tasks that finished writing this chunk, so a reader can tell whether one wrote while it read.
     */
    private final AtomicLong writes = new AtomicLong();
    @Getter
    private volatile Status status;
    /**
     * Block changes queued for relighting. Written only by the chunk's owner.
     */
    private long queuedChanges;
    /**
     * The highest count of {@link #queuedChanges} whose changes have all been lit.
     */
    private final AtomicLong litChanges = new AtomicLong();

    /**
     * Creates dark light for {@code sections} sections.
     */
    public ChunkLight(int sections) {
        this.block = new SectionLight[sections];
        this.sky = new SectionLight[sections];
        for (int i = 0; i < sections; i++) {
            this.block[i] = new SectionLight(0);
            this.sky[i] = new SectionLight(0);
        }
        this.status = Status.DARK;
    }

    private ChunkLight(SectionLight[] block, SectionLight[] sky, Status status) {
        this.block = block;
        this.sky = sky;
        this.status = status;
    }

    /**
     * Returns one channel of a section, counted up from the level's lowest section.
     */
    public SectionLight section(LightChannel channel, int sectionIndex) {
        return channel == LightChannel.BLOCK ? this.block[sectionIndex] : this.sky[sectionIndex];
    }

    public int sectionCount() {
        return this.block.length;
    }

    /**
     * Records that the light engine finished lighting the chunk.
     */
    public void markLit() {
        this.status = Status.LIT;
    }

    /**
     * Records a block write. Stored light no longer matches the blocks once they change before the chunk is lit, so
     * the chunk is then lit from scratch.
     */
    public void blockWritten() {
        if (this.status == Status.STORED) {
            this.status = Status.DARK;
        }
    }

    /**
     * Records a block change queued for relighting and returns the number queued so far. Called by the chunk's owner.
     */
    public long queueChange() {
        return ++this.queuedChanges;
    }

    /**
     * Returns the number of block changes queued so far. Called by the chunk's owner.
     */
    public long queuedChanges() {
        return this.queuedChanges;
    }

    /**
     * Records that the changes counted up to {@code queuedChanges} by {@link #queueChange()} have been lit. Batches
     * may finish out of order, so an older count never lowers a newer one.
     */
    public void changesLit(long queuedChanges) {
        this.litChanges.accumulateAndGet(queuedChanges, Math::max);
    }

    /**
     * Returns whether the light may be saved: it is not dark and every queued block change has been lit. Called by
     * the chunk's owner.
     */
    public boolean isSavable() {
        return this.status != Status.DARK && this.litChanges.get() == this.queuedChanges;
    }

    /**
     * Marks the start of a light task that may write this chunk.
     */
    public void beginWrite() {
        this.writers.incrementAndGet();
    }

    /**
     * Marks the end of a light task started with {@link #beginWrite()}.
     */
    public void endWrite() {
        this.writes.incrementAndGet();
        this.writers.decrementAndGet();
    }

    /**
     * Returns a copy to save later, or null when the light may not be saved: it is dark, has block changes still to
     * light, or a light task wrote it while it was copied. Called by the chunk's owner.
     */
    public @Nullable ChunkLight copyForSave() {
        if (!this.isSavable()) {
            return null;
        }

        long writes = this.writes.get();
        if (this.writers.get() != 0) {
            return null;
        }

        SectionLight[] block = new SectionLight[this.block.length];
        SectionLight[] sky = new SectionLight[this.sky.length];
        for (int i = 0; i < block.length; i++) {
            block[i] = this.block[i].copy();
            sky[i] = this.sky[i].copy();
        }

        VarHandle.acquireFence();
        if (this.writers.get() != 0 || this.writes.get() != writes) {
            return null;
        }

        return new ChunkLight(block, sky, Status.STORED);
    }

    /**
     * Writes both channels of every section for storage.
     *
     * @return whether no light task wrote the chunk while it was written, so the data is one consistent state
     */
    public boolean writeTo(ByteBuf out) {
        long writes = this.writes.get();
        if (this.writers.get() != 0) {
            return false;
        }

        for (SectionLight section : this.block) {
            section.writeTo(out);
        }

        for (SectionLight section : this.sky) {
            section.writeTo(out);
        }

        VarHandle.acquireFence();
        return this.writers.get() == 0 && this.writes.get() == writes;
    }

    /**
     * Reads light written by {@link #writeTo}, marked as stored until the light engine checks its edges.
     */
    public static ChunkLight readFrom(ByteBuf in, int sections) {
        SectionLight[] block = new SectionLight[sections];
        SectionLight[] sky = new SectionLight[sections];
        for (int i = 0; i < sections; i++) {
            block[i] = SectionLight.readFrom(in);
        }
        for (int i = 0; i < sections; i++) {
            sky[i] = SectionLight.readFrom(in);
        }
        return new ChunkLight(block, sky, Status.STORED);
    }

    /**
     * How far the chunk's light can be trusted.
     */
    public enum Status {
        /**
         * Not lit, so the light engine lights the chunk from scratch.
         */
        DARK,
        /**
         * Read from storage. Correct for the chunk's own blocks, but the edges still need checking against the
         * neighbors.
         */
        STORED,
        /**
         * Lit by the light engine and kept up to date by it.
         */
        LIT
    }
}
