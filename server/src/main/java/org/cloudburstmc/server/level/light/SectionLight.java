package org.cloudburstmc.server.level.light;

import com.google.common.base.Preconditions;
import io.netty.buffer.ByteBuf;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.Arrays;

/**
 * One light channel of one 16-by-16-by-16 section, using the index layout of
 * {@link org.cloudburstmc.server.level.chunk.LevelChunkSection#blockIndex}.
 *
 * <p>A section lit evenly holds no array, only its level, so dark sections and the open sky cost no memory. One
 * light task writes at a time. Other threads may read while it writes and then see a level from before or after
 * any single write, never a torn value.
 */
public class SectionLight {

    private static final int SIZE = 4096;
    private static final int BYTES = SIZE >> 1;
    /**
     * The stored marker for a section with an array, written in place of a uniform level.
     */
    private static final int STORED_ARRAY = 0x10;

    /**
     * The level of every position while {@link #nibbles} is null. Written before {@link #nibbles} is cleared, so a
     * reader that sees no array also sees this level.
     */
    private int uniform;
    private volatile byte @Nullable [] nibbles;

    /**
     * Creates a section lit evenly at {@code light}.
     */
    public SectionLight(int light) {
        this.uniform = checkLevel(light);
    }

    private SectionLight(int uniform, byte @Nullable [] nibbles) {
        this.uniform = uniform;
        this.nibbles = nibbles;
    }

    /**
     * Returns the level at an index.
     */
    public int get(int index) {
        byte[] nibbles = this.nibbles;
        if (nibbles == null) {
            return this.uniform;
        }

        byte pair = nibbles[index >> 1];
        return (index & 1) == 0 ? pair & 0x0F : (pair >> 4) & 0x0F;
    }

    /**
     * Writes the level at an index.
     */
    public void set(int index, int light) {
        byte[] nibbles = this.nibbles;
        if (nibbles == null) {
            if (light == this.uniform) {
                return;
            }

            nibbles = new byte[BYTES];
            Arrays.fill(nibbles, pair(this.uniform));
            write(nibbles, index, light);
            this.nibbles = nibbles;
            return;
        }

        write(nibbles, index, light);
    }

    /**
     * Writes the level at every index.
     */
    public void fill(int light) {
        this.uniform = checkLevel(light);
        this.nibbles = null;
    }

    /**
     * Returns whether every position holds {@code light}.
     */
    public boolean isUniform(int light) {
        byte[] nibbles = this.nibbles;
        if (nibbles == null) {
            return this.uniform == light;
        }

        byte pair = pair(light);
        for (byte value : nibbles) {
            if (value != pair) {
                return false;
            }
        }

        return true;
    }

    /**
     * Returns the level of every position when the section holds no array, otherwise -1.
     */
    public int uniformLevel() {
        return this.nibbles == null ? this.uniform : -1;
    }

    /**
     * Writes the section as one level byte when it is lit evenly, otherwise a marker followed by its nibbles.
     */
    public void writeTo(ByteBuf out) {
        byte[] nibbles = this.nibbles;
        if (nibbles == null) {
            out.writeByte(this.uniform);
            return;
        }

        int first = nibbles[0] & 0x0F;
        if (this.isUniform(first)) {
            out.writeByte(first);
            return;
        }

        out.writeByte(STORED_ARRAY);
        out.writeBytes(nibbles);
    }

    /**
     * Reads a section written by {@link #writeTo}.
     *
     * @throws IllegalArgumentException if the data is not a stored section
     */
    public static SectionLight readFrom(ByteBuf in) {
        int marker = in.readUnsignedByte();
        if (marker <= 15) {
            return new SectionLight(marker);
        }

        Preconditions.checkArgument(marker == STORED_ARRAY, "Unknown stored light marker %s", marker);
        byte[] nibbles = new byte[BYTES];
        in.readBytes(nibbles);
        return new SectionLight(0, nibbles);
    }

    /**
     * Returns an independent copy.
     */
    public SectionLight copy() {
        byte[] nibbles = this.nibbles;
        return new SectionLight(this.uniform, nibbles == null ? null : nibbles.clone());
    }

    private static void write(byte[] nibbles, int index, int light) {
        int half = index >> 1;
        byte pair = nibbles[half];
        nibbles[half] = (index & 1) == 0 ? (byte) ((pair & 0xF0) | light) : (byte) ((pair & 0x0F) | (light << 4));
    }

    private static byte pair(int light) {
        return (byte) ((light << 4) | light);
    }

    private static int checkLevel(int light) {
        Preconditions.checkArgument(light >= 0 && light <= 15, "Light level %s is not between 0 and 15", light);
        return light;
    }
}
