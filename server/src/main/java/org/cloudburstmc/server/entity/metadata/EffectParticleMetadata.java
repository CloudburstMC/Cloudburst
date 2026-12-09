package org.cloudburstmc.server.entity.metadata;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.server.network.NetworkUtils;

import java.util.Collection;
import java.util.Comparator;

@UtilityClass
public class EffectParticleMetadata {

    public static long encode(Collection<PotionEffect> effects) {
        long packed = 0;
        for (PotionEffect effect : effects.stream().filter(PotionEffect::hasParticles)
                .sorted(Comparator.comparingInt(value -> Byte.toUnsignedInt(NetworkUtils.effectToNetwork(value.getType()))))
                .limit(8).toList()) {
            int id = Byte.toUnsignedInt(NetworkUtils.effectToNetwork(effect.getType()));
            if (id > 63) {
                throw new IllegalArgumentException("Effect ID cannot be represented in particle metadata: " + id);
            }

            packed = (packed << 7) | (id << 1) | (effect.isAmbient() ? 1 : 0);
        }

        return packed;
    }
}
