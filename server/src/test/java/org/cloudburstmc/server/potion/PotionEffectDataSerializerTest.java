package org.cloudburstmc.server.potion;

import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.network.NetworkUtils;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PotionEffectDataSerializerTest {

    @Test
    void numericTagWidthsDoNotChangeTheRestoredEffect() {
        byte id = NetworkUtils.effectToNetwork(EffectTypes.SPEED);
        for (Number value : List.<Number>of(id, (short) id, (int) id, (long) id, (float) id, (double) id)) {
            NbtMapBuilder input = NbtMap.builder()
                    .putInt("Amplifier", 2)
                    .putShort("Duration", (short) 200)
                    .putInt("Ambient", 1)
                    .putShort("ShowParticles", (short) 0);
            input.put("Id", value);

            PotionEffect effect = PotionEffectDataSerializer.deserialize(input.build());

            assertEquals(new PotionEffect(EffectTypes.SPEED, 200, 2, true, false), effect);

            NbtMap saved = PotionEffectDataSerializer.serialize(effect);
            assertInstanceOf(Byte.class, saved.get("Id"));
            assertInstanceOf(Byte.class, saved.get("Amplifier"));
            assertInstanceOf(Integer.class, saved.get("Duration"));
            assertInstanceOf(Byte.class, saved.get("Ambient"));
            assertInstanceOf(Byte.class, saved.get("ShowParticles"));
        }
    }

    @Test
    void absentOptionalFieldsKeepTheirDefaults() {
        NbtMap input = NbtMap.builder()
                .putShort("Id", NetworkUtils.effectToNetwork(EffectTypes.SPEED))
                .build();

        assertEquals(new PotionEffect(EffectTypes.SPEED, 0, 0, false, false),
                PotionEffectDataSerializer.deserialize(input));
    }

    @Test
    void unknownEffectIdsAreStillRejected() {
        NbtMap input = NbtMap.builder().putInt("Id", 0).build();

        assertThrows(IllegalArgumentException.class, () -> PotionEffectDataSerializer.deserialize(input));
    }
}
