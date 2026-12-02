package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.entity.*;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.entity.misc.AreaEffectCloud;
import org.cloudburstmc.api.entity.misc.ArmorStand;
import org.cloudburstmc.api.event.entity.AreaEffectCloudApplyEvent;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.particle.ParticleType;
import org.cloudburstmc.api.level.particle.ParticleTypes;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.potion.*;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.data.CloudAreaEffectCloudData;
import org.cloudburstmc.server.event.entity.CloudEntityDamageEvent;
import org.cloudburstmc.server.network.NetworkUtils;
import org.cloudburstmc.server.potion.CloudPotionColor;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

import java.awt.*;
import java.util.*;
import java.util.List;

import static com.google.common.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes.*;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.*;

public class EntityAreaEffectCloud extends CloudEntity implements AreaEffectCloud {

    private final ExposureSchedule exposure = new ExposureSchedule();
    private boolean particleColorSet;

    private final CloudAreaEffectCloudData persistenceState;

    public EntityAreaEffectCloud(EntityType<?> type, Location location) {
        CloudAreaEffectCloudData state = new CloudAreaEffectCloudData();
        super(type, location, state);
        this.persistenceState = state;
        this.configurePhysicalPresence();
        this.data.set(AREA_EFFECT_CLOUD_RADIUS, 3.0F);
        this.data.set(AREA_EFFECT_CLOUD_WAITING, 10);
        this.data.set(AREA_EFFECT_CLOUD_PARTICLE, NetworkUtils.particleToNetwork(ParticleTypes.MOB_SPELL_AMBIENT));
        this.data.set(AUX_VALUE_DATA, NetworkUtils.potionToNetwork(PotionTypes.WATER));
        this.data().setPotionId(PotionTypes.WATER);
        this.recalculatePotionColor();
    }

    public static EntityAreaEffectCloud lingeringPotionCloud(Location location, PotionType potion, Entity owner) {
        EntityAreaEffectCloud cloud = (EntityAreaEffectCloud) CloudEntityRegistry.get()
                .newEntity(EntityTypes.AREA_EFFECT_CLOUD, location);
        cloud.setOwner(owner);
        cloud.setPotionType(potion);
        lingeringPotionSettings(cloud);
        return cloud;
    }

    static void lingeringPotionSettings(EntityAreaEffectCloud cloud) {
        cloud.setPotionDurationScale(0.25F);
        cloud.setRadius(3);
        cloud.setDuration(600);
        cloud.setRadiusPerTick(-cloud.getRadius() / cloud.getDuration());
        cloud.setRadiusOnUse(-0.5F);
        cloud.setWaitTime(10);
        cloud.setReapplicationDelay(20);
    }

    @Override
    public void setWaitTime(int ticks) {
        checkArgument(ticks >= 0, "waitTime cannot be negative");
        this.data.set(AREA_EFFECT_CLOUD_WAITING, ticks);
    }

    @Override
    public int getWaitTime() {
        return this.data.require(AREA_EFFECT_CLOUD_WAITING);
    }

    @Override
    public PotionType getPotionType() {
        PotionType potionId = this.data().getPotionId();
        return potionId == null ? PotionTypes.WATER : potionId;
    }

    @Override
    public void setPotionType(PotionType potionType) {
        requireNonNull(potionType, "potionType");
        this.data().setPotionId(potionType);
        this.data.set(AUX_VALUE_DATA, NetworkUtils.potionToNetwork(potionType));
        this.recalculatePotionColor();
    }

    private void recalculatePotionColor() {
        int color = this.particleColorSet ? this.data.require(EFFECT_COLOR)
                : 0xff000000 | CloudPotionColor.calculateEffects(this.getApplicationEffects()).orElse(0x2828ff);
        this.updatePotionColor(color);
    }

    @Override
    public void setPotionColor(int argb) {
        this.particleColorSet = true;
        this.updatePotionColor(argb);
    }

    @Override
    public void setPotionColor(int a, int r, int g, int b) {
        this.setPotionColor(new Color(r, g, b, a).getRGB());
    }

