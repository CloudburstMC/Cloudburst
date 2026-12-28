package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.*;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.CreatureSpawnEvent;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.item.ItemBehaviors;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTags;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.server.blockentity.CopperGolemStatueBlockEntity;
import org.cloudburstmc.server.entity.passive.EntityCopperGolem;
import org.cloudburstmc.server.registry.CloudEntityRegistry;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.List;

@UtilityClass
public class CopperGolemStatueBlockHandlers {

    public static final UseBlockHandler USE = (block, player, _, _, item) -> {
        if (player == null) {
            return UseResult.PASS;
        }

        CopperGolemStatueBlockEntity statue = statueAt(block);
        if (statue == null) {
            return UseResult.PASS;
        }

        if (item.isEmpty()) {
            return cyclePose(block, statue, player);
        }

        if (block.getState().getType() != BlockTypes.COPPER_GOLEM_STATUE || !CloudItemRegistry.get().getTag(ItemTags.AXES).isTagged(item.getType())) {
            return UseResult.PASS;
        }

        return reanimate(block, statue, player, item);
    };

    public static final AnalogOutputHandler ANALOG_OUTPUT = (block, _) -> {
        CopperGolemStatueBlockEntity statue = statueAt(block);
        return statue == null ? 0 : statue.getPose().getId() + 1;
    };

    public static final PickBlockHandler GET_PICK_BLOCK = block -> {
        CopperGolemStatueBlockEntity statue = statueAt(block);
        return statue == null ? DefaultBlockHandlers.GET_PICK_BLOCK.execute(block) : statue.asItem();
    };

    public static final BlockLootHandler GET_LOOT = (block, _) -> List.of(GET_PICK_BLOCK.execute(block));

    private static @Nullable CopperGolemStatueBlockEntity statueAt(Block block) {
        return block.getLevel().getBlockEntity(block.getPosition()) instanceof CopperGolemStatueBlockEntity statue ? statue : null;
    }

    private static UseResult cyclePose(Block block, CopperGolemStatueBlockEntity statue, Player player) {
        if (isChangeBlocked(block, player, block.getState())) {
            return UseResult.DENIED;
        }

        statue.setPose(statue.getPose().next());
        block.getLevel().sendGameEvent(player, GameEvents.BLOCK_CHANGE, block.getPosition());
        return UseResult.CONSUME;
    }

    private static UseResult reanimate(Block block, CopperGolemStatueBlockEntity statue, Player player, ItemStack axe) {
        BlockState replacement = block.getSecondaryState();
        if (isChangeBlocked(block, player, replacement)) {
            return UseResult.DENIED;
        }

        Vector3f position = block.getPosition().toFloat().add(0.5f, 0, 0.5f);
        float yaw = block.getState().ensureTrait(BlockTraits.CARDINAL_DIRECTION).toDirection().toYaw();
        Location location = Location.from(position, yaw, 0, block.getLevel());
        EntityCopperGolem golem = (EntityCopperGolem) CloudEntityRegistry.get().create(EntityTypes.COPPER_GOLEM, location);

        String customName = statue.getCustomName();
        if (customName != null) {
            golem.customName(Component.text(customName));
        }

        if (!golem.spawn(new CreatureSpawnEvent(golem, CreatureSpawnReason.REANIMATE))) {
            return UseResult.DENIED;
        }

        block.set(BlockStates.AIR);

        if (!player.isCreative()) {
            ItemStack damaged = CloudItemRegistry.get().requireComponent(axe.getType(), ItemBehaviors.ON_DAMAGE).execute(axe, 1, player);
            player.getInventory().setSelectedItem(damaged);
        }

        block.getLevel().playSound(block.getPosition(), SoundTypes.MOB_COPPER_GOLEM_SPAWN);
        return UseResult.CONSUME;
    }

    private static boolean isChangeBlocked(Block block, Player player, BlockState replacement) {
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(player, block, replacement);
        block.getLevel().getServer().getEventManager().fire(event);
        return event.cancellation().isCancelled() || block.getLevel().getBlockState(block.getPosition()) != block.getState();
    }
}
