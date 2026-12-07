package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.blockentity.DecoratedPotWobbleStyle;
import org.cloudburstmc.api.enchantment.EnchantmentTypes;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.item.*;
import org.cloudburstmc.api.item.data.PotDecorations;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.GameMode;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.packet.LevelEventGenericPacket;
import org.cloudburstmc.server.blockentity.DecoratedPotBlockEntity;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.*;

@UtilityClass
public class DecoratedPotBlockHandlers {

    private static final int MIN_PITCH = 700;
    private static final int PITCH_RANGE = 500;
    private static final float PLUME_HEIGHT = 1.25f;

    private static final Set<ItemType> BREAKS_DECORATED_POTS = Set.of(
            ItemTypes.WOODEN_SWORD, ItemTypes.STONE_SWORD, ItemTypes.COPPER_SWORD, ItemTypes.IRON_SWORD,
            ItemTypes.GOLDEN_SWORD, ItemTypes.DIAMOND_SWORD, ItemTypes.NETHERITE_SWORD,
            ItemTypes.WOODEN_AXE, ItemTypes.STONE_AXE, ItemTypes.COPPER_AXE, ItemTypes.IRON_AXE,
            ItemTypes.GOLDEN_AXE, ItemTypes.DIAMOND_AXE, ItemTypes.NETHERITE_AXE,
            ItemTypes.WOODEN_PICKAXE, ItemTypes.STONE_PICKAXE, ItemTypes.COPPER_PICKAXE, ItemTypes.IRON_PICKAXE,
            ItemTypes.GOLDEN_PICKAXE, ItemTypes.DIAMOND_PICKAXE, ItemTypes.NETHERITE_PICKAXE,
            ItemTypes.WOODEN_SHOVEL, ItemTypes.STONE_SHOVEL, ItemTypes.COPPER_SHOVEL, ItemTypes.IRON_SHOVEL,
            ItemTypes.GOLDEN_SHOVEL, ItemTypes.DIAMOND_SHOVEL, ItemTypes.NETHERITE_SHOVEL,
            ItemTypes.WOODEN_HOE, ItemTypes.STONE_HOE, ItemTypes.COPPER_HOE, ItemTypes.IRON_HOE,
            ItemTypes.GOLDEN_HOE, ItemTypes.DIAMOND_HOE, ItemTypes.NETHERITE_HOE,
            ItemTypes.TRIDENT, ItemTypes.MACE
    );

    private static final Set<EntityType<?>> IMPACT_PROJECTILES = Set.of(
            EntityTypes.ARROW, EntityTypes.FIREWORK_ROCKET, EntityTypes.SNOWBALL, EntityTypes.LARGE_FIREBALL,
            EntityTypes.SMALL_FIREBALL, EntityTypes.EGG, EntityTypes.THROWN_TRIDENT, EntityTypes.DRAGON_FIREBALL,
            EntityTypes.WITHER_SKULL, EntityTypes.WITHER_SKULL_DANGEROUS, EntityTypes.WIND_CHARGE,
            EntityTypes.BREEZE_WIND_CHARGE
    );

    public static final UseBlockHandler USE = (block, player, face, clickPosition, item) -> {
        if (player == null || !(block.getLevel().getBlockEntity(block.getPosition()) instanceof DecoratedPotBlockEntity pot)) {
            return UseResult.PASS;
        }

        CloudLevel level = (CloudLevel) block.getLevel();
        Vector3i position = block.getPosition();
        ItemStack stored = pot.getStoredItem();
        if (item.isEmpty() || !stored.isEmpty() && (!stored.isStackableWith(item) || stored.getCount() >= maxStackSize(stored))) {
            level.addLevelSoundEvent(position.toFloat(), SoundEvent.DECORATED_POT_INSERT_FAILED, -1);
            pot.startWobble(DecoratedPotWobbleStyle.NEGATIVE);
            level.sendGameEvent(player, GameEvents.BLOCK_CHANGE, position);
            return UseResult.CONSUME;
        }

        if (!player.isCreative()) {
            player.getInventory().setSelectedItem(item.decreaseCount());
        }

        ItemStack next = stored.isEmpty() ? item.withCount(1) : stored.increaseCount();
        pot.setStoredItem(next);
        dustPlume(level, position);
        pot.startWobble(DecoratedPotWobbleStyle.POSITIVE);
        level.addLevelSoundEvent(position.toFloat(), SoundEvent.DECORATED_POT_INSERT,
                MIN_PITCH + PITCH_RANGE * next.getCount() / maxStackSize(next));
        level.sendGameEvent(player, GameEvents.BLOCK_CHANGE, position);
        return UseResult.CONSUME;
    };

