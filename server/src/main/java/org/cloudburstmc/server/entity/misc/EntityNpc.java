package org.cloudburstmc.server.entity.misc;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypeTags;
import org.cloudburstmc.api.entity.misc.Npc;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.npc.NpcCommandExecuteEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.npc.dialogue.NpcDialogue;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.server.ServerJson;
import org.cloudburstmc.server.command.NpcCommandSourceStack;
import org.cloudburstmc.server.entity.CloudDamageResult;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.event.entity.CloudEntityDamageEvent;
import org.cloudburstmc.server.network.npc.NpcDialogueCodec;
import org.cloudburstmc.server.npc.NpcCatalog;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class EntityNpc extends CloudEntity implements Npc {

    @Getter
    private @Nullable NpcDialogue dialogue;

    @Getter
    private boolean editable;

    public EntityNpc(EntityType<?> type, Location location) {
        super(type, location);

        this.data.set(EntityDataTypes.HAS_NPC, true);
        this.data.set(EntityDataTypes.NPC_DATA, NpcCatalog.data());
        this.data.set(EntityDataTypes.ACTIONS, "");
        this.data.set(EntityDataTypes.INTERACT_TEXT, "");
        this.data.set(EntityDataTypes.VARIANT, 0);
    }

    @Override
    public float getWidth() {
        return 0.6f;
    }

    @Override
    public float getHeight() {
        return 2.1f;
    }

    @Override
    public int getSkin() {
        return this.data.require(EntityDataTypes.VARIANT);
    }

    @Override
    public void setSkin(int skin) {
        this.checkThread();
        if (NpcCatalog.isUnknownSkin(skin)) {
            throw new IllegalArgumentException("Unknown NPC skin: " + skin);
        }

        this.data.set(EntityDataTypes.VARIANT, skin);
        this.markChunkDirty();
    }

    @Override
    public void setDialogue(@Nullable NpcDialogue dialogue) {
        this.checkThread();
        String actions = dialogue == null ? "" : NpcDialogueCodec.encodeActions(dialogue);

        this.dialogue = dialogue;
        this.data.set(EntityDataTypes.ACTIONS, actions);
        this.data.set(EntityDataTypes.INTERACT_TEXT, dialogue == null ? "" : dialogue.text());
        this.markChunkDirty();
    }

    @Override
    public void setEditable(boolean editable) {
        this.checkThread();
        this.editable = editable;
        this.markChunkDirty();
    }

    public void executeCommands(Player viewer, List<String> commands) {
        for (String command : commands) {
            if (!this.isValid() || !viewer.isConnected() || viewer.getLevel() != this.getLevel()) {
                return;
            }

            NpcCommandExecuteEvent event = new NpcCommandExecuteEvent(viewer, this, command);
            this.server.getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                continue;
            }

            if (!this.isValid() || !viewer.isConnected() || viewer.getLevel() != this.getLevel()) {
                return;
            }

            this.server.getCommandRegistry().dispatch(new NpcCommandSourceStack(this.server.getConsoleSender(), this, this.getLocation(), viewer), command);
        }
    }

    @Override
    protected boolean interactDefault(Player player, ItemStack item, Vector3f clickedPos) {
        if (this.editable && player.openNpcEditor(this)) {
            return true;
        }

        NpcDialogue scene = this.dialogue;
        if (scene == null) {
            return false;
        }

        player.showNpcDialogue(this, scene);
        return true;
    }

    @Override
    public CloudDamageResult damageWithResult(float amount, DamageSource source) {
        if (!source.getDamageType().is(DamageTypeTags.IS_PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player player)) {
            return super.damageWithResult(amount, source);
        }

        if (!player.isCreative() || !player.isOp() || !this.isValid()) {
            return CloudDamageResult.REJECTED;
        }

        CloudEntityDamageEvent event = this.createDamageEvent(source, amount);
        this.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return CloudDamageResult.CANCELLED;
        }

        if (event.getDamage() <= 0 || player.getLevel() != this.getLevel() || !this.isValid()) {
            return CloudDamageResult.REJECTED;
        }

        this.remove(EntityRemoveCause.DISCARD);
        return CloudDamageResult.HANDLED;
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);
        this.setSkin(tag.getInt("NpcSkin", 0));
        this.setEditable(tag.getBoolean("NpcEditable", false));
        this.setDialogue(tag.containsKey("NpcDialogue") ? ServerJson.MAPPER.readValue(tag.getString("NpcDialogue"), NpcDialogue.class) : null);
    }

    @Override
    protected void saveCustom(NbtMapBuilder tag) {
        super.saveCustom(tag);
        tag.putInt("NpcSkin", this.getSkin());
        tag.putBoolean("NpcEditable", this.editable);

        if (this.dialogue != null) {
            tag.putString("NpcDialogue", ServerJson.MAPPER.writeValueAsString(this.dialogue));
        }
    }

    @Override
    protected Set<String> customKeys() {
        Set<String> keys = new HashSet<>(super.customKeys());
        keys.add("NpcSkin");
        keys.add("NpcEditable");
        keys.add("NpcDialogue");
        return Set.copyOf(keys);
    }

    private void checkThread() {
        if (!this.server.isPrimaryThread()) {
            throw new IllegalStateException("NPCs must be accessed on the server thread");
        }
    }
}
