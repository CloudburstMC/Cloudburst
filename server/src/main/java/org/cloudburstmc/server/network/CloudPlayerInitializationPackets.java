package org.cloudburstmc.server.network;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.level.weather.Weather;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.ChatRestrictionLevel;
import org.cloudburstmc.protocol.bedrock.data.GamePublishSetting;
import org.cloudburstmc.protocol.bedrock.data.SpawnBiomeType;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.protocol.common.util.OptionalBoolean;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Builds the initial world and registry packets in client initialization order.
 */
@UtilityClass
public class CloudPlayerInitializationPackets {

    public static List<BedrockPacket> create(CloudPlayer player) {
        List<BedrockPacket> packets = new ArrayList<>();
        packets.add(VanillaJigsawStructureNetworkData.createPacket());
        packets.add(VanillaBlockNetworkData.createVoxelShapesPacket());
        packets.add(createStartGame(player));
        packets.addAll(VanillaEntityProperties.createPackets());

        ItemComponentPacket items = new ItemComponentPacket();
        items.getItems().addAll(CloudItemRegistry.get().getPalette().getDefinitions());
        packets.add(items);
        packets.add(VanillaBiomeNetworkData.createPacket());

        AvailableEntityIdentifiersPacket entities = new AvailableEntityIdentifiersPacket();
        entities.setIdentifiers(CloudEntityRegistry.get().getEntityIdentifiersPalette());
        packets.add(entities);

        if (player.isSpectator()) {
            SetPlayerGameTypePacket gameMode = new SetPlayerGameTypePacket();
            gameMode.setGamemode(GameModeNetworkMapping.playerTypeId(player.getGameMode()));
            packets.add(gameMode);
        }

        return List.copyOf(packets);
    }

    private static StartGamePacket createStartGame(CloudPlayer player) {
        CloudServer server = player.getServer();
        CloudLevel level = player.getLevel();
        StartGamePacket packet = new StartGamePacket();
        packet.setUniqueEntityId(player.getUniqueId());
        packet.setRuntimeEntityId(player.getRuntimeId());
        packet.setPlayerGameType(GameModeNetworkMapping.forStartGame(player.getGameMode()));
        packet.setPlayerPosition(player.getPosition());
        packet.setRotation(Vector2f.from(player.getPitch(), player.getYaw()));
        packet.setSeed(-1L);
        packet.setDimensionId(level.getDimension());
        packet.setTrustingPlayers(false);
        packet.setLevelGameType(GameModeNetworkMapping.forStartGame(server.getDefaultGameMode()));
        packet.setDifficulty(server.getDifficulty().getValue());
        packet.setDefaultSpawn(level.getSpawnLocation().toInt());
        packet.setAchievementsDisabled(true);
        packet.setDayCycleStopTime(LevelTimePacketFactory.networkTime(player.getPlayerTime()));
        packet.setCurrentTick(level.getGameTime());

        Weather weather = player.getDisplayedWeather();
        packet.setRainLevel(weather != Weather.CLEAR ? 1.0f : 0.0f);
        packet.setLightningLevel(weather == Weather.THUNDER ? 1.0f : 0.0f);
        packet.setCommandsEnabled(true);
        packet.setMultiplayerGame(true);
        packet.setBroadcastingToLan(true);
        LevelTimePacketFactory.writeGameRules(player, packet.getGamerules());
        packet.setLevelId("");
        packet.setLevelName(level.getName());
        packet.setGeneratorId(1);
        packet.setXblBroadcastMode(GamePublishSetting.PUBLIC);
        packet.setPlatformBroadcastMode(GamePublishSetting.PUBLIC);
        packet.setDefaultPlayerPermission(player.getAbilities().playerPermission());
        packet.setServerChunkTickRange(4);
        packet.setBehaviorPackLocked(false);
        packet.setResourcePackLocked(false);
        packet.setFromLockedWorldTemplate(false);
        packet.setUsingMsaGamertagsOnly(false);
        packet.setFromWorldTemplate(false);
        packet.setWorldTemplateOptionLocked(false);
        packet.setVanillaVersion("*");
        packet.getExperiments().addAll(VanillaExperiments.getEnabled());
        packet.setPremiumWorldTemplateId("00000000-0000-0000-0000-000000000000");
        packet.setMultiplayerCorrelationId("");
        packet.setInventoriesServerAuthoritative(true);
        packet.setRewindHistorySize(server.getConfig().getMovement().getRewindHistorySize());
        packet.setServerAuthoritativeBlockBreaking(true);
        packet.setServerEngine("");
        packet.setPlayerPropertyData(NbtMap.EMPTY);
        packet.setWorldTemplateId(UUID.randomUUID());
        packet.setChatRestrictionLevel(ChatRestrictionLevel.NONE);
        packet.setSpawnBiomeType(SpawnBiomeType.DEFAULT);
        packet.setCustomBiomeName("");
        packet.setEducationProductionId("");
        packet.setForceExperimentalGameplay(OptionalBoolean.empty());
        packet.setServerId("");
        packet.setWorldId("");
        packet.setScenarioId("");
        packet.setOwnerId("");

        packet.getBlockProperties().addAll(VanillaBlockNetworkData.getBlockProperties());
        packet.getBlockProperties().addAll(BlockPalette.INSTANCE.network().customBlockProperties());
        packet.setBlockNetworkIdsHashed(true);
        return packet;
    }
}
