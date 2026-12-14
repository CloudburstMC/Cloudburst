package org.cloudburstmc.server.entity.misc;

import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.BlockCapture;
import org.cloudburstmc.api.block.BlockComponents;
import org.cloudburstmc.api.block.BlockState;
import org.cloudburstmc.api.block.component.FallingBlockDropHandler;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.EntityType;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.entity.damage.DamageSource;
import org.cloudburstmc.api.entity.damage.DamageTypes;
import org.cloudburstmc.api.entity.misc.FallingBlock;
import org.cloudburstmc.api.event.entity.EntityChangeBlockEvent;
import org.cloudburstmc.api.event.entity.EntityRemoveCause;
import org.cloudburstmc.api.event.entity.EntitySpawnEvent;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.api.level.sound.SoundType;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.api.util.Identifier;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.server.block.BlockPalette;
import org.cloudburstmc.server.block.BlockStateCodec;
import org.cloudburstmc.server.block.component.FallingBlockHandlers;
import org.cloudburstmc.server.entity.CloudEntity;
import org.cloudburstmc.server.entity.data.CloudFallingBlockData;
import org.cloudburstmc.server.event.entity.CloudEntityDamageEvent;

import java.util.List;
import java.util.Objects;

import static org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes.BLOCK;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.FIRE_IMMUNE;
import static org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag.MOVING;

public class EntityFallingBlock extends CloudEntity implements FallingBlock {

    public SoundType getLandingSound() {
        String id = this.data().getLandingSound();
        return id == null ? null : SoundType.of(Identifier.parse(id));
    }

    public void setLandingSound(SoundType sound) {
        this.data().setLandingSound(sound == null ? null : sound.getId().toString());
    }

    public SoundType getBreakSound() {
        String id = this.data().getBreakSound();
        return id == null ? null : SoundType.of(Identifier.parse(id));
    }

    public void setBreakSound(SoundType sound) {
        this.data().setBreakSound(sound == null ? null : sound.getId().toString());
    }

    private static final int OUTSIDE_LEVEL_TIMEOUT = 100;
    private static final int MAX_LIFETIME = 600;
    private static final int SETTLED_REMOVAL_DELAY = 3;

    private boolean landingPending;
    private float landingDistance;
    private int settledRemovalDelay;

    private final CloudFallingBlockData persistenceState;

    public EntityFallingBlock(EntityType<FallingBlock> type, Location location) {
        CloudFallingBlockData state = new CloudFallingBlockData();
        super(type, location, state);
        this.persistenceState = state;
    }

    @Override
    protected CloudFallingBlockData data() {
        return this.persistenceState;
    }

    @Override
    protected void initEntity() {
        super.initEntity();
        this.fireProof = true;
        this.data.setFlag(FIRE_IMMUNE, true);
    }

    @Override
    public float getWidth() {
        return 0.98f;
    }

    @Override
    public float getLength() {
        return 0.98f;
    }

    @Override
    public float getHeight() {
        return 0.98f;
    }

    @Override
    public float getBaseOffset() {
        return 0.49f;
    }

    @Override
    public float getGravity() {
        return 0.04f;
    }

    @Override
    public float getDrag() {
        return 0.02f;
    }

    @Override
    public boolean blocksBuilding() {
        return true;
    }

    @Override
    public boolean canCollide() {
        return false;
    }

    @Override
    public boolean canCollideWith(Entity entity) {
        return false;
    }

    @Override
    public boolean canBeMovedByCurrents() {
        return false;
    }

    @Override
    protected boolean applyDamage(CloudEntityDamageEvent event) {
        return event.getDamageType() == DamageTypes.OUT_OF_WORLD && super.applyDamage(event);
    }

    @Override
    protected void loadCustom(NbtMap tag) {
        super.loadCustom(tag);

        if (!tag.containsKey("BlockState")) {
            this.remove(EntityRemoveCause.DISCARD);
            return;
        }

        this.setBlockState(BlockStateCodec.read(tag.getCompound("BlockState")));
        this.data().setTime(tag.getInt("Time"));
        this.data().setDropItem(!tag.containsKey("DropItem") || tag.getBoolean("DropItem"));
        this.data().setCancelDrop(tag.getBoolean("CancelDrop"));
        this.data().setHurtEntities(tag.getBoolean("HurtEntities"));
        this.data().setDamagePerBlock(tag.getFloat("DamagePerBlock"));
        this.data().setMaximumDamage(tag.containsKey("MaximumDamage") ? tag.getInt("MaximumDamage") : 40);
        this.data().setAutoExpire(!tag.containsKey("AutoExpire") || tag.getBoolean("AutoExpire"));

        if (tag.containsKey("LandingSound")) {
            this.setLandingSound(SoundType.of(Identifier.parse(tag.getString("LandingSound"))));
        }

        if (tag.containsKey("BreakSound")) {
            this.setBreakSound(SoundType.of(Identifier.parse(tag.getString("BreakSound"))));
        }
    }

