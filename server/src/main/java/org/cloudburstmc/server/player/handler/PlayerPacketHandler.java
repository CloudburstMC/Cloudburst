package org.cloudburstmc.server.player.handler;

import com.google.inject.Inject;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import lombok.extern.log4j.Log4j2;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.AttackBlockHandler;
import org.cloudburstmc.api.blockentity.BlockEntity;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.misc.DroppedItem;
import org.cloudburstmc.api.entity.misc.ExperienceOrb;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.event.inventory.InventoryCloseReason;
import org.cloudburstmc.api.event.player.*;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemDataComponents;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.item.component.GetBlockStateHandler;
import org.cloudburstmc.api.item.component.StabHandler;
import org.cloudburstmc.api.level.BlockUpdateFlags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Ability;
import org.cloudburstmc.api.player.ExhaustionReason;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.registry.GlobalRegistry;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NBTOutputStream;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.protocol.bedrock.data.*;
import org.cloudburstmc.protocol.bedrock.data.command.CommandOriginData;
import org.cloudburstmc.protocol.bedrock.data.command.CommandOriginType;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityEventType;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryActionData;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventorySource;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.InventoryTransactionType;
import org.cloudburstmc.protocol.bedrock.data.inventory.transaction.ItemUseTransaction;
import org.cloudburstmc.protocol.bedrock.data.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.cloudburstmc.protocol.common.PacketSignal;
import org.cloudburstmc.server.CloudServer;
import org.cloudburstmc.server.block.BlockPlacementResult;
import org.cloudburstmc.server.blockentity.*;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.projectile.EntityArrow;
import org.cloudburstmc.server.entity.vehicle.EntityAbstractMinecart;
import org.cloudburstmc.server.entity.vehicle.EntityBoat;
import org.cloudburstmc.server.entity.vehicle.EntityChestBoat;
import org.cloudburstmc.server.event.server.DataPacketReceiveEvent;
import org.cloudburstmc.server.inventory.view.CloudCrafterView;
import org.cloudburstmc.server.inventory.view.CloudLecternView;
import org.cloudburstmc.server.inventory.view.CloudPlayerInventoryView;
import org.cloudburstmc.server.item.BookEditor;
import org.cloudburstmc.server.item.ItemStackPacketCodec;
import org.cloudburstmc.server.item.ToolUtils;
import org.cloudburstmc.server.item.component.ArmorItemHandlers;
import org.cloudburstmc.server.level.BlockInteractionResult;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.level.chunk.CloudChunk;
import org.cloudburstmc.server.level.chunk.CloudChunkSection;
import org.cloudburstmc.server.level.chunk.LockedChunk;
import org.cloudburstmc.server.network.GameModeNetworkMapping;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.player.ItemPickController;
import org.cloudburstmc.server.player.RespawnConfig;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Handles all incoming packets from a connected player.
 */
@Log4j2
public class PlayerPacketHandler implements BedrockPacketHandler {

    private static final Set<PlayerAuthInputData> ACTIVE_INPUTS = EnumSet.of(
            PlayerAuthInputData.JUMP_DOWN, PlayerAuthInputData.SNEAK_DOWN, PlayerAuthInputData.SPRINT_DOWN,
            PlayerAuthInputData.WANT_UP, PlayerAuthInputData.WANT_DOWN,
            PlayerAuthInputData.PERFORM_ITEM_INTERACTION, PlayerAuthInputData.PERFORM_BLOCK_ACTIONS,
            PlayerAuthInputData.PERFORM_ITEM_STACK_REQUEST, PlayerAuthInputData.MISSED_SWING,
            PlayerAuthInputData.START_USING_ITEM
    );

    private final CloudPlayer player;

    private final BlockInteractionThrottle blockInteractionThrottle = new BlockInteractionThrottle();
    private boolean usingItemOnBlock;
    private int blockItemActivationTick = Integer.MIN_VALUE;

    @Inject
    private GlobalRegistry globalRegistry;
    private @Nullable Vector3i completedBreakPosition;
    private @Nullable BlockBreakSession blockBreakSession;
    private boolean awaitingRespawnCompletion;

    public PlayerPacketHandler(CloudPlayer player) {
        this.player = player;
    }

    public boolean isBreakingBlock() {
        return this.blockBreakSession != null;
    }

    public boolean isAwaitingRespawnCompletion() {
        return this.awaitingRespawnCompletion;
    }

    @Override
    public PacketSignal handlePacket(BedrockPacket packet) {
        if (!player.isConnected()) {
            return PacketSignal.HANDLED;
        }

        if (log.isTraceEnabled() && !player.getServer().isIgnoredPacket(packet.getClass())) {
            log.trace("Inbound {}: {}", player.getName(), packet);
        }

        DataPacketReceiveEvent receiveEvent = new DataPacketReceiveEvent(player, packet);
        player.getServer().getEventManager().fire(receiveEvent);
        if (receiveEvent.cancellation().isCancelled()) {
            return PacketSignal.HANDLED;
        }

        return packet.handle(this);
    }

