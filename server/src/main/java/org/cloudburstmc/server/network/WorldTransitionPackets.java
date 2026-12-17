package org.cloudburstmc.server.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.LongCollection;
import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.PlayerActionType;
import org.cloudburstmc.protocol.bedrock.data.camera.CameraFadeInstruction;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.DimensionHeight;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.level.chunk.SectionBiomes;

import java.awt.*;
import java.util.function.Consumer;

@UtilityClass
public class WorldTransitionPackets {

    private static final Vector3f TEMPORARY_POSITION = Vector3f.from(0, Short.MAX_VALUE, 0);
    private static final int TEMPORARY_CHUNK_RADIUS = 3;
    private static final byte[] OVERWORLD_EMPTY_CHUNK = emptyChunkPayload(DimensionHeight.OVERWORLD.getSectionsCount());
    private static final byte[] NETHER_EMPTY_CHUNK = emptyChunkPayload(DimensionHeight.NETHER.getSectionsCount());
    private static final byte[] THE_END_EMPTY_CHUNK = emptyChunkPayload(DimensionHeight.THE_END.getSectionsCount());

    public static void sendTemporaryDimension(int currentDimension, long playerId, Consumer<BedrockPacket> send) {
        int dimension = currentDimension == CloudLevel.DIMENSION_OVERWORLD ? CloudLevel.DIMENSION_NETHER : CloudLevel.DIMENSION_OVERWORLD;
        byte[] payload = dimension == CloudLevel.DIMENSION_NETHER ? NETHER_EMPTY_CHUNK : OVERWORLD_EMPTY_CHUNK;

        send.accept(changeDimension(dimension, TEMPORARY_POSITION, true, null));
        send.accept(SoundPacketFactory.stopAll());
        send.accept(dimensionReady(playerId));

        for (int x = -TEMPORARY_CHUNK_RADIUS; x <= TEMPORARY_CHUNK_RADIUS; x++) {
            for (int z = -TEMPORARY_CHUNK_RADIUS; z <= TEMPORARY_CHUNK_RADIUS; z++) {
                LevelChunkPacket chunk = new LevelChunkPacket();
                chunk.setDimension(dimension);
                chunk.setChunkX(x);
                chunk.setChunkZ(z);
                chunk.setSubChunksLength(0);
                chunk.setData(Unpooled.wrappedBuffer(payload).asReadOnly());
                send.accept(chunk);
            }
        }
    }

    /**
     * Replaces chunks the client holds with empty ones, so nothing of a level the player left stays on screen.
     */
    public static void sendEmptyChunks(int dimension, LongCollection chunks, Consumer<BedrockPacket> send) {
        byte[] payload = switch (dimension) {
            case CloudLevel.DIMENSION_NETHER -> NETHER_EMPTY_CHUNK;
            case CloudLevel.DIMENSION_THE_END -> THE_END_EMPTY_CHUNK;
            default -> OVERWORLD_EMPTY_CHUNK;
        };

        chunks.forEach((long key) -> {
            LevelChunkPacket chunk = new LevelChunkPacket();
            chunk.setDimension(dimension);
            chunk.setChunkX(LevelChunk.fromKeyX(key));
            chunk.setChunkZ(LevelChunk.fromKeyZ(key));
            chunk.setSubChunksLength(0);
            chunk.setData(Unpooled.wrappedBuffer(payload).asReadOnly());
            send.accept(chunk);
        });
    }

    /**
     * Covers the client's screen with a color: it fades in, holds, then fades out. Times are in seconds. A new fade
     * replaces the one on screen.
     */
    public static CameraInstructionPacket screenFade(Color color, float fadeIn, float hold, float fadeOut) {
        CameraInstructionPacket packet = new CameraInstructionPacket();
        packet.setFadeInstruction(new CameraFadeInstruction(new CameraFadeInstruction.TimeData(fadeIn, hold, fadeOut), color));
        return packet;
    }

    public static ChangeDimensionPacket changeDimension(int dimension, Vector3f position, boolean respawn, @Nullable Integer loadingScreenId) {
        ChangeDimensionPacket packet = new ChangeDimensionPacket();
        packet.setDimension(dimension);
        packet.setPosition(position);
        packet.setRespawn(respawn);
        packet.setLoadingScreenId(loadingScreenId);
        return packet;
    }

    public static PlayerActionPacket dimensionReady(long playerId) {
        PlayerActionPacket packet = new PlayerActionPacket();
        packet.setAction(PlayerActionType.DIMENSION_CHANGE_SUCCESS);
        packet.setRuntimeEntityId(playerId);
        packet.setBlockPosition(Vector3i.ZERO);
        packet.setResultPosition(Vector3i.ZERO);
        packet.setFace(0);
        return packet;
    }

    private static byte[] emptyChunkPayload(int sectionCount) {
        SectionBiomes biome = new SectionBiomes(LevelChunkSection.DEFAULT_BIOME_ID);
        ByteBuf buffer = Unpooled.buffer();
        try {
            SectionBiomes previous = null;
            for (int section = 0; section < sectionCount; section++) {
                biome.writeToNetwork(buffer, previous);
                previous = biome;
            }
            buffer.writeByte(0);
            byte[] payload = new byte[buffer.readableBytes()];
            buffer.readBytes(payload);
            return payload;
        } finally {
            buffer.release();
        }
    }
}