    @Override
    public int getPotionColor() {
        return this.data.require(EFFECT_COLOR);
    }

    private void updatePotionColor(int argb) {
        this.data.set(EFFECT_COLOR, argb);
    }

    @Override
    public int getReapplicationDelay() {
        return this.data().getReapplicationDelay();
    }

    @Override
    public void setReapplicationDelay(int reapplicationDelay) {
        checkArgument(reapplicationDelay >= 0, "reapplicationDelay cannot be negative");
        this.data().setReapplicationDelay(reapplicationDelay);
    }

    @Override
    public int getDurationOnUse() {
        return this.data().getDurationOnUse();
    }

    @Override
    public void setDurationOnUse(int durationOnUse) {
        this.data().setDurationOnUse(durationOnUse);
    }

    @Override
    public float getRadiusOnUse() {
        return this.data().getRadiusOnUse();
    }

    @Override
    public void setRadiusOnUse(float radiusOnUse) {
        checkArgument(Float.isFinite(radiusOnUse), "radiusOnUse must be finite");
        this.data().setRadiusOnUse(radiusOnUse);
    }

    @Override
    public void setRadiusPerTick(float change) {
        checkArgument(Float.isFinite(change), "radiusPerTick must be finite");
        this.data().setRadiusPerTick(change);
    }

    @Override
    public float getRadiusPerTick() {
        return this.data().getRadiusPerTick();
    }

    @Override
    public void setDuration(int ticks) {
        checkArgument(ticks == PotionEffect.INFINITE_DURATION || ticks >= 0,
                "duration must be non-negative or PotionEffect.INFINITE_DURATION");
        this.data().setDuration(ticks);
    }

    @Override
    public int getDuration() {
        return this.data().getDuration();
    }

    private float potionDurationScale() {
        Float potionDurationScale = this.data().getPotionDurationScale();
        return potionDurationScale == null ? 1.0F : potionDurationScale;
    }

    public void setPotionDurationScale(float potionDurationScale) {
        checkArgument(Float.isFinite(potionDurationScale) && potionDurationScale >= 0.0F,
                "potionDurationScale must be finite and non-negative");
        this.data().setPotionDurationScale(potionDurationScale);
    }

    @Override
    public void setRadius(float blocks) {
        checkArgument(Float.isFinite(blocks), "radius must be finite");
        this.data.set(AREA_EFFECT_CLOUD_RADIUS, Math.clamp(blocks, 0.0F, 32.0F));
        if (this.boundingBox != null) {
            this.recalculateBoundingBox();
        }
    }

    @Override
    public float getRadius() {
        return this.data.require(AREA_EFFECT_CLOUD_RADIUS);
    }

    @Override
    public ParticleType getParticle() {
        return NetworkUtils.particleFromNetwork(this.data.require(AREA_EFFECT_CLOUD_PARTICLE));
    }

    @Override
    public void setParticle(ParticleType particle) {
        this.data.set(AREA_EFFECT_CLOUD_PARTICLE, NetworkUtils.particleToNetwork(requireNonNull(particle, "particle")));
    }

    @Override
    public List<PotionEffect> getCustomEffects() {
        return List.copyOf(this.data().getMobEffects());
    }

    @Override
    public boolean hasCustomEffects() {
        return !this.data().getMobEffects().isEmpty();
    }

    @Override
    public boolean hasCustomEffect(EffectType type) {
        requireNonNull(type, "type");
        return this.data().getMobEffects().stream().anyMatch(effect -> effect.getType() == type);
    }

    @Override
    public boolean addCustomEffect(PotionEffect effect, boolean overwrite) {
        requireNonNull(effect, "effect");
        for (int index = 0; index < this.data().getMobEffects().size(); index++) {
            if (this.data().getMobEffects().get(index).getType() == effect.getType()) {
                if (!overwrite) {
                    return false;
                }

                this.data().getMobEffects().set(index, effect);
                this.recalculatePotionColor();
                return true;
            }
        }

        this.data().getMobEffects().add(effect);
        this.recalculatePotionColor();
        return true;
    }

