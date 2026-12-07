package org.cloudburstmc.server.permission;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.block.BlockPermissions;
import org.cloudburstmc.api.command.CommandPermissions;
import org.cloudburstmc.api.permission.Permission;
import org.cloudburstmc.api.permission.PermissionDefault;
import org.cloudburstmc.api.permission.PermissionManager;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Registers all built-in Cloudburst permission definitions at server startup.
 */
@UtilityClass
public class DefaultPermissions {

    private static final String ROOT = "cloudburst";

    /**
     * Registers the complete built-in permission graph.
     *
     * @param manager permission registry receiving the definitions
     */
    public static void registerCorePermissions(PermissionManager manager) {
        Objects.requireNonNull(manager, "manager");
        DefinitionSet definitions = new DefinitionSet();
        Permission parent = definitions.add(new Permission(ROOT, "Allows using all Cloudburst commands and utilities", PermissionDefault.SERVER_ADMINISTRATION));
        definitions.add(new Permission(BlockPermissions.BYPASS_SPAWN_PROTECTION, "Allows modifying blocks inside spawn protection", PermissionDefault.OPERATORS), parent);

        Permission broadcasts = definitions.add(new Permission(ROOT + ".broadcast", "Allows the user to receive all broadcast messages", PermissionDefault.PLAYER_MANAGEMENT), parent);
        definitions.add(new Permission(ROOT + ".broadcast.admin", "Allows the user to receive administrative broadcasts", PermissionDefault.PLAYER_MANAGEMENT), broadcasts);
        definitions.add(new Permission(ROOT + ".broadcast.user", "Allows the user to receive user broadcasts", PermissionDefault.EVERYONE), broadcasts);

        Permission commands = definitions.add(new Permission(ROOT + ".command", "Allows using all Cloudburst commands", PermissionDefault.SERVER_ADMINISTRATION), parent);
        definitions.add(new Permission(CommandPermissions.TARGET_SELECTORS, "Allows target selectors in commands", PermissionDefault.GAMEPLAY), commands);

        Permission whitelist = definitions.add(new Permission(ROOT + ".command.whitelist", "Allows the user to modify the server whitelist", PermissionDefault.PLAYER_MANAGEMENT), commands);
        definitions.add(new Permission(ROOT + ".command.whitelist.add", "Allows the user to add a player to the server whitelist", PermissionDefault.PLAYER_MANAGEMENT), whitelist);
        definitions.add(new Permission(ROOT + ".command.whitelist.remove", "Allows the user to remove a player from the server whitelist", PermissionDefault.PLAYER_MANAGEMENT), whitelist);
        definitions.add(new Permission(ROOT + ".command.whitelist.reload", "Allows the user to reload the server whitelist", PermissionDefault.PLAYER_MANAGEMENT), whitelist);
        definitions.add(new Permission(ROOT + ".command.whitelist.enable", "Allows the user to enable the server whitelist", PermissionDefault.PLAYER_MANAGEMENT), whitelist);
        definitions.add(new Permission(ROOT + ".command.whitelist.disable", "Allows the user to disable the server whitelist", PermissionDefault.PLAYER_MANAGEMENT), whitelist);
        definitions.add(new Permission(ROOT + ".command.whitelist.list", "Allows the user to list all players on the server whitelist", PermissionDefault.PLAYER_MANAGEMENT), whitelist);

        definitions.add(new Permission(ROOT + ".command.ban", "Allows the user to ban players", PermissionDefault.PLAYER_MANAGEMENT), commands);
        definitions.add(new Permission(ROOT + ".command.ban-ip", "Allows the user to ban IP addresses", PermissionDefault.PLAYER_MANAGEMENT), commands);
        definitions.add(new Permission(ROOT + ".command.banlist", "Allows the user to list active bans", PermissionDefault.PLAYER_MANAGEMENT), commands);
        definitions.add(new Permission(ROOT + ".command.pardon", "Allows the user to pardon players", PermissionDefault.PLAYER_MANAGEMENT), commands);
        definitions.add(new Permission(ROOT + ".command.pardon-ip", "Allows the user to pardon IP addresses", PermissionDefault.PLAYER_MANAGEMENT), commands);

        Permission op = definitions.add(new Permission(ROOT + ".command.op", "Allows the user to change operators", PermissionDefault.PLAYER_MANAGEMENT), commands);
        definitions.add(new Permission(ROOT + ".command.op.give", "Allows the user to give a player operator status", PermissionDefault.PLAYER_MANAGEMENT), op);
        definitions.add(new Permission(ROOT + ".command.op.take", "Allows the user to take a player's operator status", PermissionDefault.PLAYER_MANAGEMENT), op);
        definitions.add(new Permission(CommandPermissions.MANAGE_HIGHER_OPERATORS, "Allows managing operators above the user's own level", PermissionDefault.SERVER_ADMINISTRATION), commands);

        Permission save = definitions.add(new Permission(ROOT + ".command.save", "Allows the user to save the worlds", PermissionDefault.SERVER_ADMINISTRATION), commands);
        definitions.add(new Permission(ROOT + ".command.save.enable", "Allows the user to enable automatic saving", PermissionDefault.SERVER_ADMINISTRATION), save);
        definitions.add(new Permission(ROOT + ".command.save.disable", "Allows the user to disable automatic saving", PermissionDefault.SERVER_ADMINISTRATION), save);
        definitions.add(new Permission(ROOT + ".command.save.perform", "Allows the user to perform a manual save", PermissionDefault.SERVER_ADMINISTRATION), save);

        Permission time = definitions.add(new Permission(ROOT + ".command.time", "Allows the user to alter the time", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.time.add", "Allows the user to add or subtract daylight time", PermissionDefault.GAMEPLAY), time);
        definitions.add(new Permission(ROOT + ".command.time.set", "Allows the user to change the time", PermissionDefault.GAMEPLAY), time);
        definitions.add(new Permission(ROOT + ".command.time.query", "Allows the user to query the time", PermissionDefault.GAMEPLAY), time);

        Permission kill = definitions.add(new Permission(ROOT + ".command.kill", "Allows the user to kill players", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.kill.self", "Allows the user to kill themselves", PermissionDefault.GAMEPLAY), kill);
        definitions.add(new Permission(ROOT + ".command.kill.other", "Allows the user to kill other players", PermissionDefault.GAMEPLAY), kill);

        Permission gamemode = definitions.add(new Permission(ROOT + ".command.gamemode", "Allows the user to change the gamemode of players", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.gamemode.other", "Allows the user to change the gamemode of other players", PermissionDefault.GAMEPLAY), gamemode);

        definitions.add(new Permission(ROOT + ".command.me", "Allows the user to perform a chat action", PermissionDefault.EVERYONE), commands);
        definitions.add(new Permission(ROOT + ".command.tell", "Allows the user to privately message another player", PermissionDefault.EVERYONE), commands);
        definitions.add(new Permission(ROOT + ".command.say", "Allows the user to talk as the console", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.clear", "Allows the user to clear items from player inventories", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.give", "Allows the user to give items to players", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.effect", "Allows the user to give/take potion effects", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.particle", "Allows the user to create particle effects", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.setblock", "Allows the user to change blocks", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(CommandPermissions.TELEPORT, "Allows the user to teleport players", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.kick", "Allows the user to kick players", PermissionDefault.PLAYER_MANAGEMENT), commands);
        definitions.add(new Permission(ROOT + ".command.stop", "Allows the user to stop the server", PermissionDefault.SERVER_ADMINISTRATION), commands);
        definitions.add(new Permission(ROOT + ".command.list", "Allows the user to list all online players", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.help", "Allows the user to view the help menu", PermissionDefault.EVERYONE), commands);
        definitions.add(new Permission(ROOT + ".command.plugins", "Allows the user to view the list of plugins", PermissionDefault.SERVER_ADMINISTRATION), commands);
        definitions.add(new Permission(ROOT + ".command.version", "Allows the user to view the version of the server", PermissionDefault.EVERYONE), commands);
        definitions.add(new Permission(ROOT + ".command.defaultgamemode", "Allows the user to change the default gamemode", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.seed", "Allows the user to view the seed of the world", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.tps", "Allows the user to view server tick rates", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.tpsmemory", "Allows the user to view heap usage with /tps mem", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.mspt", "Allows the user to view server tick times", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.gamerule", "Sets or queries a game rule value", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.title", "Allows the user to send titles to players", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.spawnpoint", "Allows the user to change a player's spawnpoint", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.setworldspawn", "Allows the user to change the world spawn", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.weather", "Allows the user to change the weather", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.xp", "Allows the user to give experience", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.enchant", "Allows the user to enchant items", PermissionDefault.GAMEPLAY), commands);
        definitions.add(new Permission(ROOT + ".command.difficulty", "Allows the user to change the difficulty", PermissionDefault.GAMEPLAY), commands);

        Permission debug = definitions.add(new Permission(ROOT + ".command.debug", "Allows the user to use debug commands", PermissionDefault.SERVER_ADMINISTRATION), commands);
        definitions.add(new Permission(ROOT + ".command.debug.perform", "Allows the user to use the debug paste command", PermissionDefault.SERVER_ADMINISTRATION), debug);

        definitions.add(new Permission(ROOT + ".textcolor", "Allows the user to write colored text", PermissionDefault.GAMEPLAY), parent);
        definitions.register(manager);
    }

    private static final class DefinitionSet {

        private final Map<String, Permission> definitions = new LinkedHashMap<>();

        private Permission add(Permission permission) {
            if (this.definitions.putIfAbsent(permission.name(), permission) != null) {
                throw new IllegalArgumentException("Duplicate built-in permission: " + permission.name());
            }
            return permission;
        }

        private Permission add(Permission permission, Permission parent) {
            this.add(permission);
            Permission currentParent = this.definitions.get(parent.name());
            if (currentParent == null) {
                throw new IllegalArgumentException("Unknown parent permission: " + parent.name());
            }
            LinkedHashMap<String, Boolean> children = new LinkedHashMap<>(currentParent.children());
            children.put(permission.name(), true);
            this.definitions.put(parent.name(), currentParent.toBuilder().children(children).build());
            return permission;
        }

        private void register(PermissionManager manager) {
            manager.registerAll(this.definitions.values());
        }
    }
}
