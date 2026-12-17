package org.cloudburstmc.server.level.light;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.registry.BlockRegistry;

import java.util.zip.CRC32C;

/**
 * Stores a chunk's light with the facts it was lit under, so it is only read back while they still hold.
 *
 * <p>The stored data starts with the format version, a fingerprint of the registry's light rules and a checksum of
 * the chunk's stored blocks, followed by the section range and the light of both channels. Light read back under a
 * different format, different light rules, other blocks or another section range is ignored, and the chunk is lit
 * from scratch.
 */
@UtilityClass
public class StoredLight {

    /**
     * Raised whenever the encoding or the way light is worked out changes, so light stored before is lit again.
     */
    private static final int FORMAT = 1;
    /**
     * The format, fingerprint, block checksum, lowest section and section count.
     */
    private static final int HEADER_BYTES = 1 + 4 + 4 + 1 + 1;

    private static volatile @Nullable Fingerprint fingerprint;

    /**
     * Encodes a chunk's light, or returns null when it may not be saved: it is dark, has block changes still to
     * light, or a light task wrote it while it was encoded.
     *
     * @param blockChecksum the checksum of the chunk's stored blocks, as {@link #read} receives it
     * @param minSectionY   the level's lowest section
     */
    public static @Nullable ByteBuf write(ChunkLight light, BlockRegistry registry, int blockChecksum, int minSectionY) {
        if (!light.isSavable()) {
            return null;
        }

        ByteBuf out = ByteBufAllocator.DEFAULT.ioBuffer();
        boolean written = false;
        try {
            out.writeByte(FORMAT);
            out.writeIntLE(fingerprint(registry));
            out.writeIntLE(blockChecksum);
            out.writeByte(minSectionY);
            out.writeByte(light.sectionCount());
            written = light.writeTo(out);
            return written ? out : null;
        } finally {
            if (!written) {
                out.release();
            }
        }
    }

    /**
     * Decodes light written by {@link #write}, or returns null when it no longer applies or cannot be read.
     *
     * @param blockChecksum the checksum of the chunk's blocks as they were read
     * @param minSectionY   the level's lowest section
     * @param sections      the level's section count
     */
    public static @Nullable ChunkLight read(ByteBuf in, BlockRegistry registry, int blockChecksum, int minSectionY, int sections) {
        if (in.readableBytes() < HEADER_BYTES
                || in.readUnsignedByte() != FORMAT
                || in.readIntLE() != fingerprint(registry)
                || in.readIntLE() != blockChecksum
                || in.readByte() != (byte) minSectionY
                || in.readUnsignedByte() != sections) {
            return null;
        }

        try {
            return ChunkLight.readFrom(in, sections);
        } catch (IndexOutOfBoundsException | IllegalArgumentException corrupt) {
            return null;
        }
    }

    /**
     * Returns a fingerprint of how every state of the registry takes part in lighting, computed once per registry.
     */
    private static int fingerprint(BlockRegistry registry) {
        Fingerprint cached = fingerprint;
        if (cached != null && cached.registry() == registry) {
            return cached.value();
        }

        LightStateCache states = new LightStateCache(registry);
        CRC32C checksum = new CRC32C();
        for (BlockState state : registry.getBlockStates()) {
            LightStateCache.Entry entry = states.entryFor(state);
            checksum.update(entry.dampening());
            checksum.update(entry.emission());
            for (LightStateCache.FaceKind face : entry.faces()) {
                checksum.update(face.ordinal());
            }
        }

        int value = (int) checksum.getValue();
        fingerprint = new Fingerprint(registry, value);
        return value;
    }

    private record Fingerprint(BlockRegistry registry, int value) {
    }
}