    @Override
    public boolean removeCustomEffect(EffectType type) {
        requireNonNull(type, "type");
        boolean changed = this.data().getMobEffects().removeIf(effect -> effect.getType() == type);
        if (changed) {
            this.recalculatePotionColor();
        }

        return changed;
    }

    @Override
    public boolean clearCustomEffects() {
        if (this.data().getMobEffects().isEmpty()) {
            return false;
        }

        this.data().getMobEffects().clear();
        this.recalculatePotionColor();
        return true;
    }

    @Override
    protected void initEntity() {
        this.configurePhysicalPresence();
        super.initEntity();
        this.setInvulnerable(true);
        this.data.setFlag(FIRE_IMMUNE, true);
        this.data.setFlag(NO_AI, true);
        this.data.set(AREA_EFFECT_CLOUD_DURATION, Integer.MAX_VALUE);
        this.data.set(AREA_EFFECT_CLOUD_CHANGE_RATE, Float.MIN_VALUE);
        this.data.set(AREA_EFFECT_CLOUD_CHANGE_ON_PICKUP, Float.MIN_VALUE);
        this.data.set(AREA_EFFECT_CLOUD_PICKUP_COUNT, 0);
        this.setDuration(600);
        this.setReapplicationDelay(20);
        this.setDurationOnUse(0);
        this.setRadiusOnUse(-0.5F);
        this.setRadiusPerTick(-0.005F);
        this.setDefaultMaxHealth(1);
        this.setHealth(1);
    }

    @Override
    protected CloudAreaEffectCloudData data() {
        return this.persistenceState;
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        this.age = Math.max(0, tag.getInt("Age"));
        this.exposure.restart(this.age);

        if (tag.containsKey("PotionId")) {
            PotionType potionId = this.data().getPotionId();
            if (potionId != null) {
                this.setPotionType(potionId);
            }
        }

        if (tag.containsKey("Duration")) {
            this.setDuration(this.data().getDuration());
        }

        if (tag.containsKey("DurationOnUse")) {
            this.setDurationOnUse(this.data().getDurationOnUse());
        }

        if (tag.containsKey("ReapplicationDelay")) {
            this.setReapplicationDelay(this.data().getReapplicationDelay());
        }

        if (tag.containsKey("Radius")) {
            this.setRadius(getFloat(tag, "Radius", this.getRadius()));
        }

        if (tag.containsKey("RadiusOnUse")) {
            this.setRadiusOnUse(this.data().getRadiusOnUse());
        }

        if (tag.containsKey("RadiusPerTick")) {
            this.setRadiusPerTick(this.data().getRadiusPerTick());
        }

        if (tag.containsKey("WaitTime")) {
            this.setWaitTime(getInt(tag, "WaitTime", this.getWaitTime()));
        }

        if (tag.containsKey("ParticleColor")) {
            this.setPotionColor(getInt(tag, "ParticleColor", this.getPotionColor()));
        }

        if (tag.containsKey("PotionDurationScale")) {
            this.setPotionDurationScale(getFloat(tag, "PotionDurationScale", 1.0F));
        }

        super.loadCustom(tag);
        this.configurePhysicalPresence();
    }

    @Override
    protected void saveCustom(NbtMapBuilder tag) {
        super.saveCustom(tag);
        if (this.age > 0) {
            tag.putInt("Age", this.age);
        }
        tag.putFloat("Radius", this.getRadius());
        tag.putInt("WaitTime", this.getWaitTime());
        tag.putInt("ParticleColor", this.getPotionColor());
        float potionDurationScale = this.potionDurationScale();
        if (potionDurationScale != 1.0F) {
            tag.putFloat("PotionDurationScale", potionDurationScale);
        }
    }

