package org.cloudburstmc.server.level.light;

import io.netty.buffer.ByteBuf;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.registry.CloudBlockRegistry;
import org.cloudburstmc.server.testutil.BlockTestRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks when chunk light may be stored and when stored light is accepted back.
 */
class StoredLightTest {

    private static final CloudBlockRegistry REGISTRY = BlockTestRegistry.get();
    private static final int SECTIONS = 3;
    private static final int MIN_SECTION_Y = -1;
    private static final int CHECKSUM = 0x1234_5678;

    @Test
    void lightReadBackHoldsEveryLevelAndIsMarkedStored() {
        ChunkLight light = litLight();
        light.section(LightChannel.BLOCK, 0).set(LevelChunkSection.blockIndex(3, 4, 5), 9);
        light.section(LightChannel.BLOCK, 0).set(LevelChunkSection.blockIndex(3, 5, 5), 8);
        light.section(LightChannel.SKY, 2).fill(15);
        light.section(LightChannel.SKY, 1).set(LevelChunkSection.blockIndex(0, 15, 0), 14);

        ChunkLight read = roundTrip(light, CHECKSUM, MIN_SECTION_Y, SECTIONS);

        assertNotNull(read);
        assertEquals(ChunkLight.Status.STORED, read.getStatus());
        for (LightChannel channel : LightChannel.values()) {
            for (int section = 0; section < SECTIONS; section++) {
                for (int index = 0; index < 4096; index++) {
                    assertEquals(light.section(channel, section).get(index), read.section(channel, section).get(index),
                            channel + " section " + section + " index " + index);
                }
            }
        }
    }

    @Test
    void sectionsLitEvenlyAreStoredWithoutTheirArray() {
        ChunkLight light = litLight();
        light.section(LightChannel.BLOCK, 1).set(0, 7);
        light.section(LightChannel.BLOCK, 1).set(0, 0);

        ByteBuf stored = StoredLight.write(light, REGISTRY, CHECKSUM, MIN_SECTION_Y);
        assertNotNull(stored);
        try {
            assertEquals(11 + 2 * SECTIONS, stored.readableBytes());
            ChunkLight read = StoredLight.read(stored, REGISTRY, CHECKSUM, MIN_SECTION_Y, SECTIONS);
            assertNotNull(read);
            assertEquals(0, read.section(LightChannel.BLOCK, 1).uniformLevel());
        } finally {
            stored.release();
        }
    }

    @Test
    void lightIsIgnoredWhenTheBlocksOrSectionRangeDiffer() {
        assertNull(roundTrip(litLight(), CHECKSUM + 1, MIN_SECTION_Y, SECTIONS));
        assertNull(roundTrip(litLight(), CHECKSUM, MIN_SECTION_Y - 1, SECTIONS));
        assertNull(roundTrip(litLight(), CHECKSUM, MIN_SECTION_Y, SECTIONS + 1));
    }

    @Test
    void truncatedLightIsIgnored() {
        ChunkLight light = litLight();
        light.section(LightChannel.SKY, 0).set(1, 4);
        ByteBuf stored = StoredLight.write(light, REGISTRY, CHECKSUM, MIN_SECTION_Y);
        assertNotNull(stored);
        try {
            stored.writerIndex(stored.writerIndex() - 100);
            assertNull(StoredLight.read(stored, REGISTRY, CHECKSUM, MIN_SECTION_Y, SECTIONS));
        } finally {
            stored.release();
        }
    }

    @Test
    void darkLightIsNotStored() {
        assertNull(StoredLight.write(new ChunkLight(SECTIONS), REGISTRY, CHECKSUM, MIN_SECTION_Y));
    }

    @Test
    void lightWithUnlitChangesIsNotStored() {
        ChunkLight light = litLight();
        long queued = light.queueChange();
        assertNull(StoredLight.write(light, REGISTRY, CHECKSUM, MIN_SECTION_Y));

        light.changesLit(queued);
        ByteBuf stored = StoredLight.write(light, REGISTRY, CHECKSUM, MIN_SECTION_Y);
        assertNotNull(stored);
        stored.release();
    }

    @Test
    void lightBeingWrittenByALightTaskIsNotStored() {
        ChunkLight light = litLight();
        light.beginWrite();
        assertNull(StoredLight.write(light, REGISTRY, CHECKSUM, MIN_SECTION_Y));

        light.endWrite();
        ByteBuf stored = StoredLight.write(light, REGISTRY, CHECKSUM, MIN_SECTION_Y);
        assertNotNull(stored);
        stored.release();
    }

    @Test
    void aBlockWrittenIntoStoredLightMakesItDark() {
        ChunkLight stored = roundTrip(litLight(), CHECKSUM, MIN_SECTION_Y, SECTIONS);
        assertNotNull(stored);

        stored.blockWritten();

        assertEquals(ChunkLight.Status.DARK, stored.getStatus());
        assertFalse(stored.isSavable());
    }

    @Test
    void aBlockWrittenIntoLitLightKeepsItLit() {
        ChunkLight light = litLight();

        light.blockWritten();

        assertEquals(ChunkLight.Status.LIT, light.getStatus());
    }

    private static ChunkLight litLight() {
        ChunkLight light = new ChunkLight(SECTIONS);
        light.markLit();
        return light;
    }

    private static ChunkLight roundTrip(ChunkLight light, int checksum, int minSectionY, int sections) {
        ByteBuf stored = StoredLight.write(light, REGISTRY, CHECKSUM, MIN_SECTION_Y);
        assertNotNull(stored);
        try {
            return StoredLight.read(stored, REGISTRY, checksum, minSectionY, sections);
        } finally {
            stored.release();
        }
    }
}
