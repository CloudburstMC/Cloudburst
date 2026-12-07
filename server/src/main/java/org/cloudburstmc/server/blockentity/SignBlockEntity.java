package org.cloudburstmc.server.blockentity;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.blockentity.BlockEntityType;
import org.cloudburstmc.api.blockentity.Sign;
import org.cloudburstmc.api.blockentity.SignSide;
import org.cloudburstmc.api.blockentity.SignText;
import org.cloudburstmc.api.event.block.SignChangeEvent;
import org.cloudburstmc.api.level.chunk.Chunk;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.adventure.BedrockLegacyTextSerializer;
import org.cloudburstmc.protocol.bedrock.packet.OpenSignPacket;
import org.cloudburstmc.server.blockentity.data.CloudSignData;
import org.cloudburstmc.server.blockentity.data.CloudSignTextData;
import org.cloudburstmc.server.player.CloudPlayer;

import java.util.Objects;
import java.util.Set;

public class SignBlockEntity extends BaseBlockEntity implements Sign {

    private static final String LOCKED_FOR_EDITING_BY = "LockedForEditingBy";
    private static final long UNLOCKED = -1;
    private static final int MAX_LINE_LENGTH = 255;
    private static final float WALL_SIGN_OFFSET = 7 / 16f;
    private static final float SEGMENT_DEGREES = 22.5f;

    private final CloudSignData persistenceState;

    private @Nullable CloudPlayer editor;
    private boolean editingFront;
    private boolean editorPending;

    public SignBlockEntity(BlockEntityType<?> type, Chunk chunk, Vector3i position) {
        CloudSignData state = new CloudSignData();
        super(type, chunk, position, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudSignData data() {
        return this.persistenceState;
    }

    @Override
    public SignText getText(boolean front) {
        return this.side(front).toSignText();
    }

    @Override
    public void setText(boolean front, SignText text) {
        Objects.requireNonNull(text, "text");
        this.side(front).apply(text);
        this.queueClientUpdate();
        this.setDirty();
    }

    @Override
    public boolean isWaxed() {
        return data().isWaxed();
    }

    @Override
    public void setWaxed(boolean waxed) {
        data().setWaxed(waxed);
        this.queueClientUpdate();
        this.setDirty();
    }

    @Override
    public void openEditor(Player player, boolean front) {
        this.editor = (CloudPlayer) player;
        this.editingFront = front;
        this.editorPending = false;
        this.sendEditor(this.editor);
    }

    public boolean isFacingFront(Player player) {
        BlockState state = this.getBlockState();
        float centerX = 0.5f;
        float centerZ = 0.5f;
        float yaw;
        if (state.getTraits().containsKey(BlockTraits.IS_HANGING)) {
            boolean ceiling = state.ensureTrait(BlockTraits.IS_HANGING);
            yaw = ceiling && state.ensureTrait(BlockTraits.IS_ATTACHED)
                    ? state.ensureTrait(BlockTraits.SIGN_DIRECTION).ordinal() * SEGMENT_DEGREES
                    : state.ensureTrait(BlockTraits.FACING_DIRECTION).toYaw();
        } else if (state.getTraits().containsKey(BlockTraits.FACING_DIRECTION)) {
            Direction facing = state.ensureTrait(BlockTraits.FACING_DIRECTION);
            centerX -= facing.getStepX() * WALL_SIGN_OFFSET;
            centerZ -= facing.getStepZ() * WALL_SIGN_OFFSET;
            yaw = facing.toYaw();
        } else {
            yaw = state.ensureTrait(BlockTraits.SIGN_DIRECTION).ordinal() * SEGMENT_DEGREES;
        }

        Vector3f position = player.getPosition();
        double dx = position.getX() - (this.getPosition().getX() + centerX);
        double dz = position.getZ() - (this.getPosition().getZ() + centerZ);
        float angle = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float difference = ((angle - yaw) % 360f + 540f) % 360f - 180f;
        return Math.abs(difference) <= 90f;
    }

    public boolean isEditedByOther(Player player) {
        CloudPlayer current = this.currentEditor();
        return current != null && current != player;
    }

    @Override
    public void placedBy(Player player) {
        this.editor = (CloudPlayer) player;
        this.editingFront = true;
        this.editorPending = true;
        this.queueClientUpdate();
    }

    @Override
    public void afterClientSync() {
        CloudPlayer player = this.currentEditor();
        if (!this.editorPending || player == null) {
            return;
        }

        this.editorPending = false;
        this.sendEditor(player);
    }

    private void sendEditor(CloudPlayer player) {
        OpenSignPacket packet = new OpenSignPacket();
        packet.setPosition(this.getPosition());
        packet.setFrontSide(this.editingFront);
        player.sendPacket(packet);
    }

    @Override
    protected void saveCustomClient(NbtMapBuilder tag) {
        CloudPlayer player = this.currentEditor();
        tag.putLong(LOCKED_FOR_EDITING_BY, player != null ? player.getUniqueId() : UNLOCKED);
    }

    @Override
    protected Set<String> customKeys() {
        return Set.of(LOCKED_FOR_EDITING_BY);
    }

    @Override
    protected boolean applyClientUpdate(NbtMap tag, CloudPlayer player) {
        if (this.currentEditor() != player || this.isWaxed()) {
            return false;
        }

        boolean front = this.editingFront;
        this.editor = null;
        this.editorPending = false;

        NbtMap side = tag.getCompound(front ? "FrontText" : "BackText");
        String[] lines = side.getString("Text").split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            lines[i] = lines[i].substring(0, Math.min(MAX_LINE_LENGTH, lines[i].length()));
            if (player.isRemoveFormat()) {
                lines[i] = PlainTextComponentSerializer.plainText().serialize(
                        BedrockLegacyTextSerializer.getInstance().deserialize(lines[i]));
            }
        }

        SignChangeEvent event = new SignChangeEvent(this.getBlock(), player, lines, front ? SignSide.FRONT : SignSide.BACK);
        this.server.getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return false;
        }

        this.setText(front, this.getText(front).withLines(event.getLines()).withOwner(player.getXuid()));
        return true;
    }

    @Override
    public boolean isSpawnable() {
        return true;
    }

    private CloudSignTextData side(boolean front) {
        return front ? data().getFrontText() : data().getBackText();
    }

    private @Nullable CloudPlayer currentEditor() {
        CloudPlayer player = this.editor;
        if (player != null && (!player.isOnline() || player.getLevel() != this.getLevel())) {
            this.editor = null;
            this.editorPending = false;
            return null;
        }
        return player;
    }
}
