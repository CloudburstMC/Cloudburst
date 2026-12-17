package org.cloudburstmc.server.command.defaults;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.event.entity.TeleportCause;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.math.GenericMath;
import org.cloudburstmc.math.vector.Vector3f;

import java.util.function.Consumer;

/**
 * Where the teleport command moves an entity, and the feedback it sends.
 */
public sealed interface TeleportOperation {

    Location destination(Entity origin);

    Component report(Entity origin);

    Component victimReport();

    default boolean execute(Entity origin, CommandSender sender, Consumer<Component> broadcast) {
        if (!origin.teleport(destination(origin), TeleportCause.COMMAND)) {
            sender.sendMessage(Component.translatable("cloudburst.command.teleport.failed", Component.text(origin.getName())));
            return false;
        }

        broadcast.accept(report(origin));
        if (origin instanceof Player player && origin != sender) {
            player.sendMessage(victimReport());
        }

        return true;
    }

    record ToEntity(Entity target) implements TeleportOperation {

        @Override
        public Location destination(Entity origin) {
            return this.target.getLocation();
        }

        @Override
        public Component report(Entity origin) {
            return Component.translatable("commands.tp.success",
                    Component.text(origin.getName()), Component.text(this.target.getName()));
        }

        @Override
        public Component victimReport() {
            return Component.translatable("commands.tp.successVictim", Component.text(this.target.getName()));
        }
    }

    record ToCoordinates(Vector3f position, Float yaw, Float pitch, CommandSourceStack source) implements TeleportOperation {

        @Override
        public Location destination(Entity origin) {
            float currentYaw = origin.getYaw();
            float currentPitch = origin.getPitch();
            return Location.from(this.position, this.yaw == null ? currentYaw : this.yaw,
                    this.pitch == null ? currentPitch : this.pitch, this.source.level());
        }

        @Override
        public Component report(Entity origin) {
            return Component.translatable("commands.tp.success.coordinates", Component.text(origin.getName()),
                    Component.text(String.valueOf(GenericMath.round(this.position.getX(), 2))),
                    Component.text(String.valueOf(GenericMath.round(this.position.getY(), 2))),
                    Component.text(String.valueOf(GenericMath.round(this.position.getZ(), 2)))
            );
        }

        @Override
        public Component victimReport() {
            return Component.translatable("commands.tp.successVictim", Component.text(this.position.toString()));
        }
    }
}