    @Override
    public BlockState getBlockState() {
        return this.data().getBlockState();
    }

    @Override
    public void setBlockState(BlockState blockState) {
        this.data().setBlockState(Objects.requireNonNull(blockState, "blockState"));
        this.updateBlockMetadata();
    }

    @Override
    public boolean doesDropItem() {
        return this.data().isDropItem();
    }

    @Override
    public void setDropItem(boolean dropItem) {
        this.data().setDropItem(dropItem);
    }

    @Override
    public boolean isDropCancelled() {
        return this.data().isCancelDrop();
    }

    @Override
    public void setDropCancelled(boolean cancelDrop) {
        this.data().setCancelDrop(cancelDrop);
    }

    @Override
    public boolean canHurtEntities() {
        return this.data().isHurtEntities();
    }

    @Override
    public void setHurtEntities(boolean hurtEntities) {
        this.data().setHurtEntities(hurtEntities);
    }

    @Override
    public float getDamagePerBlock() {
        return this.data().getDamagePerBlock();
    }

    @Override
    public void setDamagePerBlock(float damagePerBlock) {
        if (!(damagePerBlock >= 0)) {
            throw new IllegalArgumentException("damagePerBlock must be non-negative");
        }

        this.data().setDamagePerBlock(damagePerBlock);
        if (damagePerBlock > 0) {
            this.data().setHurtEntities(true);
        }
    }

    @Override
    public int getMaximumDamage() {
        return this.data().getMaximumDamage();
    }

    @Override
    public void setMaximumDamage(int maximumDamage) {
        if (maximumDamage < 0) {
            throw new IllegalArgumentException("maximumDamage must not be negative");
        }

        this.data().setMaximumDamage(maximumDamage);
    }

    @Override
    public boolean doesAutoExpire() {
        return this.data().isAutoExpire();
    }

    @Override
    public void setAutoExpire(boolean autoExpire) {
        this.data().setAutoExpire(autoExpire);
    }

    public boolean isUnsettled() {
        return !this.isClosed() && this.settledRemovalDelay == 0;
    }

    public boolean startFalling(Block source, BlockState replacement) {
        boolean spawned = this.spawn(new EntitySpawnEvent(this), () -> {
            Vector3i position = source.getPosition();
            if (this.level.getBlockState(position) != source.getState()
                    || !this.level.removeBlockForFallingEntity(position, replacement, this)) {
                return false;
            }

            this.data().setTime(this.data().getTime() + 1);
            this.applyGravityAndMove();
            return true;
        });

        if (!spawned) {
            return false;
        }

        this.data.setFlag(MOVING, true);
        return true;
    }

    @Override
    protected boolean tickEntity(int currentTick, int elapsedTicks) {
        if (this.isClosed()) {
            return false;
        }

        return this.tickFallingBlock(elapsedTicks);
    }

    private boolean tickFallingBlock(int elapsedTicks) {
        if (this.settledRemovalDelay > 0) {
            this.settledRemovalDelay -= elapsedTicks;
            if (this.settledRemovalDelay <= 0) {
                this.remove(EntityRemoveCause.ENTER_BLOCK);
            }
            return true;
        }

        if (this.landingPending) {
            this.land(this.getPosition().toInt(), this.landingDistance);
            return true;
        }

        boolean updated = this.entityBaseTick(elapsedTicks);
        if (!this.isAlive()) {
            return updated;
        }

        this.data().setTime(this.data().getTime() + elapsedTicks);
        this.applyGravityAndMove();

        Vector3i position = this.getPosition().toInt();
        if (this.isOnGround()) {
            this.motion = Vector3f.ZERO;
            this.updateMovement();
            this.landingPending = true;
            return true;
        }

        if (this.hasExpired(position)) {
            this.dropBlockItem(FallingBlockHandlers.BLOCK_ITEM_DROP);
            this.remove(EntityRemoveCause.DESPAWN);
            return true;
        }

        this.updateMovement();
        return updated || this.motion.lengthSquared() > 0.00001f;
    }

