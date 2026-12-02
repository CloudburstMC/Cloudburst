package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.enchantment.EnchantmentType;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.player.Player;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.command.CommandUtils;
import org.cloudburstmc.server.command.network.CommandNetworkData;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudEnchantmentRegistry;

import java.util.List;

public class EnchantCommand extends AdvertisedCommand {

    public EnchantCommand() {
        super("enchant", "commands.enchant.description", CommandNetworkData.DEFAULT,
                "cloudburst.command.enchant");
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.then(Commands.argument("player", arguments.players())
                .then(Commands.argument("enchantmentName", arguments.enchantment())
                        .executes(this::executeCommand)
                        .then(Commands.argument("level", CommandArgumentTypes.integer(1))
                                .executes(this::executeCommand))));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSender sender = sender(context);
        List<CloudPlayer> players = cloudPlayersArgument(context, "player");
        if (players.isEmpty()) {
            return success();
        }

        EnchantmentType enchantmentType = argumentValue(context, "enchantmentName", EnchantmentType.class);
        CloudEnchantmentRegistry registry = CloudEnchantmentRegistry.get();
        EnchantmentApplication.Request request = hasArgument(context, "level")
                ? new EnchantmentApplication.Request(enchantmentType, argumentValue(context, "level", Integer.class))
                : new EnchantmentApplication.Request(enchantmentType);
        EnchantmentApplication.Plan plan = request.prepare(registry);
        plan.applyTo(players.stream().map(PlayerTarget::new).toList(), sender::sendMessage,
                message -> CommandUtils.broadcastCommandMessage(sender, message));
        return success();
    }

    record PlayerTarget(Player player) implements EnchantmentApplication.Target {
        @Override
        public String name() {
            return this.player.getName();
        }

        @Override
        public ItemStack selectedItem() {
            return this.player.getInventory().getSelectedItem();
        }

        @Override
        public void setSelectedItem(ItemStack item) {
            this.player.getInventory().setSelectedItem(item);
        }
    }
}
