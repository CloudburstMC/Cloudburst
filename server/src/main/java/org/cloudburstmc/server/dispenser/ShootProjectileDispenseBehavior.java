package org.cloudburstmc.server.dispenser;

import org.cloudburstmc.api.entity.projectile.Projectile;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.item.ProjectileItem;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.random.RandomGenerator;

/**
 * Shoots the item as the projectile its {@link ProjectileItem} creates, from a point along the
 * dispensing face, with some spread.
 *
 * @param offset      the shift added to the starting point
 * @param scale       how far out from the block's center the projectile starts
 * @param uncertainty how far the shot spreads
 * @param power       the speed of the shot
 * @param sound       the sound of a shot
 */
public record ShootProjectileDispenseBehavior(Vector3f offset, double scale, float uncertainty, float power, DispenseSound sound) implements DispenseBehavior {

    public static final float DEFAULT_UNCERTAINTY = 6;
    public static final float DEFAULT_POWER = 1.1f;
    public static final double JUST_OUTSIDE = 0.5000099999997474;

    private static final double SPREAD_PER_UNCERTAINTY = 0.0172275;
    private static final Vector3f DEFAULT_OFFSET = Vector3f.from(0, 0.1f, 0);
    private static final double DEFAULT_SCALE = 0.7f;
    private static final DispenseSound DEFAULT_SOUND = DispenseSound.soundEvent(SoundEvent.BOW);

    public static final ShootProjectileDispenseBehavior DEFAULT = builder().build();

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        ProjectileItem projectileItem = CloudItemRegistry.get().getComponent(dispensed.getType(), ProjectileItem.COMPONENT);
        if (projectileItem == null) {
            return DispenseResult.failure();
        }

        Direction direction = source.facing();
        DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed,
                Vector3f.from(direction.getStepX(), direction.getStepY(), direction.getStepZ()));
        if (fired.outcome().isHandled()) {
            return DispenseResult.success(dispensed);
        }

        ItemStack shot = fired.event().getItem();
        ProjectileItem shotItem = CloudItemRegistry.get().getComponent(shot.getType(), ProjectileItem.COMPONENT);
        if (!shot.isEmpty() && shotItem != null) {
            Projectile projectile = shotItem.create(source.level(), source.dispensePosition(this.scale, this.offset), shot);
            shoot(projectile, fired.event().getVelocity(), this.power, this.uncertainty, source.random());
            projectile.spawn();
        }
        return DispenseResult.success(fired.outcome() == DispenseOutcome.ITEM_CHANGED ? dispensed : dispensed.decreaseCount());
    }

    @Override
    public void playSuccessSound(DispenseSource source) {
        Direction direction = source.facing();
        Vector3f position = source.center().add(direction.getStepX() * 0.5f, direction.getStepY() * 0.5f, direction.getStepZ() * 0.5f);
        this.sound.play(source.level(), position, source.random());
    }

    private static void shoot(Projectile projectile, Vector3f direction, float power, float uncertainty, RandomGenerator random) {
        double spread = SPREAD_PER_UNCERTAINTY * uncertainty;
        Vector3f motion = direction.normalize()
                .add((float) triangle(random, spread), (float) triangle(random, spread), (float) triangle(random, spread))
                .mul(power);
        projectile.setMotion(motion);
        double horizontal = Math.sqrt(motion.getX() * motion.getX() + motion.getZ() * motion.getZ());
        projectile.setRotation((float) Math.toDegrees(Math.atan2(motion.getX(), motion.getZ())),
                (float) Math.toDegrees(Math.atan2(motion.getY(), horizontal)));
    }

    private static double triangle(RandomGenerator random, double spread) {
        return spread * (random.nextDouble() - random.nextDouble());
    }

    /**
     * Builds a shoot behavior that starts from the defaults.
     */
    public static class Builder {

        private Vector3f offset = DEFAULT_OFFSET;
        private double scale = DEFAULT_SCALE;
        private float uncertainty = DEFAULT_UNCERTAINTY;
        private float power = DEFAULT_POWER;
        private DispenseSound sound = DEFAULT_SOUND;

        public Builder position(Vector3f offset, double scale) {
            this.offset = offset;
            this.scale = scale;
            return this;
        }

        public Builder positionJustOutside() {
            return this.position(Vector3f.ZERO, JUST_OUTSIDE);
        }

        public Builder uncertainty(float uncertainty) {
            this.uncertainty = uncertainty;
            return this;
        }

        public Builder power(float power) {
            this.power = power;
            return this;
        }

        public Builder sound(DispenseSound sound) {
            this.sound = sound;
            return this;
        }

        public ShootProjectileDispenseBehavior build() {
            return new ShootProjectileDispenseBehavior(this.offset, this.scale, this.uncertainty, this.power, this.sound);
        }
    }
}
