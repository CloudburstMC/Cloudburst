package org.cloudburstmc.server.block.component;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.entity.passive.Bee;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.event.player.PlayerHarvestBlockEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Difficulty;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.BlockDestruction;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.level.CloudLevel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class VegetationBlockHandlers {

    public static final SurviveBlockHandler CACTUS_FLOWER_CAN_SURVIVE = block -> {
        Block below = block.getRelative(0, -1, 0);
        return below.getState().getType() == BlockTypes.CACTUS || below.isFaceSturdy(Direction.UP, SupportType.CENTER);
    };

    public static final SurviveBlockHandler CAN_SURVIVE = block -> {
        if (isUpperHalf(block.getState())) {
            BlockState below = block.getRelativeState(0, -1, 0);
            return below.getType() == block.getState().getType() && !isUpperHalf(below);
        }

        return block.getRelativeState(0, -1, 0).is(BlockTags.SUPPORTS_VEGETATION);
    };

    public static final SurviveBlockHandler CENTER_SUPPORTED = block -> PlacementSupport.hasCenterFaceSupport(block.getLevel(), block.getPosition(), Direction.UP);

    public static final SurviveBlockHandler LEAF_LITTER_CAN_SURVIVE = block -> block.getSide(Direction.DOWN).isFaceSturdy(Direction.UP, SupportType.FULL);

    public static final BlockDestroyHandler DOUBLE_PLANT_DESTROY = (block, context) -> {
        BlockState state = block.getState();
        boolean upper = isUpperHalf(state);
        Block partner = block.getRelative(0, upper ? -1 : 1, 0);
        BlockState partnerState = partner.getState();

        boolean matchingPartner = partnerState.getType() == state.getType() && isUpperHalf(partnerState) != upper;
        BlockDestruction.removePair(block, matchingPartner ? partner : null);
    };

    public static final NeighborBlockHandler DOUBLE_PLANT_NEIGHBOUR_CHANGED = (block, _, _) -> {
        BlockState state = block.getState();
        boolean upper = isUpperHalf(state);
        BlockState partner = block.getRelativeState(0, upper ? -1 : 1, 0);
        boolean validPartner = partner.getType() == state.getType() && isUpperHalf(partner) != upper;
        if (!validPartner) {
            if (upper) {
                block.set(BlockStates.AIR);
            } else {
                breakNaturally(block);
            }
        } else if (!CAN_SURVIVE.execute(block)) {
            breakNaturally(block);
        }
    };

    public static final EntityInsideBlockHandler EYEBLOSSOM_ENTITY_INSIDE = (block, entity, precise) -> {
        if (block.getLevel().getDifficulty() != Difficulty.PEACEFUL && entity instanceof Bee bee && !bee.hasPotionEffect(EffectTypes.POISON)) {
            ((CloudEntity) entity).addPotionEffect(new PotionEffect(EffectTypes.POISON, 25, 0), null, PotionEffectCause.ATTACK);
        }
    };

    public static final PlacementStateHandler SEGMENTED_COVER_PLACEMENT = (state, block, player, face, click) -> {
        BlockState current = block.getState();
        if (current.getType() == state.getType()) {
            return current.withTrait(BlockTraits.GROWTH, current.ensureTrait(BlockTraits.GROWTH) + 1);
        }

        return DefaultPlacementStateHandler.INSTANCE.execute(state, block, player, face, click);
    };

    public static final ReplaceBlockHandler SEGMENTED_COVER_REPLACEABLE = (block, replacement, context) ->
            block.getState().getType() == replacement.getType() && block.getState().ensureTrait(BlockTraits.GROWTH) < 3;

    public static final NeighborBlockHandler NEIGHBOUR_CHANGED = checkSurvival(CAN_SURVIVE);

    public static final EntityInsideBlockHandler SWEET_BERRY_BUSH_ENTITY_INSIDE = (block, entity, precise) -> {
        if (!(entity instanceof LivingEntity) || entity.getType() == EntityTypes.FOX || entity.getType() == EntityTypes.BEE) {
            return;
        }

        if (entity instanceof CloudEntity target) {
            target.makeStuckInBlock(Vector3f.from(0.8f, 0.75f, 0.8f));
        }

        Vector3f movement = entity.getMotion();
        if (block.getState().ensureTrait(BlockTraits.GROWTH) != 0 && (Math.abs(movement.getX()) >= 0.003f || Math.abs(movement.getZ()) >= 0.003f)) {
            DamageSource source = DamageSource.builder(DamageTypes.SWEET_BERRY_BUSH).block(block).build();
            CloudEntity.applyDamage(entity, 1, source);
        }
    };

    public static final TickBlockHandler SWEET_BERRY_BUSH_RANDOM_TICK = (block, random) -> {
        if (CropBlockHandlers.growNaturally(block, block.up(), random)) {
            BlockState grown = block.getLevel().getBlockState(block.getPosition());
            block.getLevel().sendGameEvent(GameEvents.BLOCK_CHANGE, block.getPosition(), GameEventContext.of(grown));
        }
    };

    public static final FertilizeBlockHandler SWEET_BERRY_BUSH_FERTILIZE = (block, _, random) -> {
        CropGrowth growth = block.requireComponent(BlockComponents.CROP_GROWTH);
        if (growth.isMature(block.getState())) {
            return FertilizationResult.none();
        }

        BlockState grown = growth.withStage(block.getState(), CropBlockHandlers.fertilizedStage(block, growth, random));
        return new FertilizationResult(List.of(new BlockCapture(block, grown)), List.of());
    };

    public static final UseBlockHandler SWEET_BERRY_BUSH_USE = (block, player, direction, _, item) -> {
        int age = block.getState().ensureTrait(BlockTraits.GROWTH);
        if (player == null || age < 2 || (item.getType() == ItemTypes.BONE_MEAL && age < 3)) {
            return UseResult.PASS;
        }

        int count = ThreadLocalRandom.current().nextInt(1, 3) + (age == 3 ? 1 : 0);
        PlayerHarvestBlockEvent event = new PlayerHarvestBlockEvent(player, block, List.of(ItemStack.from(ItemTypes.SWEET_BERRIES, count)));
        ((CloudLevel) block.getLevel()).getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return UseResult.CONSUME;
        }

        BlockState picked = block.getState().withTrait(BlockTraits.GROWTH, 1);
        block.set(picked);
        block.getLevel().sendGameEvent(GameEvents.BLOCK_CHANGE, block.getPosition(), GameEventContext.of(player, picked));
        for (ItemStack harvested : event.getItemsHarvested()) {
            block.getLevel().dropItem(block.getPosition().toFloat().add(0.5f, 0.5f, 0.5f), harvested);
        }

        block.getLevel().playSound(block.getPosition(), SoundTypes.BLOCK_SWEET_BERRY_BUSH_PICK);
        return UseResult.CONSUME;
    };

    public static final EntityInsideBlockHandler WITHER_ROSE_ENTITY_INSIDE = (block, entity, precise) -> {
        if (block.getLevel().getDifficulty() != Difficulty.PEACEFUL && entity instanceof LivingEntity living && canReceiveWither(entity)) {
            ((CloudEntity) living).addPotionEffect(new PotionEffect(EffectTypes.WITHER, 40, 0), null, PotionEffectCause.WITHER_ROSE);
        }
    };

    public static SurviveBlockHandler supportedBy(BlockTagKey supportTag) {
        return block -> block.getRelativeState(0, -1, 0).is(supportTag);
    }

    public static NeighborBlockHandler checkSurvival(SurviveBlockHandler survival) {
        return (block, _, _) -> {
            if (!survival.execute(block)) {
                breakNaturally(block);
            }
        };
    }

    public static FertilizeBlockHandler duplicate(BlockType type) {
        return (block, player, random) -> new FertilizationResult(List.of(), List.of(ItemStack.from(type.getDefaultState())));
    }

    public static FertilizeBlockHandler growFlowerBed(BlockType type) {
        return (block, player, random) -> {
            BlockState state = block.getState();
            int amount = state.ensureTrait(BlockTraits.GROWTH);
            if (amount < 3) {
                return new FertilizationResult(List.of(new BlockCapture(block, state.withTrait(BlockTraits.GROWTH, amount + 1))), List.of());
            }

            return new FertilizationResult(List.of(), List.of(ItemStack.from(type.getDefaultState())));
        };
    }

    public static FertilizeBlockHandler growInto(BlockType grownType) {
        return (block, player, random) -> {
            Block above = block.up();
            BlockState grown = grownType.getDefaultState();
            if (!above.getState().isReplaceable()) {
                return FertilizationResult.none();
            }

            return new FertilizationResult(
                    List.of(new BlockCapture(block, lowerHalf(grown)), new BlockCapture(above, upperHalf(grown))),
                    List.of());
        };
    }

    public static FertilizeBlockHandler replaceWith(BlockType type) {
        return (block, player, random) -> new FertilizationResult(List.of(new BlockCapture(block, type.getDefaultState())), List.of());
    }

    public static FertilizeBlockHandler spreadGroundCover() {
        return (block, player, random) -> {
            Map<Vector3i, BlockCapture> changes = new LinkedHashMap<>();
            Vector3i origin = block.getPosition().add(0, 1, 0);
            CloudLevel level = (CloudLevel) block.getLevel();

            attempt:
            for (int attempt = 0; attempt < 128; attempt++) {
                Vector3i targetPosition = origin;
                for (int step = 0; step < attempt / 16; step++) {
                    targetPosition = targetPosition.add(
                            random.nextInt(3) - 1,
                            (random.nextInt(3) - 1) * random.nextInt(3) / 2,
                            random.nextInt(3) - 1
                    );

                    if (proposedState(level, changes, targetPosition.add(0, -1, 0)).getType() != BlockTypes.GRASS_BLOCK) {
                        continue attempt;
                    }
                }

                Block target = level.getBlock(targetPosition);
                BlockState targetState = proposedState(level, changes, targetPosition);
                if (targetState.getType() == BlockTypes.SHORT_GRASS && random.nextInt(10) == 0) {
                    Vector3i abovePosition = targetPosition.add(0, 1, 0);
                    if (proposedState(level, changes, abovePosition).isReplaceable()) {
                        BlockState tallGrass = BlockStates.TALL_GRASS;
                        changes.put(targetPosition, new BlockCapture(target, lowerHalf(tallGrass)));
                        changes.put(abovePosition, new BlockCapture(level.getBlock(abovePosition), upperHalf(tallGrass)));
                    }
                } else if (targetState.getType() == BlockTypes.AIR) {
                    BlockState vegetation = random.nextInt(8) == 0
                            ? BiomeBoneMealVegetation.select(level, targetPosition, random).getDefaultState()
                            : BlockStates.SHORT_GRASS;
                    changes.put(targetPosition, new BlockCapture(target, vegetation));
                }
            }

            return changes.isEmpty() ? FertilizationResult.none() : new FertilizationResult(List.copyOf(changes.values()), List.of());
        };
    }

    public static FertilizeBlockHandler spreadToEmptyNeighbor(BlockType type, SurviveBlockHandler survival) {
        return (block, player, random) -> {
            Block[] candidates = new Block[4];
            int count = 0;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                Block target = block.getSide(direction);
                if (target.getState().getType() == BlockTypes.AIR && target.getLiquid().isEmpty() && survival.execute(target)) {
                    candidates[count++] = target;
                }
            }

            if (count == 0) {
                return FertilizationResult.none();
            }

            BlockCapture growth = new BlockCapture(candidates[random.nextInt(count)], type.getDefaultState());
            return new FertilizationResult(List.of(growth), List.of());
        };
    }

    public static BlockState lowerHalf(BlockState state) {
        return state.withTrait(BlockTraits.IS_UPPER_BLOCK, false);
    }

    public static BlockState upperHalf(BlockState state) {
        return state.withTrait(BlockTraits.IS_UPPER_BLOCK, true);
    }

    private static boolean isUpperHalf(BlockState state) {
        return state.getTraits().containsKey(BlockTraits.IS_UPPER_BLOCK) && state.ensureTrait(BlockTraits.IS_UPPER_BLOCK);
    }

    private static boolean canReceiveWither(Entity entity) {
        if (((CloudEntity) entity).isInvulnerable() || entity.getType() == EntityTypes.WITHER || entity.getType() == EntityTypes.WITHER_SKELETON) {
            return false;
        }

        return !(entity instanceof Player player) || (!player.isCreative() && !player.isSpectator());
    }

    private static BlockState proposedState(CloudLevel level, Map<Vector3i, BlockCapture> changes, Vector3i position) {
        BlockCapture change = changes.get(position);
        return change == null ? level.getBlockState(position) : change.getState();
    }

    private static void breakNaturally(Block block) {
        block.getLevel().breakBlock(block.getPosition(), ItemStack.EMPTY, null, true);
    }
}
