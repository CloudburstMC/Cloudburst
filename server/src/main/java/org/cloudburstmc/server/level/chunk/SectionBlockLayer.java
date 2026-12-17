package org.cloudburstmc.server.level.chunk;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.nbt.NBTInputStream;
import org.cloudburstmc.nbt.NBTOutputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.protocol.common.util.VarInts;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.BlockStateCodec;
import org.cloudburstmc.server.level.chunk.bitarray.BitArray;
import org.cloudburstmc.server.level.chunk.bitarray.BitArrayVersion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

import static org.cloudburstmc.api.block.BlockStates.AIR;

/**
 * Stores one 16-by-16-by-16 block layer as a palette and packed indices, in the layout it is saved and sent in.
 *
 * <p>A single state has no index array, up to {@value #LINEAR_LIMIT} states are found by a linear scan of the
 * palette, and larger palettes add a hash index.
 * Copies share their arrays until either side writes, so snapshots for chunk packets and saves cost no copying.
 * Instances belong to one thread at a time, which may write while other threads read through
 * {@link #getBlockConcurrently(int)}. Buffer methods read or append one layer without releasing the buffer.
 */
public class SectionBlockLayer {

    private static final int SIZE = 4096;
    private static final int LINEAR_LIMIT = 16;
    /**
     * The smallest index width of a layer holding more than one state, so that a layer leaving its single state
     * usually never grows again.
     */
    private static final BitArrayVersion MIN_VERSION = BitArrayVersion.V4;

    /**
     * The palette and indices, replaced together so another thread never pairs one with the other's old version. Only
     * one thread writes the layer at a time.
     */
    private volatile Data data;
    private int paletteSize;
    private @Nullable Reference2IntOpenHashMap<BlockState> paletteIndex;
    private int nonAirCount;
    private int emitterCount;
    private boolean needsCompaction;
    /**
     * Whether the palette and index arrays may be shared with a copy, so they are cloned before the next write.
     */
    private boolean shared;

    /**
     * Creates a layer filled with air.
     */
    public SectionBlockLayer() {
        this.data = new Data(new BlockState[]{AIR}, null);
        this.paletteSize = 1;
    }

    private SectionBlockLayer(SectionBlockLayer source) {
        this.data = source.data;
        this.paletteSize = source.paletteSize;
        this.paletteIndex = source.paletteIndex;
        this.nonAirCount = source.nonAirCount;
        this.emitterCount = source.emitterCount;
        this.needsCompaction = source.needsCompaction;
        this.shared = true;
    }

    private SectionBlockLayer(@Nullable BitArray bitArray, BlockState[] palette, int paletteSize) {
        this.data = new Data(palette, bitArray);
        this.paletteSize = paletteSize;
        this.needsCompaction = true;
        this.rebuildPaletteIndex();
    }

    /**
     * Returns the state at {@code (x << 8) | (z << 4) | y} within the layer.
     * Each local coordinate ranges from 0 to 15.
     *
     * @throws IndexOutOfBoundsException if the index is outside 0 to 4095
     */
    public BlockState getBlock(int index) {
        Objects.checkIndex(index, SIZE);
        Data data = this.data;
        BitArray indices = data.bits();
        return data.palette()[indices == null ? 0 : indices.get(index)];
    }

    /**
     * Returns the state at an index while another thread may be writing the layer. Positions not being written read
     * correctly. A position being written at the same time may read as its old state or as air, so callers must
     * expect that change to be reported to them afterward.
     *
     * @throws IndexOutOfBoundsException if the index is outside 0 to 4095
     */
    public BlockState getBlockConcurrently(int index) {
        Objects.checkIndex(index, SIZE);
        Data data = this.data;
        BitArray indices = data.bits();
        BlockState[] palette = data.palette();
        int id = indices == null ? 0 : indices.get(index);
        BlockState state = id < palette.length ? palette[id] : null;
        return state == null ? AIR : state;
    }

