package org.cloudburstmc.server.network;

import org.cloudburstmc.protocol.bedrock.codec.v2259.Bedrock_v2259;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ProtocolInfoTest {

    @Test
    void usesTheCurrentProtocolByDefault() {
        assertSame(Bedrock_v2259.CODEC, ProtocolInfo.getDefaultPacketCodec());
    }

    @Test
    void advertisesTheCurrentGameVersion() {
        assertEquals("1.26.70", ProtocolInfo.getDefaultMinecraftVersion());
    }

    @Test
    void acceptsTheAdvertisedProtocol() {
        assertSame(Bedrock_v2259.CODEC, ProtocolInfo.getPacketCodec(2259));
    }
}
