package org.cloudburstmc.server.entity.hostile;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.hostile.Frostbite;
import org.cloudburstmc.api.entity.projectile.IceBall;
import org.cloudburstmc.api.event.entity.CreatureSpawnReason;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemTypes;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.sound.SoundPlayback;
import org.cloudburstmc.api.level.sound.SoundTypes;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.AnimatePacket;
import org.cloudburstmc.server.entity.data.CloudFrostbiteData;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.SHAKING;

public class EntityFrostbite extends EntityZombie implements Frostbite {

    private static final float MAX_ATTACK_DISTANCE_SQUARED = 16 * 16;
    private static final int MELEE_ATTACK_DELAY = 30;
    private static final int FREEZING_DURATION = 60;
    private static final int UNDERWATER_DELAY = 600;
    private static final int CONVERSION_DELAY = 300;

    private int attackDelay;
    private int visibleTargetTicks;
    private long observedTargetId = -1;
    private boolean ranged;

    public EntityFrostbite(EntityType<Frostbite> type, Location location) {
        super(type, location, new CloudFrostbiteData());
    }

    @Override
    protected CloudFrostbiteData data() {
        return (CloudFrostbiteData) super.data();
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.setDefaultMaxHealth(24);
        this.setHealth(24);
        if (ThreadLocalRandom.current().nextFloat() > 0.75f) {
            this.getOffhand().setOffhandItem(ItemStack.from(ItemTypes.ICE_BALL));
        }
    }

    @Override
    protected String getDefaultName() {
        return "Frostbite";
    }

    @Override
    public ItemStack[] getDrops() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<ItemStack> drops = new ArrayList<>(2);

        int flesh = random.nextInt(3);
        int iceBalls = random.nextInt(4);

        if (flesh > 0) {
            drops.add(ItemStack.from(ItemTypes.ROTTEN_FLESH).withCount(flesh));
        }

        if (iceBalls > 0) {
            drops.add(ItemStack.from(ItemTypes.ICE_BALL).withCount(iceBalls));
        }

        return drops.toArray(ItemStack[]::new);
    }

    @Override
    protected boolean convertsWhenFreezing() {
        return false;
    }

    @Override
    public boolean attack(Entity target) {
        boolean hit = super.attack(target);
        if (hit && target instanceof LivingEntity living) {
            living.addPotionEffect(new PotionEffect(EffectTypes.FREEZING, FREEZING_DURATION, 1));
        }
        return hit;
    }

    @Override
    public @Nullable IceBall throwIceBall(LivingEntity target) {
        Objects.requireNonNull(target, "target");
        if (this.isClosed() || !this.isAlive() || target == this || target.isClosed() || !target.isAlive()
                || target.getLevel() != this.getLevel()
                || this.getPosition().distanceSquared(target.getPosition()) > MAX_ATTACK_DISTANCE_SQUARED
                || !this.hasLineOfSight(target)) {
            return null;
        }

        Vector3f origin = this.getPosition().add(0, this.getEyeHeight() - 0.1f, 0);
        Vector3f direction = target.getPosition().add(0, target.getHeight() / 3f, 0).sub(origin);
        float horizontalDistance = (float) Math.hypot(direction.getX(), direction.getZ());
        direction = direction.add(0, horizontalDistance * 0.12f, 0);
        if (direction.lengthSquared() == 0) {
            return null;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        float uncertainty = (14 - this.getLevel().getDifficulty().getValue() * 4) * 0.0172275f;
        Vector3f velocity = direction.normalize().add(
                (random.nextFloat() - random.nextFloat()) * uncertainty,
                (random.nextFloat() - random.nextFloat()) * uncertainty,
                (random.nextFloat() - random.nextFloat()) * uncertainty).mul(1.6f);

        IceBall projectile = this.launchProjectile(EntityTypes.ICE_BALL, velocity);
        if (projectile != null) {
            AnimatePacket animation = new AnimatePacket();
            animation.setAction(AnimatePacket.Action.SWING_ARM);
            animation.setRuntimeEntityId(this.getRuntimeId());
            this.broadcastToViewers(animation);
            float pitch = 0.4f / (random.nextFloat() * 0.4f + 0.8f);
            this.getLevel().playEntitySound(this, this.getPosition(), new SoundPlayback(SoundTypes.MOB_FROSTBITE_SHOOT, 1, pitch));
        }

        return projectile;
    }

    @Override
    public boolean entityBaseTick(int tickDiff) {
        boolean updated = super.entityBaseTick(tickDiff);
        if (!this.isAlive() || this.isClosed()) {
            return updated;
        }

        this.tickConversion(tickDiff);
        if (this.isClosed()) {
            return false;
        }

        this.attackDelay = Math.max(0, this.attackDelay - tickDiff);
        LivingEntity target = this.getTarget();
        if (target == null || !this.hasLineOfSight(target)) {
            this.visibleTargetTicks = 0;
            this.observedTargetId = -1;
            return updated;
        }

        if (this.observedTargetId != target.getUniqueId()) {
            this.observedTargetId = target.getUniqueId();
            this.visibleTargetTicks = 0;
        }
        this.visibleTargetTicks = Math.min(10, this.visibleTargetTicks + tickDiff);

        float distance = this.getPosition().distanceSquared(target.getPosition());
        boolean armed = this.getOffhand().getOffhandItem().getType() == ItemTypes.ICE_BALL;
        this.ranged = armed && distance <= MAX_ATTACK_DISTANCE_SQUARED && distance >= (this.ranged ? 9 : 25);
        if (this.attackDelay > 0) {
            return updated;
        }

        if (this.ranged && this.visibleTargetTicks >= 10) {
            if (this.throwIceBall(target) != null) {
                this.attackDelay = switch (this.getLevel().getDifficulty()) {
                    case EASY -> 60;
                    case HARD -> ThreadLocalRandom.current().nextInt(15, 31);
                    default -> ThreadLocalRandom.current().nextInt(20, 41);
                };
            }
        } else if (distance <= 4 && this.attack(target)) {
            this.attackDelay = MELEE_ATTACK_DELAY;
        }
        return true;
    }

    private void tickConversion(int elapsedTicks) {
        if (!this.isInsideOfWater()) {
            this.data().setInWaterTime(0);
            this.data().setConversionTime(-1);
            this.data.setFlag(SHAKING, false);
            return;
        }

        int conversion = this.data().getConversionTime();
        if (conversion >= 0) {
            this.data.setFlag(SHAKING, true);
            this.data().setConversionTime(Math.max(0, conversion - elapsedTicks));
            if (this.data().getConversionTime() == 0) {
                this.convertToZombie();
            }
        } else {
            int underwater = Math.min(UNDERWATER_DELAY, this.data().getInWaterTime() + elapsedTicks);
            this.data().setInWaterTime(underwater);
            if (underwater == UNDERWATER_DELAY) {
                this.data().setConversionTime(CONVERSION_DELAY);
                this.data.setFlag(SHAKING, true);
            }
        }
    }

    private void convertToZombie() {
        if (this.convertTo(EntityTypes.ZOMBIE, CreatureSpawnReason.DROWNED, SoundTypes.MOB_FROSTBITE_CONVERTED_TO_ZOMBIE)) {
            return;
        }

        this.data().setInWaterTime(0);
        this.data().setConversionTime(-1);
        this.data.setFlag(SHAKING, false);
    }
}
