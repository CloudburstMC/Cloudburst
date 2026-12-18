package org.cloudburstmc.server.player.manager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import lombok.experimental.UtilityClass;
import lombok.extern.log4j.Log4j2;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NBTOutputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.protocol.bedrock.data.HeightMapDataType;
import org.cloudburstmc.protocol.bedrock.data.SubChunkData;
import org.cloudburstmc.protocol.bedrock.data.SubChunkRequestResult;
import org.cloudburstmc.protocol.bedrock.packet.SubChunkPacket;
import org.cloudburstmc.protocol.bedrock.packet.SubChunkRequestPacket;
import org.cloudburstmc.server.blockentity.BaseBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.TickThread;
import org.cloudburstmc.server.level.chunk.LevelChunk;
import org.cloudburstmc.server.level.chunk.LevelChunkSection;
import org.cloudburstmc.server.player.CloudPlayer;

import java.io.IOException;
import java.util.*;

/**
 * Answers sub-chunk requests.
 *
 * <p>A reply is built and sent in one step on the tick thread, so block updates sent later always reach the client
 * after it. The client replaces a whole section with the reply, so a reply built earlier would undo newer updates.
 */
@Log4j2
@UtilityClass
public class SubChunkEncoder {

    /**
     * Answers a sub-chunk request from a player.
     */
    public void respond(CloudPlayer player, SubChunkRequestPacket request) {
        TickThread.ensureTickThread("Answering a sub-chunk request");
        CloudLevel level = player.getLevel();
        if (request.getDimension() != level.getDimension()) {
            return;
        }

        List<RequestedSection> requested = readSections(level, request);
        send(player, encode(request, requested), requested);
    }

    private List<RequestedSection> readSections(CloudLevel level, SubChunkRequestPacket request) {
        Vector3i center = request.getSubChunkPosition();
        int minSectionY = level.getMinSectionY();
        int maxSectionY = minSectionY + level.getSectionsCount() - 1;
        Long2ObjectMap<int[]> highestBlocks = new Long2ObjectOpenHashMap<>();
        List<RequestedSection> requested = new ArrayList<>(request.getPositionOffsets().size());

        for (Vector3i offset : request.getPositionOffsets()) {
            int sectionY = center.getY() + offset.getY();
            int chunkX = center.getX() + offset.getX();
            int chunkZ = center.getZ() + offset.getZ();
            if (sectionY < minSectionY || sectionY > maxSectionY) {
                requested.add(RequestedSection.unanswered(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.INDEX_OUT_OF_BOUNDS));
                continue;
            }

            LevelChunk chunk = level.getLoadedChunk(chunkX, chunkZ);
            if (chunk == null) {
                requested.add(RequestedSection.unanswered(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.CHUNK_NOT_FOUND));
                continue;
            }

            int[] highest = highestBlocks.computeIfAbsent(chunk.getKey(), ignored -> highestBlocks(chunk));
            LevelChunkSection section = chunk.getSection(sectionY - minSectionY);
            if (section == null || section.isEmpty()) {
                requested.add(new RequestedSection(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.SUCCESS_ALL_AIR, highest, null, Map.of(), List.of()));
                continue;
            }

            int minBlockY = sectionY << 4;
            int maxBlockY = minBlockY + 15;
            Set<? extends BlockEntity> blockEntities = chunk.getBlockEntities();
            requested.add(new RequestedSection(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.SUCCESS, highest,
                    section, clientStates(blockEntities, minBlockY, maxBlockY),
                    blockEntityTags(blockEntities, minBlockY, maxBlockY))
            );
        }

        return requested;
    }

