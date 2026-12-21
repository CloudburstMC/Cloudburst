package org.cloudburstmc.server.block.component;

import org.cloudburstmc.api.level.ExplosionBlockInteraction;
import lombok.experimental.UtilityClass;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockStates;
import org.cloudburstmc.api.block.BlockTraits;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.misc.PrimedTnt;
import org.cloudburstmc.api.event.block.TntPrimeCause;
import org.cloudburstmc.api.event.block.TntPrimeEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.server.item.component.DefaultItemHandlers;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

@UtilityClass
public class TntBlockHandlers {

    public static final UseBlockHandler USE = (block, player, face, _, item) -> {
        if (player instanceof CloudPlayer cloudPlayer && isIgnitionItem(item)) {
            cloudPlayer.getInventory().setSelectedItem(ignite(block, cloudPlayer, item));
            return UseResult.CONSUME;
        }

        return UseResult.PASS;
    };

    public static final BlockExplosionHandler ON_EXPLOSION_HIT = (block, explosion) -> {
        if (explosion.blockInteraction() == ExplosionBlockInteraction.TRIGGER_BLOCK) {
            return false;
        }

        Entity source = explosion.sourceEntity();
        Block sourceBlock = explosion.sourceBlock();
        CloudLevel level = (CloudLevel) block.getLevel();
        return !level.getGameRules().get(GameRules.TNT_EXPLODES) || spawnPrimed(block, block.getPosition().toFloat().add(0.5f, 0, 0.5f), source, ownerOf(source), sourceBlock, TntPrimeCause.EXPLOSION, true);
    };

    public static final ComplexBlockHandler ON_PLACED = TntBlockHandlers::primeIfPowered;

    public static final NeighborBlockHandler ON_NEIGHBOUR_CHANGED = (block, source, movedByPiston) -> primeIfPowered(block);

    public static final ProjectileHitBlockHandler ON_PROJECTILE_HIT = (hit, projectile) -> {
        Block block = hit.block();
        if (projectile.isOnFire()) {
            prime(block, projectile.getOwner(), null, TntPrimeCause.PROJECTILE);
        }
    };

    public static final BlockDestroyHandler ON_DESTROY = (block, context) -> {
        if (context.entity() instanceof Player player && !player.isCreative() && block.getState().ensureTrait(BlockTraits.EXPLODE)
                && block.getLevel().getGameRules().get(GameRules.TNT_EXPLODES)
                && spawnPrimed(block, block.getPosition().toFloat().add(0.5f, 0, 0.5f), player, null, null,
                TntPrimeCause.BLOCK_BREAK, false)) {
            block.getLevel().sendGameEvent((Entity) null, GameEvents.PRIME_FUSE, block.getPosition());
        }

        DefaultBlockHandlers.ON_DESTROY.execute(block, context);
    };

    public static boolean prime(Block block, @Nullable Entity source, @Nullable Block sourceBlock, TntPrimeCause cause) {
        if (!isTnt(block)) {
            return false;
        }

        CloudLevel level = (CloudLevel) block.getLevel();
        if (!level.getGameRules().get(GameRules.TNT_EXPLODES)) {
            return false;
        }

        Vector3f position = block.getPosition().toFloat().add(0.5f, 0, 0.5f);
        if (!spawnPrimed(block, position, source, ownerOf(source), sourceBlock, cause, false)) {
            return false;
        }

        block.set(BlockStates.AIR);
        level.sendGameEvent(source, GameEvents.PRIME_FUSE, block.getPosition());
        return true;
    }

    public static ItemStack ignite(Block block, CloudPlayer player, ItemStack item) {
        if (!isIgnitionItem(item) || !prime(block, player, null, TntPrimeCause.PLAYER) || player.isCreative()) {
            return item;
        }

        if (item.getType() == ItemTypes.FLINT_AND_STEEL) {
            return DefaultItemHandlers.ON_DAMAGE.execute(item, 1, player);
        }

        return item.decreaseCount();
    }

    public static boolean isTnt(Block block) {
        return block.getState().getType().getTraits().contains(BlockTraits.EXPLODE);
    }

    private static void primeIfPowered(Block block) {
        if (block.getLevel().hasNeighborSignal(block.getPosition())) {
            prime(block, null, null, TntPrimeCause.REDSTONE);
        }
    }

    private static boolean isIgnitionItem(ItemStack item) {
        return item.getType() == ItemTypes.FLINT_AND_STEEL || item.getType() == ItemTypes.FIRE_CHARGE;
    }

    private static @Nullable Entity ownerOf(@Nullable Entity source) {
        return source instanceof PrimedTnt primed && primed.getSource() != null ? primed.getSource() : source;
    }

    private static boolean spawnPrimed(Block block, Vector3f position, @Nullable Entity source, @Nullable Entity owner,
                                       @Nullable Block sourceBlock, TntPrimeCause cause, boolean shortFuse) {
        CloudLevel level = (CloudLevel) block.getLevel();
        TntPrimeEvent event = new TntPrimeEvent(block, cause, source, sourceBlock);
        level.getServer().getEventManager().fire(event);
        if (event.cancellation().isCancelled()) {
            return false;
        }

        PrimedTnt tnt = CloudEntityRegistry.get().create(EntityTypes.TNT, Location.from(position, level));
        if (owner != null) {
            tnt.setSource(owner);
        }

        if (shortFuse) {
            int fuse = tnt.getFuseTicks();
            tnt.setFuseTicks(fuse / 8 + level.getRandom().nextInt(Math.max(1, fuse / 4)));
        }

        double angle = level.getRandom().nextDouble() * Math.PI * 2;
        tnt.setMotion(Vector3f.from(-Math.sin(angle) * 0.02, 0.2, -Math.cos(angle) * 0.02));
        if (!tnt.spawn()) {
            return false;
        }

        if (!shortFuse) {
            level.addLevelEvent(position, LevelEvent.SOUND_FUSE, 0);
        }

        return true;
    }
}