    @Override
    protected Set<String> customKeys() {
        Set<String> keys = new HashSet<>(super.customKeys());
        keys.add("Age");
        keys.add("Radius");
        keys.add("WaitTime");
        keys.add("ParticleColor");
        keys.add("PotionDurationScale");
        return Set.copyOf(keys);
    }

    /**
     * Clouds cannot be hurt, so damage is never applied and no damage event fires.
     */
    @Override
    protected boolean applyDamage(CloudEntityDamageEvent event) {
        return false;
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        boolean wasOpen = !this.isClosed();
        boolean needsNextTick = wasOpen && super.tickEntity(currentTick, elapsedTicks);
        if (!wasOpen || this.isClosed() || !this.isAlive()) {
            return needsNextTick && !this.isClosed();
        }
        return this.tickCloud(this.age);
    }

    private boolean tickCloud(int cloudAge) {
        int sinceLastUpdate = this.exposure.advanceTo(cloudAge);
        if (cloudAge < this.getWaitTime()) {
            return true;
        }
        int activeTicks = cloudAge - this.getWaitTime();
        if (this.getDuration() != PotionEffect.INFINITE_DURATION && activeTicks >= this.getDuration()) {
            this.remove(EntityRemoveCause.DESPAWN);
            return true;
        }
        if (this.getRadiusPerTick() != 0 && !this.changeRadius(this.getRadiusPerTick() * sinceLastUpdate)) {
            return true;
        }
        return !this.exposure.scanAt(cloudAge) || this.applyCloudEffects(cloudAge);
    }

    private boolean applyCloudEffects(int cloudAge) {
        List<PotionEffect> effects = this.getApplicationEffects();
        if (effects.isEmpty()) {
            this.exposure.clearRecipients();
            return true;
        }

        Set<Entity> nearby = this.level.getNearbyEntities(this, this.getBoundingBox());
        if (nearby.isEmpty()) {
            return true;
        }
        AreaEffectCloudApplyEvent event = new AreaEffectCloudApplyEvent(this, this.selectRecipients(nearby));
        this.server.getEventManager().fire(event);
        if (!this.isAlive()) {
            return !this.isClosed();
        }
        if (event.cancellation().isCancelled()) {
            return true;
        }

        // A listener may replace the recipients. Snapshot its result before effect callbacks run.
        for (LivingEntity recipient : new ArrayList<>(event.getAffectedEntities())) {
            if (recipient instanceof CloudEntity target && target.isAlive() && target.getLevel() == this.getLevel()) {
                this.exposure.record(recipient.getUniqueId(), cloudAge + this.getReapplicationDelay());
                for (PotionEffect effect : effects) {
                    if (effect.getType() == EffectTypes.INSTANT_HEALTH || effect.getType() == EffectTypes.INSTANT_DAMAGE) {
                        this.applyInstantEffect(recipient, effect);
                    } else {
                        target.addPotionEffect(effect, this, PotionEffectCause.AREA_EFFECT_CLOUD);
                    }
                }
                if (!this.consumeCloudUse()) {
                    break;
                }
            }
        }
        return true;
    }

