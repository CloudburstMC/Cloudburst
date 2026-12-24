package org.cloudburstmc.server.registry;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.BlockLootHandler;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.component.ComponentBuilder;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.server.block.component.*;

import java.util.List;

import static org.cloudburstmc.api.block.BlockTypes.*;

/**
 * Defines how crops grow and what they drop.
 */
@UtilityClass
public class VanillaCrops {

    private static final CropGrowth.Fertilizer SEVERAL_STAGES = new CropGrowth.Fertilizer(1, 2, 5);
    private static final CropGrowth.Fertilizer ONE_STAGE = new CropGrowth.Fertilizer(1, 1, 1);
    private static final CropGrowth.Fertilizer USUALLY_ONE_STAGE = new CropGrowth.Fertilizer(0.75f, 1, 1);

    private static final CropGrowth EIGHT_STAGES = new CropGrowth(BlockTraits.GROWTH, List.of(0, 1, 2, 3, 4, 5, 6, 7), null, 1, true, 9, SEVERAL_STAGES);
    private static final CropGrowth BEETROOT_STAGES = new CropGrowth(BlockTraits.GROWTH, List.of(0, 3, 4, 7), null, 2 / 3f, true, 9, USUALLY_ONE_STAGE);
    private static final CropGrowth TORCHFLOWER_STAGES = new CropGrowth(BlockTraits.GROWTH, List.of(0, 1), TORCHFLOWER.getDefaultState(), 2 / 3f, true, 9, ONE_STAGE);
    private static final CropGrowth PITCHER_STAGES = new CropGrowth(BlockTraits.GROWTH, List.of(0, 1, 2, 3, 4), null, 1, true, 8, ONE_STAGE);
    private static final CropGrowth COCOA_STAGES = new CropGrowth(BlockTraits.AGE_2, List.of(0, 1, 2), null, 0.2f, false, 0, ONE_STAGE);
    private static final CropGrowth NETHER_WART_STAGES = new CropGrowth(BlockTraits.AGE_3, List.of(0, 1, 2, 3), null, 0.1f, false, 0, null);
    private static final CropGrowth SWEET_BERRY_STAGES = new CropGrowth(BlockTraits.GROWTH, List.of(0, 1, 2, 3), null, 0.2f, false, 9, ONE_STAGE);

    public static void configure(CloudBlockRegistry registry) {
        configureFarmlandCrop(registry, WHEAT, EIGHT_STAGES, VanillaBlockLoot.crop(ItemTypes.WHEAT, ItemTypes.WHEAT_SEEDS));
        configureFarmlandCrop(registry, CARROTS, EIGHT_STAGES, VanillaBlockLoot.crop(ItemTypes.CARROT, ItemTypes.CARROT));
        configureFarmlandCrop(registry, POTATOES, EIGHT_STAGES, VanillaBlockLoot.potatoes());
        configureFarmlandCrop(registry, BEETROOT, BEETROOT_STAGES, VanillaBlockLoot.crop(ItemTypes.BEETROOT, ItemTypes.BEETROOT_SEEDS));
        configureFarmlandCrop(registry, TORCHFLOWER_CROP, TORCHFLOWER_STAGES, VanillaBlockLoot.torchflowerCrop());

        configureStem(registry, MELON_STEM, MELON_BLOCK, ItemTypes.MELON_SEEDS);
        configureStem(registry, PUMPKIN_STEM, PUMPKIN, ItemTypes.PUMPKIN_SEEDS);

        configureCrop(registry, PITCHER_CROP, PITCHER_STAGES)
                .set(BlockComponents.CAN_SURVIVE, PitcherCropBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, PitcherCropBlockHandlers.ON_NEIGHBOUR_CHANGED)
                .set(BlockComponents.ON_DESTROY, VegetationBlockHandlers.DOUBLE_PLANT_DESTROY)
                .set(BlockComponents.ON_ENTITY_INSIDE, CropBlockHandlers.ON_ENTITY_INSIDE)
                .set(BlockComponents.ON_RANDOM_TICK, PitcherCropBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.FERTILIZE, PitcherCropBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.pitcherCrop());

        configureCrop(registry, COCOA, COCOA_STAGES)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, CocoaBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, CocoaBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.UPDATE_SHAPE, CocoaBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.cocoa());

        SurviveBlockHandler netherWartSurvival = VegetationBlockHandlers.supportedBy(BlockTags.SUPPORTS_NETHER_WART);
        configureCrop(registry, NETHER_WART, NETHER_WART_STAGES)
                .set(BlockComponents.CAN_SURVIVE, netherWartSurvival)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.checkSurvival(netherWartSurvival))
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.netherWart());

        configureCrop(registry, SWEET_BERRY_BUSH, SWEET_BERRY_STAGES)
                .set(BlockComponents.ON_RANDOM_TICK, VegetationBlockHandlers.SWEET_BERRY_BUSH_RANDOM_TICK)
                .set(BlockComponents.FERTILIZE, VegetationBlockHandlers.SWEET_BERRY_BUSH_FERTILIZE);
    }

    private static void configureFarmlandCrop(CloudBlockRegistry registry, BlockType type, CropGrowth growth, BlockLootHandler loot) {
        configureCrop(registry, type, growth)
                .set(BlockComponents.CAN_SURVIVE, CropBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.checkSurvival(CropBlockHandlers.CAN_SURVIVE))
                .set(BlockComponents.ON_ENTITY_INSIDE, CropBlockHandlers.ON_ENTITY_INSIDE)
                .set(BlockComponents.GET_LOOT, loot);
    }

    private static void configureStem(CloudBlockRegistry registry, BlockType stem, BlockType fruit, ItemType seed) {
        configureCrop(registry, stem, EIGHT_STAGES)
                .set(BlockComponents.STEM_FRUIT, fruit)
                .set(BlockComponents.RESOLVE_PLACEMENT_STATE, StemBlockHandlers.RESOLVE_PLACEMENT_STATE)
                .set(BlockComponents.CAN_SURVIVE, StemBlockHandlers.CAN_SURVIVE)
                .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.checkSurvival(StemBlockHandlers.CAN_SURVIVE))
                .set(BlockComponents.UPDATE_SHAPE, StemBlockHandlers.UPDATE_SHAPE)
                .set(BlockComponents.ON_RANDOM_TICK, StemBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.FERTILIZE, StemBlockHandlers.FERTILIZE)
                .set(BlockComponents.GET_LOOT, VanillaBlockLoot.stem(seed));
    }

    private static ComponentBuilder configureCrop(CloudBlockRegistry registry, BlockType type, CropGrowth growth) {
        return registry.configure(type)
                .set(BlockComponents.CROP_GROWTH, growth)
                .set(BlockComponents.CAN_RANDOM_TICK, true)
                .set(BlockComponents.ON_RANDOM_TICK, CropBlockHandlers.ON_RANDOM_TICK)
                .set(BlockComponents.FERTILIZE, CropBlockHandlers.FERTILIZE);
    }
}