    /**
     * Replaces the state at an index using the same layout as {@link #getBlock(int)}.
     *
     * @param index layer index from 0 to 4095
     * @param state non-null state to store
     * @return the state that was there before
     * @throws IndexOutOfBoundsException if the index is outside the layer
     */
    public BlockState setBlock(int index, BlockState state) {
        Objects.checkIndex(index, SIZE);
        Objects.requireNonNull(state, "state");
        BlockState previous = this.getBlock(index);
        if (previous == state) {
            return previous;
        }

        this.unshare();
        int paletteId = this.idFor(state);
        Objects.requireNonNull(this.data.bits()).set(index, paletteId);
        this.nonAirCount += (state != AIR ? 1 : 0) - (previous != AIR ? 1 : 0);
        this.emitterCount += (state.getLightEmission() > 0 ? 1 : 0) - (previous.getLightEmission() > 0 ? 1 : 0);
        this.needsCompaction = true;
        return previous;
    }

    /**
     * Returns whether every position contains {@link org.cloudburstmc.api.block.BlockStates#AIR}.
     */
    public boolean isEmpty() {
        return this.nonAirCount == 0;
    }

    /**
     * Returns whether a placed state emits light, without looking at positions.
     */
    public boolean hasLightEmitters() {
        return this.emitterCount > 0;
    }