    List<LivingEntity> selectRecipients(Iterable<? extends Entity> nearby) {
        List<LivingEntity> recipients = new ArrayList<>();
        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive()
                    || living instanceof ArmorStand
                    || living instanceof Player player && player.isSpectator()
                    || this.exposure.isCoolingDown(living.getUniqueId())) {
                continue;
            }
            if (this.isWithinRadius(living, this.getRadius())) {
                recipients.add(living);
            }
        }
        return recipients;
    }

    private boolean changeRadius(float change) {
        float radius = this.getRadius() + change;
        if (radius < 0.5F) {
            this.remove(EntityRemoveCause.DESPAWN);
            return false;
        }
        this.setRadius(radius);
        return true;
    }

    private boolean consumeCloudUse() {
        if (this.getRadiusOnUse() != 0 && !this.changeRadius(this.getRadiusOnUse())) {
            return false;
        }
        if (this.getDuration() == PotionEffect.INFINITE_DURATION || this.getDurationOnUse() == 0) {
            return true;
        }
        int duration = this.getDuration() + this.getDurationOnUse();
        if (duration <= 0) {
            this.remove(EntityRemoveCause.DESPAWN);
            return false;
        }
        this.setDuration(duration);
        return true;
    }

    private void applyInstantEffect(LivingEntity affectedEntity, PotionEffect effect) {
        boolean damage = (effect.getType() == EffectTypes.INSTANT_DAMAGE) != affectedEntity.isUndead();
        int amount = (int) (Math.scalb(damage ? 3.0 : 2.0, effect.getAmplifier()) + 0.5);
        if (damage) {
            DamageSource.Builder sourceBuilder = DamageSource.builder(DamageTypes.INDIRECT_MAGIC).directEntity(this);
            Entity owner = this.getOwner();
            if (owner != null) {
                sourceBuilder.causingEntity(owner);
            }

            affectedEntity.damage(amount, sourceBuilder.build());
        } else {
            affectedEntity.heal(amount, RegainReason.MAGIC);
        }
    }

    private List<PotionEffect> getApplicationEffects() {
        List<PotionEffect> effects = new ArrayList<>(this.getPotionType().getEffects().size() + this.data().getMobEffects().size());
        this.getPotionType().getEffects().forEach(effect -> effects.add(this.scaleDuration(effect)));
        this.data().getMobEffects().forEach(effect -> effects.add(this.scaleDuration(effect)));
        return effects;
    }

    private PotionEffect scaleDuration(PotionEffect effect) {
        if (!effect.isInfinite() && effect.getDuration() != 0) {
            int duration = Math.max((int) Math.floor(effect.getDuration() * this.potionDurationScale()), 1);
            return effect.withDuration(duration);
        }
        return effect;
    }

    private boolean isWithinRadius(Entity entity, float radius) {
        double x = entity.getX() - this.getX();
        double z = entity.getZ() - this.getZ();
        return x * x + z * z <= radius * radius;
    }

    @Override
    public boolean canCollide() {
        return false;
    }

    private void configurePhysicalPresence() {
        this.noPhysics = true;
        this.data.setFlag(HAS_COLLISION, false);
    }

    /**
     * The cloud is a flat disc as wide as its diameter.
     */
    private float diameter() {
        return this.getRadius() * 2.0F;
    }

    @Override
    public float getWidth() {
        return this.diameter();
    }

    @Override
    public float getLength() {
        return this.diameter();
    }

    @Override
    public float getHeight() {
        return 0.5F;
    }

    static class ExposureSchedule {
        private final Map<Long, Cooldown> blocked = new HashMap<>();
        private final PriorityQueue<Cooldown> releases = new PriorityQueue<>(Comparator.comparingInt(Cooldown::expiration));
        private int observedAge;
        private int scanDue;

        int advanceTo(int age) {
            int elapsed = age - this.observedAge;
            this.observedAge = age;
            return elapsed;
        }

        boolean scanAt(int age) {
            if (age < this.scanDue) {
                return false;
            }
            this.scanDue = age + 5;
            while (!this.releases.isEmpty() && this.releases.peek().expiration() <= age) {
                Cooldown expired = this.releases.remove();
                // Event listeners can add an already-listed recipient. An older deadline
                // must not clear the replacement cooldown installed by that extra exposure.
                this.blocked.remove(expired.entityId(), expired);
            }
            return true;
        }

        boolean isCoolingDown(long entityId) {
            return this.blocked.containsKey(entityId);
        }

        void record(long entityId, int expiration) {
            Cooldown cooldown = new Cooldown(entityId, expiration);
            Cooldown previous = this.blocked.put(entityId, cooldown);
            if (previous != null) {
                this.releases.remove(previous);
            }
            this.releases.add(cooldown);
        }

        void clearRecipients() {
            this.blocked.clear();
            this.releases.clear();
        }

        void restart(int age) {
            this.observedAge = age;
            this.scanDue = age;
            this.clearRecipients();
        }

        private record Cooldown(long entityId, int expiration) {
        }
    }
}
