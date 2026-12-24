package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.EntityInsideBlockHandler;
import org.cloudburstmc.api.block.component.FertilizeBlockHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.block.component.TickBlockHandler;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.BlockGrowth;

import java.util.random.RandomGenerator;

@UtilityClass
public class CropBlockHandlers {

    private static final int SURVIVAL_LIGHT = 8;

    public static final SurviveBlockHandler CAN_SURVIVE = block -> hasLight(block, SURVIVAL_LIGHT) && block.getRelativeState(0, -1, 0).is(BlockTags.SUPPORTS_CROPS);

    public static final TickBlockHandler ON_RANDOM_TICK = (block, random) -> growNaturally(block, block, random);

    public static final FertilizeBlockHandler FERTILIZE = (block, _, random) -> {
        CropGrowth growth = block.requireComponent(BlockComponents.CROP_GROWTH);
        if (growth.fertilizer() == null || growth.isMature(block.getState())) {
            return FertilizationResult.none();
        }

        int stage = fertilizedStage(block, growth, random);
        return stage == growth.getStage(block.getState()) ? FertilizationResult.unchanged() : BlockGrowth.fertilize(block, growth.withStage(block.getState(), stage));
    };

    /**
     * Lets ravagers trample the crop while mob griefing is enabled.
     */
    public static final EntityInsideBlockHandler ON_ENTITY_INSIDE = (block, entity, _) -> {
        Level level = block.getLevel();
        if (entity.getType() != EntityTypes.RAVAGER || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            return;
        }

        EntityChangeBlockEvent event = new EntityChangeBlockEvent(entity, block, BlockStates.AIR);
        level.getServer().getEventManager().fire(event);
        if (!event.cancellation().isCancelled() && level.getBlockState(block.getPosition()) == block.getState()) {
            level.breakBlock(block.getPosition(), ItemStack.EMPTY, null, true);
        }
    };

    public static boolean growNaturally(Block block, Block lightSource, RandomGenerator random) {
        CropGrowth growth = block.requireComponent(BlockComponents.CROP_GROWTH);
        BlockState state = block.getState();
        if (growth.isMature(state) || !hasLight(lightSource, growth.minimumLight()) || !passesGrowthChance(block, growth, random)) {
            return false;
        }

        return BlockGrowth.grow(block, growth.withStage(state, growth.getStage(state) + 1), BlockUpdateFlags.CLIENTS);
    }

    public static int fertilizedStage(Block block, CropGrowth growth, RandomGenerator random) {
        int stage = growth.getStage(block.getState());
        CropGrowth.Fertilizer fertilizer = growth.fertilizer();
        if (fertilizer == null || random.nextFloat() >= fertilizer.chance()) {
            return stage;
        }

        int added = random.nextInt(fertilizer.minimumStages(), fertilizer.maximumStages() + 1);
        return Math.min(stage + added, growth.getLastStage());
    }

    public static boolean hasLight(Block block, int minimum) {
        return Math.max(block.getSkyLight(), block.getBlockLight()) >= minimum;
    }

    public static boolean passesGrowthChance(Block block, CropGrowth growth, RandomGenerator random) {
        return random.nextFloat() < growth.chance() && (!growth.dependsOnSoil() || random.nextInt((int) (25 / soilSpeed(block)) + 1) == 0);
    }

    private static float soilSpeed(Block block) {
        float speed = 1;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                float soil = soilValue(loadedState(block, x, -1, z));
                speed += x == 0 && z == 0 ? soil : soil / 4;
            }
        }

        return isCrowded(block) ? speed / 2 : speed;
    }

    private static float soilValue(BlockState soil) {
        if (!soil.is(BlockTags.GROWS_CROPS)) {
            return 0;
        }

        boolean hydrated = soil.getTraits().containsKey(BlockTraits.MOISTURIZED_AMOUNT) && soil.ensureTrait(BlockTraits.MOISTURIZED_AMOUNT) > 0;
        return hydrated ? 3 : 1;
    }

    private static boolean isCrowded(Block block) {
        boolean alongX = isSameCrop(block, Direction.WEST.getUnitVector()) || isSameCrop(block, Direction.EAST.getUnitVector());
        boolean alongZ = isSameCrop(block, Direction.NORTH.getUnitVector()) || isSameCrop(block, Direction.SOUTH.getUnitVector());
        return alongX && alongZ
                || isSameCrop(block, Vector3i.from(-1, 0, -1)) || isSameCrop(block, Vector3i.from(1, 0, -1))
                || isSameCrop(block, Vector3i.from(1, 0, 1)) || isSameCrop(block, Vector3i.from(-1, 0, 1));
    }

    private static boolean isSameCrop(Block block, Vector3i offset) {
        return loadedState(block, offset.getX(), offset.getY(), offset.getZ()).getType() == block.getState().getType();
    }

    private static BlockState loadedState(Block block, int x, int y, int z) {
        Block neighbor = block.getLevel().getLoadedBlock(block.getPosition().add(x, y, z));
        return neighbor == null ? BlockStates.AIR : neighbor.getState();
    }
}