    private void applyGravityAndMove() {
        this.motion = this.motion.sub(0, this.getGravity(), 0);
        this.move(this.motion);
        float drag = 1 - this.getDrag();
        this.motion = this.motion.mul(drag, drag, drag);
    }

    private boolean hasExpired(Vector3i position) {
        if (!this.data().isAutoExpire()) {
            return false;
        }

        boolean outsideLevel = position.getY() < this.level.getMinHeight() || position.getY() >= this.level.getMaxHeight();
        return this.data().getTime() > MAX_LIFETIME || this.data().getTime() > OUTSIDE_LEVEL_TIMEOUT && outsideLevel;
    }

    @Override
    protected void onLanding(float fallDistance) {
        this.landingDistance = fallDistance;
    }

    private void land(Vector3i position, float fallDistance) {
        Block target = this.level.getBlock(position);
        this.damageEntities(fallDistance);

        this.level.getServer().getBlockRegistry()
                .requireComponent(this.data().getBlockState().getType(), BlockComponents.ON_FALLING_LAND)
                .execute(this, target, fallDistance);

        if (this.data().isCancelDrop()) {
            this.remove(EntityRemoveCause.DROP);
            return;
        }

        if (this.level.getServer().getBlockRegistry()
                .requireComponent(this.data().getBlockState().getType(), BlockComponents.BREAKS_ON_LANDING)) {
            this.remove(EntityRemoveCause.DROP);
            this.breakBlock();
            return;
        }

        List<BlockCapture> changes = List.copyOf(this.level.getServer().getBlockRegistry()
                .requireComponent(this.data().getBlockState().getType(), BlockComponents.RESOLVE_FALLING_PLACEMENT)
                .execute(this.data().getBlockState(), target));
        if (changes.isEmpty()) {
            this.remove(EntityRemoveCause.DROP);
            this.breakBlock();
            return;
        }

        for (BlockCapture change : changes) {
            EntityChangeBlockEvent event = new EntityChangeBlockEvent(this, change.getBlock(), change.getState());
            this.server.getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                this.remove(EntityRemoveCause.DISCARD);
                return;
            }
        }

        if (!this.level.placeBlocksFromFallingEntity(changes, this)) {
            this.remove(EntityRemoveCause.DROP);
            this.breakBlock();
            return;
        }

        this.data.setFlag(MOVING, false);
        this.settledRemovalDelay = SETTLED_REMOVAL_DELAY;
        this.playLandingSound(position);
    }

    private void damageEntities(float fallDistance) {
        if (!this.data().isHurtEntities() || this.data().getDamagePerBlock() <= 0) {
            return;
        }

        int effectiveDistance = (int) Math.ceil(fallDistance - 1);
        float damage = Math.min((float) Math.floor(effectiveDistance * this.data().getDamagePerBlock()), this.data().getMaximumDamage());
        if (damage <= 0) {
            return;
        }

        DamageSource source = this.level.getServer().getBlockRegistry()
                .requireComponent(this.data().getBlockState().getType(), BlockComponents.GET_FALLING_DAMAGE_SOURCE)
                .execute(this);

        for (Entity entity : this.level.getNearbyEntities(this, this.getBoundingBox())) {
            if (entity instanceof LivingEntity living && living.isAlive()
                    && !(living instanceof Player player && (player.isCreative() || player.isSpectator()))) {
                living.damage(damage, source);
            }
        }
    }

    private void playLandingSound(Vector3i position) {
        if (this.getLandingSound() != null) {
            this.level.playSound(position, this.getLandingSound());
        }
    }

    private void breakBlock() {
        this.dropBlockItem(this.level.getServer().getBlockRegistry()
                .requireComponent(this.data().getBlockState().getType(), BlockComponents.GET_FALLING_BREAK_DROP));

        if (this.getBreakSound() != null) {
            this.level.playSound(this.getPosition(), this.getBreakSound());
        }
    }

    private void dropBlockItem(FallingBlockDropHandler drops) {
        if (this.data().isCancelDrop() || !this.data().isDropItem() || !this.level.getGameRules().get(GameRules.DO_ENTITY_DROPS)) {
            return;
        }

        ItemStack item = drops.execute(this.data().getBlockState());
        if (!item.isEmpty()) {
            this.level.dropItem(this.getPosition(), item);
        }
    }

    private void updateBlockMetadata() {
        this.data.set(BLOCK, BlockPalette.INSTANCE.network().getDefinition(this.data().getBlockState()));
    }

    @Override
    protected boolean emitsMovementEvents() {
        return false;
    }
}
