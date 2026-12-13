package org.cloudburstmc.server.potion;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.entity.RegainReason;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.player.ExhaustionReason;
import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.protocol.bedrock.packet.MobEffectPacket;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.CloudLivingEntity;
import org.cloudburstmc.server.network.NetworkUtils;
import org.cloudburstmc.server.player.CloudPlayer;

import static com.google.common.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.INVISIBLE;

/**
 * Mutable state for a potion effect currently active on an entity.
 */
public class ActivePotionEffect {

    @Getter
    private final EffectType type;

    @Getter
    private int amplifier;

    @Getter
    private boolean ambient;

    private boolean particles;

    @Getter
    private int duration;

    private @Nullable ActivePotionEffect hiddenEffect;

    private ActivePotionEffect(PotionEffect effect) {
        this.type = effect.getType();
        this.duration = effect.getDuration();
        this.amplifier = effect.getAmplifier();
        this.ambient = effect.isAmbient();
        this.particles = effect.hasParticles();
    }

    public static ActivePotionEffect from(PotionEffect effect) {
        return new ActivePotionEffect(requireNonNull(effect, "effect"));
    }

    public static ActivePotionEffect load(NbtMap tag) {
        ActivePotionEffect effect = from(PotionEffectDataSerializer.deserialize(tag));

        NbtMap hidden = tag.getCompound("CloudburstHiddenEffect");
        if (!hidden.isEmpty()) {
            ActivePotionEffect restored = load(hidden);
            checkArgument(restored.type == effect.type, "hidden effect type must match");
            effect.hiddenEffect = restored;
        }

        return effect;
    }

    public NbtMap save() {
        NbtMapBuilder tag = PotionEffectDataSerializer.serialize(this.snapshot()).toBuilder();

        if (this.hiddenEffect != null) {
            tag.putCompound("CloudburstHiddenEffect", this.hiddenEffect.save());
        }

        return tag.build();
    }

    public boolean hasParticles() {
        return this.particles;
    }

    public boolean isInfinite() {
        return this.duration == PotionEffect.INFINITE_DURATION;
    }

    public PotionEffect snapshot() {
        return new PotionEffect(this.type, this.duration, this.amplifier, this.ambient, this.particles);
    }

    public ActivePotionEffect copy() {
        ActivePotionEffect copy = from(this.snapshot());
        copy.hiddenEffect = this.hiddenEffect == null ? null : this.hiddenEffect.copy();
        return copy;
    }

    public boolean update(PotionEffect incoming) {
        checkArgument(this.type == incoming.getType(), "effect types must match");
        boolean changed = false;

        if (incoming.getAmplifier() > this.amplifier) {
            if (incoming.isShorterThan(this.snapshot())) {
                this.hiddenEffect = this.copy();
            }

            this.amplifier = incoming.getAmplifier();
            this.duration = incoming.getDuration();
            changed = true;
        } else if (this.snapshot().isShorterThan(incoming)) {
            if (incoming.getAmplifier() == this.amplifier) {
                this.duration = incoming.getDuration();
                changed = true;
            } else {
                this.retainHidden(incoming);
            }
        }

        if (this.ambient && !incoming.isAmbient() || changed) {
            this.ambient = incoming.isAmbient();
            changed = true;
        }

        if (this.particles != incoming.hasParticles()) {
            this.particles = incoming.hasParticles();
            changed = true;
        }

        return changed;
    }

    public void retainHidden(PotionEffect incoming) {
        checkArgument(this.type == incoming.getType(), "effect types must match");
        if (this.hiddenEffect == null) {
            this.hiddenEffect = from(incoming);
        } else {
            this.hiddenEffect.update(incoming);
        }
    }

    public boolean decreaseDuration(int ticks) {
        checkArgument(ticks >= 0, "ticks cannot be negative");
        if (this.hiddenEffect != null) {
            this.hiddenEffect.decreaseDuration(ticks);
        }

        if (!this.isInfinite()) {
            this.duration = Math.max(0, this.duration - ticks);
        }

        if (this.duration != 0 || this.hiddenEffect == null) {
            return false;
        }

        ActivePotionEffect resumed = this.hiddenEffect;
        this.duration = resumed.duration;
        this.amplifier = resumed.amplifier;
        this.ambient = resumed.ambient;
        this.particles = resumed.particles;
        this.hiddenEffect = resumed.hiddenEffect;
        return true;
    }

    public boolean shouldApplyTick(int currentTick) {
        if (!this.isInfinite() && this.duration == 0) {
            return false;
        }

        if (this.type == EffectTypes.SATURATION || this.type == EffectTypes.HUNGER || this.type == EffectTypes.FREEZING) {
            return true;
        }

        int timingValue = this.isInfinite() ? currentTick : this.duration;
        int interval;

        if (this.type == EffectTypes.POISON) {
            interval = 25 >> this.amplifier;
        } else if (this.type == EffectTypes.WITHER) {
            interval = 40 >> this.amplifier;
        } else if (this.type == EffectTypes.REGENERATION) {
            interval = 50 >> this.amplifier;
        } else {
            return false;
        }

        return interval == 0 || timingValue % interval == 0;
    }

    public void applyTick(CloudEntity entity) {
        if (this.type == EffectTypes.POISON) {
            if (entity.getHealth() > 1) {
                entity.damage(1, DamageSource.of(DamageTypes.MAGIC));
            }
        } else if (this.type == EffectTypes.WITHER) {
            entity.damage(1, DamageSource.of(DamageTypes.WITHER));
        } else if (this.type == EffectTypes.REGENERATION && entity.getHealth() < entity.getMaxHealth()) {
            entity.heal(1, RegainReason.MAGIC_REGEN);
        } else if (this.type == EffectTypes.SATURATION && entity instanceof CloudPlayer player) {
            int nutrition = this.amplifier + 1;
            player.getFoodData().eat(nutrition, nutrition * 2.0f);
        } else if (this.type == EffectTypes.HUNGER && entity instanceof CloudPlayer player) {
            player.addExhaustion(0.005f * (this.amplifier + 1), ExhaustionReason.HUNGER_EFFECT);
        } else if (this.type == EffectTypes.FREEZING && entity instanceof CloudLivingEntity living) {
            living.freezeForTicks(1);
        }
    }

    public void onApplied(CloudEntity entity, @Nullable ActivePotionEffect previousEffect) {
        if (entity instanceof CloudPlayer player) {
            MobEffectPacket.Event event = previousEffect == null ? MobEffectPacket.Event.ADD : MobEffectPacket.Event.MODIFY;
            player.sendPacket(NetworkUtils.effectToNetwork(this.snapshot(), player.getRuntimeId(), event, player.getServer().getTick()));
        }

        if (this.type == EffectTypes.INVISIBILITY) {
            entity.getData().setFlag(INVISIBLE, true);
            entity.setCustomNameVisible(false);
        } else if (this.type == EffectTypes.ABSORPTION) {
            float absorption = (this.amplifier + 1.0f) * 4;
            entity.setAbsorption(Math.max(entity.getAbsorption(), absorption));
        }
    }

    public void onRemoved(CloudEntity entity) {
        if (entity instanceof CloudPlayer player) {
            player.sendPacket(NetworkUtils.effectToNetwork(this.snapshot(), player.getRuntimeId(),
                    MobEffectPacket.Event.REMOVE, player.getServer().getTick()));
        }

        if (this.type == EffectTypes.INVISIBILITY) {
            entity.getData().setFlag(INVISIBLE, false);
            entity.setCustomNameVisible(true);
        } else if (this.type == EffectTypes.ABSORPTION) {
            entity.setAbsorption(0);
        }
    }
}
