package org.cloudburstmc.server.registry;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.SurviveBlockHandler;
import org.cloudburstmc.api.block.component.TreeGrower;
import org.cloudburstmc.api.level.TreeType;
import org.cloudburstmc.server.block.component.SaplingBlockHandlers;
import org.cloudburstmc.server.block.component.VegetationBlockHandlers;
import org.cloudburstmc.server.level.tree.*;
import org.cloudburstmc.server.level.tree.foliage.*;
import org.cloudburstmc.server.level.tree.trunk.*;

import java.util.List;
import java.util.Map;

import static org.cloudburstmc.api.block.BlockTypes.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class VanillaTreeGrowers {

    private static final TreeConfiguration ACACIA = tree(
            TreeType.ACACIA, new TreeHeight(5, 2, 2),
            BlockStates.ACACIA_LOG, BlockStates.ACACIA_LEAVES,
            new ForkingTrunkPlacer(),
            new AcaciaFoliagePlacer(constant(2), constant(0)),
            TreeClearance.twoLayers(1, 0, 2)
    );

    private static final TreeConfiguration AZALEA_TREE = tree(
            TreeType.AZALEA, new TreeHeight(4, 2, 0),
            BlockStates.OAK_LOG, BlockStates.AZALEA_LEAVES,
            new BendingTrunkPlacer(3, range(1, 2)),
            new RandomSpreadFoliagePlacer(constant(3), constant(0), constant(2), 50),
            TreeClearance.twoLayers(1, 0, 1)
    )
            .toBuilder()
            .soil(DIRT_WITH_ROOTS.getDefaultState())
            .leaves(random -> random.nextInt(4) < 3 ? BlockStates.AZALEA_LEAVES : BlockStates.AZALEA_LEAVES_FLOWERED)
            .build();

    private static final TreeConfiguration BIRCH = blob(
            TreeType.BIRCH, new TreeHeight(5, 2, 0), BlockStates.BIRCH_LOG, BlockStates.BIRCH_LEAVES
    );

    private static final TreeConfiguration CHERRY = tree(
            TreeType.CHERRY, new TreeHeight(7, 1, 0),
            BlockStates.CHERRY_LOG, BlockStates.CHERRY_LEAVES,
            new CherryTrunkPlacer(range(1, 3), range(2, 4), range(-4, -3), range(-1, 0)),
            new CherryFoliagePlacer(constant(4), constant(0), constant(5), 0.25f, 0.5f, 0.16666667f, 0.33333334f),
            TreeClearance.twoLayers(1, 0, 2)
    );

    private static final TreeConfiguration DARK_OAK = tree(
            TreeType.DARK_OAK, new TreeHeight(6, 2, 1),
            BlockStates.DARK_OAK_LOG, BlockStates.DARK_OAK_LEAVES,
            new DarkOakTrunkPlacer(),
            new DarkOakFoliagePlacer(constant(0), constant(0)),
            new TreeClearance(1, 1, 0, 1, 2, -1)
    );

    private static final TreeConfiguration FANCY_OAK = tree(
            TreeType.BIG_TREE, new TreeHeight(3, 11, 0),
            BlockStates.OAK_LOG, BlockStates.OAK_LEAVES,
            new FancyTrunkPlacer(),
            new FancyFoliagePlacer(constant(2), constant(4), 4),
            new TreeClearance(0, 0, 0, 0, 0, 4)
    );

    private static final TreeConfiguration JUNGLE = blob(
            TreeType.SMALL_JUNGLE, new TreeHeight(4, 8, 0),
            BlockStates.JUNGLE_LOG, BlockStates.JUNGLE_LEAVES
    );

    private static final TreeConfiguration MANGROVE = mangrove(
            TreeType.MANGROVE, new TreeHeight(2, 1, 4), range(1, 4), range(1, 3), 2
    );

    private static final TreeConfiguration MEGA_JUNGLE = tree(
            TreeType.JUNGLE, new TreeHeight(10, 2, 19),
            BlockStates.JUNGLE_LOG, BlockStates.JUNGLE_LEAVES,
            new MegaJungleTrunkPlacer(),
            new MegaJungleFoliagePlacer(constant(2), constant(0), 2),
            TreeClearance.twoLayers(1, 1, 2)
    )
            .toBuilder()
            .ignoreVines(false)
            .decorators(List.of(TreeDecorators.trunkVines(), TreeDecorators.leafVines(0.25f)))
            .build();

    private static final TreeConfiguration MEGA_PINE = tree(
            TreeType.MEGA_PINE, new TreeHeight(13, 2, 14),
            BlockStates.SPRUCE_LOG, BlockStates.SPRUCE_LEAVES,
            new GiantTrunkPlacer(),
            new MegaPineFoliagePlacer(constant(0), constant(0), range(3, 7)),
            TreeClearance.twoLayers(1, 1, 2)
    )
            .toBuilder()
            .ignoreVines(false)
            .decorators(List.of(TreeDecorators.podzol()))
            .build();

    private static final TreeConfiguration MEGA_SPRUCE = MEGA_PINE.toBuilder()
            .type(TreeType.MEGA_REDWOOD)
            .foliage(new MegaPineFoliagePlacer(constant(0), constant(0), range(13, 17)))
            .build();

    private static final TreeConfiguration OAK = blob(
            TreeType.TREE, new TreeHeight(4, 2, 0), BlockStates.OAK_LOG, BlockStates.OAK_LEAVES
    );

    private static final TreeConfiguration ORANGE_POPLAR = poplar(TreeType.ORANGE_POPLAR, ORANGE_POPLAR_LEAVES.getDefaultState());

    private static final TreeConfiguration PALE_OAK = DARK_OAK.toBuilder()
            .type(TreeType.PALE_OAK)
            .log(PALE_OAK_LOG.getDefaultState())
            .leaves(_ -> PALE_OAK_LEAVES.getDefaultState())
            .build();

    private static final TreeConfiguration RED_POPLAR = poplar(TreeType.RED_POPLAR, RED_POPLAR_LEAVES.getDefaultState());

    private static final TreeConfiguration SPRUCE = tree(
            TreeType.REDWOOD, new TreeHeight(5, 2, 1),
            BlockStates.SPRUCE_LOG, BlockStates.SPRUCE_LEAVES,
            new StraightTrunkPlacer(),
            new SpruceFoliagePlacer(range(2, 3), range(0, 2), range(1, 2)),
            TreeClearance.twoLayers(2, 0, 2)
    );

    private static final TreeConfiguration TALL_MANGROVE = mangrove(
            TreeType.TALL_MANGROVE, new TreeHeight(4, 1, 9), range(1, 6), range(3, 7), 3
    );

    private static final TreeConfiguration YELLOW_POPLAR = poplar(TreeType.YELLOW_POPLAR, YELLOW_POPLAR_LEAVES.getDefaultState());

    private static final Map<BlockType, TreeGrower> GROWERS = Map.ofEntries(
            Map.entry(ACACIA_SAPLING, new ConfiguredTreeGrower(
                    weighted(ACACIA), List.of(), List.of(), ACACIA.height().base(), false
            )),
            Map.entry(AZALEA, azalea()),
            Map.entry(BIRCH_SAPLING, flowering(BIRCH)),
            Map.entry(CHERRY_SAPLING, flowering(CHERRY)),
            Map.entry(DARK_OAK_SAPLING, new ConfiguredTreeGrower(List.of(), weighted(DARK_OAK), List.of(), 0, false)),
            Map.entry(FLOWERING_AZALEA, azalea()),
            Map.entry(JUNGLE_SAPLING, new ConfiguredTreeGrower(
                    weighted(JUNGLE), weighted(MEGA_JUNGLE), List.of(), 4, false
            )),
            Map.entry(MANGROVE_PROPAGULE, new ConfiguredTreeGrower(
                    List.of(new WeightedTree(MANGROVE, 15), new WeightedTree(TALL_MANGROVE, 85)),
                    List.of(),
                    List.of(),
                    2,
                    false
            )),
            Map.entry(OAK_SAPLING, new ConfiguredTreeGrower(
                    List.of(new WeightedTree(OAK, 9), new WeightedTree(FANCY_OAK, 1)),
                    List.of(),
                    List.of(new WeightedTree(withBees(OAK), 9), new WeightedTree(withBees(FANCY_OAK), 1)),
                    4,
                    false
            )),
            Map.entry(PALE_OAK_SAPLING, new ConfiguredTreeGrower(List.of(), weighted(PALE_OAK), List.of(), 0, false)),
            Map.entry(POPLAR_SAPLING, new ConfiguredTreeGrower(
                    List.of(
                            new WeightedTree(RED_POPLAR, 1),
                            new WeightedTree(ORANGE_POPLAR, 1),
                            new WeightedTree(YELLOW_POPLAR, 1)
                    ),
                    List.of(),
                    List.of(),
                    7,
                    false
            )),
            Map.entry(SPRUCE_SAPLING, new ConfiguredTreeGrower(
                    weighted(SPRUCE),
                    List.of(new WeightedTree(MEGA_SPRUCE, 1), new WeightedTree(MEGA_PINE, 1)),
                    List.of(),
                    5,
                    false
            ))
    );

    public static void configure(CloudBlockRegistry registry) {
        GROWERS.forEach((type, grower) -> {
            registry.configure(type).set(BlockComponents.TREE_GROWER, grower);

            if (type == MANGROVE_PROPAGULE) {
                return;
            }

            boolean azalea = type == AZALEA || type == FLOWERING_AZALEA;
            SurviveBlockHandler survival = azalea
                    ? VegetationBlockHandlers.supportedBy(BlockTags.SUPPORTS_AZALEA)
                    : VegetationBlockHandlers.CAN_SURVIVE;

            registry.configure(type)
                    .set(BlockComponents.CAN_SURVIVE, survival)
                    .set(BlockComponents.ON_NEIGHBOUR_CHANGED, VegetationBlockHandlers.checkSurvival(survival))
                    .set(BlockComponents.FERTILIZE, SaplingBlockHandlers.FERTILIZE);

            if (!azalea) {
                registry.configure(type)
                        .set(BlockComponents.CAN_RANDOM_TICK, true)
                        .set(BlockComponents.ON_RANDOM_TICK, SaplingBlockHandlers.ON_RANDOM_TICK);
            }
        });
    }

    private static ConfiguredTreeGrower azalea() {
        return new ConfiguredTreeGrower(weighted(AZALEA_TREE), List.of(), List.of(), 6, true);
    }

    private static TreeConfiguration blob(TreeType type, TreeHeight height, BlockState log, BlockState leaves) {
        return tree(
                type, height, log, leaves,
                new StraightTrunkPlacer(),
                new BlobFoliagePlacer(constant(2), constant(0), 3),
                TreeClearance.twoLayers(1, 0, 1)
        );
    }

    private static TreeIntProvider constant(int value) {
        return new ConstantTreeInt(value);
    }

    private static ConfiguredTreeGrower flowering(TreeConfiguration tree) {
        return new ConfiguredTreeGrower(weighted(tree), List.of(), weighted(withBees(tree)), tree.height().base(), false);
    }

    private static TreeConfiguration mangrove(
            TreeType type, TreeHeight height, TreeIntRange steps, TreeIntRange offset, int clearance) {
        return tree(
                type, height, BlockStates.MANGROVE_LOG, BlockStates.MANGROVE_LEAVES,
                new UpwardsBranchingTrunkPlacer(steps, 0.5f, range(0, 1)),
                new RandomSpreadFoliagePlacer(constant(3), constant(0), constant(2), 70),
                TreeClearance.twoLayers(clearance, 0, 2)
        )
                .toBuilder()
                .roots(new MangroveRootPlacer(offset))
                .trunkGrowThrough(BlockTags.MANGROVE_LOGS_CAN_GROW_THROUGH)
                .decorators(List.of(
                        TreeDecorators.leafVines(0.125f),
                        TreeDecorators.propagules(),
                        TreeDecorators.beeNest(0.01f)
                ))
                .build();
    }

    private static TreeConfiguration poplar(TreeType type, BlockState leaves) {
        WeightedTreeInt radius = new WeightedTreeInt(List.of(
                new WeightedTreeValue(5, 5),
                new WeightedTreeValue(6, 5),
                new WeightedTreeValue(7, 1),
                new WeightedTreeValue(8, 1)
        ));

        return tree(
                type, new TreeHeight(7, 4, 0), POPLAR_LOG.getDefaultState(), leaves,
                new PoplarTrunkPlacer(constant(4), range(1, 4)),
                new PoplarFoliagePlacer(radius, constant(0), range(5, 6), 0.15f),
                TreeClearance.twoLayers(1, 0, 2)
        )
                .toBuilder()
                .decorators(List.of(TreeDecorators.shelfMushrooms(0.4f)))
                .build();
    }

    private static TreeIntRange range(int minimum, int maximum) {
        return new TreeIntRange(minimum, maximum);
    }

    private static TreeConfiguration tree(
            TreeType type, TreeHeight height, BlockState log, BlockState leaves,
            TreeTrunkPlacer trunk, TreeFoliagePlacer foliage, TreeClearance clearance) {
        return TreeConfiguration.builder()
                .type(type)
                .height(height)
                .log(log)
                .leaves(_ -> leaves)
                .trunk(trunk)
                .foliage(foliage)
                .clearance(clearance)
                .ignoreVines(true)
                .decorators(List.of())
                .build();
    }

    private static List<WeightedTree> weighted(TreeConfiguration tree) {
        return List.of(new WeightedTree(tree, 1));
    }

    private static TreeConfiguration withBees(TreeConfiguration tree) {
        return tree.toBuilder()
                .decorators(List.of(TreeDecorators.beeNest(0.05f)))
                .build();
    }
}
