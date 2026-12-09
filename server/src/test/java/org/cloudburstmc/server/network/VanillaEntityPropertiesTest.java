package org.cloudburstmc.server.network;

import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.entity.IntEntityProperty;
import org.cloudburstmc.protocol.bedrock.packet.SyncEntityPropertyPacket;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VanillaEntityPropertiesTest {

    @Test
    void eggClimateValuesComeFromTheCapturedSchema() {
        assertEquals(new IntEntityProperty(0, 0), VanillaEntityProperties.enumValue(EntityTypes.EGG, "minecraft:climate_variant", "temperate"));
        assertEquals(new IntEntityProperty(0, 1), VanillaEntityProperties.enumValue(EntityTypes.EGG, "minecraft:climate_variant", "warm"));
        assertEquals(new IntEntityProperty(0, 2), VanillaEntityProperties.enumValue(EntityTypes.EGG, "minecraft:climate_variant", "cold"));
    }

    @Test
    void chickenSoundPropertiesFollowTheClimateProperty() {
        assertEquals(new IntEntityProperty(1, 0), VanillaEntityProperties.enumValue(EntityTypes.CHICKEN, "minecraft:sound_variant", "default"));
    }

    @Test
    void loginAdvertisesTheEggPropertyDefinition() {
        SyncEntityPropertyPacket packet = VanillaEntityProperties.createPackets().stream()
                .filter(value -> value.getData().getString("type").equals("minecraft:egg")).findFirst().orElseThrow();

        assertEquals("minecraft:climate_variant", packet.getData().getList("properties", NbtType.COMPOUND)
                .getFirst().getString("name"));
    }

    @Test
    void invalidValuesAreRejectedInsteadOfSilentlyChangingVariants() {
        assertThrows(IllegalArgumentException.class,
                () -> VanillaEntityProperties.enumValue(EntityTypes.EGG, "minecraft:climate_variant", "unknown"));
    }
}