    /**
     * Returns the highest block of each column, indexed {@code (z << 4) | x}, below the level's lowest y when the
     * column is empty.
     */
    private int[] highestBlocks(LevelChunk chunk) {
        int[] byColumn = chunk.getHighestBlocks();
        int[] highest = new int[256];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                highest[(z << 4) | x] = byColumn[(x << 4) | z];
            }
        }
        return highest;
    }

    private Map<Integer, BlockState> clientStates(Set<? extends BlockEntity> blockEntities, int minY, int maxY) {
        Map<Integer, BlockState> shown = new HashMap<>();
        for (BlockEntity blockEntity : blockEntities) {
            Vector3i position = blockEntity.getPosition();
            if (position.getY() < minY || position.getY() > maxY || !(blockEntity instanceof BaseBlockEntity entity) || entity.isClosed()) {
                continue;
            }

            BlockState state = entity.getClientBlockState();
            if (state != null) {
                shown.put(LevelChunkSection.blockIndex(position.getX() & 0xf, position.getY() & 0xf, position.getZ() & 0xf), state);
            }
        }

        return shown;
    }

    private List<NbtMap> blockEntityTags(Set<? extends BlockEntity> blockEntities, int minY, int maxY) {
        List<NbtMap> tags = new ArrayList<>(0);
        for (BlockEntity blockEntity : blockEntities) {
            int y = blockEntity.getPosition().getY();
            if (y >= minY && y <= maxY && blockEntity instanceof BaseBlockEntity entity) {
                tags.add(entity.getChunkTag());
            }
        }
        return tags;
    }

    private SubChunkPacket encode(SubChunkRequestPacket request, List<RequestedSection> requested) {
        List<SubChunkData> sections = new ArrayList<>(requested.size());
        SubChunkPacket response = new SubChunkPacket();
        response.setDimension(request.getDimension());
        response.setCenterPosition(request.getSubChunkPosition());
        response.setSubChunks(sections);

        try {
            for (RequestedSection section : requested) {
                sections.add(encode(section));
            }
        } catch (Throwable failure) {
            response.release();
            throw failure;
        }

        return response;
    }

    private SubChunkData encode(RequestedSection requested) {
        SubChunkData data = new SubChunkData();
        data.setPosition(requested.offset());
        data.setResult(requested.result());
        if (requested.highestBlocks() == null) {
            data.setHeightMapType(HeightMapDataType.NO_DATA);
            data.setRenderHeightMapType(HeightMapDataType.NO_DATA);
            return data;
        }

        writeHeightMap(data, requested.highestBlocks(), requested.sectionY());
        LevelChunkSection section = requested.section();
        if (section != null) {
            data.setData(encodeSection(section, requested));
        }

        return data;
    }

    /**
     * Writes where the highest block of each column sits relative to the section.
     */
    private void writeHeightMap(SubChunkData data, int[] highestBlocks, int sectionY) {
        byte[] heightMap = new byte[256];
        boolean allHigher = true;
        boolean allLower = true;
        for (int column = 0; column < 256; column++) {
            int highestY = highestBlocks[column];
            int highestSection = highestY < 0 ? Integer.MIN_VALUE : highestY >> 4;
            if (highestSection > sectionY) {
                heightMap[column] = 16;
                allLower = false;
            } else if (highestSection < sectionY) {
                heightMap[column] = -1;
                allHigher = false;
            } else {
                heightMap[column] = (byte) (highestY & 0xf);
                allHigher = false;
                allLower = false;
            }
        }

        HeightMapDataType type = allHigher ? HeightMapDataType.TOO_HIGH : allLower ? HeightMapDataType.TOO_LOW : HeightMapDataType.HAS_DATA;
        data.setHeightMapType(type);
        if (type == HeightMapDataType.HAS_DATA) {
            data.setHeightMapData(Unpooled.wrappedBuffer(heightMap));
            data.setRenderHeightMapType(HeightMapDataType.COPIED);
        } else {
            data.setRenderHeightMapType(type);
        }
    }

    private ByteBuf encodeSection(LevelChunkSection section, RequestedSection requested) {
        ByteBuf buffer = ByteBufAllocator.DEFAULT.ioBuffer();
        try {
            section.writeToNetwork(buffer, requested.sectionY(), requested.clientStates());
            if (!requested.blockEntities().isEmpty()) {
                try (ByteBufOutputStream stream = new ByteBufOutputStream(buffer);
                     NBTOutputStream nbt = NbtUtils.createNetworkWriter(stream)) {
                    for (NbtMap tag : requested.blockEntities()) {
                        nbt.writeTag(tag);
                    }
                } catch (IOException exception) {
                    log.error("Unable to encode the block entities of sub-chunk ({}, {}, {})", requested.chunkX(), requested.sectionY(), requested.chunkZ(), exception);
                }
            }
            return buffer;
        } catch (Throwable failure) {
            buffer.release();
            throw failure;
        }
    }

    private void send(CloudPlayer player, SubChunkPacket response, List<RequestedSection> requested) {
        if (!player.sendPacket(response)) {
            response.release();
            return;
        }

        Long2IntMap served = new Long2IntOpenHashMap();
        for (RequestedSection section : requested) {
            if (section.result() == SubChunkRequestResult.SUCCESS || section.result() == SubChunkRequestResult.SUCCESS_ALL_AIR) {
                served.mergeInt(LevelChunk.key(section.chunkX(), section.chunkZ()), 1, Integer::sum);
            }
        }

        for (Long2IntMap.Entry entry : served.long2IntEntrySet()) {
            player.recordSubChunkServed(LevelChunk.fromKeyX(entry.getLongKey()), LevelChunk.fromKeyZ(entry.getLongKey()), entry.getIntValue());
        }
    }

    /**
     * What was read for one requested section. Requests that cannot be answered carry no height map.
     */
    private record RequestedSection(Vector3i offset, int chunkX, int chunkZ, int sectionY, SubChunkRequestResult result,
                                    int @Nullable [] highestBlocks, @Nullable LevelChunkSection section,
                                    Map<Integer, BlockState> clientStates, List<NbtMap> blockEntities) {

        private static RequestedSection unanswered(Vector3i offset, int chunkX, int chunkZ, int sectionY, SubChunkRequestResult result) {
            return new RequestedSection(offset, chunkX, chunkZ, sectionY, result, null, null, Map.of(), List.of());
        }
    }
}
