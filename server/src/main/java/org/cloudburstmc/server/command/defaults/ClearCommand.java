package org.cloudburstmc.server.command.defaults;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.cloudburstmc.api.command.CommandSender;
import org.cloudburstmc.api.command.CommandSourceStack;
import org.cloudburstmc.api.command.Commands;
import org.cloudburstmc.api.command.argument.CommandArgumentTypes;
import org.cloudburstmc.api.command.argument.CommandArguments;
import org.cloudburstmc.api.inventory.InventoryScreen;
import org.cloudburstmc.api.inventory.ItemContainer;
import org.cloudburstmc.api.inventory.PlayerInventoryScreen;
import org.cloudburstmc.api.inventory.view.SlotGroupTypes;
import org.cloudburstmc.api.item.ItemStack;
import org.cloudburstmc.api.item.ItemType;
import org.cloudburstmc.server.command.AdvertisedCommand;
import org.cloudburstmc.server.command.CommandUtils;
import org.cloudburstmc.server.command.network.CommandNetworkData;
import org.cloudburstmc.server.player.CloudPlayer;
import org.cloudburstmc.server.registry.CloudItemRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public class ClearCommand extends AdvertisedCommand {

    public ClearCommand() {
        super("clear", "commands.clear.description", CommandNetworkData.DEFAULT, "cloudburst.command.clear");
    }

    @Override
    public void configure(LiteralArgumentBuilder<CommandSourceStack> builder, String label, CommandArguments arguments) {
        builder.executes(this::executeCommand)
                .then(Commands.argument("player", arguments.players())
                        .executes(this::executeCommand)
                        .then(Commands.argument("itemName", arguments.item())
                                .executes(this::executeCommand)
                                .then(Commands.argument("data", CommandArgumentTypes.integer(0, Short.MAX_VALUE))
                                        .executes(this::executeCommand)
                                        .then(Commands.argument("maxCount", CommandArgumentTypes.integer(0))
                                                .executes(this::executeCommand)))));
    }

    @Override
    protected int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSender sender = sender(context);
        List<CloudPlayer> targets;
        if (hasArgument(context, "player")) {
            targets = cloudPlayersArgument(context, "player");
            if (targets.isEmpty()) {
                return success();
            }
        } else if (sender instanceof CloudPlayer player) {
            targets = List.of(player);
        } else {
            return usage();
        }

        ItemType type = hasArgument(context, "itemName") ? argumentValue(context, "itemName", ItemType.class) : null;
        Integer data = hasArgument(context, "data") ? argumentValue(context, "data", Integer.class) : null;
        int maxCount = hasArgument(context, "maxCount") ? argumentValue(context, "maxCount", Integer.class) : Integer.MAX_VALUE;
        Predicate<ItemStack> filter = filter(type, data);

        int total = 0;
        for (CloudPlayer target : targets) {
            total += clearOrCount(target, filter, maxCount);
        }

        boolean single = targets.size() == 1;
        Component subject = single ? Component.text(targets.getFirst().getName()) : Component.text(targets.size());
        String suffix = single ? ".single" : ".multiple";
        if (total == 0) {
            return failure(context, Component.translatable("cloudburst.command.clear.failed" + suffix, subject)
                    .color(NamedTextColor.RED));
        }

        String key = maxCount == 0 ? "cloudburst.command.clear.test" : "cloudburst.command.clear.success";
        CommandUtils.broadcastCommandMessage(sender, Component.translatable(key + suffix, Component.text(total), subject));
        return total;
    }

    private static Predicate<ItemStack> filter(ItemType type, Integer data) {
        if (type == null) {
            return stack -> true;
        }

        return stack -> stack.getType() == type
                && (data == null || CloudItemRegistry.get().getSerializer(type).getAuxValue(stack) == data);
    }

    private static int clearOrCount(CloudPlayer player, Predicate<ItemStack> filter, int maxCount) {
        List<ItemContainer> containers = new ArrayList<>(5);
        containers.add(player.getInventory());
        containers.add(player.getArmor());
        containers.add(player.getOffhand());

        InventoryScreen screen = player.getOpenInventory();
        if (screen != null) {
            screen.getSlots(SlotGroupTypes.CURSOR).ifPresent(containers::add);
            if (screen instanceof PlayerInventoryScreen inventoryScreen) {
                containers.add(inventoryScreen.getCraftingGrid());
            }
        }

        int count = 0;
        for (ItemContainer container : containers) {
            count += clearOrCount(container, filter, maxCount == 0 ? 0 : maxCount - count);
            if (maxCount > 0 && count >= maxCount) {
                break;
            }
        }

        return count;
    }

    private static int clearOrCount(ItemContainer container, Predicate<ItemStack> filter, int maxCount) {
        int count = 0;
        for (int slot = 0; slot < container.size(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty() || !filter.test(stack)) {
                continue;
            }

            if (maxCount == 0) {
                count += stack.getCount();
                continue;
            }

            int remove = Math.min(stack.getCount(), maxCount - count);
            container.setItem(slot, remove == stack.getCount() ? ItemStack.EMPTY : stack.withCount(stack.getCount() - remove));
            count += remove;
            if (count >= maxCount) {
                break;
            }
        }

        return count;
    }
}
