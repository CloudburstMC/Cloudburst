package org.cloudburstmc.server;

import org.cloudburstmc.server.utils.Zlib;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Random;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class ZlibTest {
    @Test
    void compressedOutputIsReadableByJdkAcrossLevelsAndRepeatedCalls() throws Exception {
        for (boolean raw : new boolean[]{false, true}) {
            Zlib codec = new Zlib(-1, raw);
            for (byte[] payload : payloads()) {
                for (int level : new int[]{0, 1, 9}) {
                    byte[] encoded = codec.deflate(payload, level);
                    Inflater inflater = new Inflater(raw);
                    try (InflaterInputStream stream = new InflaterInputStream(new ByteArrayInputStream(encoded), inflater)) {
                        assertArrayEquals(payload, stream.readAllBytes());
                    } finally {
                        inflater.end();
                    }
                }
            }
        }
    }

    @Test
    void readsJdkCompressedPayloadsWithoutRetainingPreviousStreamState() throws Exception {
        for (boolean raw : new boolean[]{false, true}) {
            Zlib codec = new Zlib(-1, raw);
            for (byte[] payload : payloads()) {
                ByteArrayOutputStream encoded = new ByteArrayOutputStream();
                Deflater deflater = new Deflater(6, raw);
                try (DeflaterOutputStream stream = new DeflaterOutputStream(encoded, deflater)) {
                    stream.write(payload);
                } finally {
                    deflater.end();
                }
                assertArrayEquals(payload, codec.inflate(encoded.toByteArray()));
            }
        }
    }

    private static byte[][] payloads() {
        byte[] repeated = new byte[20_000];
        Arrays.fill(repeated, (byte) 0x6a);
        byte[] random = new byte[16_385];
        new Random(0x27cd4).nextBytes(random);
        return new byte[][]{new byte[0], {0}, repeated, random, {1, 2, 3}};
    }
}
