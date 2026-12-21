package org.cloudburstmc.server.network.camera;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodecHelper;
import org.cloudburstmc.protocol.bedrock.data.camera.CameraSetInstruction;
import org.cloudburstmc.protocol.bedrock.packet.CameraInstructionPacket;
import org.cloudburstmc.server.network.ProtocolInfo;
import org.junit.jupiter.api.Test;

import static java.util.Objects.requireNonNull;
import static org.junit.jupiter.api.Assertions.*;

class CameraDefinitionsTest {

    @Test
    void freeCameraInstructionRoundTripsWithTheAdvertisedPresetIdentity() {
        BedrockCodec codec = ProtocolInfo.getDefaultPacketCodec();
        BedrockCodecHelper helper = codec.createHelper();
        helper.setCameraPresetDefinitions(CameraDefinitions.DEFINITIONS);
        CameraInstructionPacket outgoing = new CameraInstructionPacket();
        outgoing.setSetInstruction(CameraSetInstruction.builder().preset(CameraDefinitions.FREE)
                .pos(Vector3f.from(-40, 72, 20)).rot(Vector2f.from(15, 170)).build());
        ByteBuf bytes = Unpooled.buffer();
        try {
            codec.tryEncode(helper, bytes, outgoing);
            CameraInstructionPacket incoming = assertInstanceOf(CameraInstructionPacket.class, codec.tryDecode(helper, bytes,
                    requireNonNull(codec.getPacketDefinition(CameraInstructionPacket.class)).getId()));
            assertEquals(outgoing.getSetInstruction(), incoming.getSetInstruction());
            int index = CameraDefinitions.FREE.getRuntimeId();
            assertEquals(CameraDefinitions.FREE.getIdentifier(),
                    CameraDefinitions.packet().getPresets().get(index).getIdentifier());
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
    }
}
