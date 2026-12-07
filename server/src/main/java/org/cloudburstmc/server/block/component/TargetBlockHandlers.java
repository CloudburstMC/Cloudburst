package org.cloudburstmc.server.block.component;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.Block;
import org.cloudburstmc.api.block.component.*;
import org.cloudburstmc.api.entity.projectile.AbstractArrow;
import org.cloudburstmc.api.entity.projectile.Projectile;
import org.cloudburstmc.api.event.block.TargetHitEvent;
import org.cloudburstmc.api.level.Level;
import org.cloudburstmc.api.level.SignalGetter;
import org.cloudburstmc.api.util.Direction;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.server.event.RedstoneEvents;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@UtilityClass
public class TargetBlockHandlers {

    private static final int ARROW_ACTIVATION_TICKS = 20;
    private static final int OTHER_ACTIVATION_TICKS = 8;

    private static final Map<Level, Map<Vector3i, Integer>> OUTPUTS = Collections.synchronizedMap(new WeakHashMap<>());

    public static final ProjectileHitBlockHandler ON_PROJECTILE_HIT = (hit, projectile) -> {
        Direction face = hit.face();
        if (face == null) {
            return;
        }

        Block block = hit.block();
        Level level = block.getLevel();
        Vector3i position = block.getPosition();
        int output = strength(face, hit.position());
        if (projectile instanceof Projectile shot) {
            TargetHitEvent event = new TargetHitEvent(shot, hit, output);
            level.getServer().getEventManager().fire(event);
            if (event.cancellation().isCancelled()) {
                return;
            }
            output = event.getSignalStrength();
        }

        if (!level.isUpdateScheduled(position, block.getState().getType())) {
            int previous = output(block);
            if (previous != output) {
                output = RedstoneEvents.callRedstoneChange(block, previous, output).getNewCurrent();
            }
            setOutput(block, output);
            level.scheduleUpdate(position, block.getState().getType(), projectile instanceof AbstractArrow ? ARROW_ACTIVATION_TICKS : OTHER_ACTIVATION_TICKS);
        }
    };

    public static final TickBlockHandler ON_TICK = (block, random) -> {
        int previous = output(block);
        if (previous != 0 && RedstoneEvents.callRedstoneChange(block, previous, 0).getNewCurrent() > 0) {
            return;
        }
        setOutput(block, 0);
    };

    public static final BlockRemovedHandler ON_REMOVE = (block, movedByPiston) -> outputs(block.getLevel()).remove(block.getPosition());

    public static final BooleanBlockStateHandler IS_SIGNAL_SOURCE = state -> true;

    public static final RedstoneSignalHandler GET_REDSTONE_SIGNAL = (block, direction) ->
            output(block);

    private static int output(Block block) {
        return outputs(block.getLevel()).getOrDefault(block.getPosition(), 0);
    }

    private static void setOutput(Block block, int output) {
        Map<Vector3i, Integer> outputs = outputs(block.getLevel());
        int previous = outputs.getOrDefault(block.getPosition(), 0);
        if (previous == output) {
            return;
        }

        if (output == 0) {
            outputs.remove(block.getPosition());
        } else {
            outputs.put(block.getPosition(), output);
        }

        block.getLevel().updateNeighborsAt(block.getPosition(), block.getState().getType());
    }

    private static int strength(Direction face, Vector3f hit) {
        double distX = Math.abs(fraction(hit.getX()) - 0.5);
        double distY = Math.abs(fraction(hit.getY()) - 0.5);
        double distZ = Math.abs(fraction(hit.getZ()) - 0.5);
        double distance = switch (face.getAxis()) {
            case Y -> Math.max(distX, distZ);
            case Z -> Math.max(distX, distY);
            case X -> Math.max(distY, distZ);
        };

        return Math.max(1, (int) Math.ceil(SignalGetter.MAX_SIGNAL * Math.clamp((0.5 - distance) / 0.5, 0.0, 1.0)));
    }

    private static double fraction(double value) {
        return value - Math.floor(value);
    }

    private static Map<Vector3i, Integer> outputs(Level level) {
        return OUTPUTS.computeIfAbsent(level, _ -> Collections.synchronizedMap(new HashMap<>()));
    }
}
