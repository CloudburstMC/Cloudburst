package org.cloudburstmc.server.item.serializer;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.api.util.data.FireworkData.Explosion;
import org.cloudburstmc.api.util.data.FireworkData.Shape;
import org.cloudburstmc.nbt.NbtMap;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes one firework explosion, for rockets and firework stars.
 */
@UtilityClass
public class FireworkExplosionCodec {

    public static NbtMap encode(Explosion explosion) {
        return NbtMap.builder()
                .putByte("FireworkType", explosion.shape().networkId())
                .putByteArray("FireworkColor", palette(explosion.colors()))
                .putByteArray("FireworkFade", palette(explosion.fades()))
                .putBoolean("FireworkFlicker", explosion.flicker())
                .putBoolean("FireworkTrail", explosion.trail())
                .build();
    }

    public static Explosion decode(NbtMap tag, int customColor) {
        return new Explosion(
                palette(tag.getByteArray("FireworkColor")),
                palette(tag.getByteArray("FireworkFade")),
                tag.getByte("FireworkFlicker", (byte) 0) != 0,
                tag.getByte("FireworkTrail", (byte) 0) != 0,
                Shape.fromNetworkId(tag.getByte("FireworkType", (byte) 0)),
                customColor);
    }

    private static byte[] palette(List<DyeColor> colors) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(colors.size());
        colors.forEach(color -> bytes.write(color.getDyeData()));
        return bytes.toByteArray();
    }

    private static List<DyeColor> palette(byte[] bytes) {
        List<DyeColor> colors = new ArrayList<>(bytes.length);
        for (byte data : bytes) {
            colors.add(DyeColor.getByDyeData(data));
        }

        return List.copyOf(colors);
    }
}