    public static final AnalogOutputHandler ANALOG_OUTPUT = (block, direction) ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof DecoratedPotBlockEntity pot
                    ? AnalogOutputHandlers.containerSignal(pot) : 0;

    public static final BlockLootHandler GET_LOOT = (block, context) -> {
        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof DecoratedPotBlockEntity pot)) {
            return DefaultBlockHandlers.GET_LOOT.execute(block, context);
        }

        if (!pot.isCracked() && !shatters(context.tool())) {
            return List.of(pot.asItem());
        }

        PotDecorations decorations = pot.getDecorations();
        List<ItemStack> sherds = new ArrayList<>(4);
        for (ItemType side : Arrays.asList(decorations.left(), decorations.back(), decorations.front(), decorations.right())) {
            if (side != null) {
                sherds.add(ItemStack.from(side));
            }
        }

        return sherds;
    };

    public static final PickBlockHandler GET_PICK_BLOCK = block ->
            block.getLevel().getBlockEntity(block.getPosition()) instanceof DecoratedPotBlockEntity pot
                    ? pot.asItem()
                    : ItemStack.from(ItemTypes.DECORATED_POT);

    public static final ProjectileHitBlockHandler ON_PROJECTILE_HIT = (hit, projectile) -> {
        Block block = hit.block();
        if (!(block.getLevel().getBlockEntity(block.getPosition()) instanceof DecoratedPotBlockEntity pot)
                || !IMPACT_PROJECTILES.contains(projectile.getType())
                || !block.getLevel().getGameRules().get(GameRules.PROJECTILES_CAN_BREAK_BLOCKS)
                || !ownerMayBreak(block, projectile.getOwner())) {
            return;
        }

        EntityChangeBlockEvent event = new EntityChangeBlockEvent(projectile, block, BlockStates.AIR);
        block.getLevel().getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return;
        }

        pot.crack();
        block.getLevel().breakBlock(block.getPosition(), ItemStack.EMPTY, null, true);
    };

    /**
     * Returns whether breaking a pot with this tool breaks it into its sides.
     *
     * @param tool the tool in the main hand
     * @return whether the pot shatters
     */
    public static boolean shatters(ItemStack tool) {
        return BREAKS_DECORATED_POTS.contains(tool.getType())
                && !tool.getOrDefault(ItemDataComponents.ENCHANTMENTS, Map.of()).containsKey(EnchantmentTypes.SILK_TOUCH);
    }

    private static boolean ownerMayBreak(Block block, @Nullable Entity owner) {
        if (owner instanceof Player player) {
            return !player.isSpectator()
                    && player.getGameMode() != GameMode.ADVENTURE
                    && (player.isOp() || !(block.getLevel() instanceof CloudLevel level) || !level.isInSpawnRadius(block.getPosition()));
        }

        if (owner != null) {
            return block.getLevel().getGameRules().get(GameRules.MOB_GRIEFING);
        }

        return block.getLevel().getServer().getDefaultGameMode() != GameMode.ADVENTURE;
    }

    private static void dustPlume(CloudLevel level, Vector3i position) {
        LevelEventGenericPacket packet = new LevelEventGenericPacket();
        packet.setType(LevelEvent.DUST_PLUME);
        packet.setTag(NbtMap.builder()
                .putFloat("x", position.getX() + 0.5f)
                .putFloat("y", position.getY() + PLUME_HEIGHT)
                .putFloat("z", position.getZ() + 0.5f)
                .build());
        level.addChunkPacket(position, packet);
    }

    private static int maxStackSize(ItemStack item) {
        return CloudItemRegistry.get().requireComponent(item.getType(), ItemBehaviors.GET_MAX_STACK_SIZE).execute(item);
    }
}
