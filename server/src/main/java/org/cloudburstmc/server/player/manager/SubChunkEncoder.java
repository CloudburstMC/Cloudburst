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
 * <p>The requested sections are copied on the tick thread, which is cheap because a copy shares its storage until
 * the section changes. The copies are encoded on the chunk workers, and the reply is sent on the tick thread, where
 * the player's chunk loader records the sections as served. A reply is dropped when its player left the level in
 * between.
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

        List<SectionCopy> copies = copySections(level, request);
        level.runOnWorkers(() -> {
            SubChunkPacket response = encode(request, copies);
            level.executeOnTick(() -> send(player, level, response, copies));
        }).whenComplete((ignored, failure) -> {
            if (failure != null) {
                log.error("Unable to encode sub-chunks for {}", player.getName(), failure);
            }
        });
    }

    private List<SectionCopy> copySections(CloudLevel level, SubChunkRequestPacket request) {
        Vector3i center = request.getSubChunkPosition();
        int minSectionY = level.getMinSectionY();
        int maxSectionY = minSectionY + level.getSectionsCount() - 1;
        Long2ObjectMap<int[]> highestBlocks = new Long2ObjectOpenHashMap<>();
        List<SectionCopy> copies = new ArrayList<>(request.getPositionOffsets().size());

        for (Vector3i offset : request.getPositionOffsets()) {
            int sectionY = center.getY() + offset.getY();
            int chunkX = center.getX() + offset.getX();
            int chunkZ = center.getZ() + offset.getZ();
            if (sectionY < minSectionY || sectionY > maxSectionY) {
                copies.add(SectionCopy.unanswered(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.INDEX_OUT_OF_BOUNDS));
                continue;
            }

            LevelChunk chunk = level.getLoadedChunk(chunkX, chunkZ);
            if (chunk == null) {
                copies.add(SectionCopy.unanswered(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.CHUNK_NOT_FOUND));
                continue;
            }

            int[] highest = highestBlocks.computeIfAbsent(chunk.getKey(), ignored -> highestBlocks(chunk));
            LevelChunkSection section = chunk.getSection(sectionY - minSectionY);
            if (section == null || section.isEmpty()) {
                copies.add(new SectionCopy(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.SUCCESS_ALL_AIR, highest, null, Map.of(), List.of()));
                continue;
            }

            int minBlockY = sectionY << 4;
            int maxBlockY = minBlockY + 15;
            Set<? extends BlockEntity> blockEntities = chunk.getBlockEntities();
            copies.add(new SectionCopy(offset, chunkX, chunkZ, sectionY, SubChunkRequestResult.SUCCESS, highest,
                    section.copy(), clientStates(blockEntities, minBlockY, maxBlockY),
                    blockEntityTags(blockEntities, minBlockY, maxBlockY))
            );
        }

        return copies;
    }

    private SubChunkPacket encode(SubChunkRequestPacket request, List<SectionCopy> copies) {
        List<SubChunkData> sections = new ArrayList<>(copies.size());
        SubChunkPacket response = new SubChunkPacket();
        response.setDimension(request.getDimension());
        response.setCenterPosition(request.getSubChunkPosition());
        response.setSubChunks(sections);

        try {
            for (SectionCopy copy : copies) {
                sections.add(encode(copy));
            }
        } catch (Throwable failure) {
            response.release();
            throw failure;
        }

        return response;
    }

    private SubChunkData encode(SectionCopy copy) {
        SubChunkData data = new SubChunkData();
        data.setPosition(copy.offset());
        data.setResult(copy.result());
        if (copy.highestBlocks() == null) {
            data.setHeightMapType(HeightMapDataType.NO_DATA);
            data.setRenderHeightMapType(HeightMapDataType.NO_DATA);
            return data;
        }

        writeHeightMap(data, copy.highestBlocks(), copy.sectionY());
        LevelChunkSection section = copy.section();
        if (section != null) {
            data.setData(encodeSection(section, copy));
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

    private ByteBuf encodeSection(LevelChunkSection section, SectionCopy copy) {
        ByteBuf buffer = ByteBufAllocator.DEFAULT.ioBuffer();
        try {
            section.writeToNetwork(buffer, copy.sectionY(), copy.clientStates());
            if (!copy.blockEntities().isEmpty()) {
                try (ByteBufOutputStream stream = new ByteBufOutputStream(buffer);
                     NBTOutputStream nbt = NbtUtils.createNetworkWriter(stream)) {
                    for (NbtMap tag : copy.blockEntities()) {
                        nbt.writeTag(tag);
                    }
                } catch (IOException exception) {
                    log.error("Unable to encode the block entities of sub-chunk ({}, {}, {})", copy.chunkX(), copy.sectionY(), copy.chunkZ(), exception);
                }
            }
            return buffer;
        } catch (Throwable failure) {
            buffer.release();
            throw failure;
        }
    }

    private void send(CloudPlayer player, CloudLevel level, SubChunkPacket response, List<SectionCopy> copies) {
        if (player.getLevel() != level || !player.sendPacket(response)) {
            response.release();
            return;
        }

        Long2IntMap served = new Long2IntOpenHashMap();
        for (SectionCopy copy : copies) {
            if (copy.result() == SubChunkRequestResult.SUCCESS || copy.result() == SubChunkRequestResult.SUCCESS_ALL_AIR) {
                served.mergeInt(LevelChunk.key(copy.chunkX(), copy.chunkZ()), 1, Integer::sum);
            }
        }

        for (Long2IntMap.Entry entry : served.long2IntEntrySet()) {
            player.recordSubChunkServed(LevelChunk.fromKeyX(entry.getLongKey()), LevelChunk.fromKeyZ(entry.getLongKey()), entry.getIntValue());
        }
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

    /**
     * What the tick thread gathered for one requested section. Requests that cannot be answered carry no height map.
     */
    private record SectionCopy(Vector3i offset, int chunkX, int chunkZ, int sectionY, SubChunkRequestResult result,
                               int @Nullable [] highestBlocks, @Nullable LevelChunkSection section,
                               Map<Integer, BlockState> clientStates, List<NbtMap> blockEntities) {

        private static SectionCopy unanswered(Vector3i offset, int chunkX, int chunkZ, int sectionY, SubChunkRequestResult result) {
            return new SectionCopy(offset, chunkX, chunkZ, sectionY, result, null, null, Map.of(), List.of());
        }
    }
}
