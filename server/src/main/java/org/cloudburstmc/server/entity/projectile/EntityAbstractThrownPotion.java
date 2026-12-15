package org.cloudburstmc.server.entity.projectile;

import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.projectile.LingeringPotion;
import org.cloudburstmc.api.entity.projectile.ThrownPotion;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.potion.PotionType;
import org.cloudburstmc.api.potion.PotionTypes;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.server.entity.data.CloudThrownPotionData;
import org.cloudburstmc.server.network.LevelEffectPacketFactory;
import org.cloudburstmc.server.network.NetworkUtils;
import org.cloudburstmc.server.potion.CloudPotionColor;

import static java.util.Objects.requireNonNull;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes.AUX_VALUE_DATA;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.ENCHANTED;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.LINGERING;

public abstract class EntityAbstractThrownPotion extends EntityThrowableItemProjectile implements ThrownPotion {

    private final CloudThrownPotionData persistenceState;
    private boolean resolvingImpact;

    protected EntityAbstractThrownPotion(EntityType<? extends ThrownPotion> type, Location location) {
        CloudThrownPotionData state = new CloudThrownPotionData();
        super(type, location, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudThrownPotionData data() {
        return this.persistenceState;
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.data.setFlag(LINGERING, this instanceof LingeringPotion);
        this.setPotionType(PotionTypes.WATER);
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        if (tag.containsKey("PotionId")) {
            PotionType potionId = this.data().getPotionId();
            if (potionId != null) {
                this.setPotionType(potionId);
            }
        }
        super.loadCustom(tag);
    }

    @Override
    public PotionType getPotionType() {
        PotionType potionId = this.data().getPotionId();
        return potionId == null ? PotionTypes.WATER : potionId;
    }

    @Override
    public void setPotionType(PotionType type) {
        requireNonNull(type, "type");
        this.data().setPotionId(type);
        this.data.set(AUX_VALUE_DATA, NetworkUtils.potionToNetwork(type));
        this.data.setFlag(ENCHANTED, type != PotionTypes.WATER && type != PotionTypes.MUNDANE && type != PotionTypes.THICK && type != PotionTypes.AWKWARD);
    }

    @Override
    public float getGravity() {
        return 0.05f;
    }

    @Override
    protected float getThrowSoundVerticalOffset() {
        return -0.3f;
    }

    @Override
    protected boolean damageEntity(Entity entity) {
        return false;
    }

    @Override
    protected void onImpact() {
        this.splash(null);
    }

    @Override
    protected void onEntityImpact(Entity entity) {
        this.splash(entity);
    }

    protected void splash(Entity collidedWith) {
        if (this.isClosed() || this.resolvingImpact) {
            return;
        }

        this.resolvingImpact = true;
        try {
            this.revealLaunch();
            this.applyPotionImpact(collidedWith);
            int color = CloudPotionColor.calculateEffects(this.getPotionType().getEffects()).orElse(0x2828ff);
            this.getLevel().addChunkPacket(this.getPosition(), LevelEffectPacketFactory.event(this.getPosition(), LevelEvent.PARTICLE_POTION_SPLASH, 0xff000000 | color));
            this.playProjectileSound(SoundEvent.LAND);
        } finally {
            this.remove(EntityRemoveCause.HIT);
            this.resolvingImpact = false;
        }
    }

    protected abstract void applyPotionImpact(Entity collidedWith);
}
