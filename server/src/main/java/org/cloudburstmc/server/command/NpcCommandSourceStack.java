package org.cloudburstmc.server.command;

import net.kyori.adventure.text.Component;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.level.Location;
import org.cloudburstmc.api.player.Player;

import java.util.Objects;

public record NpcCommandSourceStack(CommandSender sender, Entity executor, Location location, Player initiator) implements CommandSourceStack {

    public NpcCommandSourceStack {
        Objects.requireNonNull(sender, "sender");
        Objects.requireNonNull(executor, "executor");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(initiator, "initiator");
    }

    @Override
    public void sendSuccess(Component message, boolean broadcast) {
        new CloudCommandSourceStack(this.sender, this.executor, this.location).sendSuccess(message, broadcast);
    }

    @Override
    public void sendFailure(Component message) {
        new CloudCommandSourceStack(this.sender, this.executor, this.location).sendFailure(message);
    }

    @Override
    public CommandSourceStack withLocation(Location location) {
        return new NpcCommandSourceStack(this.sender, this.executor, location, this.initiator);
    }

    @Override
    public CommandSourceStack withExecutor(Entity executor) {
        return new NpcCommandSourceStack(this.sender, executor, this.location, this.initiator);
    }
}
