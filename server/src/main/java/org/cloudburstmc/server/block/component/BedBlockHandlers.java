package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.blockentity.Bed;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemStackBuilder;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.api.util.data.CardinalDirection;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.block.util.PlacementSupport;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.List;

@UtilityClass
public class BedBlockHandlers {

    private static final List<RelativeOffset> ABOVE_OFFSETS = List.of(
            new RelativeOffset(0, 0),
            new RelativeOffset(0, -1)
    );

    private static final List<RelativeOffset> SURROUND_OFFSETS = List.of(
            new RelativeOffset(1, 0),
            new RelativeOffset(1, -1),
            new RelativeOffset(1, -2),
            new RelativeOffset(0, -2),
            new RelativeOffset(-1, -2),
            new RelativeOffset(-1, -1),
            new RelativeOffset(-1, 0),
            new RelativeOffset(-1, 1),
            new RelativeOffset(0, 1),
            new RelativeOffset(1, 1)
    );

    public static final UseBlockHandler BED = (block, player, direction, _, item) -> {
        if (!(player instanceof CloudPlayer cloudPlayer)) {
            return UseResult.PASS;
        }

        Vector3i headPos = resolveHeadPos(block);
        return cloudPlayer.sleepOn(headPos) ? UseResult.CONSUME : UseResult.PASS;
    };

    public static final BlockLootHandler GET_LOOT = (block, context) -> {
        DyeColor color = DyeColor.WHITE;
        CloudLevel level = (CloudLevel) block.getLevel();
        BlockEntity be = level.getBlockEntity(block.getPosition());
        if (be instanceof Bed bed) {
            color = bed.getColor();
        } else {
            Vector3i partnerPos = resolvePartnerPos(block);
            BlockEntity partnerBe = level.getBlockEntity(partnerPos);
            if (partnerBe instanceof Bed partnerBed) {
                color = partnerBed.getColor();
            }
        }

        BlockState defaultState = block.getState().getType().getDefaultState();
        ItemStackBuilder builder;
        try {
            builder = ItemStack.from(defaultState).toBuilder().amount(1);
        } catch (IllegalArgumentException e) {
            return List.of();
        }

        int woolData = color.getId();
        if (woolData != 0) {
            builder.setData(ItemDataComponents.DAMAGE, woolData);
        }

        return List.of(builder.build());
    };

    public static final PickBlockHandler GET_PICK_BLOCK = (block) -> {
        DyeColor color = DyeColor.WHITE;
        CloudLevel level = (CloudLevel) block.getLevel();
        BlockEntity be = level.getBlockEntity(block.getPosition());
        if (be instanceof Bed bed) {
            color = bed.getColor();
        } else {
            Vector3i partnerPos = resolvePartnerPos(block);
            BlockEntity partnerBe = level.getBlockEntity(partnerPos);
            if (partnerBe instanceof Bed partnerBed) {
                color = partnerBed.getColor();
            }
        }

        BlockState defaultState = block.getState().getType().getDefaultState();
        ItemStackBuilder builder;
        try {
            builder = ItemStack.from(defaultState).toBuilder().amount(1);
        } catch (IllegalArgumentException e) {
            return ItemStack.EMPTY;
        }

        int woolData = color.getId();
        if (woolData != 0) {
            builder.setData(ItemDataComponents.DAMAGE, woolData);
        }

        return builder.build();
    };

    public static final BlockDestroyHandler ON_DESTROY = (block, context) -> {
        Vector3i partnerPos = resolvePartnerPos(block);
        BlockType bedType = block.getState().getType();
        CloudLevel level = (CloudLevel) block.getLevel();

        block.set(BlockStates.AIR);

        BlockState partnerState = level.getBlockState(partnerPos.getX(), partnerPos.getY(), partnerPos.getZ());
        if (partnerState.getType() == bedType) {
            Vector3f position = partnerPos.toFloat().add(0.5f, 0.5f, 0.5f);
            level.addChunkPacket(position, LevelEffectPacketFactory.blockDestruction(position, partnerState, true));
            level.setBlockState(partnerPos.getX(), partnerPos.getY(), partnerPos.getZ(), BlockLayer.PRIMARY, BlockStates.AIR);
        }
    };

