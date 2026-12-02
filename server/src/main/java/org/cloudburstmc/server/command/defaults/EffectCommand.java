package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.entity.Entity;
import org.cloudburstmc.api.entity.LivingEntity;
import org.cloudburstmc.api.event.entity.PotionEffectCause;
import org.cloudburstmc.api.potion.EffectType;
import org.cloudburstmc.api.potion.EffectTypes;
import org.cloudburstmc.api.potion.PotionEffect;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.command.CommandUtils;
import org.cloudburstmc.server.command.network.CommandNetworkData;
import org.cloudburstmc.server.entity.CloudEntity;

import java.util.List;

public class EffectCommand extends AdvertisedCommand {
    public EffectCommand() {
        super("effect", "commands.effect.description", CommandNetworkData.DEFAULT,
                "cloudburst.command.effect");
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.then(Commands.argument("player", arguments.entities())
                .then(Commands.argument("clear", CommandArgumentTypes.fixedEnumNamed("effect", "EffectClear", "clear"))
                        .executes(this::executeCommand))
                .then(Commands.argument("effectName", arguments.effect())
                        .executes(this::executeCommand)
                        .then(Commands.argument("seconds", CommandArgumentTypes.integer(0, 1_000_000))
                                .executes(this::executeCommand)
                                .then(Commands.argument("amplifier", CommandArgumentTypes.integer(0, 255))
                                        .executes(this::executeCommand)
                                        .then(Commands.argument("hideParticles", CommandArgumentTypes.bool())
                                                .executes(this::executeCommand))))));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSender sender = sender(context);
        List<LivingEntity> targets = CommandArgumentTypes.entities(context, "player").stream()
                .filter(LivingEntity.class::isInstance)
                .map(LivingEntity.class::cast)
                .toList();

        if (targets.isEmpty()) {
            return success();
        }

        EffectCommandAction action = readAction(context, sender);
        for (LivingEntity target : targets) {
            action.execute(new EntityTarget(target)).deliver(sender::sendMessage,
                    message -> CommandUtils.broadcastCommandMessage(sender, message));
        }
        return success();
    }

    private static EffectCommandAction readAction(CommandContext<CommandSourceStack> context, CommandSender sender) {
        if (hasArgument(context, "clear")) {
            return new EffectCommandAction.Clear();
        }
        EffectType type = argumentValue(context, "effectName", EffectType.class);
        boolean visible = !hasArgument(context, "hideParticles")
                || !argumentValue(context, "hideParticles", Boolean.class);
        PotionEffect effect = commandEffect(type,
                hasArgument(context, "seconds") ? argumentValue(context, "seconds", Integer.class) : null,
                hasArgument(context, "amplifier") ? argumentValue(context, "amplifier", Integer.class) : null,
                visible);
        return EffectCommandAction.forEffect(effect, sender instanceof Entity entity ? entity : null);
    }

    static PotionEffect commandEffect(EffectType type, Integer seconds, Integer amplifier, boolean visible) {
        // Without a duration an effect lasts 300 ticks. Instant effects read the duration as ticks.
        int ticks = switch (seconds) {
            case null -> 300;
            case Integer value when type == EffectTypes.INSTANT_HEALTH || type == EffectTypes.INSTANT_DAMAGE -> value;
            default -> seconds * 20;
        };
        return new PotionEffect(type, ticks, amplifier == null ? 0 : amplifier, false, visible);
    }

    record EntityTarget(LivingEntity entity) implements EffectCommandAction.Target {
        @Override
        public String name() {
            return this.entity.getName();
        }

        @Override
        public boolean has(EffectType type) {
            return this.entity.hasPotionEffect(type);
        }

        @Override
        public boolean hasAny() {
            return !this.entity.getActivePotionEffects().isEmpty();
        }

        @Override
        public boolean clear(PotionEffectCause cause) {
            return ((CloudEntity) this.entity).clearActivePotionEffects(cause);
        }

        @Override
        public boolean remove(EffectType type, PotionEffectCause cause) {
            return ((CloudEntity) this.entity).removePotionEffect(type, cause);
        }

        @Override
        public boolean apply(PotionEffect effect, @Nullable Entity source, PotionEffectCause cause) {
            return ((CloudEntity) this.entity).addPotionEffect(effect, source, cause);
        }
    }
}