    /**
     * Returns whether any state in the palette matches. A state that is no longer placed may still be in the palette
     * and match, but a placed state always is.
     */
    public boolean maybeHas(Predicate<BlockState> predicate) {
        BlockState[] palette = this.data.palette();
        for (int i = 0; i < this.paletteSize; i++) {
            if (predicate.test(palette[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * Counts the positions whose state matches, testing each palette entry once rather than each position.
     */
    public int count(Predicate<BlockState> predicate) {
        Data data = this.data;
        BitArray indices = data.bits();
        if (indices == null) {
            return predicate.test(data.palette()[0]) ? SIZE : 0;
        }

        boolean[] matches = new boolean[this.paletteSize];
        boolean any = false;
        for (int i = 0; i < this.paletteSize; i++) {
            matches[i] = predicate.test(data.palette()[i]);
            any |= matches[i];
        }

        if (!any) {
            return 0;
        }

        int count = 0;
        for (int index = 0; index < SIZE; index++) {
            if (matches[indices.get(index)]) {
                count++;
            }
        }

        return count;
    }

    /**
     * Returns a copy that shares this layer's arrays until either side is written to.
     */
    public SectionBlockLayer copy() {
        this.shared = true;
        return new SectionBlockLayer(this);
    }

    /**
     * Returns a compacted copy with some blocks replaced by the states clients are shown, such as a piston arm in
     * place of a moving block. Compacting drops replaced states that are no longer used, so they are never sent.
     *
     * @param shownStates the replacement states by block index
     */
    public SectionBlockLayer copyShowing(Map<Integer, BlockState> shownStates) {
        SectionBlockLayer shown = this.copy();
        for (Map.Entry<Integer, BlockState> entry : shownStates.entrySet()) {
            shown.setBlock(entry.getKey(), entry.getValue());
        }
        shown.compact();
        return shown;
    }

    /**
     * Appends a layer encoded with runtime block IDs. The palette is written as it stands, unused entries included,
     * so sending never rewrites the layer.
     */
    public void writeToNetwork(ByteBuf buffer) {
        this.writeIndices(buffer, true);

        Data data = this.data;
        if (data.bits() != null) {
            VarInts.writeInt(buffer, this.paletteSize);
        }

        for (int i = 0; i < this.paletteSize; i++) {
            VarInts.writeInt(buffer, BlockPalette.INSTANCE.network().getDefinition(data.palette()[i]).getRuntimeId());
        }
    }

    /**
     * Appends a layer encoded with named block states for persistence.
     */
    public void writeToStorage(ByteBuf buffer) {
        this.compact();
        this.writeIndices(buffer, false);

        Data data = this.data;
        if (data.bits() != null) {
            buffer.writeIntLE(this.paletteSize);
        }

        try (NBTOutputStream output = NbtUtils.createWriterLE(new ByteBufOutputStream(buffer))) {
            for (int i = 0; i < this.paletteSize; i++) {
                output.writeTag(BlockStateCodec.write(data.palette()[i]));
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to write block palette", exception);
        }
    }

    /**
     * Reads one named-state layer from the current buffer position.
     * Bytes following the layer remain unread.
     * Runtime-ID palettes and invalid indices are rejected.
     * Unregistered block names load as {@code minecraft:unknown}.
     */
    public static SectionBlockLayer readFromStorage(ByteBuf buffer) {
        return readFromStorage(buffer, BlockStateCodec::read);
    }

    /**
     * Decodes a named-state layer with the supplied palette-entry decoder.
     * Storage headers and indices are validated independently of state resolution.
     * Each decoder result must be non-null.
     * Bytes following the layer remain unread.
     */
    public static SectionBlockLayer readFromStorage(ByteBuf buffer, Function<NbtMap, BlockState> decoder) {
        Objects.requireNonNull(decoder, "decoder");
        int header = buffer.readUnsignedByte();
        if ((header & 1) != 0) {
            throw new IllegalArgumentException("Runtime-ID palettes cannot be read as persisted block states");
        }

        int bits = header >>> 1;
        BitArray indices = null;
        int paletteSize = 1;
        if (bits != 0) {
            BitArrayVersion version = BitArrayVersion.fromBits(bits);
            int[] words = new int[version.wordCount(SIZE)];
            for (int index = 0; index < words.length; index++) {
                words[index] = buffer.readIntLE();
            }

            indices = version.createArray(SIZE, words);
            paletteSize = buffer.readIntLE();
            if (paletteSize < 1 || paletteSize - 1 > version.getMaxValue()) {
                throw new IllegalArgumentException("Invalid block palette size " + paletteSize + " for " + bits + "-bit indices");
            }
        }

        BlockState[] palette = new BlockState[paletteSize];
        try (NBTInputStream input = NbtUtils.createReaderLE(new ByteBufInputStream(buffer))) {
            for (int index = 0; index < paletteSize; index++) {
                if (!(input.readTag() instanceof NbtMap tag)) {
                    throw new IllegalArgumentException("Block palette entry " + index + " must be a compound");
                }

                palette[index] = Objects.requireNonNull(decoder.apply(tag), "decoded block state");
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to read block palette", exception);
        }

        SectionBlockLayer storage = new SectionBlockLayer(indices, palette, paletteSize);
        storage.recount();
        return storage;
    }

    private int idFor(BlockState state) {
        int existing = this.find(state);
        if (existing != -1) {
            return existing;
        }

        if (this.paletteSize >= SIZE) {
            this.compact();
        }

        int id = this.paletteSize;
        BitArray bits = this.data.bits();
        if (bits == null || id > bits.getVersion().getMaxValue()) {
            this.resize(versionFor(id + 1));
        }

        Data data = this.data;
        if (id == data.palette().length) {
            data = new Data(Arrays.copyOf(data.palette(), Math.clamp(id * 2L, 4, SIZE)), data.bits());
            this.data = data;
        }

        data.palette()[id] = state;
        this.paletteSize = id + 1;

        if (this.paletteIndex != null) {
            this.paletteIndex.put(state, id);
        } else if (this.paletteSize > LINEAR_LIMIT) {
            this.rebuildPaletteIndex();
        }

        return id;
    }

    private int find(BlockState state) {
        if (this.paletteIndex != null) {
            return this.paletteIndex.getInt(state);
        }

        BlockState[] palette = this.data.palette();
        for (int i = 0, size = this.paletteSize; i < size; i++) {
            if (palette[i] == state) {
                return i;
            }
        }

        return -1;
    }

    /**
     * Returns the index width for a palette of more than one state, never below {@link #MIN_VERSION}.
     */
    private static BitArrayVersion versionFor(int paletteSize) {
        BitArrayVersion needed = BitArrayVersion.forPaletteSize(paletteSize);
        return needed.getBits() < MIN_VERSION.getBits() ? MIN_VERSION : needed;
    }

    private void resize(BitArrayVersion version) {
        Data current = this.data;
        BitArray indices = current.bits();
        BitArray resized = version.createArray(SIZE);
        if (indices != null) {
            for (int index = 0; index < SIZE; index++) {
                resized.set(index, indices.get(index));
            }
        }

        this.data = new Data(current.palette(), resized);
    }

    /**
     * Counts the layer from how often each palette entry is placed, without rewriting it. The layer still needs
     * compacting before it is saved when an entry is unused or listed twice.
     */
    private void recount() {
        BitArray indices = this.data.bits();
        int[] uses = new int[this.paletteSize];
        if (indices == null) {
            uses[0] = SIZE;
        } else {
            for (int index = 0; index < SIZE; index++) {
                int id = indices.get(index);
                if (id >= this.paletteSize) {
                    throw new IllegalArgumentException("Block palette index " + id + " at position " + index + " exceeds palette size " + this.paletteSize);
                }
                uses[id]++;
            }
        }

        BlockState[] palette = this.data.palette();
        int nonAir = 0;
        int emitters = 0;
        boolean wasteful = false;
        for (int id = 0; id < this.paletteSize; id++) {
            BlockState state = palette[id];
            if (uses[id] == 0 || (this.paletteIndex != null ? this.paletteIndex.getInt(state) != id : this.find(state) != id)) {
                wasteful = true;
            }

            if (state != AIR) {
                nonAir += uses[id];
            }

            if (state.getLightEmission() > 0) {
                emitters += uses[id];
            }
        }

        this.nonAirCount = nonAir;
        this.emitterCount = emitters;
        this.needsCompaction = wasteful;
    }

    /**
     * Drops palette entries no longer placed and recounts the layer, before saving.
     */
    private void compact() {
        if (!this.needsCompaction) {
            return;
        }

        BlockState[] live = new BlockState[Math.min(this.paletteSize, SIZE)];
        int liveSize = 0;
        int[] remap = new int[this.paletteSize];
        Arrays.fill(remap, -1);
        int nonAir = 0;
        int emitters = 0;
        BlockState[] palette = this.data.palette();
        BitArray indices = this.data.bits();

        for (int index = 0; index < SIZE; index++) {
            int oldId = indices == null ? 0 : indices.get(index);
            if (oldId >= this.paletteSize) {
                throw new IllegalArgumentException("Block palette index " + oldId + " at position " + index + " exceeds palette size " + this.paletteSize);
            }

            BlockState state = palette[oldId];
            if (remap[oldId] == -1) {
                int newId = -1;
                for (int i = 0; i < liveSize; i++) {
                    if (live[i] == state) {
                        newId = i;
                        break;
                    }
                }

                if (newId == -1) {
                    newId = liveSize;
                    live[liveSize++] = state;
                }

                remap[oldId] = newId;
            }

            if (state != AIR) {
                nonAir++;
            }

            if (state.getLightEmission() > 0) {
                emitters++;
            }
        }

        BitArray compacted = null;
        if (liveSize > 1) {
            compacted = versionFor(liveSize).createArray(SIZE);
            for (int index = 0; index < SIZE; index++) {
                compacted.set(index, remap[indices == null ? 0 : indices.get(index)]);
            }
        }

        this.data = new Data(Arrays.copyOf(live, Math.max(liveSize, 1)), compacted);
        this.paletteSize = liveSize;
        this.nonAirCount = nonAir;
        this.emitterCount = emitters;
        this.needsCompaction = false;
        this.shared = false;
        this.rebuildPaletteIndex();
    }

    private void rebuildPaletteIndex() {
        if (this.paletteSize <= LINEAR_LIMIT) {
            this.paletteIndex = null;
            return;
        }

        Reference2IntOpenHashMap<BlockState> index = new Reference2IntOpenHashMap<>(this.paletteSize);
        index.defaultReturnValue(-1);
        BlockState[] palette = this.data.palette();
        for (int i = 0; i < this.paletteSize; i++) {
            index.putIfAbsent(palette[i], i);
        }
        this.paletteIndex = index;
    }

    /**
     * Clones the arrays a copy may still read, before this layer writes to them.
     */
    private void unshare() {
        if (!this.shared) {
            return;
        }

        Data data = this.data;
        this.data = new Data(data.palette().clone(), data.bits() == null ? null : data.bits().copy());
        this.paletteIndex = this.paletteIndex == null ? null : new Reference2IntOpenHashMap<>(this.paletteIndex);
        this.shared = false;
    }

    private void writeIndices(ByteBuf buffer, boolean runtime) {
        BitArray indices = this.data.bits();
        int bits = indices == null ? 0 : indices.getVersion().getBits();
        buffer.writeByte((bits << 1) | (runtime ? 1 : 0));
        if (indices != null) {
            for (int word : indices.getWords()) {
                buffer.writeIntLE(word);
            }
        }
    }

    private record Data(BlockState[] palette, @Nullable BitArray bits) {
    }
}