    public static final PlaceBlockHandler PLACE = (blockState, block, player, face, clickPosition) -> {
        if (!(player instanceof CloudPlayer cloudPlayer)) {
            return false;
        }

        Vector3i footPos = block.getPosition();
        Direction facing = Direction.fromYaw(player.getYaw());
        Vector3i headPos = Vector3i.from(footPos.getX() + facing.getStepX(), footPos.getY(), footPos.getZ() + facing.getStepZ());

        CloudLevel level = (CloudLevel) block.getLevel();
        if (level.isOutsideBuildHeight(headPos.getY())) {
            return false;
        }

        BlockState footExisting = level.getBlockState(footPos.getX(), footPos.getY(), footPos.getZ());
        BlockState headExisting = level.getBlockState(headPos.getX(), headPos.getY(), headPos.getZ());
        if (!headExisting.isReplaceable()) {
            return false;
        }

        if (!PlacementSupport.hasFloorSupport(level, footPos) || !PlacementSupport.hasFloorSupport(level, headPos)) {
            return false;
        }

        BlockState footState = withFacing(blockState, facing)
                .withTrait(BlockTraits.IS_HEAD_PIECE, false)
                .withTrait(BlockTraits.IS_OCCUPIED, false);

        BlockState headState = withFacing(blockState, facing)
                .withTrait(BlockTraits.IS_HEAD_PIECE, true)
                .withTrait(BlockTraits.IS_OCCUPIED, false);

        if (level.hasPlacementObstruction(headState.getCollisionShape(), headPos)) {
            return false;
        }

        if (!level.setBlockState(footPos.getX(), footPos.getY(), footPos.getZ(), BlockLayer.PRIMARY, footState, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE)) {
            return false;
        }

        if (!level.setBlockState(headPos.getX(), headPos.getY(), headPos.getZ(), BlockLayer.PRIMARY, headState, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE)) {
            level.setBlockState(footPos.getX(), footPos.getY(), footPos.getZ(), BlockLayer.PRIMARY, footExisting, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
            return false;
        }

        DyeColor color = DyeColor.byId(cloudPlayer.getInventory().getSelectedItem().getDamage());

        setColor(level, footPos, color);
        setColor(level, headPos, color);

        return true;
    };

    public static void consume(Block block) {
        BlockType type = block.getState().getType();
        SoundType sound = block.requireComponent(BlockComponents.BED_PROPERTIES).consumptionSound();
        Vector3i partner = resolvePartnerPos(block);

        block.getLevel().batchBlockUpdates(() -> {
            if (block.refresh().getState().getType() == type) {
                block.set(BlockStates.AIR);
            }

            Block other = block.getLevel().getBlock(partner);
            if (other.getState().getType() == type) {
                other.set(BlockStates.AIR);
            }
        });

        if (sound != null) {
            block.getLevel().playSound(block.getPosition(), sound);
        }
    }

    public static @Nullable Vector3f findStandUpPosition(CloudLevel level, Vector3i position, Direction forward, float yaw) {
        Direction right = forward.rotateClockwise();
        Direction side = right.isFacing(yaw) ? right.getOpposite() : right;
        if (level.getBlockState(position.sub(0, 1, 0)).is(BlockTags.BEDS)) {
            return findBunkBedStandUpPosition(level, position, forward, side);
        }

        Vector3f safePosition = findBedStandUpPosition(level, position, forward, side, true);
        return safePosition != null ? safePosition : findBedStandUpPosition(level, position, forward, side, false);
    }

    public static Direction getFacing(BlockState state) {
        if (state.getType().getTraits().contains(BlockTraits.DIRECTION)) {
            return state.ensureTrait(BlockTraits.DIRECTION);
        }

        if (state.getType().getTraits().contains(BlockTraits.CARDINAL_DIRECTION)) {
            CardinalDirection direction = state.ensureTrait(BlockTraits.CARDINAL_DIRECTION);
            return direction.toDirection();
        }

        throw new IllegalArgumentException("Block state does not define a bed facing direction: " + state);
    }

    private static @Nullable Vector3f findBunkBedStandUpPosition(CloudLevel level, Vector3i position, Direction forward, Direction side) {
        Vector3f safePosition = findStandUpPositionAtOffset(level, position, forward, side, SURROUND_OFFSETS, true);
        if (safePosition != null) {
            return safePosition;
        }

        Vector3i below = position.sub(0, 1, 0);
        safePosition = findStandUpPositionAtOffset(level, below, forward, side, SURROUND_OFFSETS, true);
        if (safePosition != null) {
            return safePosition;
        }

        safePosition = findStandUpPositionAtOffset(level, position, forward, side, ABOVE_OFFSETS, true);
        if (safePosition != null) {
            return safePosition;
        }

        safePosition = findStandUpPositionAtOffset(level, position, forward, side, SURROUND_OFFSETS, false);
        if (safePosition != null) {
            return safePosition;
        }

        safePosition = findStandUpPositionAtOffset(level, below, forward, side, SURROUND_OFFSETS, false);
        return safePosition != null ? safePosition
                : findStandUpPositionAtOffset(level, position, forward, side, ABOVE_OFFSETS, false);
    }

    private static @Nullable Vector3f findBedStandUpPosition(CloudLevel level, Vector3i position, Direction forward, Direction side, boolean avoidDanger) {
        Vector3f safePosition = findStandUpPositionAtOffset(level, position, forward, side, SURROUND_OFFSETS, avoidDanger);
        return safePosition != null ? safePosition
                : findStandUpPositionAtOffset(level, position, forward, side, ABOVE_OFFSETS, avoidDanger);
    }

    private static @Nullable Vector3f findStandUpPositionAtOffset(CloudLevel level, Vector3i position, Direction forward, Direction side, List<RelativeOffset> offsets, boolean avoidDanger) {
        for (RelativeOffset offset : offsets) {
            int x = side.getStepX() * offset.sideSteps() + forward.getStepX() * offset.forwardSteps();
            int z = side.getStepZ() * offset.sideSteps() + forward.getStepZ() * offset.forwardSteps();
            Vector3f safePosition = StandUpPosition.find(level, position.add(x, 0, z), avoidDanger);
            if (safePosition != null) {
                return safePosition;
            }
        }

        return null;
    }

    private static void setColor(CloudLevel level, Vector3i pos, DyeColor color) {
        if (level.getBlockEntity(pos) instanceof Bed bed) {
            bed.setColor(color);
        }
    }

    private static Vector3i resolveHeadPos(Block block) {
        BlockState state = block.getState();
        if (state.ensureTrait(BlockTraits.IS_HEAD_PIECE)) {
            return block.getPosition();
        }

        Direction facing = getFacing(state);
        Vector3i foot = block.getPosition();
        return Vector3i.from(
                foot.getX() + facing.getStepX(),
                foot.getY(),
                foot.getZ() + facing.getStepZ()
        );
    }

    private static Vector3i resolvePartnerPos(Block block) {
        BlockState state = block.getState();
        Direction facing = getFacing(state);
        boolean isHead = state.ensureTrait(BlockTraits.IS_HEAD_PIECE);
        Vector3i pos = block.getPosition();
        int stepX = facing.getStepX();
        int stepZ = facing.getStepZ();

        if (isHead) {
            return Vector3i.from(pos.getX() - stepX, pos.getY(), pos.getZ() - stepZ);
        } else {
            return Vector3i.from(pos.getX() + stepX, pos.getY(), pos.getZ() + stepZ);
        }
    }

    private static BlockState withFacing(BlockState state, Direction direction) {
        if (state.getType().getTraits().contains(BlockTraits.DIRECTION)) {
            return state.withTrait(BlockTraits.DIRECTION, direction);
        }

        return state.withTrait(BlockTraits.CARDINAL_DIRECTION, direction.getCardinalDirection());
    }

    private record RelativeOffset(int sideSteps, int forwardSteps) {
    }
}
