package org.cloudburstmc.server.level.chunk;

import io.netty.buffer.ByteBuf;
import org.cloudburstmc.api.level.biome.BiomeTypes;
import org.cloudburstmc.api.level.weather.ClientWeather;
import org.cloudburstmc.api.level.weather.Weather;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.LevelChunkPacket;
import org.cloudburstmc.protocol.common.util.VarInts;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudBiomeRegistry;
import org.cloudburstmc.server.testutil.HeadlessServer;
import org.cloudburstmc.server.testutil.TestPlayer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ClientSnowfallTest {

    @Test
    void playerWeatherOverridesTheLevelUntilItIsReset() {
        CloudLevel level = HeadlessServer.level();
        ClientWeather previous = level.getClientWeather();
        TestPlayer testPlayer = TestPlayer.join("WeatherView", level, Vector3f.from(0.5, 65, 0.5));
        try {
            CloudPlayer player = testPlayer.getPlayer();
            Weather worldWeather = level.getWeather();
            level.setClientWeather(ClientWeather.SNOW);
            assertEquals(ClientWeather.SNOW, player.getEffectiveClientWeather());
            assertEquals(Weather.RAIN, player.getDisplayedWeather());

            player.setClientWeather(ClientWeather.CLEAR);
            assertEquals(Weather.CLEAR, player.getDisplayedWeather());
            assertEquals(ClientWeather.SNOW, level.getClientWeather());
            assertEquals(worldWeather, level.getWeather());

            player.setClientWeather(ClientWeather.INHERIT);
            assertEquals(ClientWeather.SNOW, player.getEffectiveClientWeather());
        } finally {
            testPlayer.leave();
            level.setClientWeather(previous);
        }
    }

    @Test
    void overridesNetworkBiomesWithoutChangingTheChunkOrWorldWeather() {
        CloudLevel level = HeadlessServer.level();
        Weather weather = level.getWeather();
        ClientWeather previous = level.getClientWeather();
        int snowBiome = CloudBiomeRegistry.get().getRuntimeId(BiomeTypes.ICE_PLAINS);

        LevelChunk chunk = new LevelChunk(0, 0, level);
        try {
            int y = level.getMinHeight();
            int savedBiome = chunk.getBiome(0, y, 0);
            assertNotEquals(savedBiome, snowBiome);

            level.setClientWeather(ClientWeather.SNOW);

            assertNetworkBiomes(chunk, level.getSectionsCount(), true, snowBiome);
            assertEquals(savedBiome, chunk.getBiome(0, y, 0));
            assertEquals(weather, level.getWeather());

            assertNetworkBiomes(chunk, level.getSectionsCount(), false, savedBiome);
        } finally {
            level.setClientWeather(previous);
        }
    }

    private static void assertNetworkBiomes(LevelChunk chunk, int sectionCount, boolean snowy, int biome) {
        LevelChunkPacket packet = chunk.createChunkPacket(snowy);
        try {
            ByteBuf data = packet.getData();
            for (int i = 0; i < sectionCount; i++) {
                assertEquals(1, data.readUnsignedByte());
                assertEquals(biome, VarInts.readInt(data));
            }
            assertEquals(0, data.readUnsignedByte());
            assertEquals(0, data.readableBytes());
        } finally {
            packet.release();
        }
    }
}