    @Override
    public PacketSignal handle(PlayerSkinPacket packet) {
        SerializedSkin skin = packet.getSkin();
        if (!skin.isValid()) {
            return PacketSignal.HANDLED;
        }

        PlayerChangeSkinEvent playerChangeSkinEvent = new PlayerChangeSkinEvent(player, player.getProfile().getSkin());
        if (TimeUnit.SECONDS.toMillis(player.getServer().getPlayerSkinChangeCooldown()) > System.currentTimeMillis() - player.lastSkinChange) {
            playerChangeSkinEvent.cancellation().cancel();
        } else {
            playerChangeSkinEvent.cancellation().allow();
        }

        player.getServer().getEventManager().fire(playerChangeSkinEvent);
        if (!playerChangeSkinEvent.cancellation().isCancelled()) {
            player.lastSkinChange = System.currentTimeMillis();
            player.setSkin(skin);
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(MovePlayerPacket packet) {
        log.debug("Received unexpected MovePlayerPacket from {}", player.getName());
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(PlayerAuthInputPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        player.setClientTick(packet.getTick());

        Set<PlayerAuthInputData> inputData = packet.getInputData();

        player.setScaffoldDescentInput(inputData.contains(PlayerAuthInputData.DESCEND_BLOCK));
        processInputFlags(inputData);
        processContinuousInputState(inputData);
        if (isActiveInput(packet)) {
            player.resetLastActionTime();
        }

        processMovement(packet);
        player.applyInputMovement();

        if (inputData.contains(PlayerAuthInputData.PERFORM_BLOCK_ACTIONS)) {
            processBlockActions(packet);
        } else {
            refreshBlockBreak(packet.getTick());
        }

        if (inputData.contains(PlayerAuthInputData.PERFORM_ITEM_INTERACTION)) {
            ItemUseTransaction transaction = packet.getItemUseTransaction();
            if (transaction != null) {
                handleItemUse(new ItemInteraction(transaction.getActionType(), transaction.getBlockPosition(),
                        Direction.fromIndex(transaction.getBlockFace()), transaction.getClickPosition(), transaction.getItemInHand(),
                        transaction.getTriggerType() == ItemUseTransaction.TriggerType.SIMULATION_TICK));
            } else {
                log.debug("{} sent item interaction input without a transaction", player.getName());
            }
        }

        if (inputData.contains(PlayerAuthInputData.PERFORM_ITEM_STACK_REQUEST) && packet.getItemStackRequest() != null) {
            player.getInventoryRequestQueue().handleSingleRequest(packet.getItemStackRequest());
        }

        return PacketSignal.HANDLED;
    }

    private static boolean isActiveInput(PlayerAuthInputPacket packet) {
        Vector2f move = packet.getRawMoveVector();
        if (move != null && (move.getX() != 0 || move.getY() != 0)) {
            return true;
        }

        for (PlayerAuthInputData input : packet.getInputData()) {
            if (ACTIVE_INPUTS.contains(input)) {
                return true;
            }
        }

        return false;
    }

    private void processContinuousInputState(Set<PlayerAuthInputData> inputData) {
        boolean packetSneaking = inputData.contains(PlayerAuthInputData.SNEAKING);
        if (packetSneaking != player.isSneaking()) {
            player.setSneaking(packetSneaking);
        }

        player.updateBlockingState();
    }

    private void processMovement(PlayerAuthInputPacket packet) {
        if (player.getVehicle() != null) {
            processVehicleInput(packet);
            return;
        }

        if (player.getTeleportPosition() != null) {
            if (packet.getInputData().contains(PlayerAuthInputData.HANDLE_TELEPORT)) {
                Vector3f clientPosition = packet.getPosition().sub(0, player.getBaseOffset(), 0);
                if (!player.acknowledgeTeleport(clientPosition)) {
                    return;
                }
            } else {
                return;
            }
        }

        Vector3f rawPos = packet.getPosition();
        Vector3f rawRot = packet.getRotation();
        Vector3f delta = packet.getDelta();

        if (!Float.isFinite(rawPos.getX()) || !Float.isFinite(rawPos.getY()) || !Float.isFinite(rawPos.getZ())
                || !Float.isFinite(rawRot.getX()) || !Float.isFinite(rawRot.getY()) || !Float.isFinite(rawRot.getZ())
                || !Float.isFinite(delta.getX()) || !Float.isFinite(delta.getY()) || !Float.isFinite(delta.getZ())) {
            log.debug("[{}] movement packet dropped: non-finite position/rotation/delta {}/{}/{}", player.getName(), rawPos, rawRot, delta);
            return;
        }

        Vector3f newPos = rawPos.sub(0, player.getBaseOffset(), 0);
        Vector3f currentPos = player.getPosition();

        float yaw = rawRot.getY() % 360;
        float pitch = rawRot.getX() % 360;
        if (yaw < 0) {
            yaw += 360;
        }

        final float rotationEpsilon = 0.001f;
        boolean rotationChanged = Math.abs(yaw - player.getYaw()) >= rotationEpsilon || Math.abs(pitch - player.getPitch()) >= rotationEpsilon;
        if (rotationChanged) {
            player.setRotation(yaw, pitch);
        }

        float maxDelta = player.getServer().getConfig().getMovement().getMaxPositionDelta();
        float distance = currentPos.distance(newPos);
        if (distance > maxDelta) {
            log.debug("[{}] movement corrected: claimed {} is {} blocks from current {}, exceeds max {}", player.getName(), newPos, String.format(Locale.ROOT, "%.2f", distance), currentPos, maxDelta);
            player.sendMovementCorrection(currentPos, player.getClientTick());
            return;
        }

        if (!player.isAlive() || !player.isSpawned()) {
            log.debug("[{}] movement packet dropped: player not alive or not spawned (alive={} spawned={})", player.getName(), player.isAlive(), player.isSpawned());
            player.sendMovementCorrection(currentPos, player.getClientTick());
            return;
        }

        player.acceptInputMotion(delta);

        player.setNewPosition(newPos);
    }

    private void processVehicleInput(PlayerAuthInputPacket packet) {
        if (!Float.isFinite(packet.getRotation().getX()) || !Float.isFinite(packet.getRotation().getY())) {
            return;
        }

        player.setRotation(packet.getRotation().getY() % 360, packet.getRotation().getX() % 360);
        if (player.getVehicle() instanceof EntityAbstractMinecart minecart) {
            minecart.handleRiderInput(player, readMinecartInput(packet));
        } else if (player.getVehicle() instanceof EntityBoat boat && boat.isControlling(player)) {
            Set<PlayerAuthInputData> input = packet.getInputData();
            Vector2f rotation = packet.getVehicleRotation();

            if (!input.contains(PlayerAuthInputData.IN_CLIENT_PREDICTED_IN_VEHICLE)
                    || packet.getPredictedVehicle() != boat.getUniqueId() || rotation == null
                    || !Float.isFinite(rotation.getX()) || !Float.isFinite(rotation.getY())) {
                return;
            }

            boolean left;
            boolean right;
            boolean forward;

            if (packet.getInputMode() == InputMode.TOUCH && packet.getInputInteractionModel() == InputInteractionModel.CLASSIC) {
                boolean paddleLeft = input.contains(PlayerAuthInputData.PADDLE_LEFT);
                boolean paddleRight = input.contains(PlayerAuthInputData.PADDLE_RIGHT);

                left = paddleRight && !paddleLeft;
                right = paddleLeft && !paddleRight;
                forward = paddleLeft && paddleRight;
            } else if (packet.getInputMode() == InputMode.MOUSE) {
                left = input.contains(PlayerAuthInputData.LEFT) || input.contains(PlayerAuthInputData.UP_LEFT);
                right = input.contains(PlayerAuthInputData.RIGHT) || input.contains(PlayerAuthInputData.UP_RIGHT);
                forward = input.contains(PlayerAuthInputData.UP) || input.contains(PlayerAuthInputData.UP_LEFT) || input.contains(PlayerAuthInputData.UP_RIGHT);
            } else {
                Vector2f motion = packet.getMotion();
                if (!Float.isFinite(motion.getX()) || !Float.isFinite(motion.getY())) {
                    return;
                }

                left = motion.getX() > 0.35f;
                right = motion.getX() < -0.35f;
                forward = motion.getY() > 0.35f;
            }

            boat.handleInput(player, new EntityBoat.Input(packet.getTick(), packet.getPosition(), rotation.getY() - 90, left, right, forward));
        }
    }

    private static Vector2f readMinecartInput(PlayerAuthInputPacket packet) {
        InputMode inputMode = packet.getInputMode();
        boolean classicTouch = inputMode == InputMode.TOUCH && packet.getInputInteractionModel() == InputInteractionModel.CLASSIC;
        if (inputMode != InputMode.MOUSE && !classicTouch) {
            return packet.getAnalogMoveVector();
        }

        Set<PlayerAuthInputData> input = packet.getInputData();
        boolean forward = input.contains(PlayerAuthInputData.UP) || input.contains(PlayerAuthInputData.UP_LEFT) || input.contains(PlayerAuthInputData.UP_RIGHT);
        boolean backward = input.contains(PlayerAuthInputData.DOWN) || input.contains(PlayerAuthInputData.DOWN_LEFT) || input.contains(PlayerAuthInputData.DOWN_RIGHT);
        boolean left = input.contains(PlayerAuthInputData.LEFT) || input.contains(PlayerAuthInputData.UP_LEFT) || input.contains(PlayerAuthInputData.DOWN_LEFT);
        boolean right = input.contains(PlayerAuthInputData.RIGHT) || input.contains(PlayerAuthInputData.UP_RIGHT) || input.contains(PlayerAuthInputData.DOWN_RIGHT);
        return Vector2f.from(left == right ? 0 : left ? 1 : -1, forward == backward ? 0 : forward ? 1 : -1);
    }

    private void processBlockActions(PlayerAuthInputPacket packet) {
        long inputTick = packet.getTick();
        for (PlayerBlockActionData actionData : packet.getPlayerActions()) {
            Vector3i blockPos = actionData.getBlockPosition();

            switch (actionData.getAction()) {
                case START_BREAK -> handleStartBreak(blockPos, Direction.fromIndex(actionData.getFace()), inputTick);
                case ABORT_BREAK, STOP_BREAK -> handleStopBreak(blockPos);
                case CONTINUE_BREAK, BLOCK_CONTINUE_DESTROY -> {
                    if (!blockPos.equals(this.completedBreakPosition)) {
                        handleContinueBreak(blockPos, Direction.fromIndex(actionData.getFace()), inputTick);
                    }
                }
                case BLOCK_PREDICT_DESTROY -> {
                    if (!acknowledgeCompletedBreak(blockPos)) {
                        handleBlockPredictDestroy(blockPos, Direction.fromIndex(actionData.getFace()), inputTick);
                    }
                }

                default -> {}
            }
        }
    }

    private void handleStartBreak(Vector3i blockPos, Direction face, long inputTick) {
        CloudLevel level = player.getLevel();
        if (player.isSpectator() || !player.canInteractWithBlock(blockPos)) {
            return;
        }

        Block target = getLoadedMiningBlock(blockPos);
        if (target == null) {
            return;
        }

        BlockState targetState = target.getState();
        ItemStack tool = player.getInventory().getSelectedItem();
        BlockBreakSession session = this.blockBreakSession;
        if (session != null && session.matches(blockPos, targetState, tool)) {
            return;
        }

        clearBlockBreak();
        this.completedBreakPosition = null;

        PlayerInteractAction action = targetState == BlockStates.AIR ? PlayerInteractAction.LEFT_CLICK_AIR : PlayerInteractAction.LEFT_CLICK_BLOCK;
        PlayerInteractEvent playerInteractEvent = new PlayerInteractEvent(player, tool, target, face, action);
        boolean protectedAtSpawn = level.isUnderSpawnProtection(blockPos, player);
        if (protectedAtSpawn) {
            playerInteractEvent.cancellation().cancel();
        }

        player.getServer().getEventManager().fire(playerInteractEvent);
        if (playerInteractEvent.cancellation().isCancelled()) {
            if (protectedAtSpawn) {
                sendSpawnProtectionMessage();
            }

            rollbackBlock(blockPos, face);
            return;
        }

        player.interruptBlocking();
        AttackBlockHandler attackHandler = target.getComponent(BlockComponents.ATTACK);
        if (attackHandler != null && attackHandler.execute(target, player, face)) {
            this.completedBreakPosition = blockPos;
            restorePredictedBlock(blockPos);
            return;
        }

        Block block = target.getSide(face);
        if (block.getState().getType() == BlockTypes.FIRE) {
            if (level.isUnderSpawnProtection(block.getPosition(), player)) {
                sendSpawnProtectionMessage();
                rollbackBlock(blockPos, face);
                return;
            }

            block.set(BlockStates.AIR, BlockUpdateFlags.DEFAULT | BlockUpdateFlags.IMMEDIATE);
            level.addLevelSoundEvent(block.getPosition(), SoundEvent.EXTINGUISH_FIRE);
            return;
        }

        if (targetState == BlockStates.AIR || !targetState.equals(level.getBlockState(blockPos))) {
            return;
        }

        tool = player.getInventory().getSelectedItem();
        double progress = ToolUtils.getDestroyProgress(player, tool, targetState);
        if (!player.isCreative() && progress > 0D) {
            target.requireComponent(BlockComponents.ON_START_MINING).execute(target, player);
            if (!targetState.equals(level.getBlockState(blockPos))) {
                restorePredictedBlock(blockPos);
                return;
            }

            tool = player.getInventory().getSelectedItem();
            progress = ToolUtils.getDestroyProgress(player, tool, targetState);
        }

        if (player.isCreative() || progress >= 1D) {
            finishBlockBreak(blockPos, tool, null);
        } else if (progress > 0D) {
            this.blockBreakSession = new BlockBreakSession(blockPos, targetState, tool, face, progress, inputTick);
            sendBlockBreakEvent(LevelEvent.BLOCK_START_BREAK, blockPos, encodeBreakEventData(progress));
            sendBlockBreakParticle(blockPos, targetState, face);
        }
    }

    private void handleStopBreak(Vector3i blockPos) {
        if (this.blockBreakSession != null && this.blockBreakSession.matches(blockPos)) {
            clearBlockBreak();
        }
    }

    private void handleContinueBreak(Vector3i blockPos, Direction face, long inputTick) {
        if (player.isSpectator() || !player.canInteractWithBlock(blockPos)) {
            clearBlockBreak();
            return;
        }

        BlockBreakSession session = this.blockBreakSession;
        if (session == null || !session.matches(blockPos)) {
            handleStartBreak(blockPos, face, inputTick);
            return;
        }

        Block target = getLoadedMiningBlock(blockPos);
        ItemStack tool = player.getInventory().getSelectedItem();
        if (target == null || !session.matches(blockPos, target.getState(), tool)) {
            clearBlockBreak();
            handleStartBreak(blockPos, face, inputTick);
            return;
        }

        updateBlockBreak(session, face, inputTick, true);
    }

    private void refreshBlockBreak(long inputTick) {
        BlockBreakSession session = this.blockBreakSession;
        if (session == null) {
            return;
        }

        Vector3i blockPos = session.position();
        Block target = getLoadedMiningBlock(blockPos);
        ItemStack tool = player.getInventory().getSelectedItem();
        if (target == null || !session.matches(blockPos, target.getState(), tool) || player.isSpectator() || !player.canInteractWithBlock(blockPos)) {
            clearBlockBreak();
            return;
        }

        updateBlockBreak(session, session.face(), inputTick, player.getServer().getTick() % 5 == 0);
    }

    private void updateBlockBreak(BlockBreakSession session, Direction face, long inputTick, boolean particles) {
        double progress = ToolUtils.getDestroyProgress(player, session.tool(), session.state());
        BlockBreakSession advanced = session.advance(face, progress, inputTick);
        if (advanced == session) {
            return;
        }

        this.blockBreakSession = advanced;
        if (isServerTimedBreak(advanced) && advanced.isComplete()) {
            finishBlockBreak(advanced.position(), advanced.tool(), advanced);
            return;
        }

        if (particles) {
            sendBlockBreakParticle(session.position(), session.state(), face);
        }

        sendBlockBreakEvent(LevelEvent.BLOCK_UPDATE_BREAK, session.position(), encodeBreakEventData(progress));
    }

    private void handleBlockPredictDestroy(Vector3i blockPos, Direction face, long inputTick) {
        BlockBreakSession session = this.blockBreakSession;
        Block target = getLoadedMiningBlock(blockPos);
        if (target != null && target.getState() == BlockStates.AIR) {
            handleStopBreak(blockPos);
            return;
        }

        ItemStack tool = player.getInventory().getSelectedItem();
        if (session == null || target == null || !session.matches(blockPos, target.getState(), tool) || player.isSpectator() || !player.canInteractWithBlock(blockPos)) {
            handleStopBreak(blockPos);
            restorePredictedBlock(blockPos);
            return;
        }

        double progress = ToolUtils.getDestroyProgress(player, tool, session.state());
        session = session.advance(face, progress, inputTick);
        this.blockBreakSession = session;
        boolean confirmed = isServerTimedBreak(session) ? session.isComplete() : session.canConfirmPrediction();
        if (!confirmed) {
            restorePredictedBlock(blockPos);
            return;
        }

        finishBlockBreak(blockPos, tool, session);
    }

    private void finishBlockBreak(Vector3i blockPos, ItemStack tool, @Nullable BlockBreakSession session) {
        CloudLevel level = player.getLevel();
        ItemStack result = level.breakBlock(blockPos, tool, player, true);
        if (result == null) {
            clearBlockBreak();
            this.completedBreakPosition = blockPos;
            restorePredictedBlock(blockPos);
            return;
        }

        if (player.isSurvival() || player.isAdventure()) {
            player.addExhaustion(0.005f, ExhaustionReason.BLOCK_MINED);
            if (!result.equals(tool)) {
                player.getInventory().setSelectedItem(result);
            }
        }

        sendAuthoritativeBlock(blockPos);
        clearBlockBreak();

        if (session != null) {
            BlockState remainingState = level.getBlockState(blockPos);
            ItemStack heldTool = player.getInventory().getSelectedItem();
            BlockBreakSession continued = session.continueAfterBreak(remainingState, heldTool);
            if (continued != null) {
                double progress = ToolUtils.getDestroyProgress(player, heldTool, remainingState);
                if (progress > 0D) {
                    this.blockBreakSession = continued;
                    sendBlockBreakEvent(LevelEvent.BLOCK_START_BREAK, blockPos, encodeBreakEventData(progress));
                    return;
                }
            }
        }

        this.completedBreakPosition = blockPos;
    }

    private void clearBlockBreak() {
        BlockBreakSession session = this.blockBreakSession;
        this.blockBreakSession = null;
        if (session != null) {
            sendBlockBreakEvent(LevelEvent.BLOCK_STOP_BREAK, session.position(), 0);
        }
    }

    private boolean isServerTimedBreak(BlockBreakSession session) {
        return this.player.getServer().getBlockRegistry().isCustomBlock(session.state().getType());
    }

    private boolean acknowledgeCompletedBreak(Vector3i blockPos) {
        if (blockPos.equals(this.completedBreakPosition)) {
            this.completedBreakPosition = null;
            return true;
        }

        return false;
    }

    private void restorePredictedBlock(Vector3i blockPos) {
        player.sendInventoryContents();
        sendAuthoritativeBlock(blockPos);
    }

    private void sendAuthoritativeBlock(Vector3i blockPos) {
        Block target = getLoadedMiningBlock(blockPos);
        if (target == null) {
            return;
        }

        player.getLevel().sendBlocks(new CloudPlayer[]{player}, new Block[]{target});

        if (player.getLevel().getLoadedBlockEntity(blockPos) instanceof BaseBlockEntity blockEntity && blockEntity.isSpawnable()) {
            player.getLevel().sendBlockEntityUpdate(blockEntity, player);
        }
    }

    private @Nullable Block getLoadedMiningBlock(Vector3i blockPos) {
        CloudLevel level = player.getLevel();
        if (level.isOutsideBuildHeight(blockPos.getY())) {
            return null;
        }

        return level.getLoadedBlock(blockPos);
    }

    private void sendBlockBreakEvent(LevelEvent event, Vector3i blockPos, int data) {
        LevelEventPacket levelEvent = new LevelEventPacket();
        levelEvent.setType(event);
        levelEvent.setPosition(blockPos.toFloat());
        levelEvent.setData(data);
        broadcastBlockBreakPacket(blockPos, levelEvent);
    }

    private void sendBlockBreakParticle(Vector3i blockPos, BlockState state, Direction face) {
        if (state.equals(BlockStates.AIR)) {
            return;
        }

        Vector3f position = blockPos.toFloat().add(0.5f, 0.5f, 0.5f);
        LevelEventPacket packet = LevelEffectPacketFactory.blockPunch(position, state, face);
        broadcastBlockBreakPacket(blockPos, packet);
    }

    private void broadcastBlockBreakPacket(Vector3i blockPos, LevelEventPacket packet) {
        Set<Player> viewers = new HashSet<>(player.getLevel().getChunkPlayers(blockPos.getX() >> 4, blockPos.getZ() >> 4));
        viewers.add(player);
        CloudServer.broadcastPacket(viewers.toArray(Player[]::new), packet);
    }

    private static int encodeBreakEventData(double progress) {
        return progress > 0D ? Math.clamp((int) (65535 * progress), 1, 65535) : 0;
    }

    /**
     * Returns {@code true} if the item the player's game claims to be holding does not match what the server has
     * in the selected hotbar slot. When this occurs the interaction must be rejected and the player's
     * inventory resynchronized to avoid ghost items.
     */
    private boolean isHeldItemDesynced(@Nullable ItemData clientItemData) {
        ItemStack serverItem = this.player.getInventory().getSelectedItem();
        if (clientItemData != null && clientItemData.isUsingNetId() && !serverItem.isEmpty() && this.player.getItemStackNetworkIds().matches(serverItem, clientItemData.getNetId())) {
            return false;
        }

        ItemStack clientItem = clientItemData == null ? ItemStack.EMPTY : ItemStackPacketCodec.fromNetwork(clientItemData);
        if (!serverItem.isSimilar(clientItem)) {
            return true;
        }

        return serverItem.getType() == ItemTypes.CROSSBOW
                && (serverItem.get(ItemDataComponents.CHARGED_PROJECTILE) == null)
                != (clientItem.get(ItemDataComponents.CHARGED_PROJECTILE) == null);
    }

    private record ItemInteraction(int actionType, Vector3i blockPosition, Direction face, Vector3f clickPosition, @Nullable ItemData clientItem, boolean repeated) {
    }

    private void handleItemUse(ItemInteraction interaction) {
        if (player.isSpectator() && interaction.actionType() != 0) {
            return;
        }

        switch (interaction.actionType()) {
            case 0 -> handleItemUseOnBlock(interaction);
            case 1 -> handleItemUseInAir(interaction.clientItem(), interaction.face());
            case 2 -> {
                // Block destruction is processed through player block actions.
            }
            case 3 -> {
                ItemStack stabItem = player.getInventory().getSelectedItem();
                StabHandler stab = stabItem.isEmpty() ? null : CloudItemRegistry.get().getComponent(stabItem.getType(), ItemBehaviors.STAB);
                if (stab != null) {
                    if (isHeldItemDesynced(interaction.clientItem())) {
                        player.sendHeldItemSlot();
                    } else {
                        stab.execute(stabItem, player);
                    }
                } else if (stabItem.getType() == ItemTypes.TRIDENT) {
                    AnimatePacket animation = new AnimatePacket();
                    animation.setAction(AnimatePacket.Action.SWING_ARM);
                    animation.setRuntimeEntityId(player.getRuntimeId());
                    CloudServer.broadcastPacket(player.getViewers(), animation);
                }
            }

            default -> log.debug("{} sent unsupported item interaction action {}", player.getName(), interaction.actionType());
        }
    }

    private void handleItemUseOnBlock(ItemInteraction interaction) {
        Vector3i blockPos = interaction.blockPosition();
        Direction face = interaction.face();
        Vector3f clickPos = interaction.clickPosition();
        ItemStack item = player.getInventory().getSelectedItem();

        if (!this.blockInteractionThrottle.tryBegin(blockPos, face, player.getPosition(), System.nanoTime())) {
            rollbackBlock(blockPos, face);
            return;
        }

        if (!player.isSpectator() && isHeldItemDesynced(interaction.clientItem())) {
            rollbackBlock(blockPos, face);
            return;
        }

        if (!player.canInteractWithBlock(blockPos)) {
            rollbackBlock(blockPos, face);
            return;
        }

        CloudLevel level = player.getLevel();
        Block target = level.getLoadedBlock(blockPos);
        if (target == null || target.getState().getType() == BlockTypes.AIR) {
            rollbackBlock(blockPos, face);
            return;
        }

        player.interruptBlocking();

        Block side = target.getSide(face);

        BlockInteractionResult result = level.interactWithBlock(target, face, clickPos, item, player);
        if (result != BlockInteractionResult.PASS) {
            this.blockInteractionThrottle.markHandled();
            if (result == BlockInteractionResult.DENIED && !interaction.repeated() && level.isUnderSpawnProtection(blockPos, player)) {
                sendSpawnProtectionMessage();
            }

            rollbackBlock(blockPos, face);
            return;
        }

        if (!item.isEmpty()) {
            ItemStack afterUse = level.tryUseItem(target, face, clickPos, item, player);
            if (afterUse != null) {
                this.blockInteractionThrottle.markHandled();
                player.getInventory().setSelectedItem(afterUse);
                rollbackBlock(blockPos, face);
                return;
            }
        }

        if (!item.isEmpty()) {
            BlockPlacementResult placement = level.tryPlaceBlock(target, side, face, clickPos, item, player, true);
            if (placement != null) {
                this.blockInteractionThrottle.markHandled();
                player.getInventory().setSelectedItem(placement.remainingItem());
                this.reconcilePlacementPrediction(target.getPosition(), side.getPosition(), placement.position());
                return;
            }
        }

        if (!item.isEmpty() && !interaction.repeated()) {
            ItemStack afterUse = level.tryActivateItem(item, player);
            if (afterUse != null) {
                this.blockInteractionThrottle.markHandled();
                this.blockItemActivationTick = player.getServer().getTick();
                player.getInventory().setSelectedItem(afterUse);
                rollbackBlock(blockPos, face);
                return;
            }
        }

        rollbackBlock(blockPos, face);
    }

    private void handleItemUseInAir(@Nullable ItemData clientItemData, Direction face) {
        if (this.usingItemOnBlock || this.blockItemActivationTick == player.getServer().getTick()) {
            return;
        }

        ItemStack useItem = player.getInventory().getSelectedItem();
        if (isHeldItemDesynced(clientItemData)) {
            if (useItem.getType() == ItemTypes.CROSSBOW && useItem.get(ItemDataComponents.CHARGED_PROJECTILE) != null) {
                player.consumeRecentCompletedItemUse();
            }

            player.sendHeldItemSlot();
            return;
        }

        if (player.isUsingItem() && ArmorItemHandlers.armorSlot(useItem) == -1) {
            return;
        }

        Vector3f directionVector = player.getDirectionVector();
        PlayerInteractEvent interactEvent = new PlayerInteractEvent(player, useItem, directionVector, face, PlayerInteractAction.RIGHT_CLICK_AIR);
        player.getServer().getEventManager().fire(interactEvent);

        if (interactEvent.cancellation().isCancelled()) {
            player.sendHeldItemSlot();
            return;
        }

        if (!useItem.isEmpty()) {
            if (CloudItemRegistry.get().getComponent(useItem.getType(), ItemBehaviors.BLOCKS_ATTACKS) == null) {
                player.interruptBlocking();
            }

            CloudLevel level = player.getLevel();
            ItemStack afterUse = level.tryActivateItem(useItem, player);
            if (afterUse != null) {
                player.getInventory().setSelectedItem(afterUse);
                if (afterUse.equals(useItem) && !player.isUsingItem()) {
                    player.sendHeldItemSlot();
                }
            }
        }
    }

    private void reconcilePlacementPrediction(Vector3i clicked, Vector3i adjacent, Vector3i placed) {
        if (placed.equals(clicked)) {
            sendBlockCorrections(List.of(adjacent));
        } else if (placed.equals(adjacent)) {
            sendBlockCorrections(List.of(clicked));
        } else {
            sendBlockCorrections(List.of(clicked, adjacent));
        }
    }

    private void sendSpawnProtectionMessage() {
        player.sendActionBar(Component.translatable("cloudburst.spawnprotection.denied"));
    }

    private void rollbackBlock(Vector3i blockPos, Direction face) {
        if (blockPos.distanceSquared(player.getPosition().toInt()) > 10000) {
            return;
        }

        Set<Vector3i> positions = new LinkedHashSet<>();
        Vector3i adjacent = face.relative(blockPos);
        positions.add(blockPos);
        positions.add(adjacent);

        ItemStack item = player.getInventory().getSelectedItem();
        if (!item.isEmpty()) {
            GetBlockStateHandler blockState = CloudItemRegistry.get()
                    .requireComponent(item.getType(), ItemBehaviors.GET_BLOCK);
            BlockState placement = blockState.execute(item).orElse(null);
            if (placement != null && placement.getType().getTraits().contains(BlockTraits.IS_UPPER_BLOCK)) {
                positions.add(blockPos.add(0, 1, 0));
                positions.add(adjacent.add(0, 1, 0));
            }
        }

        sendBlockCorrections(positions);
        player.sendHeldItemSlot();
    }

    private void sendBlockCorrections(Collection<Vector3i> positions) {
        CloudLevel level = player.getLevel();
        List<Block> blocks = new ArrayList<>(positions.size());
        for (Vector3i position : positions) {
            if (!level.isOutsideBuildHeight(position.getY())) {
                Block block = level.getLoadedBlock(position);
                if (block != null) {
                    blocks.add(block);
                }
            }
        }

        if (!blocks.isEmpty()) {
            level.sendBlocks(new CloudPlayer[]{player}, blocks.toArray(Block[]::new));
        }
    }

    private void processInputFlags(Set<PlayerAuthInputData> inputData) {
        processGlidingInput(inputData);

        Set<PlayerAuthInputData> remainingInput = new HashSet<>(inputData);
        for (PlayerAuthInputData input : inputData) {
            remainingInput.remove(input);
            switch (input) {
                case START_SPRINTING: {
                    if (remainingInput.contains(PlayerAuthInputData.STOP_SPRINTING) || player.isSprinting()) {
                        break;
                    }

                    if (player.isFoodEnabled() && player.getFoodLevel() <= 6) {
                        player.sendFlags(player);
                        break;
                    }

                    PlayerToggleSprintEvent event = new PlayerToggleSprintEvent(player, true);
                    player.getServer().getEventManager().fire(event);
                    if (event.cancellation().isCancelled()) {
                        player.sendFlags(player);
                    } else {
                        player.setSprinting(true);
                    }

                    break;
                }
                case STOP_SPRINTING: {
                    if (!remainingInput.contains(PlayerAuthInputData.START_SPRINTING) && player.isSprinting()) {
                        PlayerToggleSprintEvent event = new PlayerToggleSprintEvent(player, false);
                        player.getServer().getEventManager().fire(event);
                        if (event.cancellation().isCancelled()) {
                            player.sendFlags(player);
                        } else {
                            player.setSprinting(false);
                        }
                    }

                    if (player.isSwimming()) {
                        PlayerToggleSwimEvent event = new PlayerToggleSwimEvent(player, false);
                        player.getServer().getEventManager().fire(event);
                        if (event.cancellation().isCancelled()) {
                            player.sendFlags(player);
                        } else {
                            player.setSwimming(false);
                        }
                    }

                    break;
                }
                case START_SNEAKING: {
                    PlayerToggleSneakEvent event = new PlayerToggleSneakEvent(player, true);
                    player.getServer().getEventManager().fire(event);
                    if (event.cancellation().isCancelled()) {
                        player.sendFlags(player);
                    } else {
                        player.setSneaking(true);
                    }

                    break;
                }
                case STOP_SNEAKING: {
                    PlayerToggleSneakEvent event = new PlayerToggleSneakEvent(player, false);
                    player.getServer().getEventManager().fire(event);
                    if (event.cancellation().isCancelled()) {
                        player.sendFlags(player);
                    } else {
                        player.setSneaking(false);
                    }

                    break;
                }
                case START_SWIMMING: {
                    PlayerToggleSwimEvent event = new PlayerToggleSwimEvent(player, true);
                    player.getServer().getEventManager().fire(event);
                    if (event.cancellation().isCancelled()) {
                        player.sendFlags(player);
                    } else {
                        player.setSwimming(true);
                    }

                    break;
                }
                case STOP_SWIMMING: {
                    PlayerToggleSwimEvent event = new PlayerToggleSwimEvent(player, false);
                    player.getServer().getEventManager().fire(event);
                    if (event.cancellation().isCancelled()) {
                        player.sendFlags(player);
                    } else {
                        player.setSwimming(false);
                    }

                    break;
                }
                case START_GLIDING:
                case STOP_GLIDING:
                    break;
                case START_CRAWLING: {
                    PlayerToggleCrawlEvent event = new PlayerToggleCrawlEvent(player, true);
                    player.getServer().getEventManager().fire(event);
                    if (event.cancellation().isCancelled()) {
                        player.sendFlags(player);
                    } else {
                        player.setCrawling(true);
                    }

                    break;
                }
                case STOP_CRAWLING:
                    PlayerToggleCrawlEvent event = new PlayerToggleCrawlEvent(player, false);
                    player.getServer().getEventManager().fire(event);
                    if (event.cancellation().isCancelled()) {
                        player.sendFlags(player);
                    } else {
                        player.setCrawling(false);
                    }

                    break;
                case START_SPIN_ATTACK:
                    break;
                case STOP_SPIN_ATTACK:
                    break;
                case START_JUMPING:
                    player.getServer().getEventManager().fire(new PlayerJumpEvent(player));
                    if (player.isOnGround() && (player.isSurvival() || player.isAdventure())) {
                        player.addExhaustion(player.isSprinting() ? 0.2f : 0.05f, player.isSprinting() ? ExhaustionReason.JUMP_SPRINT : ExhaustionReason.JUMP);
                    }

                    break;
                case MISSED_SWING:
                    player.swingAtAir();
                    break;
                case START_FLYING:
                    if (!player.getServer().getAllowFlight() && !player.getAbilities().get(org.cloudburstmc.api.player.Ability.MAY_FLY)) {
                        player.kick(Component.translatable("cloudburst.disconnect.flying"), KickCause.FLYING_PLAYER);
                    } else {
                        FlightRequests.apply(player, true, FlightRequestSource.MOVEMENT_INPUT);
                    }

                    break;
                case STOP_FLYING:
                    FlightRequests.apply(player, false, FlightRequestSource.MOVEMENT_INPUT);
                    break;
                default:
                    break;
            }
        }

        player.flushEntityData();
    }

    private void processGlidingInput(Set<PlayerAuthInputData> inputData) {
        Set<PlayerAuthInputData> remainingInput = new HashSet<>(inputData);
        for (PlayerAuthInputData input : inputData) {
            remainingInput.remove(input);
            switch (input) {
                case START_GLIDING:
                    if (!remainingInput.contains(PlayerAuthInputData.STOP_GLIDING)) {
                        player.tryStartGliding();
                    }

                    break;
                case STOP_GLIDING:
                    player.stopGliding();
                    break;
                default:
                    break;
            }
        }
    }

    @Override
    public PacketSignal handle(RequestAbilityPacket packet) {
        if (packet.getType() != org.cloudburstmc.protocol.bedrock.data.Ability.Type.BOOLEAN) {
            return PacketSignal.HANDLED;
        }

        org.cloudburstmc.protocol.bedrock.data.Ability requested = packet.getAbility();
        if (requested == org.cloudburstmc.protocol.bedrock.data.Ability.FLYING) {
            boolean wantsToFly = packet.isBoolValue();
            if (wantsToFly && !player.getAbilities().get(org.cloudburstmc.api.player.Ability.MAY_FLY)) {
                player.getAbilities().update();
                return PacketSignal.HANDLED;
            }

            FlightRequests.apply(player, wantsToFly, FlightRequestSource.ABILITY_REQUEST);
            return PacketSignal.HANDLED;
        }

        if (requested == org.cloudburstmc.protocol.bedrock.data.Ability.NO_CLIP) {
            if (!player.getAbilities().get(org.cloudburstmc.api.player.Ability.NO_CLIP)) {
                player.getAbilities().update();
            }

            return PacketSignal.HANDLED;
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(EmotePacket packet) {
        if (!player.isSpawned()) {
            return PacketSignal.HANDLED;
        }

        player.resetLastActionTime();
        if (packet.getRuntimeEntityId() != player.getRuntimeId()) {
            log.warn("{} sent EmotePacket with invalid entity id: {} != {}", player.getName(), packet.getRuntimeEntityId(), player.getRuntimeId());
            return PacketSignal.HANDLED;
        }

        for (CloudPlayer p : this.player.getViewers()) {
            p.sendPacket(packet);
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(PacketViolationWarningPacket packet) {
        log.warn("Received packet violation warning: {}", packet.toString());
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(MobEquipmentPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        player.resetLastActionTime();

        if (packet.getContainerId() != ContainerId.INVENTORY) {
            return PacketSignal.HANDLED;
        }

        int newSlot = packet.getHotbarSlot();
        if (newSlot < 0 || newSlot > 8) {
            player.sendHotbarSelection();
            return PacketSignal.HANDLED;
        }

        if (player.getSelectedHotbarSlot() != newSlot) {
            applyClientHotbarSlot(newSlot);
        }

        return PacketSignal.HANDLED;
    }

    private void applyClientHotbarSlot(int slot) {
        ItemStack heldItem = player.getInventory().getItem(slot);
        PlayerItemHeldEvent event = new PlayerItemHeldEvent(player, heldItem, slot);
        player.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            player.sendHotbarSelection();
            return;
        }

        player.acknowledgeHotbarSlot(slot);
    }

    private @Nullable Location performRespawn() {
        if (!player.isSpawned() || player.isAlive() || !player.isOnline()) {
            return null;
        }

        if (player.getServer().isHardcore()) {
            player.ban("Died in hardcore mode", null, "Server", true);
            return null;
        }

        player.closeInventory(InventoryCloseReason.DEATH);
        resetInteractionState();
        player.stopSleep();

        Location respawnLocation = player.findRespawnPosition();
        boolean bedSpawn = false;
        boolean anchorSpawn = false;

        Set<PlayerRespawnFlag> respawnFlags = EnumSet.noneOf(PlayerRespawnFlag.class);
        if (respawnLocation != null) {
            RespawnConfig config = player.getRespawnConfig();
            if (config != null) {
                if (config.spawnType() == RespawnConfig.SpawnType.BED) {
                    respawnFlags.add(PlayerRespawnFlag.BED_SPAWN);
                    bedSpawn = true;
                } else {
                    respawnFlags.add(PlayerRespawnFlag.ANCHOR_SPAWN);
                    anchorSpawn = true;
                }
            }
        } else {
            respawnLocation = player.getServer().getDefaultLevel().getSafeSpawn();
        }

        PlayerRespawnEvent respawnEvent = new PlayerRespawnEvent(player, respawnLocation, PlayerRespawnReason.DEATH, respawnFlags);
        player.getServer().getEventManager().fire(respawnEvent);
        respawnLocation = respawnEvent.getRespawnLocation();

        if (!player.teleportForRespawn(respawnLocation)) {
            return null;
        }

        player.setSprinting(false);
        player.setSneaking(false);
        player.setSwimming(false);
        player.setGliding(false);
        player.setCrawling(false);
        player.getAbilities().set(Ability.FLYING, false);
        player.getData().set(EntityDataTypes.AIR_SUPPLY, (short) 400);
        player.deadTicks = 0;
        player.clearActivePotionEffects(PotionEffectCause.DEATH);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().reset();

        player.recalculateBoundingBox();
        player.sendAttributes();
        player.sendData(player);
        player.getAbilities().update();
        player.getInventoryManager().sendAllInventories();
        player.refreshViewers();
        player.scheduleUpdate();

        PlayerPostRespawnEvent postRespawnEvent = new PlayerPostRespawnEvent(player, respawnLocation, bedSpawn, anchorSpawn);
        player.getServer().getEventManager().fire(postRespawnEvent);
        return respawnLocation;
    }

    private void completeRespawnHandshake() {
        if (!this.awaitingRespawnCompletion || !player.isAlive()) {
            return;
        }

        this.awaitingRespawnCompletion = false;

        EntityEventPacket respawnPacket = new EntityEventPacket();
        respawnPacket.setRuntimeEntityId(player.getRuntimeId());
        respawnPacket.setType(EntityEventType.RESPAWN);
        respawnPacket.setData(0);
        player.sendPacket(respawnPacket);

        player.sendAttributes();
        player.recalculateBoundingBox();
        player.sendData(player);
        player.refreshBossBars();
    }

    private void resetInteractionState() {
        this.blockInteractionThrottle.reset();
        this.usingItemOnBlock = false;
        this.blockItemActivationTick = Integer.MIN_VALUE;
        this.completedBreakPosition = null;
        clearBlockBreak();
        player.setUsingItem(false);
    }

    @Override
    public PacketSignal handle(PlayerActionPacket packet) {
        if (!player.isSpawned() || (!player.isAlive() && packet.getAction() != PlayerActionType.RESPAWN)) {
            return PacketSignal.HANDLED;
        }

        player.resetLastActionTime();

        packet.setRuntimeEntityId(player.getRuntimeId());

        switch (packet.getAction()) {
            case START_ITEM_USE_ON:
                this.usingItemOnBlock = true;
                break;
            case STOP_ITEM_USE_ON:
                this.usingItemOnBlock = false;
                break;
            case GET_UPDATED_BLOCK:
                break; //TODO
            case DROP_ITEM:
                break; //TODO
            case STOP_SLEEP:
                player.stopSleep();
                break;
            case RESPAWN:
                completeRespawnHandshake();
                break;
            case DIMENSION_CHANGE_REQUEST_OR_CREATIVE_DESTROY_BLOCK:
            default:
                break;
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(InteractPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        if (packet.getAction() != InteractPacket.Action.MOUSEOVER) {
            player.resetLastActionTime();
        }

        Entity targetEntity = player.getLevel().getEntityByRuntimeId(packet.getRuntimeEntityId());

        if (targetEntity == null || !player.isAlive() || !targetEntity.isAlive()) {
            return PacketSignal.HANDLED;
        }

        if (targetEntity instanceof DroppedItem || targetEntity instanceof EntityArrow || targetEntity instanceof ExperienceOrb) {
            player.kick(Component.translatable("cloudburst.disconnect.invalidEntityAttacked"), KickCause.INVALID_ENTITY_ATTACKED);
            log.warn(player.getServer().getLanguage().translate("cloudburst.player.invalidEntity", player.getName()));
            return PacketSignal.HANDLED;
        }

        switch (packet.getAction()) {
            case MOUSEOVER:
                if (packet.getRuntimeEntityId() == 0) {
                    break;
                }

                player.getServer().getEventManager().fire(new PlayerMouseOverEntityEvent(player, targetEntity));
                break;
            case LEAVE_VEHICLE:
                if (player.getVehicle() == null || player.getVehicle() != targetEntity) {
                    break;
                }

                Vector3f exitPosition = packet.getMousePosition() == null ? null
                        : packet.getMousePosition().sub(0, player.getBaseOffset(), 0);
                player.dismount(player.getVehicle(), true, exitPosition);
                break;
            case OPEN_INVENTORY:
                Entity storageTarget = targetEntity == player ? player.getVehicle() : targetEntity;
                if (storageTarget instanceof EntityChestBoat chestBoat) {
                    chestBoat.openStorage(player);
                    break;
                }

                if (((CloudEntity) targetEntity).getRuntimeId() != player.getRuntimeId()) {
                    break;
                }

                if (!(player.getOpenInventory() instanceof CloudPlayerInventoryView)) {
                    player.getInventoryManager().openView(new CloudPlayerInventoryView(player));
                }

                break;
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(BlockPickRequestPacket packet) {
        Vector3i position = packet.getBlockPosition();
        CloudLevel level = player.getLevel();
        if (!player.isAlive() || player.isSpectator() || !player.isSpawned()
                || level.isOutsideBuildHeight(position.getY())
                || level.getLoadedChunk(position) == null || !player.canInteractWithBlock(position)) {
            return PacketSignal.HANDLED;
        }

        Block block = level.getBlock(position.getX(), position.getY(), position.getZ());
        ItemStack item = block.requireComponent(BlockComponents.GET_PICK_BLOCK).execute(block);
        if (item.isEmpty()) {
            return PacketSignal.HANDLED;
        }

        boolean includeData = player.isCreative() && packet.isAddUserData();
        if (includeData) {
            switch (level.getLoadedBlockEntity(position)) {
                case ShulkerBoxBlockEntity box -> item = box.asItem();
                case BannerBlockEntity banner -> item = banner.asItem(true);
                case null, default -> {}
            }
        }

        int sourceSlot = player.getInventory().first(item);
        int targetSlot = ItemPickController.getTargetSlot(player.getInventory(), sourceSlot);

        PlayerPickBlockEvent event = new PlayerPickBlockEvent(player, block, item, includeData, targetSlot, sourceSlot);
        player.getServer().getEventManager().fire(event);
        if (!event.cancellation().isCancelled() && player.isAlive() && !player.isSpectator() && player.isSpawned()) {
            ItemPickController.pick(player.getInventory(), event.getItem(), event.getSourceSlot(), event.getTargetSlot(), player.isCreative());
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(EntityPickRequestPacket packet) {
        if (!player.isAlive() || player.isSpectator() || !player.isSpawned()) {
            return PacketSignal.HANDLED;
        }

        Entity entity = player.getLevel().getEntityByRuntimeId(packet.getRuntimeEntityId());
        if (entity == null || entity.isClosed() || !entity.isAlive()
                || !entity.getViewers().contains(player) || player.isEntityOutOfReach(entity)) {
            return PacketSignal.HANDLED;
        }

        boolean includeData = player.isCreative() && packet.isWithData();
        ItemStack item = entity.getPickItem(includeData);
        if (item.isEmpty()) {
            return PacketSignal.HANDLED;
        }

        int sourceSlot = player.getInventory().first(item);
        int targetSlot = ItemPickController.getTargetSlot(player.getInventory(), sourceSlot);

        PlayerPickEntityEvent event = new PlayerPickEntityEvent(player, entity, item, includeData, targetSlot, sourceSlot);
        player.getServer().getEventManager().fire(event);
        if (!event.cancellation().isCancelled() && player.isAlive() && !player.isSpectator() && player.isSpawned()) {
            ItemPickController.pick(player.getInventory(), event.getItem(), event.getSourceSlot(), event.getTargetSlot(), player.isCreative());
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(AnimatePacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        if (packet.getAction() == AnimatePacket.Action.SWING_ARM) {
            player.resetLastActionTime();
        }

        PlayerAnimationType animationType = switch (packet.getAction()) {
            case NO_ACTION -> PlayerAnimationType.NO_ACTION;
            case SWING_ARM -> PlayerAnimationType.SWING_ARM;
            case WAKE_UP -> PlayerAnimationType.WAKE_UP;
            case CRITICAL_HIT -> PlayerAnimationType.CRITICAL_HIT;
            case MAGIC_CRITICAL_HIT -> PlayerAnimationType.MAGIC_CRITICAL_HIT;
            default -> null;
        };

        if (animationType == null) {
            return PacketSignal.HANDLED;
        }

        PlayerAnimationEvent animationEvent = new PlayerAnimationEvent(player, animationType);
        player.getServer().getEventManager().fire(animationEvent);
        if (animationEvent.cancellation().isCancelled()) {
            return PacketSignal.HANDLED;
        }

        if (animationEvent.getAnimationType() == PlayerAnimationType.SWING_ARM) {
            player.interruptBlocking();
        }

        AnimatePacket animatePacket = new AnimatePacket();
        animatePacket.setRuntimeEntityId(player.getRuntimeId());
        animatePacket.setAction(switch (animationEvent.getAnimationType()) {
            case NO_ACTION -> AnimatePacket.Action.NO_ACTION;
            case SWING_ARM -> AnimatePacket.Action.SWING_ARM;
            case WAKE_UP -> AnimatePacket.Action.WAKE_UP;
            case CRITICAL_HIT -> AnimatePacket.Action.CRITICAL_HIT;
            case MAGIC_CRITICAL_HIT -> AnimatePacket.Action.MAGIC_CRITICAL_HIT;
        });
        CloudServer.broadcastPacket(player.getViewers(), animatePacket);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(SetHealthPacket packet) {
        // Cannot be trusted. Use UpdateAttributePacket instead
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(EntityEventPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        if (packet.getType() == EntityEventType.EATING_ITEM) {
            if (packet.getData() == 0 || packet.getRuntimeEntityId() != player.getRuntimeId()) {
                return PacketSignal.HANDLED;
            }

            packet.setRuntimeEntityId(player.getRuntimeId());

            player.sendPacket(packet);
            CloudServer.broadcastPacket(player.getViewers(), packet);
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(CommandRequestPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        player.resetLastActionTime();

        CommandOriginData origin = packet.getCommandOriginData();
        if (origin == null || origin.getOrigin() != CommandOriginType.PLAYER) {
            return PacketSignal.HANDLED;
        }

        String command = packet.getCommand();
        if (command == null || command.isBlank()) {
            return PacketSignal.HANDLED;
        }

        PlayerCommandPreprocessEvent playerCommandPreprocessEvent = new PlayerCommandPreprocessEvent(player, command);
        player.getServer().getEventManager().fire(playerCommandPreprocessEvent);
        if (playerCommandPreprocessEvent.cancellation().isCancelled()) {
            return PacketSignal.HANDLED;
        }

        player.getServer().dispatchCommand(playerCommandPreprocessEvent.getPlayer(), playerCommandPreprocessEvent.getMessage());

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(TextPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        player.resetLastActionTime();

        if (packet.getType() == TextPacket.Type.CHAT) {
            player.chat(packet.getMessage(CharSequence.class).toString());
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ModalFormResponsePacket packet) {
        this.player.getFormManager().handleResponse(packet);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(NpcRequestPacket packet) {
        this.player.getNpcDialogueManager().handleRequest(packet);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ServerboundDataStorePacket packet) {
        this.player.getDialogManager().handleUpdate(packet);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ServerboundDataDrivenScreenClosedPacket packet) {
        this.player.getDialogManager().handleClose(packet);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ServerSettingsRequestPacket packet) {
        this.player.getFormManager().handleSettingsRequest();
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ContainerClosePacket packet) {
        if (!player.isSpawned()) {
            return PacketSignal.HANDLED;
        }

        player.handleClientContainerClose(packet);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(VirtualContainerClosePacket packet) {
        if (this.player.isSpawned()) {
            this.player.getInventoryManager().handleVirtualWindowClose(packet);
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(InventoryContentPacket packet) {
        // Clients must not be allowed to overwrite server inventory state.
        // Re-sync all inventories so the client reflects the authoritative state.
        if (player.isSpawned()) {
            player.getInventoryManager().sendAllInventories();
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(BlockEntityDataPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            return PacketSignal.HANDLED;
        }

        Vector3i blockPos = packet.getBlockPosition();
        if (blockPos.distanceSquared(player.getPosition().toInt()) > 10000) {
            return PacketSignal.HANDLED;
        }

        CloudLevel level = player.getLevel();
        BaseBlockEntity blockEntity = (BaseBlockEntity) level.getLoadedBlockEntity(blockPos);
        if (blockEntity != null && blockEntity.isSpawnable()) {
            if (level.isUnderSpawnProtection(blockPos, player) || !blockEntity.updateFromClient(packet.getData(), player)) {
                level.sendBlockEntityUpdate(blockEntity, player);
            }
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(RequestChunkRadiusPacket packet) {
        player.setChunkRadius(packet.getRadius());
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(SetPlayerGameTypePacket packet) {
        SetPlayerGameTypePacket correction = new SetPlayerGameTypePacket();
        correction.setGamemode(GameModeNetworkMapping.playerTypeId(player.getGameMode()));
        player.sendPacket(correction);
        player.getAbilities().update();
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(MapInfoRequestPacket packet) {
        ((CloudServer) player.getServer()).maps().request(player, packet.getUniqueMapId());
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(MapCreateLockedCopyPacket packet) {
        ((CloudServer) this.player.getServer()).maps().sendLockedPreview(this.player, packet.getOriginalMapId(), packet.getNewMapId());
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ItemStackRequestPacket packet) {
        this.player.resetLastActionTime();
        this.player.getInventoryRequestQueue().handlePacket(packet);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(InventoryTransactionPacket packet) {
        if (!player.isSpawned() || !player.isAlive()) {
            player.getInventoryManager().sendAllInventories();
            return PacketSignal.HANDLED;
        }

        if (player.isSpectator()) {
            if (packet.getTransactionType() == InventoryTransactionType.ITEM_USE && packet.getActionType() == 0) {
                handleItemUse(new ItemInteraction(0, packet.getBlockPosition(),
                        Direction.fromIndex(packet.getBlockFace()), packet.getClickPosition(), packet.getItemInHand(),
                        packet.getTriggerType() == ItemUseTransaction.TriggerType.SIMULATION_TICK));
            } else {
                player.getInventoryManager().sendAllInventories();
            }

            return PacketSignal.HANDLED;
        }

        player.resetLastActionTime();

        switch (packet.getTransactionType()) {
            case ITEM_USE, ITEM_USE_ON_ENTITY, ITEM_RELEASE -> {
                int slot = packet.getHotbarSlot();
                if (slot >= 0 && slot <= 8 && player.getSelectedHotbarSlot() != slot) {
                    applyClientHotbarSlot(slot);
                }
            }

            default -> {
            }
        }

        switch (packet.getTransactionType()) {
            case NORMAL:
                if (BookEditor.isInventoryPrediction(packet.getActions())) {
                    return PacketSignal.HANDLED;
                }

                if (packet.getActions().size() == 2) {
                    InventoryActionData worldAction = null;
                    InventoryActionData containerAction = null;

                    for (InventoryActionData action : packet.getActions()) {
                        if (action.getSource().getType() == InventorySource.Type.WORLD_INTERACTION && action.getSource().getFlag() == InventorySource.Flag.DROP_ITEM) {
                            worldAction = action;
                        } else {
                            containerAction = action;
                        }
                    }

                    if (worldAction != null && containerAction != null) {
                        int slot = containerAction.getSlot();
                        if (slot < 0 || slot > 8) {
                            return PacketSignal.HANDLED;
                        }

                        ItemStack currentItem = player.getInventoryStorage().getItem(slot);
                        if (currentItem.isEmpty()) {
                            return PacketSignal.HANDLED;
                        }

                        if (currentItem.get(ItemDataComponents.ITEM_LOCK) != null) {
                            player.getInventoryManager().sendAllInventories();
                            return PacketSignal.HANDLED;
                        }

                        boolean dropAll = worldAction.getToItem().getCount() > 1;
                        ItemStack dropItem = dropAll ? currentItem : currentItem.withCount(1);
                        ItemStack newItem = dropAll ? ItemStack.EMPTY : currentItem.withCount(currentItem.getCount() - 1);

                        Runnable drop = player.prepareInventoryDrop(dropItem);
                        if (drop == null || !currentItem.equals(player.getInventoryStorage().getItem(slot))) {
                            player.getInventoryManager().sendAllInventories();
                            return PacketSignal.HANDLED;
                        }

                        player.getInventoryStorage().setItem(slot, newItem);
                        drop.run();
                        return PacketSignal.HANDLED;
                    }
                }

                log.debug("Ignoring unsupported normal inventory transaction from {} ({} actions)", player.getName(), packet.getActions().size());
                return PacketSignal.HANDLED;
            case INVENTORY_MISMATCH:
                player.getInventoryManager().sendAllInventories();
                return PacketSignal.HANDLED;
            case ITEM_USE:
                handleItemUse(new ItemInteraction(packet.getActionType(), packet.getBlockPosition(),
                        Direction.fromIndex(packet.getBlockFace()), packet.getClickPosition(), packet.getItemInHand(),
                        packet.getTriggerType() == ItemUseTransaction.TriggerType.SIMULATION_TICK));
                player.getInventoryRequestQueue().acknowledgeLegacyTransaction(packet.getLegacyRequestId(), packet.getLegacySlots());
                return PacketSignal.HANDLED;
            case ITEM_USE_ON_ENTITY: {
                ItemStack heldItem = player.getInventory().getSelectedItem();
                if (!heldItem.isEmpty() && CloudItemRegistry.get().getComponent(heldItem.getType(), ItemBehaviors.STAB) != null) {
                    break;
                }

                Entity target = player.getLevel().getEntityByRuntimeId(packet.getRuntimeEntityId());
                if (target == null || !target.isAlive()) {
                    break;
                }

                if (target instanceof DroppedItem || target instanceof EntityArrow || target instanceof ExperienceOrb) {
                    break;
                }

                if (player.isEntityOutOfReach(target)) {
                    break;
                }

                Vector3f clickPos = packet.getClickPosition();
                switch (packet.getActionType()) {
                    case 0: { // interact with entity
                        if (!(target instanceof CloudEntity entity)) {
                            break;
                        }

                        PlayerInteractEntityEvent interactEntityEvent = new PlayerInteractEntityEvent(player, target, heldItem, clickPos);
                        player.getServer().getEventManager().fire(interactEntityEvent);
                        if (interactEntityEvent.cancellation().isCancelled()) {
                            break;
                        }

                        entity.handleInteraction(player, heldItem, clickPos);
                        break;
                    }
                    case 1: { // attack entity
                        player.attack(target);
                        break;
                    }
                    default:
                        break;
                }

                break;
            }
            case ITEM_RELEASE:
                if (packet.getActionType() == 0) {
                    player.releaseUsingItem();
                }

                break;
            default:
                player.getInventoryManager().sendAllInventories();
                break;
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(RespawnPacket packet) {
        if (player.isAlive() || packet.getState() != RespawnPacket.State.CLIENT_READY) {
            return PacketSignal.HANDLED;
        }

        this.awaitingRespawnCompletion = true;
        Location respawnLocation = performRespawn();
        if (respawnLocation == null) {
            this.awaitingRespawnCompletion = false;
            return PacketSignal.HANDLED;
        }

        RespawnPacket response = new RespawnPacket();
        response.setRuntimeEntityId(0);
        response.setPosition(respawnLocation.getPosition());
        response.setState(RespawnPacket.State.SERVER_READY);
        player.sendPacket(response);
        player.sendPosition(player.getPosition(), player.getYaw(), player.getPitch(), MovePlayerPacket.Mode.RESPAWN);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ShowCreditsPacket packet) {
        if (packet.getStatus() == ShowCreditsPacket.Status.END_CREDITS) {
            player.finishEndCredits();
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(BookEditPacket packet) {
        if (!BookEditor.edit(this.player, packet)) {
            this.player.sendInventoryContents();
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(LecternUpdatePacket packet) {
        if (!(this.player.getInventoryManager().getView() instanceof CloudLecternView view) || !view.getBlock().getPosition().equals(packet.getBlockPosition())) {
            return PacketSignal.HANDLED;
        }

        if (!view.isAvailable()) {
            this.player.getInventoryManager().closeView(InventoryCloseReason.CANT_USE);
            return PacketSignal.HANDLED;
        }

        LecternBlockEntity lectern = view.lecternEntity();
        int oldPage = lectern.getPage();
        if (packet.getPage() == oldPage) {
            view.closeByReader();
            return PacketSignal.HANDLED;
        }

        int requested = Math.clamp(packet.getPage(), Math.max(0, oldPage - 1), Math.min(oldPage + 1, lectern.lastPage()));
        if (requested != oldPage) {
            PlayerLecternPageChangeEvent event = new PlayerLecternPageChangeEvent(this.player, view, lectern, requested);
            this.player.getServer().getEventManager().fire(event);
            if (this.player.getInventoryManager().getView() != view || !view.isAvailable()) {
                return PacketSignal.HANDLED;
            }

            if (!event.cancellation().isCancelled() && lectern.getBook().equals(event.getBook()) && lectern.getPage() == oldPage) {
                lectern.setPage(event.getNewPage());
                if (lectern.getPage() != oldPage) {
                    return PacketSignal.HANDLED;
                }
            }
        }

        this.player.getLevel().sendBlockEntityUpdate(lectern, this.player);
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ToggleCrafterSlotRequestPacket packet) {
        if (this.player.isSpectator() || !(this.player.getInventoryManager().getView() instanceof CloudCrafterView view) || !view.getBlock().getPosition().equals(packet.getBlockPosition())) {
            return PacketSignal.HANDLED;
        }

        if (!view.isAvailable()) {
            this.player.getInventoryManager().closeView(InventoryCloseReason.CANT_USE);
            return PacketSignal.HANDLED;
        }

        CrafterBlockEntity crafter = view.crafterEntity();
        if (!crafter.toggleSlot(packet.getSlot(), packet.isDisabled())) {
            this.player.getLevel().sendBlockEntityUpdate(crafter, this.player);
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(SetLocalPlayerAsInitializedPacket packet) {
        if (player.isClientInitialized() || !player.isSpawned() || packet.getRuntimeEntityId() != player.getRuntimeId()) {
            return PacketSignal.HANDLED;
        }

        player.completeClientInitialization();
        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(ServerboundLoadingScreenPacket packet) {
        if (packet.getType() == ServerboundLoadingScreenPacketType.END_LOADING_SCREEN) {
            this.player.completeWorldLoading(packet.getLoadingScreenId());
        }

        return PacketSignal.HANDLED;
    }

    @Override
    public PacketSignal handle(SubChunkRequestPacket packet) {
        if (packet.getDimension() != this.player.getLevel().getDimension()) {
            return PacketSignal.HANDLED;
        }

        Vector3i center = packet.getSubChunkPosition();
        List<SubChunkData> responseChunks = new ArrayList<>(packet.getPositionOffsets().size());

        int minSectionY = this.player.getLevel().getMinSectionY();
        int maxSectionY = minSectionY + this.player.getLevel().getSectionsCount() - 1;

        Long2IntMap servedPerColumn = new Long2IntOpenHashMap();
        for (Vector3i offset : packet.getPositionOffsets()) {
            int sectionY = center.getY() + offset.getY();
            int chunkX = center.getX() + offset.getX();
            int chunkZ = center.getZ() + offset.getZ();

            SubChunkData subChunkData = new SubChunkData();
            subChunkData.setPosition(offset);

            if (sectionY < minSectionY || sectionY > maxSectionY) {
                subChunkData.setResult(SubChunkRequestResult.INDEX_OUT_OF_BOUNDS);
                subChunkData.setHeightMapType(HeightMapDataType.NO_DATA);
                subChunkData.setRenderHeightMapType(HeightMapDataType.NO_DATA);
                responseChunks.add(subChunkData);
                continue;
            }

            CloudLevel level = player.getLevel();
            CloudChunk chunk = level.getLoadedChunk(chunkX, chunkZ);

            if (chunk == null) {
                subChunkData.setResult(SubChunkRequestResult.CHUNK_NOT_FOUND);
                subChunkData.setHeightMapType(HeightMapDataType.NO_DATA);
                subChunkData.setRenderHeightMapType(HeightMapDataType.NO_DATA);
                responseChunks.add(subChunkData);
                continue;
            }

            // Array index for this sectionY
            int sectionIdx = sectionY - minSectionY;

            try (LockedChunk locked = chunk.lockForRead()) {
                CloudChunkSection section = (CloudChunkSection) locked.getSection(sectionIdx);

                byte[] heightMap = new byte[256];
                boolean allHigher = true;
                boolean allLower = true;
                for (int hx = 0; hx < 16; hx++) {
                    for (int hz = 0; hz < 16; hz++) {
                        int highestY = locked.getHighestBlock(hx, hz);
                        int heightSectionCoord;
                        if (highestY < 0) {
                            // Empty column, treat as below all sections
                            heightSectionCoord = minSectionY - 1;
                        } else {
                            heightSectionCoord = highestY >> 4;
                        }

                        int idx = (hz << 4) | hx;
                        if (heightSectionCoord > sectionY) {
                            heightMap[idx] = 16;
                            allLower = false;
                        } else if (heightSectionCoord < sectionY) {
                            heightMap[idx] = -1;
                            allHigher = false;
                        } else {
                            heightMap[idx] = (byte) (highestY & 0xf);
                            allHigher = false;
                            allLower = false;
                        }
                    }
                }

                HeightMapDataType hMapType;
                if (allHigher) {
                    hMapType = HeightMapDataType.TOO_HIGH;
                } else if (allLower) {
                    hMapType = HeightMapDataType.TOO_LOW;
                } else {
                    hMapType = HeightMapDataType.HAS_DATA;
                }

                subChunkData.setHeightMapType(hMapType);
                subChunkData.setRenderHeightMapType(hMapType);
                if (hMapType == HeightMapDataType.HAS_DATA) {
                    subChunkData.setHeightMapData(Unpooled.copiedBuffer(heightMap));
                    subChunkData.setRenderHeightMapData(Unpooled.copiedBuffer(heightMap));
                }

                if (section == null || section.isEmpty()) {
                    subChunkData.setResult(SubChunkRequestResult.SUCCESS_ALL_AIR);
                } else {
                    subChunkData.setResult(SubChunkRequestResult.SUCCESS);

                    ByteBuf sectionBuf = ByteBufAllocator.DEFAULT.ioBuffer();
                    try {
                        int minBlockY = sectionY * 16;
                        int maxBlockY = minBlockY + 15;
                        Set<? extends BlockEntity> tiles = locked.getBlockEntities();
                        section.writeToNetwork(sectionBuf, sectionY, clientStates(tiles, minBlockY, maxBlockY));

                        // Append block entities in this section
                        if (!tiles.isEmpty()) {
                            try (ByteBufOutputStream stream = new ByteBufOutputStream(sectionBuf);
                                 NBTOutputStream nbtOut = NbtUtils.createNetworkWriter(stream)) {
                                for (BlockEntity tile : tiles) {
                                    Vector3i pos = tile.getPosition();
                                    if (pos.getY() >= minBlockY && pos.getY() <= maxBlockY && tile instanceof BaseBlockEntity) {
                                        nbtOut.writeTag(((BaseBlockEntity) tile).getChunkTag());
                                    }
                                }
                            } catch (IOException e) {
                                log.error("Error encoding block entity in sub-chunk ({},{},{})", chunkX, sectionY, chunkZ, e);
                            }
                        }

                        subChunkData.setData(sectionBuf);
                        sectionBuf = null;
                    } finally {
                        if (sectionBuf != null) {
                            sectionBuf.release();
                        }
                    }
                }
            }

            SubChunkRequestResult result = subChunkData.getResult();
            if (result == SubChunkRequestResult.SUCCESS || result == SubChunkRequestResult.SUCCESS_ALL_AIR) {
                long columnKey = CloudChunk.key(chunkX, chunkZ);
                servedPerColumn.mergeInt(columnKey, 1, Integer::sum);
            }

            responseChunks.add(subChunkData);
        }

        SubChunkPacket response = new SubChunkPacket();
        response.setDimension(packet.getDimension());
        response.setCenterPosition(center);
        response.setSubChunks(responseChunks);
        if (!player.sendPacket(response)) {
            response.release();
            return PacketSignal.HANDLED;
        }

        servedPerColumn.long2IntEntrySet().forEach(entry -> {
            long key = entry.getLongKey();
            int chunkX2 = CloudChunk.fromKeyX(key);
            int chunkZ2 = CloudChunk.fromKeyZ(key);
            player.recordSubChunkServed(chunkX2, chunkZ2, entry.getIntValue());
        });

        return PacketSignal.HANDLED;
    }

    private static Map<Integer, BlockState> clientStates(Set<? extends BlockEntity> blockEntities, int minY, int maxY) {
        Map<Integer, BlockState> shown = new HashMap<>();
        for (BlockEntity blockEntity : blockEntities) {
            Vector3i position = blockEntity.getPosition();
            if (position.getY() < minY || position.getY() > maxY || !(blockEntity instanceof BaseBlockEntity entity) || entity.isClosed()) {
                continue;
            }

            BlockState state = entity.getClientBlockState();
            if (state != null) {
                shown.put(CloudChunkSection.blockIndex(position.getX() & 0xf, position.getY() & 0xf, position.getZ() & 0xf), state);
            }
        }

        return shown;
    }

}
