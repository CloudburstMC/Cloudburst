package org.cloudburstmc.server.potion;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.network.NetworkUtils;

import static java.util.Objects.requireNonNull;

/**
 * Reads potion-effect numeric fields across NBT widths and writes their canonical tag types.
 */
@UtilityClass
public class PotionEffectDataSerializer {

    private static final String TAG_AMBIENT = "Ambient";
    private static final String TAG_AMPLIFIER = "Amplifier";
    private static final String TAG_DURATION = "Duration";
    private static final String TAG_ID = "Id";
    private static final String TAG_SHOW_PARTICLES = "ShowParticles";

    public static PotionEffect deserialize(NbtMap tag) {
        requireNonNull(tag, "tag");
        return new PotionEffect(
                NetworkUtils.effectFromNetwork(number(tag, TAG_ID).byteValue()),
                number(tag, TAG_DURATION).intValue(),
                Byte.toUnsignedInt(number(tag, TAG_AMPLIFIER).byteValue()),
                number(tag, TAG_AMBIENT).intValue() != 0,
                number(tag, TAG_SHOW_PARTICLES).intValue() != 0);
    }

    public static NbtMap serialize(PotionEffect effect) {
        requireNonNull(effect, "effect");
        return NbtMap.builder()
                .putByte(TAG_ID, NetworkUtils.effectToNetwork(effect.getType()))
                .putByte(TAG_AMPLIFIER, (byte) effect.getAmplifier())
                .putInt(TAG_DURATION, effect.getDuration())
                .putBoolean(TAG_AMBIENT, effect.isAmbient())
                .putBoolean(TAG_SHOW_PARTICLES, effect.hasParticles())
                .build();
    }

    private static Number number(NbtMap tag, String key) {
        Object value = tag.get(key);
        return value instanceof Number number ? number : 0;
    }
}
