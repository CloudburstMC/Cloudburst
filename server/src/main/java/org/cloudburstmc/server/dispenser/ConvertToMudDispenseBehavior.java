package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTags;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.particle.ParticleTypes;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.random.RandomGenerator;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ConvertToMudDispenseBehavior implements DispenseBehavior {

    public static final ConvertToMudDispenseBehavior INSTANCE = new ConvertToMudDispenseBehavior();

    private static final int SPLASHES = 5;

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        if (dispensed.getOrDefault(ItemDataComponents.POTION_TYPE, PotionTypes.WATER) != PotionTypes.WATER) {
            return DispenseResult.failure();
        }

        CloudLevel level = source.level();
        Vector3i target = source.target();
        if (!level.getBlockState(target).is(BlockTags.CONVERTIBLE_TO_MUD)) {
            return DispenseResult.failure();
        }

        if (DispenseEvents.handled(source, this, target, dispensed)) {
            return DispenseResult.success(dispensed);
        }

        RandomGenerator random = level.getRandom();
        Vector3f top = source.pos().toFloat().add(0, 1, 0);
        for (int i = 0; i < SPLASHES; i++) {
            level.spawnParticle(ParticleTypes.WATER_SPLASH, top.add(random.nextFloat(), 0, random.nextFloat()));
        }

        level.playSound(source.pos(), SoundTypes.BOTTLE_EMPTY);
        level.sendGameEvent(GameEvents.FLUID_PLACE, source.pos(), GameEventContext.EMPTY);
        level.setBlockState(target, BlockStates.MUD);
        return DispenseBehavior.consumeWithRemainder(source, dispensed, ItemStack.from(ItemTypes.GLASS_BOTTLE));
    }
}
