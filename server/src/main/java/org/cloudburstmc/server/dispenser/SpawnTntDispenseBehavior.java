package org.cloudburstmc.server.dispenser;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.cloudburstmc.api.entity.EntityTypes;
import org.cloudburstmc.api.entity.misc.PrimedTnt;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.level.gameevent.GameEventContext;
import org.cloudburstmc.api.level.gameevent.GameEvents;
import org.cloudburstmc.api.level.gamerule.GameRules;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.server.level.CloudLevel;
import org.cloudburstmc.server.registry.CloudEntityRegistry;

/**
 * Spawns lit TNT in front of the block, unless TNT is not allowed to explode.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class SpawnTntDispenseBehavior implements DispenseBehavior {

    public static final SpawnTntDispenseBehavior INSTANCE = new SpawnTntDispenseBehavior();

    @Override
    public DispenseResult execute(DispenseSource source, ItemStack dispensed) {
        CloudLevel level = source.level();
        if (!level.getGameRules().get(GameRules.TNT_EXPLODES)) {
            return DispenseResult.failure();
        }

        DispenseEvents.Fired fired = DispenseEvents.fire(source, this, dispensed, source.target().toFloat().add(0.5f, 0, 0.5f));
        if (fired.outcome().isHandled()) {
            return DispenseResult.success(dispensed);
        }

        Vector3f position = fired.event().getVelocity();
        Vector3i target = position.floor().toInt();
        PrimedTnt tnt = CloudEntityRegistry.get().newEntity(EntityTypes.TNT, Location.from(position, level));
        double angle = level.getRandom().nextDouble() * Math.PI * 2;
        tnt.setMotion(Vector3f.from(-Math.sin(angle) * 0.02, 0.2, -Math.cos(angle) * 0.02));
        tnt.spawn();
        level.addLevelEvent(position, LevelEvent.SOUND_FUSE, 0);
        level.sendGameEvent(GameEvents.ENTITY_PLACE, target, GameEventContext.EMPTY);
        return DispenseResult.success(fired.outcome() == DispenseOutcome.ITEM_CHANGED ? dispensed : dispensed.decreaseCount());
    }
}
