package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.component.UseBlockHandler;
import org.cloudburstmc.api.block.component.UseResult;
import org.cloudburstmc.api.blockentity.SignText;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.util.data.DyeColor;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.blockentity.SignBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;

@UtilityClass
public class SignBlockHandlers {

    public static final UseBlockHandler USE = (block, player, direction, _, item) -> {
        if (!(player instanceof CloudPlayer cloudPlayer) || !(block.getLevel().getBlockEntity(block.getPosition()) instanceof SignBlockEntity sign)) {
            return UseResult.PASS;
        }

        boolean front = sign.isFacingFront(cloudPlayer);
        if (!sign.isWaxed() && !cloudPlayer.isAdventure() && applyItem(sign, cloudPlayer, front, item)) {
            sign.getLevel().sendGameEvent(GameEvents.BLOCK_CHANGE, sign.getPosition(), GameEventContext.of(cloudPlayer, sign.getBlockState()));
            if (!cloudPlayer.isCreative()) {
                cloudPlayer.getInventory().setSelectedItem(item.decreaseCount());
            }

            return UseResult.CONSUME;
        }

        if (sign.isWaxed()) {
            sign.getLevel().addLevelSoundEvent(sign.getPosition(), SoundEvent.WAXED_SIGN_INTERACT_FAIL);
            return UseResult.CONSUME;
        }

        if (sign.isEditedByOther(cloudPlayer) || cloudPlayer.isAdventure()) {
            return UseResult.PASS;
        }

        sign.openEditor(cloudPlayer, front);
        return UseResult.CONSUME;
    };

    private static boolean applyItem(SignBlockEntity sign, CloudPlayer player, boolean front, ItemStack item) {
        CloudLevel level = sign.getLevel();
        Vector3i position = sign.getPosition();
        ItemType type = item.getType();
        if (type == ItemTypes.HONEYCOMB) {
            sign.setWaxed(true);
            level.addLevelEvent(position.toFloat().add(0.5f, 0.5f, 0.5f), LevelEvent.PARTICLE_WAX_ON, 0);
            return true;
        }

        SignText text = sign.getText(front);
        if (!hasMessage(text)) {
            return false;
        }

        SignText changed;
        LevelEvent sound;
        if (type == ItemTypes.GLOW_INK_SAC || type == ItemTypes.INK_SAC) {
            changed = text.withIgnoreLighting(type == ItemTypes.GLOW_INK_SAC);
            sound = LevelEvent.SOUND_INK_SACE_USED;
        } else if (DyeColor.fromDyeItem(type) instanceof DyeColor dye) {
            changed = text.withColor(dye.getTextColor());
            sound = LevelEvent.SOUND_DYE_USED;
        } else {
            return false;
        }

        if (changed.equals(text)) {
            return false;
        }

        sign.setText(front, changed);
        level.addLevelEvent(position.toFloat(), sound, 0);
        return true;
    }

    private static boolean hasMessage(SignText text) {
        for (String line : text.lines()) {
            if (!line.isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
